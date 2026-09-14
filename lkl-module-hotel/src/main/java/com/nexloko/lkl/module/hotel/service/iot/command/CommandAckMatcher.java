package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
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
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceBindRecordMapper deviceBindRecordMapper;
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
        if (logType != 0xC2 && logType != 0xC3 && logType != 0xC4 && logType != 0xC5) return null;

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
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(command.getDeviceId());
        if (topology == null || command.getGatewayDeviceId() == null
                || !command.getGatewayDeviceId().equals(topology.getGatewayDeviceId())) {
            log.warn("[网关绑定ACK][忽略不匹配拓扑][commandNo={}, childId={}, gatewayId={}]",
                    command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId());
            return;
        }

        if (!success) {
            // 失败时撤销仅用于slot预留的待确认拓扑；房间路由从未提前写入，因此无需补偿回滚。
            topologyMapper.logicDeleteByChildDeviceId(command.getDeviceId(), "mqtt-bind-ack-failed");
            return;
        }

        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceId(command.getGatewayDeviceId());
        RoomDeviceBindDO childBind = roomDeviceBindMapper.selectActiveByDeviceId(command.getDeviceId());
        if (childBind == null) {
            log.error("[网关绑定ACK][设备侧成功但子设备业务绑定缺失，保留拓扑待人工修复][commandNo={}, childId={}, gatewayId={}]",
                    command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId());
            return;
        }
        if (childBind.getGatewayDeviceId() != null
                && !command.getGatewayDeviceId().equals(childBind.getGatewayDeviceId())) {
            log.error("[网关绑定ACK][并发关系冲突，拒绝覆盖][commandNo={}, currentGateway={}, ackGateway={}]",
                    command.getCommandNo(), childBind.getGatewayDeviceId(), command.getGatewayDeviceId());
            return;
        }

        // 网关允许没有酒店/房间绑定。此时 gateway_bind_id 保持 NULL，
        // 以 gateway_device_id + gateway_mac 作为稳定父子关系；后续网关再分配房间也无需重建物理关系。
        childBind.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
        childBind.setGatewayDeviceId(command.getGatewayDeviceId());
        childBind.setGatewayMac(command.getGatewayMac());
        childBind.setUpdateTime(LocalDateTime.now());
        roomDeviceBindMapper.updateById(childBind);
        topologyMapper.updateConfiguredFlagByChildDeviceId(command.getDeviceId(), 1,
                "mqtt_bind_ack", "网关业务回执确认BLE子设备绑定成功");
        appendGatewayBindAudit(command, topology, childBind, gatewayBind);
        log.info("[网关绑定ACK][平台关系提交完成][commandNo={}, childId={}, gatewayId={}, gatewayBindId={}]",
                command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId(),
                gatewayBind == null ? null : gatewayBind.getId());
    }

    private void appendGatewayBindAudit(SelfIotCommandDO command,
                                        SelfIotGatewayTopologyDO topology,
                                        RoomDeviceBindDO childBind,
                                        RoomDeviceBindDO gatewayBind) {
        DeviceDO child = deviceMapper.selectById(command.getDeviceId());
        if (child == null) return;
        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(child.getId());
        record.setDeviceMac(child.getDeviceMac());
        record.setDeviceType(child.getDeviceType());
        record.setProductName(child.getProductName());
        record.setActionType(1);
        record.setRelationType("GATEWAY");
        record.setNewBindId(childBind.getId());
        record.setNewStoreId(childBind.getStoreId());
        record.setNewRoomId(childBind.getRoomId());
        record.setNewBuildId(childBind.getBuildId());
        record.setNewFloorId(childBind.getFloorId());
        record.setBindRole(childBind.getBindRole());
        record.setPositionNo(childBind.getPositionNo());
        record.setPrimaryFlag(childBind.getPrimaryFlag());
        record.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
        record.setGatewayDeviceId(command.getGatewayDeviceId());
        record.setGatewayMac(command.getGatewayMac());
        record.setBindSource(childBind.getBindSource() == null ? 1 : childBind.getBindSource());
        record.setControlChannel(childBind.getControlChannel());
        record.setOperatorName("mqtt-ack");
        record.setRemark("网关业务回执确认绑定成功，commandNo=" + command.getCommandNo());
        record.setCreator("mqtt-ack");
        record.setUpdater("mqtt-ack");
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }
}
