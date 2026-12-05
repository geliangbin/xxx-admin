package com.nexloko.lkl.framework.quartz.config;

import com.nexloko.lkl.framework.quartz.core.scheduler.SchedulerManager;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Scheduler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;

import java.util.Optional;

/**
 * 定时任务 Configuration
 */
@AutoConfiguration
@Slf4j
public class LklQuartzAutoConfiguration {

    @Bean
    public SchedulerManager schedulerManager(Optional<Scheduler> scheduler,
                                             @Value("${lkl.scheduling.enabled:false}") boolean enabled) {
        // dev 即使 Quartz Scheduler Bean 已创建，也禁止手动触发/同步写入共享 QRTZ 表。
        if (!enabled || !scheduler.isPresent()) {
            log.info("[定时任务 - 已禁用][参考 https://doc.iocoder.cn/job/ 开启]");
            return new SchedulerManager(null);
        }
        return new SchedulerManager(scheduler.get());
    }

}
