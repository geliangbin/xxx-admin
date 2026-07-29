package com.nexloko.lkl.module.hotel.service.beancomm.dto;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 翼数设备在线状态刷新结果。
 *
 * <p>说明：</p>
 * <ul>
 *     <li>candidateRoomCount：本次真正请求 /room/status 的房间数，只包含已绑定 beancomm_room_uuid 的房间。</li>
 *     <li>successRoomCount：/room/status 请求未抛异常的房间数；即使翼数未返回设备列表，也算本房间已检查完成。</li>
 *     <li>updatedBindCount：实际更新 h_room_device_bind 的绑定记录数。</li>
 *     <li>updatedDeviceCount：实际更新 h_device 的设备记录数。</li>
 * </ul>
 */
@Data
public class BeancommDeviceStatusRefreshResult {

    /** 本次配置的房间上限。 */
    private Integer limit = 0;

    /** 本次涉及的门店数量。 */
    private Integer storeCount = 0;

    /** 本次实际候选房间数：只统计已绑定翼数 room_uuid 的房间。 */
    private Integer candidateRoomCount = 0;

    /** 刷新成功的房间数。 */
    private Integer successRoomCount = 0;

    /** 刷新失败的房间数。 */
    private Integer failRoomCount = 0;

    /** 翼数未返回设备状态或本地无翼数绑定的房间数。 */
    private Integer skippedRoomCount = 0;

    /** 实际更新的 h_room_device_bind 记录数。 */
    private Integer updatedBindCount = 0;

    /** 实际更新的 h_device 记录数。 */
    private Integer updatedDeviceCount = 0;

    /** 网关离线时级联置离线的绑定记录数。 */
    private Integer cascadeOfflineBindCount = 0;

    /** 本次处理过的门店 ID。 */
    private List<Long> storeIds = new ArrayList<>();

    /** 补充说明，便于直接显示到调度日志详情。 */
    private List<String> messages = new ArrayList<>();

    public void addStore(Long storeId) {
        if (storeId != null && !storeIds.contains(storeId)) {
            storeIds.add(storeId);
            storeCount = storeIds.size();
        }
    }

    public void addMessage(String message) {
        if (message != null && !message.trim().isEmpty()) {
            messages.add(message.trim());
        }
    }

    public void merge(BeancommDeviceStatusRefreshResult other) {
        if (other == null) {
            return;
        }
        candidateRoomCount += safe(other.getCandidateRoomCount());
        successRoomCount += safe(other.getSuccessRoomCount());
        failRoomCount += safe(other.getFailRoomCount());
        skippedRoomCount += safe(other.getSkippedRoomCount());
        updatedBindCount += safe(other.getUpdatedBindCount());
        updatedDeviceCount += safe(other.getUpdatedDeviceCount());
        cascadeOfflineBindCount += safe(other.getCascadeOfflineBindCount());
        if (other.getStoreIds() != null) {
            for (Long storeId : other.getStoreIds()) {
                addStore(storeId);
            }
        }
        if (other.getMessages() != null) {
            for (String message : other.getMessages()) {
                addMessage(message);
            }
        }
    }

    private int safe(Integer value) {
        return value == null ? 0 : value;
    }

    /**
     * 输出给定时任务日志看的短摘要。
     */
    public String toJobSummary() {
        return "候选房间=" + safe(candidateRoomCount)
                + "，成功房间=" + safe(successRoomCount)
                + "，失败房间=" + safe(failRoomCount)
                + "，跳过房间=" + safe(skippedRoomCount)
                + "，更新绑定=" + safe(updatedBindCount)
                + "，更新设备=" + safe(updatedDeviceCount)
                + "，级联离线=" + safe(cascadeOfflineBindCount)
                + "，门店=" + storeIds;
    }
}
