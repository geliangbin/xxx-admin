package com.nexloko.lkl.module.hotel.job.alert;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 门锁长期未连接扫描任务。
 *
 * <p>使用方式：后台【基础设施 -> 定时任务】新增 Job：</p>
 * <ul>
 *     <li>处理器 Bean：lockDisconnectedScanJob</li>
 *     <li>Cron：0 0 3 * * ?（每天凌晨 3 点）或按门店运维需要调整</li>
 *     <li>参数格式：storeId,minutes,limit，例如：162,1440,200</li>
 * </ul>
 */
@Slf4j
@Component("lockDisconnectedScanJob")
public class LockDisconnectedScanJob implements JobHandler {

    @Resource
    private AlertEventService alertEventService;

    @Override
    @TenantIgnore
    public String execute(String param) {
        JobParam jobParam = parseParam(param);
        if (jobParam.storeId == null) {
            return "门锁长期未连接扫描跳过：请按 storeId,minutes,limit 格式配置参数，例如 162,1440,200";
        }
        int count = alertEventService.scanDisconnectedLocks(jobParam.storeId, jobParam.minutes, jobParam.limit);
        String result = String.format("门锁长期未连接扫描完成：storeId=%s，minutes=%s，生成告警=%s 条",
                jobParam.storeId, jobParam.minutes, count);
        log.info("[LockDisconnectedScanJob]{}", result);
        return result;
    }

    private JobParam parseParam(String param) {
        JobParam result = new JobParam();
        result.minutes = 1440;
        result.limit = 200;
        if (param == null || param.trim().isEmpty()) {
            return result;
        }
        String[] parts = param.split(",");
        result.storeId = parseLong(parts, 0);
        Integer minutes = parseInteger(parts, 1);
        Integer limit = parseInteger(parts, 2);
        if (minutes != null && minutes > 0) {
            result.minutes = minutes;
        }
        if (limit != null && limit > 0) {
            result.limit = Math.min(limit, 1000);
        }
        return result;
    }

    private Long parseLong(String[] parts, int index) {
        if (parts == null || parts.length <= index) {
            return null;
        }
        try {
            return Long.valueOf(parts[index].trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private Integer parseInteger(String[] parts, int index) {
        if (parts == null || parts.length <= index) {
            return null;
        }
        try {
            return Integer.valueOf(parts[index].trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private static class JobParam {
        private Long storeId;
        private Integer minutes;
        private Integer limit;
    }
}
