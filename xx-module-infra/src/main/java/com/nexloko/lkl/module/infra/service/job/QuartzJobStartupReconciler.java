package com.nexloko.lkl.module.infra.service.job;

import com.nexloko.lkl.framework.quartz.core.scheduler.SchedulerManager;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/** test/prod 启动后，把 infra_job 中的配置同步至当前环境的 Quartz JDBC JobStore。 */
@Slf4j
@Component
@Profile({"test", "prod"})
@ConditionalOnProperty(prefix = "lkl.scheduling", name = "enabled", havingValue = "true")
public class QuartzJobStartupReconciler {

    @Resource
    private SchedulerManager schedulerManager;
    @Resource
    private JobService jobService;

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        try {
            if (!schedulerManager.isRunning()) {
                log.error("[Quartz启动对账][拒绝执行] 当前 Scheduler 未启动；请检查 spring.quartz.auto-startup");
                return;
            }
            log.info("[Quartz启动对账][开始] scheduler={}", schedulerManager.getSchedulerName());
            jobService.syncJob();
            log.info("[Quartz启动对账][成功] scheduler={}", schedulerManager.getSchedulerName());
        } catch (Exception ex) {
            // 不终止 MQTT/HTTP 服务，但记录明确错误；运维须处理该异常。
            log.error("[Quartz启动对账][失败] 定时任务可能缺失，请检查日志或手动执行 /infra/job/sync", ex);
        }
    }
}
