package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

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

    /**
     * 物理删除指定网关的 MQTT 调试 F0/04 关系。
     *
     * <p>这里不能使用逻辑删除：当前表的唯一键是 (gateway_mac, child_mac) 与
     * (gateway_mac, slot_no)，唯一键没有 deleted 字段。若只把 deleted 置为1，
     * 后续同一门锁/槽位重新测试会直接命中唯一键冲突。因此“清空测试关系”必须 hard delete。
     * 本方法只操作独立调试关系表，不碰正式 topology / 房间绑定 / h_device。</p>
     */
    @Delete("DELETE FROM h_self_iot_mqtt_debug_f004_relation WHERE gateway_mac = #{gatewayMac}")
    int hardDeleteByGateway(@Param("gatewayMac") String gatewayMac);


    /**
     * 仅当本次 protocolCommandId 仍是“当前意图”时补充 commandNo。
     *
     * <p>prepareBind/prepareUnbind 会先把 last_protocol_command_id 切到本轮 commandId。
     * 若用户马上重试，新的 commandId 会覆盖旧意图；此时旧请求即使稍后返回，也不能再把
     * last_command_no 覆盖回来。</p>
     */
    default int attachCommandIfCurrent(String gatewayMac, String childMac,
                                       Long protocolCommandId, String commandNo) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null || protocolCommandId == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                .eq(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId)
                .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                .set(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo));
    }

    /**
     * 只有“当前意图”对应的真实成功 ACK 才能改变已确认关系状态。
     *
     * <p>新语义下 relation.status 只代表最后一次<strong>已确认物理状态</strong>：
     * 1=BOUND，3=UNBOUND。发起绑定/解绑不会再把 status 改成 PENDING。
     * last_protocol_command_id/last_command_no 仅作为本轮操作意图的 CAS 版本。</p>
     */
    default int applyConfirmedState(String gatewayMac, String childMac,
                                    int expectedConfirmedStatus, int confirmedStatus,
                                    Integer confirmedSlotNo, boolean releaseSlot,
                                    String commandNo, Long protocolCommandId,
                                    String resultCode, String resultMsg,
                                    String eventType, String eventName, LocalDateTime ackTime) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null || protocolCommandId == null) return 0;

        LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO> wrapper =
                new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                        .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                        .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                        .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                        .eq(SelfIotMqttDebugF004RelationDO::getStatus, expectedConfirmedStatus)
                        .eq(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId)
                        .set(SelfIotMqttDebugF004RelationDO::getStatus, confirmedStatus)
                        .set(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo)
                        .set(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId)
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultCode, resultCode)
                        .set(SelfIotMqttDebugF004RelationDO::getLastResultMsg, resultMsg)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventType, eventType)
                        .set(SelfIotMqttDebugF004RelationDO::getLastEventName, eventName)
                        .set(SelfIotMqttDebugF004RelationDO::getLastAckTime,
                                ackTime == null ? LocalDateTime.now() : ackTime);
        if (releaseSlot) {
            wrapper.set(SelfIotMqttDebugF004RelationDO::getSlotNo, null);
        } else if (confirmedSlotNo != null) {
            wrapper.set(SelfIotMqttDebugF004RelationDO::getSlotNo, confirmedSlotNo);
        }
        return update(null, wrapper);
    }

    /**
     * 记录本轮失败/下发失败，但绝不改变已确认 BOUND/UNBOUND 状态。
     * 这样绑定失败后仍是 UNBOUND，可继续重试；解绑失败后仍是 BOUND，也可继续重试。
     */
    default int recordAttemptResultIfCurrent(String gatewayMac, String childMac,
                                             Long protocolCommandId, String commandNo,
                                             String resultCode, String resultMsg,
                                             String eventType, String eventName,
                                             LocalDateTime ackTime) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || child == null || protocolCommandId == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotMqttDebugF004RelationDO>()
                .eq(SelfIotMqttDebugF004RelationDO::getGatewayMac, gateway)
                .eq(SelfIotMqttDebugF004RelationDO::getChildMac, child)
                .eq(SelfIotMqttDebugF004RelationDO::getLastProtocolCommandId, protocolCommandId)
                .eq(SelfIotMqttDebugF004RelationDO::getDeleted, false)
                .set(SelfIotMqttDebugF004RelationDO::getLastCommandNo, commandNo)
                .set(SelfIotMqttDebugF004RelationDO::getLastResultCode, resultCode)
                .set(SelfIotMqttDebugF004RelationDO::getLastResultMsg, resultMsg)
                .set(SelfIotMqttDebugF004RelationDO::getLastEventType, eventType)
                .set(SelfIotMqttDebugF004RelationDO::getLastEventName, eventName)
                .set(SelfIotMqttDebugF004RelationDO::getLastAckTime, ackTime));
    }

    static String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }
}
