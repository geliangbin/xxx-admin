package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotDeviceEventMapper extends BaseMapperX<SelfIotDeviceEventDO> {


    /**
     * 判断某条命令是否已经收到并落库了指定的已匹配上行事件。
     *
     * <p>F0/04 绑定的 C5/01 可能使用新的异步 logId，不能只靠 C5/01 的 logId 与下行 commandId
     * 做一一关联。为了避免周期性/迟到的 C5/01 把一个刚下发、但尚未完成真实下行回显的命令
     * 误判为成功，绑定终态必须能回溯到同一 commandNo 的 C3/02 F0/04 回显证据。</p>
     */
    default boolean existsMatchedCommandEvent(String commandNo, String logType, String logSubType) {
        if (commandNo == null || commandNo.trim().isEmpty()
                || logType == null || logSubType == null) {
            return false;
        }
        Long count = selectCount(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getMatchedCommandNo, commandNo.trim())
                .eq(SelfIotDeviceEventDO::getCommandAckMatched, true)
                .eq(SelfIotDeviceEventDO::getLogType, logType.trim().toUpperCase())
                .eq(SelfIotDeviceEventDO::getLogSubType, logSubType.trim().toUpperCase())
                .eq(SelfIotDeviceEventDO::getDeleted, false));
        return count != null && count > 0;
    }

    /** 同一命令是否存在指定 logId 的已匹配事件。用于确认终态本身是否严格回显本轮 commandId。 */
    default boolean existsMatchedCommandEvent(String commandNo, String logType, String logSubType, Long logId) {
        if (commandNo == null || commandNo.trim().isEmpty()
                || logType == null || logSubType == null || logId == null) {
            return false;
        }
        Long count = selectCount(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getMatchedCommandNo, commandNo.trim())
                .eq(SelfIotDeviceEventDO::getCommandAckMatched, true)
                .eq(SelfIotDeviceEventDO::getLogType, logType.trim().toUpperCase())
                .eq(SelfIotDeviceEventDO::getLogSubType, logSubType.trim().toUpperCase())
                .eq(SelfIotDeviceEventDO::getLogId, logId)
                .eq(SelfIotDeviceEventDO::getDeleted, false));
        return count != null && count > 0;
    }

    /**
     * QoS1 并发重复事件的“只升不降”修复：如果较早插入的重复副本尚未带上 ACK 关联信息，
     * 后续已经确认关联的副本只允许把 false/null 提升为 true，并同步 commandNo/payloadJson。
     * 绝不允许反向把 true 覆盖成 false。
     */
    default int promoteCommandAckMatch(String gatewayMac, Long mqttSessionEpoch, Long logId, String logType, String logSubType,
                                       String matchedCommandNo, String payloadJson,
                                       String contentHex, String rawPayloadHex) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || mqttSessionEpoch == null || logId == null
                || logType == null || logSubType == null || matchedCommandNo == null
                || rawPayloadHex == null || rawPayloadHex.trim().isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<SelfIotDeviceEventDO> update = new LambdaUpdateWrapper<SelfIotDeviceEventDO>()
                .set(SelfIotDeviceEventDO::getCommandAckMatched, true)
                .set(SelfIotDeviceEventDO::getMatchedCommandNo, matchedCommandNo)
                .set(payloadJson != null, SelfIotDeviceEventDO::getPayloadJson, payloadJson)
                // 较早的重复副本可能来自旧逻辑或在敏感字段展开前先抢到唯一键。
                // 后续确认 ACK 的副本如果携带完整协议字段，一并做“只补全不清空”。
                .set(contentHex != null && !contentHex.trim().isEmpty(), SelfIotDeviceEventDO::getContentHex, contentHex)
                .set(rawPayloadHex != null && !rawPayloadHex.trim().isEmpty(), SelfIotDeviceEventDO::getRawPayloadHex, rawPayloadHex)
                .eq(SelfIotDeviceEventDO::getGatewayMac, gatewayMac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase())
                .eq(SelfIotDeviceEventDO::getMqttSessionEpoch, mqttSessionEpoch)
                .eq(SelfIotDeviceEventDO::getLogId, logId)
                .eq(SelfIotDeviceEventDO::getLogType, logType)
                .eq(SelfIotDeviceEventDO::getLogSubType, logSubType)
                // 2026-10-13 V2: 帧指纹索引允许同 logId 对应不同帧，ACK 提升只能作用于当前这条原始帧。
                .eq(SelfIotDeviceEventDO::getRawPayloadHex, rawPayloadHex)
                .eq(SelfIotDeviceEventDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotDeviceEventDO::getCommandAckMatched)
                        .or().eq(SelfIotDeviceEventDO::getCommandAckMatched, false));
        return update(null, update);
    }
}
