package com.nexloko.lkl.framework.quartz.core.scheduler;

import com.nexloko.lkl.framework.quartz.core.enums.JobDataKeyEnum;
import com.nexloko.lkl.framework.quartz.core.handler.JobHandlerInvoker;
import org.quartz.*;

import java.util.Objects;
import java.util.TimeZone;

import static com.nexloko.lkl.framework.common.exception.enums.GlobalErrorCodeConstants.NOT_IMPLEMENTED;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;

/**
 * {@link Scheduler} 的管理器，负责创建任务
 *
 * 考虑到实现的简洁性，我们使用 jobHandlerName 作为唯一标识，即：
 * 1. Job 的 {@link JobDetail#getKey()}
 * 2. Trigger 的 {@link Trigger#getKey()}
 *
 * 另外，jobHandlerName 对应到 Spring Bean 的名字，直接调用
 *
 * @author jack
 */
public class SchedulerManager {

    private final Scheduler scheduler;

    public SchedulerManager(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    /**
     * 添加 Job 到 Quartz 中
     *
     * @param jobId 任务编号
     * @param jobHandlerName 任务处理器的名字
     * @param jobHandlerParam 任务处理器的参数
     * @param cronExpression CRON 表达式
     * @param retryCount 重试次数
     * @param retryInterval 重试间隔
     * @throws SchedulerException 添加异常
     */
    public void addJob(Long jobId, String jobHandlerName, String jobHandlerParam, String cronExpression,
                       Integer retryCount, Integer retryInterval)
            throws SchedulerException {
        validateScheduler();
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        // 创建 JobDetail 对象
        JobDetail jobDetail = JobBuilder.newJob(JobHandlerInvoker.class)
                .usingJobData(JobDataKeyEnum.JOB_ID.name(), jobId)
                .usingJobData(JobDataKeyEnum.JOB_HANDLER_NAME.name(), jobHandlerName)
                .withIdentity(jobHandlerName).build();
        // 创建 Trigger 对象
        Trigger trigger = this.buildTrigger(jobHandlerName, jobHandlerParam, cronExpression, retryCount, retryInterval);
        // 新增 Job 调度
        scheduler.scheduleJob(jobDetail, trigger);
    }

    /**
     * 更新 Job 到 Quartz
     *
     * @param jobHandlerName 任务处理器的名字
     * @param jobHandlerParam 任务处理器的参数
     * @param cronExpression CRON 表达式
     * @param retryCount 重试次数
     * @param retryInterval 重试间隔
     * @throws SchedulerException 更新异常
     */
    public void updateJob(Long jobId, String oldJobHandlerName, String newJobHandlerName, String jobHandlerParam, String cronExpression,
                          Integer retryCount, Integer retryInterval)
            throws SchedulerException {
        validateScheduler();
        oldJobHandlerName = normalizeJobHandlerName(oldJobHandlerName);
        newJobHandlerName = normalizeJobHandlerName(newJobHandlerName);

        if (oldJobHandlerName.equals(newJobHandlerName)) {
            reconcileJob(jobId, newJobHandlerName, jobHandlerParam, cronExpression, retryCount, retryInterval, true);
            return;
        }
        // 改名必须清理旧 JobKey；普通参数/Cron 更新绝不删建。
        // 删除再创建，保证 Quartz JDBC 表中的 JobDataMap 与 system_job 最新配置一致。
        if (scheduler.checkExists(new JobKey(oldJobHandlerName))) {
            scheduler.pauseTrigger(new TriggerKey(oldJobHandlerName));
            scheduler.unscheduleJob(new TriggerKey(oldJobHandlerName));
            scheduler.deleteJob(new JobKey(oldJobHandlerName));
        }
        if (!newJobHandlerName.equals(oldJobHandlerName) && scheduler.checkExists(new JobKey(newJobHandlerName))) {
            scheduler.pauseTrigger(new TriggerKey(newJobHandlerName));
            scheduler.unscheduleJob(new TriggerKey(newJobHandlerName));
            scheduler.deleteJob(new JobKey(newJobHandlerName));
        }
        addJob(jobId, newJobHandlerName, jobHandlerParam, cronExpression, retryCount, retryInterval);
    }

    /**
     * 删除 Quartz 中的 Job
     *
     * @param jobHandlerName 任务处理器的名字
     * @throws SchedulerException 删除异常
     */
    public void deleteJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        // 暂停 Trigger 对象
        scheduler.pauseTrigger(new TriggerKey(jobHandlerName));
        // 取消并删除 Job 调度
        scheduler.unscheduleJob(new TriggerKey(jobHandlerName));
        scheduler.deleteJob(new JobKey(jobHandlerName));
    }

