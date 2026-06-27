package com.nexloko.lkl.module.hotel.job.alert;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.alert.NotifyRecordService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 微信服务号告警推送失败重试任务。
 *
 * <p>使用方式：后台【基础设施 -> 定时任务】新增 Job：</p>
 * <ul>
 *     <li>处理器 Bean：notifyRecordRetryJob</li>
 *     <li>Cron：0 0/2 * * * ?（每 2 分钟）</li>
 *     <li>参数：单次重试数量，例如 100；为空默认 50。</li>
 * </ul>
 */
@Slf4j
@Component("notifyRecordRetryJob")
public class NotifyRecordRetryJob implements JobHandler {

    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 500;

    @Resource
    private NotifyRecordService notifyRecordService;

    @Override
    @TenantIgnore
    public String execute(String param) {
        int limit = parseLimit(param);
        int count = notifyRecordService.retryWaiting(limit);
        String result = String.format("微信服务号告警推送重试完成：本次处理 %s 条", count);
        log.info("[NotifyRecordRetryJob]{}", result);
        return result;
    }

    private int parseLimit(String param) {
        if (param == null || param.trim().isEmpty()) {
            return DEFAULT_LIMIT;
        }
        try {
            int value = Integer.parseInt(param.trim());
            if (value <= 0) {
                return DEFAULT_LIMIT;
            }
            return Math.min(value, MAX_LIMIT);
        } catch (Exception ex) {
            return DEFAULT_LIMIT;
        }
    }
}
