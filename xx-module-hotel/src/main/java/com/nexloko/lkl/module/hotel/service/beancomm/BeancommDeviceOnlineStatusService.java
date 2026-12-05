package com.nexloko.lkl.module.hotel.service.beancomm;

import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;

/**
 * 翼数设备在线状态同步服务。
 *
 * <p>核心原则：</p>
 * <ul>
 *     <li>h_device.online_status 是后台设备列表、首页统计、自有 IoT 设备页的统一在线状态来源。</li>
 *     <li>h_room_device_bind.beancomm_online_status 是房间维度展示翼数设备状态的冗余字段。</li>
 *     <li>callback 负责实时同步，定时任务通过 /room/status 兜底修正。</li>
 * </ul>
 */
public interface BeancommDeviceOnlineStatusService {

    /**
     * 处理翼数设备状态/透传 callback，尽可能实时同步在线状态和最近状态。
     */
    void handleNotify(BeancommDeviceNotifyDTO notifyDTO, String rawBody);

    /**
     * 刷新全部已绑定翼数酒店房间的设备状态。
     *
     * @param limit 本次最多刷新多少个房间；为空或小于等于 0 时使用默认值。
     * @return 实际成功刷新房间数
     */
    int refreshBoundRoomStatus(Integer limit);

    /**
     * 刷新单个门店下已绑定翼数房间的设备状态。
     *
     * @param storeId 门店 ID
     * @param limit 本次最多刷新多少个房间；为空或小于等于 0 时不限制，保证一次任务全量刷新。
     * @return 实际成功刷新房间数
     */
    int refreshStoreBoundRoomStatus(Long storeId, Integer limit);

    /**
     * 记录某个门店需要做一次翼数在线状态全量刷新，并尽量立即触发 Quartz 执行一次。
     *
     * <p>用于翼数上线/离线 callback。避免只刷新单房间，导致大面积恢复时要靠多轮 cron 慢慢补偿。</p>
     *
     * @param storeId 门店 ID
     * @param reason 触发原因，写日志使用
     */
    void requestStoreStatusRefresh(Long storeId, String reason);

    /**
     * 消费待刷新门店队列。
     *
     * <p>Quartz 使用 param=pending 调用该方法；callback 触发 Quartz 失败时也会走该方法兜底。</p>
     *
     * @return 本次成功刷新房间数
     */
    int refreshPendingStoreStatusRequests();
}

