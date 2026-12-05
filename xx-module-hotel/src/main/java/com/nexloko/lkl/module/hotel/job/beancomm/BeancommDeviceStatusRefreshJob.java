package com.nexloko.lkl.module.hotel.job.beancomm;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.service.beancomm.BeancommDeviceOnlineStatusService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;

/**
 * 翼数设备在线/离线状态刷新任务。
 *
 * <p>推荐配置：</p>
 * <ul>
 *     <li>处理器 Bean：beancommDeviceStatusRefreshJob</li>
 *     <li>参数：pending</li>
 *     <li>Cron：0/10 * * * * ? 或 0/30 * * * * ?</li>
 * </ul>
 *
 * <p>参数说明：</p>
 * <ul>
 *     <li>pending：只消费翼数 callback 标记的待刷新门店，轻量、高频推荐。</li>
 *     <li>all/full：全局刷新全部已绑定翼数房间，不再默认限制 300 个。</li>
 *     <li>storeId：刷新指定门店全部已绑定翼数房间，例如 47。</li>
 *     <li>storeId,limit：刷新指定门店前 limit 个房间，例如 47,500。limit 仅用于人工限流排查。</li>
 * </ul>
 */
@Slf4j
@Component("beancommDeviceStatusRefreshJob")
public class BeancommDeviceStatusRefreshJob implements JobHandler {

    /**
     * 0 表示不限制。设备在线状态是实时状态，不能默认 LIMIT 300，否则大面积恢复时会多轮慢慢同步。
     */
    private static final int NO_LIMIT = 0;
    private static final int MAX_LIMIT = 50_000;

    private static final String MODE_PENDING = "pending";
    private static final String MODE_ALL = "all";
    private static final String MODE_FULL = "full";

    @Resource
    private BeancommDeviceOnlineStatusService beancommDeviceOnlineStatusService;

    @PostConstruct
    public void init() {
        log.info("[BeancommDeviceStatusRefreshJob][init][Bean已注册][beanName=beancommDeviceStatusRefreshJob, executor={}]", currentExecutor());
    }

    @Override
    @TenantIgnore
    public String execute(String param) {
        JobParam jobParam = parseParam(param);

        if (MODE_PENDING.equals(jobParam.mode)) {
            int refreshed = beancommDeviceOnlineStatusService.refreshPendingStoreStatusRequests();
            String result = String.format("翼数设备在线/离线状态待刷新门店处理完成：refreshedRoomCount=%s，executor=%s", refreshed, currentExecutor());
            log.info("[BeancommDeviceStatusRefreshJob]{}", result);
            return result;
        }

        if (jobParam.storeId != null) {
            int refreshed = beancommDeviceOnlineStatusService.refreshStoreBoundRoomStatus(jobParam.storeId, jobParam.limit);
            String result = String.format("翼数设备在线/离线状态门店全量刷新完成：storeId=%s，本次刷新房间=%s 个，limit=%s，executor=%s",
                    jobParam.storeId, refreshed, showLimit(jobParam.limit), currentExecutor());
            log.info("[BeancommDeviceStatusRefreshJob]{}", result);
            return result;
        }

        // all/full/空参数：全局全量刷新。这里不再默认 300，避免必须执行多次定时任务。
        int refreshed = beancommDeviceOnlineStatusService.refreshBoundRoomStatus(jobParam.limit);
        String result = String.format("翼数设备在线/离线状态全局全量刷新完成：本次刷新房间=%s 个，limit=%s，executor=%s",
                refreshed, showLimit(jobParam.limit), currentExecutor());
        log.info("[BeancommDeviceStatusRefreshJob]{}", result);
        return result;
    }

    private String showLimit(Integer limit) {
        return limit == null || limit <= 0 ? "ALL" : String.valueOf(limit);
    }

    private String currentExecutor() {
        try {
            String host = InetAddress.getLocalHost().getHostName();
            String runtime = ManagementFactory.getRuntimeMXBean().getName();
            return host + "/" + runtime;
        } catch (Exception e) {
            return ManagementFactory.getRuntimeMXBean().getName();
        }
    }

    private JobParam parseParam(String param) {
        JobParam result = new JobParam();
        result.limit = NO_LIMIT;
        result.mode = MODE_ALL;

        if (param == null || param.trim().isEmpty()) {
            return result;
        }

        String text = param.trim();
        String lower = text.toLowerCase();
        if (MODE_PENDING.equals(lower)) {
            result.mode = MODE_PENDING;
            return result;
        }
        if (MODE_ALL.equals(lower) || MODE_FULL.equals(lower)) {
            result.mode = MODE_ALL;
            return result;
        }

        String[] parts = text.split(",");
        if (parts.length == 1) {
            Integer onlyLimit = parseInteger(parts[0]);
            if (onlyLimit != null) {
                result.limit = normalizeLimit(onlyLimit);
                return result;
            }
            result.storeId = parseLong(parts[0]);
            return result;
        }

        result.storeId = parseLong(parts[0]);
        Integer limit = parseInteger(parts[1]);
        if (limit != null) {
            result.limit = normalizeLimit(limit);
        }
        return result;
    }

    private Integer normalizeLimit(Integer value) {
        if (value == null || value <= 0) {
            return NO_LIMIT;
        }
        return Math.min(value, MAX_LIMIT);
    }

    private Long parseLong(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private Integer parseInteger(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private static class JobParam {
        private String mode;
        private Long storeId;
        private Integer limit;
    }
}
