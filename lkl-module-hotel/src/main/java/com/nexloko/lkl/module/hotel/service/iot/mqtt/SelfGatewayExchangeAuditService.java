package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayAuditContextResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.BleRemoteCommandAckSupport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** 审计 F3/01 与 C4/01，不读写控制命令的业务状态。 */
@Slf4j
@Component
public class SelfGatewayExchangeAuditService {

    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private static final int MAX_CANDIDATES = 51;

    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private UnifiedLockLogService logs;
    @Resource private UplinkDeferredExecutor executor;

    public void brokerAccepted(SelfIotCommandDO command, LklGatewayMqttFrame wire, Instant attemptTime) {
        if (wire.getCommandType() != 0xF3 || wire.getCommandSubType() != 0x01) return;
        // Pre-filter without an additional SQL read for non-lock commands.
        try {
            Frame frame = frameFromContent(command, commandPayload(command), wire.getContentHex());
            if (frame == null) return;
            executor.execute(() -> TenantUtils.executeIgnore(() -> recordSend(command, frame, attemptTime)));
        } catch (RuntimeException e) {
            log.warn("[门锁日志][网关下发审计失败 commandNo={}]", command.getCommandNo(), e);
        }
    }

    private void recordSend(SelfIotCommandDO command, Frame frame, Instant attemptTime) {
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByGatewayChildMac(command.getGatewayMac(), frame.mac());
        Long storeId = command.getStoreId();
        Long deviceId = command.getDeviceId();
        Long roomId = command.getRoomId();
        // 调试入口的 command.storeId/roomId 记录的是网关位置；审计归属使用真实门锁拓扑。
        if (topology != null && topology.getChildDeviceId() != null) {
            if (storeId != null && !storeId.equals(topology.getStoreId())) return;
            storeId = topology.getStoreId();
            deviceId = topology.getChildDeviceId();
            roomId = topology.getRoomId();
        } else if (!frame.mac().equalsIgnoreCase(command.getDeviceMac())
                || deviceId == null || deviceId.equals(command.getGatewayDeviceId())) {
            return;
        }
        if (storeId == null) return;
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null || store.getTenantId() == null) return;
        RoomDO room = roomId == null ? null : roomMapper.selectById(roomId);
        if (room != null && (Boolean.TRUE.equals(room.getDeleted()) || !storeId.equals(room.getStoreId()))) return;
        logs.recordGatewayExchange(store.getTenantId().longValue(), storeId, deviceId,
                room == null ? null : room.getNum(), frame.mac(), frame.source(), exchangeId(command),
                "SEND", frame.hex(), attemptTime);
    }

    /**
     * 已通过网关授权和真实门锁拓扑校验后调用。返回 true 表示已保存为成对日志。
     * B0/B2 用原指令字节和序号做关联，B1/B3 不进入匹配。
     */
    public boolean recordReply(SelfIotDeviceEventDO event, Long tenantId, Long storeId, Long lockId,
                               String room, String mac, String replyHex) {
        String signature = replySignature(replyHex);
        if (signature == null) return false;
        LocalDateTime received = event.getReceiveTime() == null ? LocalDateTime.now(CHINA) : event.getReceiveTime();
        SelfIotCommandDO command = commandMapper.selectByCommandNo(event.getMatchedCommandNo());
        if (!BleRemoteCommandAckSupport.isRemoteAction(command)
                || !matches(command, event, storeId, mac, signature, received)) {
            command = findSingleEcho(event, storeId, mac, signature, received);
        }
        if (command == null) return false;
        Frame frame = frame(command);
        if (frame == null || !matchesConfigurationReply(frame.hex(), replyHex)) return false;
        LocalDateTime sent = command.getSendTime() == null ? command.getCreateTime() : command.getSendTime();
        // 包含经验证的原下行报文，可兼容 B0 早于 Broker 确认和投影先于下发审计的情况。
        logs.recordGatewayExchange(tenantId, storeId, lockId, room, mac, frame.source(),
                exchangeId(command), "SEND", frame.hex(), instant(sent));
        logs.recordGatewayExchange(tenantId, storeId, lockId, room, mac, frame.source(),
                exchangeId(command), "REPLY", replyHex, instant(received));
        return true;
    }

    private SelfIotCommandDO findSingleEcho(SelfIotDeviceEventDO event, Long storeId, String mac,
                                          String signature, LocalDateTime received) {
        List<SelfIotCommandDO> candidates = commandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, event.getGatewayMac())
                .and(q -> q.eq(SelfIotCommandDO::getStoreId, storeId).or().isNull(SelfIotCommandDO::getStoreId))
                .eq(SelfIotCommandDO::getDeleted, false)
                .in(SelfIotCommandDO::getAction, "mqtt_dynamic", "open", "close", "remote_unlock_sync_clock",
                        "remote_normal_unlock", "remote_emergency_unlock")
                .ge(SelfIotCommandDO::getCreateTime, received.minusMinutes(2))
                .le(SelfIotCommandDO::getCreateTime, received)
                .and(q -> q.isNotNull(SelfIotCommandDO::getSendTime).or().isNotNull(SelfIotCommandDO::getAckTime)
                        .or().in(SelfIotCommandDO::getResultCode, "DISPATCHING", "PUBLISH_RESULT_UNKNOWN"))
                .orderByDesc(SelfIotCommandDO::getId).last("LIMIT " + MAX_CANDIDATES));
        if (candidates.size() >= MAX_CANDIDATES) return null;
        SelfIotCommandDO matched = null;
        for (SelfIotCommandDO candidate : candidates) {
            if (!matches(candidate, event, storeId, mac, signature, received)) continue;
            if (matched != null) return null;
            matched = candidate;
        }
        return matched;
    }

    private boolean matches(SelfIotCommandDO command, SelfIotDeviceEventDO event, Long storeId,
                            String mac, String signature, LocalDateTime received) {
        if (command == null || command.getCreateTime() == null || command.getCommandNo() == null
                || (command.getStoreId() != null && !Objects.equals(storeId, command.getStoreId()))
                || !event.getGatewayMac().equalsIgnoreCase(command.getGatewayMac())
                || received.isBefore(command.getCreateTime().minusSeconds(1))
                || (command.getExpireTime() != null && received.isAfter(command.getExpireTime().plusSeconds(10)))) {
            return false;
        }
        Frame frame = frame(command);
        return frame != null && frame.mac().equals(mac) && signature.equals(sendSignature(frame.hex()));
    }

    static String sendSignature(String hex) {
        if (hex == null || hex.length() < 8) return null;
        int length = switch (hex.substring(0, 2)) {
            case "A0" -> 24;
            case "A1" -> 26;
            case "A2" -> 38;
            case "A4" -> 40;
            default -> -1;
        };
        return hex.length() == length ? hex.substring(0, 8) : null;
    }

    private static boolean matchesConfigurationReply(String send, String reply) {
        return !reply.startsWith("B2") || (send.length() == 38 && reply.length() == 32
                && send.substring(16, 18).equals("0C") && send.substring(18, 20).equals(reply.substring(18, 20)));
    }

    static String replySignature(String hex) {
        if (hex == null) return null;
        if (hex.startsWith("B0") && hex.length() == 38) return hex.substring(2, 10);
        if (hex.startsWith("B2") && hex.length() == 32 && "A2".equals(hex.substring(10, 12))) {
            return hex.substring(10, 18);
        }
        return null;
    }

    private static Map<?, ?> commandPayload(SelfIotCommandDO command) {
        if (command == null || command.getPayloadJson() == null || command.getCommandNo() == null) return null;
        try {
            return JsonUtils.parseObject(command.getPayloadJson(), Map.class);
        } catch (RuntimeException ex) {
            log.debug("[门锁日志][历史命令缺少可解析的原始下发数据 commandNo={}]", command.getCommandNo());
            return null;
        }
    }

    private static Frame frame(SelfIotCommandDO command) {
        Map<?, ?> payload = commandPayload(command);
        if (payload == null) return null;
        if ("F3".equalsIgnoreCase(String.valueOf(payload.get("cmdType")))
                && "01".equalsIgnoreCase(String.valueOf(payload.get("cmdSubType")))
                && payload.get("contentHex") instanceof String content) {
            return frameFromContent(command, payload, content);
        }
        if (!"open".equals(command.getAction()) && !"close".equals(command.getAction())) return null;
        for (String key : List.of("lockCommandHex", "bleCommandHex", "passthroughHex")) {
            Object value = payload.get(key);
            if (value instanceof String text && !text.isBlank()) {
                return frameFromContent(command, payload, command.getDeviceMac() + text.trim());
            }
        }
        return null;
    }

    private static Frame frameFromContent(SelfIotCommandDO command, Map<?, ?> payload, String content) {
        if (command == null || command.getCommandNo() == null || payload == null
                || !(payload.get("_audit") instanceof Map<?, ?> audit)) return null;
        content = content.toUpperCase(Locale.ROOT);
        if (!content.matches("[0-9A-F]{12}A[0-9A-F]([0-9A-F]{2}){0,248}")) return null;
        String source = GatewayAuditContextResolver.lockLogSource(audit);
        return source == null ? null : new Frame(content.substring(0, 12), content.substring(12), source);
    }

    private static String exchangeId(SelfIotCommandDO command) {
        return "mqtt-" + command.getCommandNo();
    }

    private static Instant instant(LocalDateTime time) {
        return time == null ? Instant.now() : time.atZone(CHINA).toInstant();
    }

    private record Frame(String mac, String hex, String source) {}
}
