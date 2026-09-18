package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/** MQTT 调试平台 F0/04 关系 Mapper。 */
@Mapper
public interface SelfIotMqttDebugF004RelationMapper extends BaseMapperX<SelfIotMqttDebugF004RelationDO> {

    default SelfIotMqttDebugF004RelationDO selectByGatewayChild(String gatewayMac, String childMac) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotMqttDebugF004RelationDO>()
                .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default List<SelfIotMqttDebugF004RelationDO> selectByGateway(String gatewayMac) {
        String gateway = normalizeMac(gatewayMac);
        if (gateway == null) return Collections.emptyList();
        return selectList(new LambdaQueryWrapper<SelfIotMqttDebugF004RelationDO>()
                .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                .orderByAsc(SelfIotMqttDebugF004RelationDO::getSlotNo)
                .orderByAsc(SelfIotMqttDebugF004RelationDO::getId));
    }


    /** 仅更新命令关联字段，避免并发 ACK 已把 status/result 写成终态后被整行旧对象覆盖。 */
    default int updateCommandMeta(String gatewayMac, String childMac, String commandNo, Long protocolCommandId) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                .set(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo)
                .set(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId));
    }

    /**
     * 把一条 F0/04 待回执关系原子推进到终态。
     *
     * <p>这里不能再使用“select + updateById整行覆盖”。C5/01 可能由多个 MQTT consumer/实例
     * 并发处理，也可能晚于下一次操作到达。条件 UPDATE 同时约束 pending 状态与 commandNo，
     * 可避免旧 ACK 把一个已经进入新操作的关系覆盖回旧终态。</p>
     *
     * <p>last_command_no 为空时允许更新，兼容设备 ACK 快于 publishService.attachCommand 的极端竞态。</p>
     */
    default int applyTerminalResult(String gatewayMac, String childMac,
                                    int expectedPendingStatus, int terminalStatus,
                                    Integer terminalSlotNo, boolean releaseSlot,
                                    String commandNo, Long protocolCommandId,
                                    String resultCode, String resultMsg,
                                    String eventType, String eventName, LocalDateTime ackTime) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null) return 0;

        LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO> wrapper =
                new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                        .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                        .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                        .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                        .eq(SelfIotMqttDebugF004RelationDO::getStatus, expectedPendingStatus)
                        .set(SelfIotMqttDebugF004RelationDO::getStatus, terminalStatus)
                        .set(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo)
                        .set(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId)
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultCode, resultCode)
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultMsg, resultMsg)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventType, eventType)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventName, eventName)
                        .set(SelfIotMqttDebugF004RelationDO::getLastAckTime, ackTime == null ? LocalDateTime.now() : ackTime);
        if (commandNo != null && !commandNo.trim().isEmpty()) {
            wrapper.and(w -> w.isNull(SelfIotMqttDebugF004RelationDO::getLastCommandNo)
                    .or().eq(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo));
        }
        if (releaseSlot) {
            wrapper.set(SelfIotMqttDebugF004RelationDO::getSlotNo, null);
        } else if (terminalSlotNo != null) {
            wrapper.set(SelfIotMqttDebugF004RelationDO::getSlotNo, terminalSlotNo);
        }
        return update(null, wrapper);
    }

    /** 仅当关系仍处于指定待回执状态时标记下发失败，避免覆盖已经先到的真实 ACK。 */
    default int markDispatchFailed(String gatewayMac, String childMac, int expectedPendingStatus,
                                   int failedStatus, boolean releaseSlot, String eventType,
                                   String eventName, String message) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null) return 0;
        LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO> wrapper =
                new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                        .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                        .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                        .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                        .eq(SelfIotMqttDebugF004RelationDO::getStatus, expectedPendingStatus)
                        .set(SelfIotMqttDebugF004RelationDO::getStatus, failedStatus)
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultCode, "DISPATCH_FAILED")
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultMsg, message)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventType, eventType)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventName, eventName);
        if (releaseSlot) wrapper.set(SelfIotMqttDebugF004RelationDO::getSlotNo, null);
        return update(null, wrapper);
    }

    static String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
