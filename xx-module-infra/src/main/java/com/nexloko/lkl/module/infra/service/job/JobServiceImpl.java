package com.nexloko.lkl.module.infra.service.job;

import cn.hutool.extra.spring.SpringUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.quartz.core.scheduler.SchedulerManager;
import com.nexloko.lkl.framework.quartz.core.util.CronUtils;
import com.nexloko.lkl.module.infra.controller.admin.job.vo.job.JobPageReqVO;
import com.nexloko.lkl.module.infra.controller.admin.job.vo.job.JobSaveReqVO;
import com.nexloko.lkl.module.infra.dal.dataobject.job.JobDO;
import com.nexloko.lkl.module.infra.dal.mysql.job.JobMapper;
import com.nexloko.lkl.module.infra.enums.job.JobStatusEnum;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.containsAny;
import static com.nexloko.lkl.module.infra.enums.ErrorCodeConstants.*;

/**
 * 定时任务 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
@Slf4j
public class JobServiceImpl implements JobService {

    @Resource
    private JobMapper jobMapper;

    @Resource
    private SchedulerManager schedulerManager;

    @Resource
    private RedissonClient redissonClient;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createJob(JobSaveReqVO createReqVO) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        normalizeJobSaveReqVO(createReqVO);
        validateCronExpression(createReqVO.getCronExpression());
        // 1.1 校验唯一性
        if (jobMapper.selectByHandlerName(createReqVO.getHandlerName()) != null) {
            throw exception(JOB_HANDLER_EXISTS);
        }
        // 1.2 校验 JobHandler 是否存在
        validateJobHandlerExists(createReqVO.getHandlerName());

        // 2. 插入 JobDO
        JobDO job = BeanUtils.toBean(createReqVO, JobDO.class);
        job.setStatus(JobStatusEnum.INIT.getStatus());
        fillJobMonitorTimeoutEmpty(job);
        jobMapper.insert(job);

        // 3.1 添加 Job 到 Quartz 中
        schedulerManager.addJob(job.getId(), job.getHandlerName(), job.getHandlerParam(), job.getCronExpression(),
                createReqVO.getRetryCount(), createReqVO.getRetryInterval());
        // 3.2 更新 JobDO
        JobDO updateObj = JobDO.builder().id(job.getId()).status(JobStatusEnum.NORMAL.getStatus()).build();
        jobMapper.updateById(updateObj);
        return job.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateJob(JobSaveReqVO updateReqVO) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        normalizeJobSaveReqVO(updateReqVO);
        validateCronExpression(updateReqVO.getCronExpression());
        // 1.1 校验存在
        JobDO job = validateJobExists(updateReqVO.getId());
        // 1.2 只有开启状态，才可以修改.原因是，如果出暂停状态，修改 Quartz Job 时，会导致任务又开始执行
        if (!job.getStatus().equals(JobStatusEnum.NORMAL.getStatus())) {
            throw exception(JOB_UPDATE_ONLY_NORMAL_STATUS);
        }
        // 1.3 校验 JobHandler 是否存在
        validateJobHandlerExists(updateReqVO.getHandlerName());

        // 2. 更新 JobDO
        JobDO updateObj = BeanUtils.toBean(updateReqVO, JobDO.class);
        fillJobMonitorTimeoutEmpty(updateObj);
        jobMapper.updateById(updateObj);

        // 3. 更新 Job 到 Quartz 中
        schedulerManager.updateJob(job.getId(), job.getHandlerName(), updateReqVO.getHandlerName(),
                updateReqVO.getHandlerParam(), updateReqVO.getCronExpression(),
                updateReqVO.getRetryCount(), updateReqVO.getRetryInterval());
    }

    private void validateJobHandlerExists(String handlerName) {
        try {
            Object handler = SpringUtil.getBean(handlerName);
            assert handler != null;
            if (!(handler instanceof JobHandler)) {
                throw exception(JOB_HANDLER_BEAN_TYPE_ERROR);
            }
        } catch (NoSuchBeanDefinitionException e) {
            throw exception(JOB_HANDLER_BEAN_NOT_EXISTS);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateJobStatus(Long id, Integer status) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        // 校验 status
        if (!containsAny(status, JobStatusEnum.NORMAL.getStatus(), JobStatusEnum.STOP.getStatus())) {
            throw exception(JOB_CHANGE_STATUS_INVALID);
        }
        // 校验存在
        JobDO job = validateJobExists(id);
        // 校验是否已经为当前状态
        if (job.getStatus().equals(status)) {
            throw exception(JOB_CHANGE_STATUS_EQUALS);
        }
        // 更新 Job 状态
        JobDO updateObj = JobDO.builder().id(id).status(status).build();
        jobMapper.updateById(updateObj);

        // 更新状态 Job 到 Quartz 中
        if (JobStatusEnum.NORMAL.getStatus().equals(status)) { // 开启
            validateJobHandlerExists(job.getHandlerName());
            schedulerManager.reconcileJob(job.getId(), job.getHandlerName(), job.getHandlerParam(),
                    job.getCronExpression(), job.getRetryCount(), job.getRetryInterval(), true);
        } else { // 暂停
            schedulerManager.pauseJob(job.getHandlerName());
        }
    }

    @Override
    public void triggerJob(Long id) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        // 校验存在
        JobDO job = validateJobExists(id);

        // 已暂停任务禁止人工触发，避免 Quartz 产生长期悬挂的 MT_* Simple Trigger。
        if (!Objects.equals(job.getStatus(), JobStatusEnum.NORMAL.getStatus())) {
            throw new SchedulerException("任务处于暂停/初始化状态，不允许立即触发：" + job.getHandlerName());
        }
        // 先恢复缺失的 JobDetail/Trigger，再进行人工触发。
        validateJobHandlerExists(job.getHandlerName());
        schedulerManager.reconcileJob(job.getId(), job.getHandlerName(), job.getHandlerParam(),
                job.getCronExpression(), job.getRetryCount(), job.getRetryInterval(),
                Objects.equals(job.getStatus(), JobStatusEnum.NORMAL.getStatus()));
        schedulerManager.triggerJob(job.getId(), job.getHandlerName(), job.getHandlerParam());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncJob() throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        String schedulerName = schedulerManager.getSchedulerName();
        RLock lock = redissonClient.getLock("lkl:quartz:job-reconcile:" + schedulerName);
        // 多实例不能并发补注册。watchdog 续约，不能使用固定时间导致对账未完成就解锁。
        if (!lock.tryLock()) {
            log.info("[syncJob][另一个实例正在同步，scheduler={}，本次跳过]", schedulerName);
            return;
        }
        int repaired = 0;
        int errors = 0;
        try {
            List<JobDO> jobs = jobMapper.selectList();
            for (JobDO job : jobs) {
                String handler = normalizeHandlerName(job.getHandlerName());
                try {
                    // 已删除任务不从 Mapper 返回；有效任务（包含暂停）都需要在本环境存在。
                    validateJobHandlerExists(handler);
                    validateCronExpression(job.getCronExpression());
                    schedulerManager.reconcileJob(job.getId(), handler, job.getHandlerParam(),
                            job.getCronExpression(), job.getRetryCount(), job.getRetryInterval(),
                            Objects.equals(job.getStatus(), JobStatusEnum.NORMAL.getStatus()));
                    repaired++;
                } catch (Exception e) {
                    errors++;
                    log.error("[syncJob][任务对账失败] scheduler={}, id={}, handler={}",
                            schedulerName, job.getId(), handler, e);
                }
            }
            log.info("[syncJob][对账结束] scheduler={}, success={}, failed={}", schedulerName, repaired, errors);
            // 让管理端知道有错误，不把错误伪装成同步成功。
            if (errors > 0) {
                throw new SchedulerException("Quartz 对账失败 " + errors + " 个任务，请检查服务日志和 Bean 注册情况");
            }
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteJob(Long id) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        // 校验存在
        JobDO job = validateJobExists(id);
        // 更新
        jobMapper.deleteById(id);

        // 删除 Job 到 Quartz 中
        schedulerManager.deleteJob(job.getHandlerName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteJobList(List<Long> ids) throws SchedulerException {
        schedulerManager.requireActiveScheduler();
        // 批量删除
        List<JobDO> jobs = jobMapper.selectByIds(ids);
        jobMapper.deleteByIds(ids);

        // 删除 Job 到 Quartz 中
        for (JobDO job : jobs) {
            schedulerManager.deleteJob(job.getHandlerName());
        }
    }

    private JobDO validateJobExists(Long id) {
        JobDO job = jobMapper.selectById(id);
        if (job == null) {
            throw exception(JOB_NOT_EXISTS);
        }
        return job;
    }

    private void normalizeJobSaveReqVO(JobSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setHandlerName(normalizeHandlerName(reqVO.getHandlerName()));
        reqVO.setCronExpression(reqVO.getCronExpression() == null ? null : reqVO.getCronExpression().trim());
        reqVO.setHandlerParam(reqVO.getHandlerParam() == null ? null : reqVO.getHandlerParam().trim());
    }

    private String normalizeHandlerName(String handlerName) {
        return handlerName == null ? null : handlerName.trim();
    }

    private void validateCronExpression(String cronExpression) {
        if (!CronUtils.isValid(cronExpression)) {
            throw exception(JOB_CRON_EXPRESSION_VALID);
        }
    }

    @Override
    public JobDO getJob(Long id) {
        return jobMapper.selectById(id);
    }

    @Override
    public PageResult<JobDO> getJobPage(JobPageReqVO pageReqVO) {
        return jobMapper.selectPage(pageReqVO);
    }

    private static void fillJobMonitorTimeoutEmpty(JobDO job) {
        if (job.getMonitorTimeout() == null) {
            job.setMonitorTimeout(0);
        }
    }

}
