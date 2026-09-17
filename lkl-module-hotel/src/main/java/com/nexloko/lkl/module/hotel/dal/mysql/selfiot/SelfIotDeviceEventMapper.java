package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotDeviceEventMapper extends BaseMapperX<SelfIotDeviceEventDO> {

    /**
     * QoS1 并发重复事件的“只升不降”修复：如果较早插入的重复副本尚未带上 ACK 关联信息，
     * 后续已经确认关联的副本只允许把 false/null 提升为 true，并同步 commandNo/payloadJson。
     * 绝不允许反向把 true 覆盖成 false。
     */
    default int promoteCommandAckMatch(String gatewayMac, Long logId, String logType, String logSubType,
                                       String matchedCommandNo, String payloadJson,
                                       String contentHex, String rawPayloadHex) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || logId == null
                || logType == null || logSubType == null || matchedCommandNo == null) {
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
                .eq(SelfIotDeviceEventDO::getLogId, logId)
                .eq(SelfIotDeviceEventDO::getLogType, logType)
                .eq(SelfIotDeviceEventDO::getLogSubType, logSubType)
                .eq(SelfIotDeviceEventDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotDeviceEventDO::getCommandAckMatched)
                        .or().eq(SelfIotDeviceEventDO::getCommandAckMatched, false));
        return update(null, update);
    }
}