    /**
     * 暂停 Quartz 中的 Job
     *
     * @param jobHandlerName 任务处理器的名字
     * @throws SchedulerException 暂停异常
     */
    public void pauseJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        scheduler.pauseJob(new JobKey(jobHandlerName));
    }

    /**
     * 启动 Quartz 中的 Job
     *
     * @param jobHandlerName 任务处理器的名字
     * @throws SchedulerException 启动异常
     */
    public void resumeJob(String jobHandlerName) throws SchedulerException {
        validateScheduler();
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        scheduler.resumeJob(new JobKey(jobHandlerName));
        scheduler.resumeTrigger(new TriggerKey(jobHandlerName));
    }

    /**
     * 立即触发一次 Quartz 中的 Job
     *
     * @param jobId 任务编号
     * @param jobHandlerName 任务处理器的名字
     * @param jobHandlerParam 任务处理器的参数
     * @throws SchedulerException 触发异常
     */
    public void triggerJob(Long jobId, String jobHandlerName, String jobHandlerParam)
            throws SchedulerException {
        validateScheduler();
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        // 触发任务
        JobDataMap data = new JobDataMap(); // 无需重试，所以不设置 retryCount 和 retryInterval
        data.put(JobDataKeyEnum.JOB_ID.name(), jobId);
        data.put(JobDataKeyEnum.JOB_HANDLER_NAME.name(), jobHandlerName);
        data.put(JobDataKeyEnum.JOB_HANDLER_PARAM.name(), jobHandlerParam);
        JobKey key = new JobKey(jobHandlerName);
        if (!scheduler.checkExists(key)) {
            throw new SchedulerException("Quartz JobDetail 不存在：scheduler=" + scheduler.getSchedulerName()
                    + ", handler=" + jobHandlerName + "；请先执行任务同步/自动对账");
        }
        if (!scheduler.isStarted() || scheduler.isInStandbyMode()) {
            throw new SchedulerException("Quartz 调度器未启动：" + scheduler.getSchedulerName());
        }
        scheduler.triggerJob(key, data);
    }

    /**
     * 以 infra_job 为源进行单任务幂等对账。不删除再创建，避免已有有效 Trigger 的短暂消失。
     * 只修复当前 Scheduler Name 的数据，绝不跨环境迁移旧 QRTZ 数据。
     */
    public void reconcileJob(Long jobId, String handlerName, String handlerParam, String cron,
                             Integer retryCount, Integer retryInterval, boolean enabled) throws SchedulerException {
        validateScheduler();
        handlerName = normalizeJobHandlerName(handlerName);
        JobKey jobKey = new JobKey(handlerName);
        TriggerKey triggerKey = new TriggerKey(handlerName);
        JobDetail desired = buildJobDetail(jobId, handlerName);

        JobDetail existing = scheduler.getJobDetail(jobKey);
        if (existing == null) {
            try {
                scheduler.addJob(desired, false);
            } catch (ObjectAlreadyExistsException concurrentRegistration) {
                // 另一台 Quartz 集群节点同时注册，下面重新读取并修正即可。
            }
        } else if (!Objects.equals(existing.getJobClass(), desired.getJobClass())
                || !Objects.equals(existing.getJobDataMap().get(JobDataKeyEnum.JOB_ID.name()), jobId)
                || !Objects.equals(existing.getJobDataMap().get(JobDataKeyEnum.JOB_HANDLER_NAME.name()), handlerName)) {
            scheduler.addJob(desired, true);
        }

        Trigger existingTrigger = scheduler.getTrigger(triggerKey);
        Trigger desiredTrigger = buildTrigger(handlerName, handlerParam, cron, retryCount, retryInterval)
                .getTriggerBuilder().forJob(jobKey).build();
        if (existingTrigger == null) {
            try {
                scheduler.scheduleJob(desiredTrigger);
            } catch (ObjectAlreadyExistsException concurrentRegistration) {
                existingTrigger = scheduler.getTrigger(triggerKey);
            }
        }
        if (existingTrigger != null && !triggerMatches(existingTrigger, cron, handlerParam,
                retryCount, retryInterval, jobKey)) {
            scheduler.rescheduleJob(triggerKey, desiredTrigger);
        }
        if (enabled) {
            // Scheduler.resumeJob 不会创建缺失的 JobDetail，上面已确保存在。
            scheduler.resumeJob(jobKey);
            scheduler.resumeTrigger(triggerKey);
        } else {
            scheduler.pauseJob(jobKey);
        }
    }

    private JobDetail buildJobDetail(Long jobId, String handlerName) {
        return JobBuilder.newJob(JobHandlerInvoker.class)
                .withIdentity(handlerName)
                .usingJobData(JobDataKeyEnum.JOB_ID.name(), jobId)
                .usingJobData(JobDataKeyEnum.JOB_HANDLER_NAME.name(), handlerName)
                .storeDurably()
                .build();
    }

    private boolean triggerMatches(Trigger trigger, String cron, String param, Integer count,
                                   Integer interval, JobKey jobKey) {
        if (!(trigger instanceof CronTrigger) || !jobKey.equals(trigger.getJobKey())) {
            return false;
        }
        CronTrigger ct = (CronTrigger) trigger;
        JobDataMap data = ct.getJobDataMap();
        return Objects.equals(ct.getCronExpression(), cron)
                && Objects.equals(ct.getTimeZone().getID(), "Asia/Shanghai")
                && Objects.equals(data.get(JobDataKeyEnum.JOB_HANDLER_PARAM.name()), param)
                && Objects.equals(data.get(JobDataKeyEnum.JOB_RETRY_COUNT.name()), count)
                && Objects.equals(data.get(JobDataKeyEnum.JOB_RETRY_INTERVAL.name()), interval);
    }

    /** 所有写操作需要真实启动的 Scheduler；dev 将在此处明确拒绝。 */
    public void requireActiveScheduler() throws SchedulerException {
        validateScheduler();
        if (!isRunning()) {
            throw new SchedulerException("Quartz 未启动，不允许执行任务管理写操作：" + scheduler.getSchedulerName());
        }
    }

    public String getSchedulerName() throws SchedulerException {
        validateScheduler();
        return scheduler.getSchedulerName();
    }

    public boolean isRunning() throws SchedulerException {
        validateScheduler();
        return scheduler.isStarted() && !scheduler.isInStandbyMode() && !scheduler.isShutdown();
    }

    private Trigger buildTrigger(String jobHandlerName, String jobHandlerParam, String cronExpression,
                                 Integer retryCount, Integer retryInterval) {
        jobHandlerName = normalizeJobHandlerName(jobHandlerName);
        return TriggerBuilder.newTrigger()
                .withIdentity(jobHandlerName)
                .withSchedule(CronScheduleBuilder.cronSchedule(cronExpression)
                        .inTimeZone(TimeZone.getTimeZone("Asia/Shanghai"))
                        .withMisfireHandlingInstructionDoNothing())
                .usingJobData(JobDataKeyEnum.JOB_HANDLER_PARAM.name(), jobHandlerParam)
                .usingJobData(JobDataKeyEnum.JOB_RETRY_COUNT.name(), retryCount)
                .usingJobData(JobDataKeyEnum.JOB_RETRY_INTERVAL.name(), retryInterval)
                .build();
    }

    private void validateScheduler() {
        if (scheduler == null) {
            throw exception0(NOT_IMPLEMENTED.getCode(),
                    "[定时任务 - 已禁用][参考 https://doc.iocoder.cn/job/ 开启]");
        }
    }

    private String normalizeJobHandlerName(String jobHandlerName) {
        return jobHandlerName == null ? null : jobHandlerName.trim();
    }

}
