package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 0x51 业务回执匹配器。
 *
 * <p>支持协议明确的严格关联：C2、C3/01、C3/02、C4/01。
 * 匹配必须同时满足 gatewayMac + logId + 下行/上行协议签名，不能只靠ID。</p>
 */
@Slf4j
@Component
public class CommandAckMatcher {

    @Resource private SelfIotCommandMapper mapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private CommandAckPolicyResolver policyResolver;

    /** HTTP/显式 commandNo 之外的直接 protocolCommandId 回执兼容入口。 */
    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac, Long protocolCommandId, String resultCode, String resultMsg, String resultJson) {
        List<SelfIotCommandDO> candidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
        if (candidates.size() != 1) return null;
        SelfIotCommandDO command = candidates.get(0);
        int rows = mapper.markAckResult(command.getId(), true, LocalDateTime.now(), resultCode, resultMsg, resultJson);
        if (rows > 0) {
            markTopologyConfigured(command, true);
            return command.getCommandNo();
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public String match(UplinkEventContext context, String resultJson) {
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return null;
        int logType = context.getLogType();
        if (logType != 0xC2 && logType != 0xC3 && logType != 0xC4) return null;

        List<SelfIotCommandDO> candidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(
                context.getGatewayMac(), context.getLogId());
        if (candidates.isEmpty()) return null;
        if (candidates.size() > 1) {
            log.warn("[LKL网关MQTT回执][匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}, commandNos={}]",
                    context.getGatewayMac(), context.getLogId(),
                    candidates.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
            return null;
        }

        SelfIotCommandDO command = candidates.get(0);
        String ackMode = command.getAckMode();
        if (ackMode == null) ackMode = policyResolver.resolveAckMode(command);
        if (!policyResolver.waitsForTerminalAck(ackMode)) {
            log.debug("[LKL网关MQTT回执][命令不属于直接ACK模式，跳过][commandNo={}, ackMode={}, actual={}/{}]",
                    command.getCommandNo(), ackMode, context.getLogTypeHex(), context.getLogSubTypeHex());
            return null;
        }
        if (!policyResolver.matchesExpectedAck(command, context)) {
            log.warn("[LKL网关MQTT回执][logId命中但协议签名不匹配，拒绝误更新][commandNo={}, ackMode={}, actual={}/{} payload={}]",
                    command.getCommandNo(), ackMode, context.getLogTypeHex(), context.getLogSubTypeHex(), context.getPayload());
            return null;
        }

        String code = context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        if (policyResolver.isProgressEvent(context)) {
            int rows = mapper.markAckProgress(command.getId(), code, context.getEventName(), resultJson);
            if (rows > 0) {
                log.info("[LKL网关MQTT回执][过程事件匹配完成][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                        command.getCommandNo(), context.getGatewayMac(), context.getLogId(), code);
                return command.getCommandNo();
            }
            return null;
        }

        boolean success = !policyResolver.isFailureEvent(context);
        int rows = mapper.markAckResult(command.getId(), success, LocalDateTime.now(), code,
                context.getEventName(), resultJson);
        if (rows == 0) {
            log.warn("[LKL网关MQTT回执][迟到ACK或命令已进入终态，不覆盖][commandNo={}, gatewayMac={}, protocolCommandId={}]",
                    command.getCommandNo(), context.getGatewayMac(), context.getLogId());
            return null;
        }
        markTopologyConfigured(command, success);
        log.info("[LKL网关MQTT回执][严格匹配完成][commandNo={}, gatewayMac={}, protocolCommandId={}, success={}, resultCode={}, detail={}]",
                command.getCommandNo(), context.getGatewayMac(), context.getLogId(), success, code,
                JsonUtils.toJsonString(context.getPayload()));
        return command.getCommandNo();
    }

    private void markTopologyConfigured(SelfIotCommandDO command, boolean success) {
        if (command == null || command.getDeviceId() == null || !"bind_child".equals(command.getAction())) {
            return;
        }
        topologyMapper.updateConfiguredFlagByChildDeviceId(command.getDeviceId(), success ? 1 : 0,
                success ? "mqtt_config_ack" : "mqtt_config_ack_failed",
                success ? "MQTT回执确认子设备配置成功" : "MQTT回执确认子设备配置失败");
    }
}
