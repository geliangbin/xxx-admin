package com.nexloko.lkl.module.hotel.job.liveorder;

import cn.hutool.core.collection.CollUtil;
import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 入住单自动退房任务。
 *
 * 业务背景：
 * 房态页倒计时到 0 分钟后，如果只靠前端刷新，后台订单仍可能保持 status = 1。
 * 这样其它终端、其它页面重新查询时，仍会把房间展示为“在住”。
 *
 * 处理策略：
 * 1. 查询 live_out_at <= 当前时间 且 status = 1 的入住单；
 * 2. 调用 liveOrderService.autoCheckOut(orderId, storeId)；
 * 3. checkOut 内部会同时更新：
 *    - h_live_order.status = 2
 *    - h_guests 离店状态
 *    - h_room.live_status = 2
 *    - h_room.clean_state = 脏房
 * 4. 单条失败不影响后续订单，避免一个脏数据卡住整个任务。
 *
 * 使用方式：
 * 在后台【基础设施 -> 定时任务】里新增 Job：
 * - 处理器 Bean：liveOrderAutoCheckOutJob
 * - Cron：0 0/1 * * * ?  （每分钟执行一次）
 * - 参数：可填单次处理数量，例如 200；为空默认 200。
 */
@Slf4j
@Component("liveOrderAutoCheckOutJob")
public class LiveOrderAutoCheckOutJob implements JobHandler {

    private static final int DEFAULT_LIMIT = 200;
    private static final int MAX_LIMIT = 1000;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private LiveOrderService liveOrderService;

    @Override
    @TenantIgnore
    public String execute(String param) {
        int limit = parseLimit(param);
        LocalDateTime now = LocalDateTime.now();

        List<LiveOrderDO> expiredOrders = liveOrderMapper.selectExpiredLivingOrders(now, limit);
        if (CollUtil.isEmpty(expiredOrders)) {
            return "没有需要自动退房的入住单";
        }

        int successCount = 0;
        int failCount = 0;

        for (LiveOrderDO order : expiredOrders) {
            if (order == null || order.getId() == null || order.getStoreId() == null) {
                failCount++;
                log.warn("[LiveOrderAutoCheckOutJob][跳过异常订单，order={}]", order);
                continue;
            }

            try {
                liveOrderService.autoCheckOut(order.getId(), order.getStoreId());
                successCount++;
            } catch (Exception ex) {
                failCount++;
                log.warn("[LiveOrderAutoCheckOutJob][自动退房失败，orderId={}, storeId={}, liveOutAt={}]",
                        order.getId(), order.getStoreId(), order.getLiveOutAt(), ex);
            }
        }

        String result = String.format("自动退房完成：扫描 %s 条，成功 %s 条，失败 %s 条",
                expiredOrders.size(), successCount, failCount);
        log.info("[LiveOrderAutoCheckOutJob]{}", result);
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
        } catch (NumberFormatException ex) {
            log.warn("[LiveOrderAutoCheckOutJob][参数不是数字，使用默认 limit，param={}]", param);
            return DEFAULT_LIMIT;
        }
    }
}
