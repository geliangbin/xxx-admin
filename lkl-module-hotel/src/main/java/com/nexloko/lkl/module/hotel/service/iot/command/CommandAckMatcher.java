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
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.iot.remote.BleLockReplyCodec;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugF004RelationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 0x51 业务回执匹配器。
 *
 * <p>普通同步回执优先按 gatewayMac + logId + 协议签名严格关联。
 * F0/04 的 C3/02、C3/05~06、C5/01~02 构成多阶段业务事件：实机日志证明 C5 logId
 * 不保证等于下行 commandId，因此这类事件在严格ID关联失败后，再按
 * gatewayMac + action + childMac + 有效时间窗做受控语义匹配；绑定事件额外校验槽位。
 * F0/05 的 C3/03~04 同样是异步广播搜索结果，上行不携带搜索槽位且 logId 可独立生成，
 * 因此按 gatewayMac + search_child_broadcast + deviceMac 做一对一语义关联。</p>
 */
@Slf4j
@Component
public class CommandAckMatcher {

    @Resource private SelfIotCommandMapper mapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceBindRecordMapper deviceBindRecordMapper;
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private CommandAckPolicyResolver policyResolver;
    @Resource private MqttDebugF004RelationService mqttDebugF004RelationService;

    /** HTTP/显式 commandNo 之外的直接 protocolCommandId 回执兼容入口。 */
    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac, Long protocolCommandId, String resultCode, String resultMsg, String resultJson) {
        String normalizedResultCode = normalizeCode(resultCode);
        List<SelfIotCommandDO> candidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
        if (candidates.size() == 1) {
            SelfIotCommandDO command = candidates.get(0);
            // 只有0x51上下文入口才可终结正式F0/04，禁止裸字符串success抢先提交拓扑。
            if (isBusinessPhysicalF004(command) || BleRemoteCommandAckSupport.isRemoteAction(command)) return null;
            LocalDateTime ackTime = LocalDateTime.now();
            int rows = mapper.markAckResult(command.getId(), true, ackTime, normalizedResultCode, resultMsg, resultJson);
            if (rows > 0) {
                applyTopologyResult(command, true, null);
                return command.getCommandNo();
            }

            // 两个 business 线程同时命中同一 pending 命令时，第二个 UPDATE 可能在第一个
            // 提交后返回0。使用条件 UPDATE 做 current-read 幂等确认，不再依赖 FOR UPDATE SQL。
            if (mapper.confirmSameTerminalAck(command.getId(), true, normalizedResultCode, LocalDateTime.now()) > 0) {
                log.info("[LKL网关MQTT回执][重复ACK并发幂等命中][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                        command.getCommandNo(), gatewayMac, protocolCommandId, normalizedResultCode);
                return command.getCommandNo();
            }
            return null;
        }

        // 顺序重复包场景：第二个 0x51 可能在第一个事务已经提交后才进入，此时 pending 查询
        // 天然为空。必须回看最新终态，否则会把真实重复 ACK 记成 command_ack_matched=false。
        if (candidates.isEmpty()) {
            SelfIotCommandDO latest = mapper.selectLatestByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
            if (!BleRemoteCommandAckSupport.isRemoteAction(latest)
                    && isSameTerminalAck(latest, normalizedResultCode)) {
                log.info("[LKL网关MQTT回执][重复ACK顺序幂等命中][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                        latest.getCommandNo(), gatewayMac, protocolCommandId, normalizedResultCode);
                return latest.getCommandNo();
            }
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public String match(UplinkEventContext context, String resultJson) {
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return null;
        int logType = context.getLogType();
        if (logType != 0xC2 && logType != 0xC3 && logType != 0xC4 && logType != 0xC5) return null;

        SelfIotCommandDO command = resolveCandidate(context);
        if (command == null) {
            return null;
        }
        String ackMode = command.getAckMode();
        if (ackMode == null) ackMode = policyResolver.resolveAckMode(command);
        if (!policyResolver.acceptsCorrelatedResponse(ackMode)) {
            log.debug("[LKL网关MQTT回执][命令不接受业务关联回传，跳过][commandNo={}, ackMode={}, actual={}/{}]",
                    command.getCommandNo(), ackMode, context.getLogTypeHex(), context.getLogSubTypeHex());
            return null;
        }
        if (!policyResolver.matchesExpectedAck(command, context)) {
            log.warn("[LKL网关MQTT回执][logId命中但协议签名不匹配，拒绝误更新][commandNo={}, ackMode={}, actual={}/{} payload={}]",
                    command.getCommandNo(), ackMode, context.getLogTypeHex(), context.getLogSubTypeHex(), context.getPayload());
            return null;
        }

        BleLockReplyCodec.B0 remoteB0 = BleRemoteCommandAckSupport.isRemoteAction(command)
                ? BleRemoteCommandAckSupport.extractB0(context) : null;
        String code = remoteB0 == null
                ? context.getLogTypeHex() + "/" + context.getLogSubTypeHex()
                : BleRemoteCommandAckSupport.resultCode(remoteB0);
        String resultMessage = remoteB0 == null
                ? context.getEventName() : BleRemoteCommandAckSupport.resultMessage(remoteB0);
        if (policyResolver.isProgressEvent(command, context)) {
            int rows = mapper.markAckProgress(command.getId(), code, context.getEventName(), resultJson);
            if (rows > 0) {
                log.info("[LKL网关MQTT回执][过程事件匹配完成][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                        command.getCommandNo(), context.getGatewayMac(), context.getLogId(), code);
                return command.getCommandNo();
            }
            return null;
        }

        // C4/01 的设备失败码可能是 E5(已过期)等，不能因为事件类型不属于 C3/06
        // 就默认认定执行成功。真正的 B0 结果 01 才是设备成功。
        boolean success = remoteB0 == null
                ? !policyResolver.isFailureEvent(context) : remoteB0.getResultCode() == 1;

        // DEBUG F0/04 的绑定/解绑终态必须形成“本轮下行 -> 本轮上行”的闭环。
        // 不能只因为 childMac/slot 相同就让一个迟到/周期性 C5/01 或 C5/02 结束当前命令。
        // BIND 的 C5/01 常见 logId != commandId，因此当终态不是严格 commandId 回显时，
        // 必须先存在同一 commandNo 已匹配的 C3/02 F0/04 回显证据。
        if ((isDebugF004PhysicalSuccess(command, context)
                && !mqttDebugF004RelationService.canAcceptTerminalAck(command, context))
                || (isBusinessPhysicalF004(command) && isPhysicalTerminal(command, context)
                && !canAcceptBusinessTerminal(command, context))) {
            log.warn("[LKL网关MQTT回执][F004终态拒绝-未形成本轮完整闭环][commandNo={}, action={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, actual={}/{}]",
                    command.getCommandNo(), command.getAction(), context.getGatewayMac(), context.getLogId(),
                    command.getProtocolCommandId(), context.getLogTypeHex(), context.getLogSubTypeHex());
            return null;
        }

        LocalDateTime ackTime = LocalDateTime.now();
        int rows = mapper.markAckResult(command.getId(), success, ackTime, code,
                resultMessage, resultJson);
        if (rows == 0) {
            // 并发重复 ACK：另一个线程可能刚刚把 status 从 0/1 原子推进到 2/3。
            // 不再执行 SELECT ... FOR UPDATE，改用条件 UPDATE 做 InnoDB current read：
            // 只有“同一 commandId + 同一成功/失败终态 + 同一 resultCode”才允许确认成功。
            int confirmed = mapper.confirmSameTerminalAck(command.getId(), success, code, LocalDateTime.now());
            if (confirmed > 0) {
                // 关键：命令终态可能由另一个 MQTT consumer/实例先提交。当前线程虽然确认了
                // “同一终态ACK”，但如果直接 return，F0/04 独立关系投影可能永久停在 PENDING。
                // 仅对 DEBUG F0/04 重放幂等投影；正式业务拓扑不在重复分支重放，避免重复审计。
                replayDebugF004Projection(command, success, context);
                log.info("[LKL网关MQTT回执][重复ACK并发幂等命中][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                        command.getCommandNo(), context.getGatewayMac(), context.getLogId(), code);
                return command.getCommandNo();
            }
            log.warn("[LKL网关MQTT回执][迟到ACK或命令已进入其它终态，不覆盖][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                    command.getCommandNo(), context.getGatewayMac(), context.getLogId(), code);
            return null;
        }
        applyTopologyResult(command, success, context);
        log.info("[LKL网关MQTT回执][终态匹配完成][commandNo={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, success={}, resultCode={}, detail={}]",
                command.getCommandNo(), context.getGatewayMac(), context.getLogId(), command.getProtocolCommandId(), success, code,
                JsonUtils.toJsonString(context.getPayload()));
        return command.getCommandNo();
    }

    /** 生产回执必须与本轮命令关联，不能用其它网关或历史C5状态推进正式拓扑。 */
    private boolean isBusinessPhysicalF004(SelfIotCommandDO command) {
        if (command == null || !CommandAckPolicyResolver.SOURCE_BUSINESS.equalsIgnoreCase(command.getSourceType())) return false;
        return "bind_child".equals(command.getAction()) || "unbind_child".equals(command.getAction());
    }

    private boolean isPhysicalTerminal(SelfIotCommandDO command, UplinkEventContext context) {
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return false;
        return Integer.valueOf(0xC5).equals(context.getLogType())
                && (("bind_child".equals(command.getAction()) && Integer.valueOf(0x01).equals(context.getLogSubType()))
                || ("unbind_child".equals(command.getAction()) && Integer.valueOf(0x02).equals(context.getLogSubType())));
    }

    private boolean canAcceptBusinessTerminal(SelfIotCommandDO command, UplinkEventContext context) {
        if (command.getProtocolCommandId() == null || command.getDeviceId() == null
                || command.getGatewayDeviceId() == null || context == null) return false;
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(command.getDeviceId());
        // 正式绑定的待执行记录只存在于 h_self_iot_command；此时没有有效拓扑是正确状态。
        // 解绑则必须验证本轮命令锁定的、仍然存在的已确认拓扑。
        if ("unbind_child".equals(command.getAction())) {
            if (topology == null || !Objects.equals(topology.getGatewayDeviceId(), command.getGatewayDeviceId())
                    || !Integer.valueOf(1).equals(topology.getConfiguredFlag())
                    || !Objects.equals(topology.getId(), payloadLong(command, "topologyId"))) return false;
        } else if (topology != null) {
            // 只兼容旧版已存在的待确认占位关系，拒绝另一网关的拓扑和已确认关系。
            if (!Objects.equals(topology.getGatewayDeviceId(), command.getGatewayDeviceId())
                    || Integer.valueOf(1).equals(topology.getConfiguredFlag())) return false;
            if (!Objects.equals(payloadLong(command, "positionNo"),
                    topology.getSlotNo() == null ? null : topology.getSlotNo().longValue())) return false;
        }
        if (!Objects.equals(normalizePhysicalMac(command.getGatewayMac()), normalizePhysicalMac(context.getGatewayMac()))) return false;
        // MAC 匹配不代表物理动作成功：C5/01 必须连接状态1，C5/02 必须断开状态0。
        Object state = context.getPayload() == null ? null : context.getPayload().get("state");
        int expectedState = "bind_child".equals(command.getAction()) ? 1 : 0;
        if (state == null || !String.valueOf(expectedState).equals(String.valueOf(state))) return false;
        // 优先强命令ID关联；否则必须存在本轮已经校验完整7B配置的C3/02匹配证据。
        return Objects.equals(context.getLogId(), command.getProtocolCommandId())
                || eventMapper.existsMatchedCommandEvent(command.getCommandNo(), "C3", "02");
    }

    private java.util.Map<String, Object> commandPayload(SelfIotCommandDO command) {
        if (command == null || command.getPayloadJson() == null) return java.util.Collections.emptyMap();
        try {
            java.util.Map<String, Object> value = JsonUtils.parseObject(command.getPayloadJson(), java.util.Map.class);
            return value == null ? java.util.Collections.emptyMap() : value;
        } catch (Exception e) {
            throw new IllegalStateException("F0/04命令上下文JSON不可解析：" + command.getCommandNo(), e);
        }
    }

    private Long payloadLong(SelfIotCommandDO command, String key) {
        Object input = commandPayload(command).get(key);
        if (input == null) return null;
        try { return Long.parseLong(String.valueOf(input)); }
        catch (NumberFormatException e) { return null; }
    }

    private String normalizePhysicalMac(String mac) {
        return mac == null ? "" : mac.replace(":", "").replace("-", "").trim().toUpperCase(java.util.Locale.ROOT);
    }

    private boolean isDebugF004PhysicalSuccess(SelfIotCommandDO command, UplinkEventContext context) {
        if (command == null || context == null
                || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())) {
            return false;
        }
        if ("bind_child".equals(command.getAction())) {
            return Integer.valueOf(0xC5).equals(context.getLogType())
                    && Integer.valueOf(0x01).equals(context.getLogSubType());
        }
        if ("unbind_child".equals(command.getAction())) {
            return Integer.valueOf(0xC5).equals(context.getLogType())
                    && Integer.valueOf(0x02).equals(context.getLogSubType());
        }
        return false;
    }

    /**
     * 仅当数据库中的终态确实由当前这类 ACK 产生时，才允许把重复报文视为已匹配。
     * status=4(TIMEOUT) 以及 resultCode 不一致的失败/其它终态绝不能被“复活”。
     */
    private boolean isSameTerminalAck(SelfIotCommandDO command, String resultCode) {
        if (command == null || command.getStatus() == null) return false;
        if (command.getStatus() != 2 && command.getStatus() != 3) return false;
        return Objects.equals(normalizeCode(command.getResultCode()), normalizeCode(resultCode));
    }

    private String normalizeCode(String value) {
        return value == null ? null : value.trim().toUpperCase();
    }

    private SelfIotCommandDO resolveCandidate(UplinkEventContext context) {
        // C4/01 B0 的 0x51 logId 独立分配。先按 BLE 序列语义匹配，禁止偶然的
        // logId 数值相等将 A4 回包误关联到其它 F3/01 指令。
        if (BleRemoteCommandAckSupport.extractB0(context) != null) {
            return resolveRemoteBleCandidate(context);
        }
        List<SelfIotCommandDO> strictCandidates = mapper.selectPendingByGatewayMacAndProtocolCommandId(
                context.getGatewayMac(), context.getLogId());
        List<SelfIotCommandDO> strictMatched = filterExpected(strictCandidates, context);
        if (strictMatched.size() == 1) {
            return strictMatched.get(0);
        }
        if (strictMatched.size() > 1) {
            log.warn("[LKL网关MQTT回执][严格匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}, commandNos={}]",
                    context.getGatewayMac(), context.getLogId(),
                    strictMatched.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
            return null;
        }

        // 顺序重复 ACK：如果本次事务第一次 pending 查询就已经为空，说明前一个相同回包
        // 可能早已把命令推进到终态并提交。此时允许回看同 gatewayMac + logId 的最新命令，
        // 但必须同时满足“相同终态 resultCode + 相同协议签名”才返回。
        // 注意：只有 strictCandidates 真的为空才走这里；如果存在 pending 命令但协议签名不匹配，
        // 绝不能拿历史终态兜底，否则会掩盖真实的错包/串包。
        if (strictCandidates.isEmpty()) {
            SelfIotCommandDO terminal = mapper.selectLatestByGatewayMacAndProtocolCommandId(
                    context.getGatewayMac(), context.getLogId());
            String code = context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
            if (isSameTerminalAck(terminal, code)) {
                String ackMode = terminal.getAckMode();
                if (ackMode == null) ackMode = policyResolver.resolveAckMode(terminal);
                if (policyResolver.acceptsCorrelatedResponse(ackMode)
                        && policyResolver.matchesExpectedAck(terminal, context)) {
                    log.info("[LKL网关MQTT回执][重复ACK顺序候选命中][commandNo={}, gatewayMac={}, protocolCommandId={}, resultCode={}]",
                            terminal.getCommandNo(), context.getGatewayMac(), context.getLogId(), code);
                    return terminal;
                }
            }
        }

        SelfIotCommandDO f005Candidate = resolveF005SemanticCandidate(context);
        if (f005Candidate != null) {
            return f005Candidate;
        }

        String semanticAction = resolveF004SemanticAction(context);
        if (semanticAction == null) {
            return null;
        }
        List<SelfIotCommandDO> semanticCandidates = mapper.selectPendingByGatewayMacAndAction(
                context.getGatewayMac(), semanticAction, LocalDateTime.now(), 50);
        List<SelfIotCommandDO> semanticMatched = filterExpected(semanticCandidates, context);
        if (semanticMatched.size() == 1) {
            SelfIotCommandDO command = semanticMatched.get(0);
            log.info("[LKL网关MQTT回执][F004异步语义匹配][commandNo={}, action={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, childMac={}, slot={}]",
                    command.getCommandNo(), command.getAction(), context.getGatewayMac(), context.getLogId(),
                    command.getProtocolCommandId(), payloadText(context, "childMac"), payloadText(context, "slotIndex"));
            return command;
        }
        if (semanticMatched.size() > 1) {
            log.warn("[LKL网关MQTT回执][F004异步匹配歧义，拒绝误更新][gatewayMac={}, action={}, eventLogId={}, childMac={}, slot={}, commandNos={}]",
                    context.getGatewayMac(), semanticAction, context.getLogId(), payloadText(context, "childMac"),
                    payloadText(context, "slotIndex"),
                    semanticMatched.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
            return null;
        }

        // 顺序重复的 F0/04 C5 不能依赖 eventLogId 回看：实机 C5 logId 与下行 commandId
        // 本来就可能不同。当前 pending 已被其它 consumer/实例提交为终态后，再按
        // gateway + action + childMac(+slot) + resultCode 回看最近终态，给关系投影一次自愈机会。
        String terminalCode = context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        List<SelfIotCommandDO> terminalCandidates = mapper.selectRecentTerminalByGatewayMacAndAction(
                context.getGatewayMac(), semanticAction, LocalDateTime.now(), 50);
        List<SelfIotCommandDO> terminalMatched = filterExpected(terminalCandidates, context).stream()
                .filter(candidate -> isSameTerminalAck(candidate, terminalCode))
                .collect(Collectors.toList());
        if (terminalMatched.size() == 1) {
            SelfIotCommandDO command = terminalMatched.get(0);
            log.info("[LKL网关MQTT回执][F004异步终态重复候选命中][commandNo={}, action={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, childMac={}, slot={}, resultCode={}]",
                    command.getCommandNo(), command.getAction(), context.getGatewayMac(), context.getLogId(),
                    command.getProtocolCommandId(), payloadText(context, "childMac"), payloadText(context, "slotIndex"), terminalCode);
            return command;
        }
        if (terminalMatched.size() > 1) {
            log.warn("[LKL网关MQTT回执][F004异步终态重复匹配歧义，拒绝误更新][gatewayMac={}, action={}, eventLogId={}, childMac={}, slot={}, commandNos={}]",
                    context.getGatewayMac(), semanticAction, context.getLogId(), payloadText(context, "childMac"),
                    payloadText(context, "slotIndex"),
                    terminalMatched.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
        }
        return null;
    }

    /**
     * 独立 C4/01 B0 回包匹配。两次检索都按网关+动作缩小候选集，再严格比较门锁MAC、
     * A0/A4、BLE序列、接收时间；唯一匹配才允许 ACK CAS，绝不猜测归属。
     */
    private SelfIotCommandDO resolveRemoteBleCandidate(UplinkEventContext context) {
        BleLockReplyCodec.B0 b0 = BleRemoteCommandAckSupport.extractB0(context);
        if (b0 == null) return null;
        String[] actions = b0.getInstruction() == 0xA0
                ? new String[]{"remote_unlock_sync_clock"}
                : new String[]{"remote_normal_unlock", "remote_emergency_unlock"};
        List<SelfIotCommandDO> pending = new ArrayList<>();
        for (String action : actions) {
            pending.addAll(mapper.selectPendingByGatewayMacAndAction(
                    context.getGatewayMac(), action, LocalDateTime.now(), 50));
        }
        List<SelfIotCommandDO> matching = filterExpected(pending, context);
        if (matching.size() == 1) return matching.get(0);
        if (matching.size() > 1) {
            log.warn("[remoteUnlock][B0 ACK匹配歧义，拒绝][gatewayMac={}, seq={}, instruction={}]",
                    context.getGatewayMac(), b0.getSequence(), b0.getInstruction());
            return null;
        }
        // 设备 QoS1 重传与多消费者并发：已终态的同一回执允许只读关联，不能覆盖结果。
        List<SelfIotCommandDO> terminal = new ArrayList<>();
        for (String action : actions) {
            terminal.addAll(mapper.selectRecentTerminalByGatewayMacAndAction(
                    context.getGatewayMac(), action, LocalDateTime.now(), 50));
        }
        String expectedCode = BleRemoteCommandAckSupport.resultCode(b0);
        List<SelfIotCommandDO> repeated = filterExpected(terminal, context).stream()
                .filter(candidate -> isSameTerminalAck(candidate, expectedCode))
                .collect(Collectors.toList());
        if (repeated.size() == 1) return repeated.get(0);
        if (repeated.size() > 1) {
            log.warn("[remoteUnlock][B0 终态重复匹配歧义，拒绝][gatewayMac={}, seq={}]",
                    context.getGatewayMac(), b0.getSequence());
        }
        return null;
    }

    /**
     * F0/05 的 C3/03 / C3/04 是独立异步日志：设备端 logId 不要求等于下行 commandId。
     * 候选集先用 gatewayMac + 专用 action + 有效期收窄，再由 policyResolver 按目标从机MAC严格过滤。
     * 同一批重复MAC会产生天然歧义，因此前端会禁止；即使绕过前端，后端遇到多个候选也 fail-closed。
     */
    private SelfIotCommandDO resolveF005SemanticCandidate(UplinkEventContext context) {
        if (context == null || !Integer.valueOf(0xC3).equals(context.getLogType())
                || !(Integer.valueOf(0x03).equals(context.getLogSubType())
                || Integer.valueOf(0x04).equals(context.getLogSubType()))) {
            return null;
        }
        String deviceMac = payloadText(context, "deviceMac");
        if (deviceMac == null || deviceMac.trim().isEmpty()) return null;

        List<SelfIotCommandDO> pending = mapper.selectPendingByGatewayMacAndAction(
                context.getGatewayMac(), CommandAckPolicyResolver.ACTION_SEARCH_CHILD_BROADCAST,
                LocalDateTime.now(), 100);
        List<SelfIotCommandDO> matched = filterExpected(pending, context);
        if (matched.size() == 1) {
            SelfIotCommandDO command = matched.get(0);
            log.info("[LKL网关MQTT回执][F005异步搜索结果匹配][commandNo={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, deviceMac={}, result={}/{}]",
                    command.getCommandNo(), context.getGatewayMac(), context.getLogId(),
                    command.getProtocolCommandId(), deviceMac, context.getLogTypeHex(), context.getLogSubTypeHex());
            return command;
        }
        if (matched.size() > 1) {
            log.warn("[LKL网关MQTT回执][F005异步搜索结果匹配歧义，拒绝误更新][gatewayMac={}, eventLogId={}, deviceMac={}, commandNos={}]",
                    context.getGatewayMac(), context.getLogId(), deviceMac,
                    matched.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
            return null;
        }

        // 并发/重复上报：若前一个 consumer 已经提交终态，再按同一目标MAC + 同一终态码回看最近命令，
        // 让重复 C3/03/C3/04 仍能携带 matchedCommandNo，而不是掉回“主动上报”。
        String terminalCode = context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        List<SelfIotCommandDO> recentTerminal = mapper.selectRecentTerminalByGatewayMacAndAction(
                context.getGatewayMac(), CommandAckPolicyResolver.ACTION_SEARCH_CHILD_BROADCAST,
                LocalDateTime.now(), 100);
        List<SelfIotCommandDO> terminalMatched = filterExpected(recentTerminal, context).stream()
                .filter(candidate -> isSameTerminalAck(candidate, terminalCode))
                .collect(Collectors.toList());
        if (terminalMatched.size() == 1) {
            SelfIotCommandDO command = terminalMatched.get(0);
            log.info("[LKL网关MQTT回执][F005异步搜索结果重复候选命中][commandNo={}, gatewayMac={}, eventLogId={}, commandProtocolId={}, deviceMac={}, resultCode={}]",
                    command.getCommandNo(), context.getGatewayMac(), context.getLogId(),
                    command.getProtocolCommandId(), deviceMac, terminalCode);
            return command;
        }
        if (terminalMatched.size() > 1) {
            log.warn("[LKL网关MQTT回执][F005异步搜索结果重复匹配歧义，拒绝误更新][gatewayMac={}, eventLogId={}, deviceMac={}, commandNos={}]",
                    context.getGatewayMac(), context.getLogId(), deviceMac,
                    terminalMatched.stream().map(SelfIotCommandDO::getCommandNo).collect(Collectors.toList()));
        }
        return null;
    }

    private List<SelfIotCommandDO> filterExpected(List<SelfIotCommandDO> candidates, UplinkEventContext context) {
        List<SelfIotCommandDO> matched = new ArrayList<>();
        if (candidates == null) return matched;
        for (SelfIotCommandDO candidate : candidates) {
            String ackMode = candidate.getAckMode();
            if (ackMode == null) ackMode = policyResolver.resolveAckMode(candidate);
            if (!policyResolver.acceptsCorrelatedResponse(ackMode)) continue;
            if (policyResolver.matchesExpectedAck(candidate, context)) matched.add(candidate);
        }
        return matched;
    }

    private String resolveF004SemanticAction(UplinkEventContext context) {
        if (context == null || context.getLogType() == null || context.getLogSubType() == null) return null;
        int type = context.getLogType();
        int subType = context.getLogSubType();
        // C3/02 是 F0/04 “配置已接受/回显”的过程事件。通常其 logId=下行 commandId，
        // 但这里仍提供安全语义兜底：只有 parser 明确解析出 configuration=F0/04，
        // 且 marker 能区分绑定/解绑时才进入候选集；最终仍由 policyResolver 对完整7B内容严格比对。
        if (type == 0xC3 && subType == 0x02 && context.getPayload() != null) {
            Object value = context.getPayload().get("configuration");
            if (value instanceof java.util.Map) {
                java.util.Map<?, ?> config = (java.util.Map<?, ?>) value;
                String configType = String.valueOf(config.get("configType"));
                String configSubType = String.valueOf(config.get("configSubType"));
                if ("F0".equalsIgnoreCase(configType) && "04".equalsIgnoreCase(configSubType)) {
                    Object markerValue = config.get("f004Marker");
                    Integer marker = null;
                    if (markerValue instanceof Number) marker = ((Number) markerValue).intValue();
                    else if (markerValue != null) {
                        try { marker = Integer.parseInt(String.valueOf(markerValue)); } catch (Exception ignored) { }
                    }
                    if (marker != null) return marker == 0 ? "unbind_child" : "bind_child";
                }
            }
        }

        // 解绑终态只认 C5/02 BLE 直连断开事件。
        if (type == 0xC5 && subType == 0x02) return "unbind_child";
        if ((type == 0xC5 && subType == 0x01)
                || (type == 0xC3 && (subType == 0x05 || subType == 0x06))) return "bind_child";
        return null;
    }

    private String payloadText(UplinkEventContext context, String key) {
        if (context == null || context.getPayload() == null || context.getPayload().get(key) == null) return null;
        return String.valueOf(context.getPayload().get(key));
    }

    /**
     * 重复ACK分支只修复 MQTT DEBUG F0/04 的独立关系投影。
     * applyAck 内部使用 pending + commandNo 条件 UPDATE，本方法可安全重复调用。
     */
    private void replayDebugF004Projection(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        if (command == null
                || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())
                || (!("bind_child".equals(command.getAction())) && !("unbind_child".equals(command.getAction())))) {
            return;
        }
        mqttDebugF004RelationService.applyAck(command, success, context);
        log.info("[LKL网关MQTT回执][F004重复ACK关系投影已重放][commandNo={}, gatewayMac={}, action={}, success={}]",
                command.getCommandNo(), command.getGatewayMac(), command.getAction(), success);
    }

    private void applyTopologyResult(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        if (command == null) {
            return;
        }

        // MQTT 调试台的 F0/04 明确与正式酒店/房间/设备拓扑隔离。
        // 即使 MAC 在 h_device 中存在，也只更新独立的调试关系表，绝不写 h_room_device_bind
        // 或 h_self_iot_gateway_topology。这样测试“网关能否绑/解绑某 MAC”不会改变真实业务关系。
        if (CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())
                && ("bind_child".equals(command.getAction()) || "unbind_child".equals(command.getAction()))) {
            mqttDebugF004RelationService.applyAck(command, success, context);
            return;
        }

        if (command.getDeviceId() == null) {
            return;
        }
        if ("bind_child".equals(command.getAction())) {
            applyBindResult(command, success, context);
        } else if ("unbind_child".equals(command.getAction())) {
            applyUnbindResult(command, success, context);
        }
    }

    private void applyBindResult(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(command.getDeviceId());
        if (command.getGatewayDeviceId() == null || (topology != null
                && (!command.getGatewayDeviceId().equals(topology.getGatewayDeviceId())
                || Integer.valueOf(1).equals(topology.getConfiguredFlag())))) {
            log.warn("[网关绑定ACK][忽略不匹配拓扑][commandNo={}, childId={}, gatewayId={}]",
                    command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId());
            throw new IllegalStateException("绑定成功回执与当前拓扑冲突，拒绝把命令提交成成功：" + command.getCommandNo());
        }

        if (!success) {
            // 新正式流程失败不生成有效拓扑。旧数据 pending 不再重写为“有效但失败”。
            if (topology != null && !Integer.valueOf(1).equals(topology.getConfiguredFlag())) {
                topologyMapper.logicDeleteByIdAndGateway(topology.getId(), command.getGatewayDeviceId(), command.getDeviceId(),
                        "mqtt-bind-failed");
            }
            return;
        }

        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceId(command.getGatewayDeviceId());
        RoomDeviceBindDO childBind = roomDeviceBindMapper.selectActiveByDeviceId(command.getDeviceId());
        if (childBind != null) {
            if (childBind.getGatewayDeviceId() != null
                    && !command.getGatewayDeviceId().equals(childBind.getGatewayDeviceId())) {
                log.error("[网关绑定ACK][并发关系冲突，拒绝覆盖][commandNo={}, currentGateway={}, ackGateway={}]",
                        command.getCommandNo(), childBind.getGatewayDeviceId(), command.getGatewayDeviceId());
                throw new IllegalStateException("门锁已被其它网关占用，拒绝提交绑定ACK：" + command.getCommandNo());
            }

            // 已存在房间/酒店业务绑定时同步更新 h_room_device_bind 的网关路由。
            childBind.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
            childBind.setGatewayDeviceId(command.getGatewayDeviceId());
            childBind.setGatewayMac(command.getGatewayMac());
            childBind.setUpdateTime(LocalDateTime.now());
            roomDeviceBindMapper.updateById(childBind);
        } else if (isBusinessPhysicalF004(command)) {
            throw new IllegalStateException("正式F004绑定确认时门锁业务归属已经失效：" + command.getCommandNo());
        }

        if (topology == null) {
            // 仅此处，在与本轮C3/02证据关联的C5/01到达以后，创建正式有效拓扑。
            if (!isBusinessPhysicalF004(command)) {
                throw new IllegalStateException("非正式F004命令不得创建正式拓扑：" + command.getCommandNo());
            }
            Long slotValue = payloadLong(command, "positionNo");
            if (slotValue == null || slotValue < 1 || slotValue > 20) {
                throw new IllegalStateException("绑定成功ACK缺少合法的预留槽位：" + command.getCommandNo());
            }
            int slot = slotValue.intValue();
            SelfIotGatewayTopologyDO occupied = topologyMapper.selectActiveByGatewayDeviceAndDirectIndex(
                    command.getGatewayDeviceId(), slot - 1);
            if (occupied != null) {
                throw new IllegalStateException("网关槽位已被其它门锁占用，拒绝提交绑定ACK：" + slot);
            }
            DeviceDO child = deviceMapper.selectById(command.getDeviceId());
            if (child == null || Boolean.TRUE.equals(child.getDeleted())) {
                throw new IllegalStateException("绑定成功ACK的门锁不存在：" + command.getDeviceId());
            }
            topology = new SelfIotGatewayTopologyDO();
            topology.setStoreId(childBind == null ? command.getStoreId() : childBind.getStoreId());
            topology.setRoomId(childBind == null ? command.getRoomId() : childBind.getRoomId());
            topology.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
            topology.setGatewayDeviceId(command.getGatewayDeviceId());
            topology.setGatewayMac(normalizePhysicalMac(command.getGatewayMac()));
            topology.setChildBindId(childBind == null ? null : childBind.getId());
            topology.setChildDeviceId(command.getDeviceId());
            topology.setChildMac(normalizePhysicalMac(child.getDeviceMac()));
            topology.setChildDeviceType(child.getDeviceType());
            topology.setBindRole(childBind == null ? null : childBind.getBindRole());
            topology.setPositionNo(childBind == null ? null : childBind.getPositionNo());
            topology.setLinkMode("BLE_DIRECT");
            topology.setSlotNo(slot);
            topology.setDirectIndex(slot - 1);
            topology.setConfiguredFlag(1);
            topology.setDirectConnectStatus(1);
            topology.setOnlineStatus(1);
            topology.setLastEventType("mqtt_bind_ack");
            topology.setLastEventName("网关业务回执确认BLE子设备绑定成功");
            topology.setLastReportTime(LocalDateTime.now());
            topology.setLastSeenTime(LocalDateTime.now());
            topology.setDeleted(false);
            topologyMapper.insert(topology);
        } else {
            int changed = topologyMapper.confirmByIdAndGateway(topology.getId(), command.getGatewayDeviceId(), command.getDeviceId());
            if (changed != 1) throw new IllegalStateException("待确认拓扑已变化，拒绝提交绑定ACK：" + command.getCommandNo());
        }
        topologyMapper.updateRuntimeStatus(topology.getId(), 1, 1, null, null,
                "mqtt_bind_ack", "BLE直连门锁连接成功", null, LocalDateTime.now());
        appendGatewayRelationAudit(command, topology, childBind, gatewayBind, 1,
                "网关业务回执确认绑定成功，commandNo=" + command.getCommandNo());
        log.info("[网关绑定ACK][平台关系提交完成][commandNo={}, childId={}, gatewayId={}, gatewayBindId={}]",
                command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId(),
                gatewayBind == null ? null : gatewayBind.getId());
    }

    private void applyUnbindResult(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(command.getDeviceId());
        if (!success) {
            if (topology != null) {
                topologyMapper.updateRuntimeStatus(topology.getId(), null, null, null, null,
                        "mqtt_unbind_ack_failed", "BLE直连解绑失败", null, LocalDateTime.now());
            }
            return;
        }

        if (topology == null || !Objects.equals(command.getGatewayDeviceId(), topology.getGatewayDeviceId())
                || !Integer.valueOf(1).equals(topology.getConfiguredFlag())
                || !Objects.equals(payloadLong(command, "topologyId"), topology.getId())) {
            throw new IllegalStateException("解绑ACK命中的拓扑已切换到其它网关，拒绝误删：commandNo="
                    + command.getCommandNo() + ", currentGateway=" + (topology == null ? null : topology.getGatewayDeviceId())
                    + ", ackGateway=" + command.getGatewayDeviceId());
        }

        RoomDeviceBindDO gatewayBind = command.getGatewayDeviceId() == null
                ? null : roomDeviceBindMapper.selectActiveByDeviceId(command.getGatewayDeviceId());
        RoomDeviceBindDO childBind = roomDeviceBindMapper.selectActiveByDeviceId(command.getDeviceId());
        if (childBind != null && command.getGatewayDeviceId() != null) {
            if (childBind.getGatewayDeviceId() != null
                    && !Objects.equals(childBind.getGatewayDeviceId(), command.getGatewayDeviceId())) {
                throw new IllegalStateException("解绑ACK到达时子设备已绑定其它网关，拒绝清除新关系：commandNo="
                        + command.getCommandNo() + ", currentGateway=" + childBind.getGatewayDeviceId()
                        + ", ackGateway=" + command.getGatewayDeviceId());
            }
            if (Objects.equals(childBind.getGatewayDeviceId(), command.getGatewayDeviceId())
                    || (childBind.getGatewayDeviceId() == null && childBind.getGatewayBindId() != null
                    && gatewayBind != null && Objects.equals(childBind.getGatewayBindId(), gatewayBind.getId()))) {
                int affected = roomDeviceBindMapper.clearGatewayRelation(
                        childBind.getId(), childBind.getGatewayDeviceId(), childBind.getGatewayBindId());
                if (affected <= 0) {
                    throw new IllegalStateException("解绑ACK清除房间网关关系失败，关系可能并发变化：commandNo="
                            + command.getCommandNo() + ", childBindId=" + childBind.getId());
                }
            }
        }

        String ackCode = context == null ? "UNKNOWN"
                : context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        appendGatewayRelationAudit(command, topology, childBind, gatewayBind, 2,
                "网关" + ackCode + "业务回执确认解绑成功，commandNo=" + command.getCommandNo());
        if (topology != null) {
            int deleted = topologyMapper.logicDeleteByIdAndGateway(topology.getId(), command.getGatewayDeviceId(),
                    command.getDeviceId(), "mqtt-unbind-ack");
            if (deleted != 1) {
                throw new IllegalStateException("解绑ACK删除拓扑失败：commandNo=" + command.getCommandNo()
                        + ", childId=" + command.getDeviceId());
            }
        }
        log.info("[网关解绑ACK][平台关系解除完成][commandNo={}, childId={}, gatewayId={}, eventLogId={}]",
                command.getCommandNo(), command.getDeviceId(), command.getGatewayDeviceId(),
                context == null ? null : context.getLogId());
    }

    private void appendGatewayRelationAudit(SelfIotCommandDO command,
                                            SelfIotGatewayTopologyDO topology,
                                            RoomDeviceBindDO childBind,
                                            RoomDeviceBindDO gatewayBind,
                                            int actionType,
                                            String remark) {
        DeviceDO child = deviceMapper.selectById(command.getDeviceId());
        if (child == null) return;
        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(child.getId());
        record.setDeviceMac(child.getDeviceMac());
        record.setDeviceType(child.getDeviceType());
        record.setProductName(child.getProductName());
        record.setActionType(actionType);
        record.setRelationType("GATEWAY");
        // MQTT ACK 可能发生于库存门锁，无房间归属；用已授权网关的门店作为审计可见性兜底。
        Long auditStoreId = childBind == null ? (topology == null ? null : topology.getStoreId()) : childBind.getStoreId();
        if (auditStoreId == null && gatewayBind != null) auditStoreId = gatewayBind.getStoreId();
        if (actionType == 2) {
            record.setOldBindId(childBind == null ? (topology == null ? null : topology.getChildBindId()) : childBind.getId());
            record.setOldStoreId(auditStoreId);
            record.setOldRoomId(childBind == null ? (topology == null ? null : topology.getRoomId()) : childBind.getRoomId());
            record.setOldBuildId(childBind == null ? null : childBind.getBuildId());
            record.setOldFloorId(childBind == null ? null : childBind.getFloorId());
        } else {
            record.setNewBindId(childBind == null ? (topology == null ? null : topology.getChildBindId()) : childBind.getId());
            record.setNewStoreId(auditStoreId);
            record.setNewRoomId(childBind == null ? (topology == null ? null : topology.getRoomId()) : childBind.getRoomId());
            record.setNewBuildId(childBind == null ? null : childBind.getBuildId());
            record.setNewFloorId(childBind == null ? null : childBind.getFloorId());
        }
        record.setBindRole(childBind == null ? (topology == null ? null : topology.getBindRole()) : childBind.getBindRole());
        record.setPositionNo(childBind == null ? (topology == null ? null : topology.getPositionNo()) : childBind.getPositionNo());
        record.setPrimaryFlag(childBind == null ? null : childBind.getPrimaryFlag());
        record.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
        record.setGatewayDeviceId(command.getGatewayDeviceId());
        record.setGatewayMac(command.getGatewayMac());
        record.setBindSource(childBind == null || childBind.getBindSource() == null ? 1 : childBind.getBindSource());
        record.setControlChannel(childBind == null ? null : childBind.getControlChannel());
        record.setOperatorName("mqtt-ack");
        record.setRemark(remark);
        record.setCreator("mqtt-ack");
        record.setUpdater("mqtt-ack");
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }
}
