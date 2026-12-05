package com.nexloko.lkl.module.infra.service.job;

import cn.hutool.core.util.IdUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.infra.controller.admin.job.vo.log.JobLogPageReqVO;
import com.nexloko.lkl.module.infra.dal.dataobject.job.JobLogDO;
import com.nexloko.lkl.module.infra.dal.mongo.job.JobLogMongoRepository;
import com.nexloko.lkl.module.infra.enums.job.JobLogStatusEnum;
import javax.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDateTime;

/**
 * Job 日志 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
@Slf4j
public class JobLogServiceImpl implements JobLogService {

    @Resource
    private JobLogMongoRepository jobLogMongoRepository;

    @Override
    public Long createJobLog(Long jobId, LocalDateTime beginTime,
                             String jobHandlerName, String jobHandlerParam, Integer executeIndex) {
        JobLogDO logDO = JobLogDO.builder().id(IdUtil.getSnowflakeNextId()).jobId(jobId).handlerName(jobHandlerName)
                .handlerParam(jobHandlerParam).executeIndex(executeIndex)
                .beginTime(beginTime).status(JobLogStatusEnum.RUNNING.getStatus()).build();
        try {
            jobLogMongoRepository.insert(logDO);
        } catch (Exception ex) {
            // 定时任务日志不能影响任务本身执行；返回已生成 ID，后续更新失败也只记录错误日志。
            log.error("[createJobLog][定时任务日志写入 MongoDB 失败，jobId({}) handlerName({}) logId({})]",
                    jobId, jobHandlerName, logDO.getId(), ex);
        }
        return logDO.getId();
    }

    @Override
    @Async
    public void updateJobLogResultAsync(Long logId, LocalDateTime endTime, Integer duration, boolean success, String result) {
        try {
            jobLogMongoRepository.updateResult(logId, endTime, duration,
                    success ? JobLogStatusEnum.SUCCESS.getStatus() : JobLogStatusEnum.FAILURE.getStatus(), result);
        } catch (Exception ex) {
            log.error("[updateJobLogResultAsync][logId({}) endTime({}) duration({}) success({}) result({})]",
                    logId, endTime, duration, success, result);
        }
    }

    @Override
    @SuppressWarnings("DuplicatedCode")
    public Integer cleanJobLog(Integer exceedDay, Integer deleteLimit) {
        int count = 0;
        LocalDateTime expireDate = LocalDateTime.now().minusDays(exceedDay);
        // 循环删除，直到没有满足条件的数据
        for (int i = 0; i < Short.MAX_VALUE; i++) {
            int deleteCount = jobLogMongoRepository.deleteByCreateTimeLt(expireDate, deleteLimit);
            count += deleteCount;
            // 达到删除预期条数，说明到底了
            if (deleteCount < deleteLimit) {
                break;
            }
        }
        return count;
    }

    @Override
    public JobLogDO getJobLog(Long id) {
        return jobLogMongoRepository.selectById(id);
    }

    @Override
    public PageResult<JobLogDO> getJobLogPage(JobLogPageReqVO pageReqVO) {
        return jobLogMongoRepository.selectPage(pageReqVO);
    }

}
