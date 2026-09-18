package com.nexloko.lkl.module.hotel.service.iot.debug;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotMqttDebugF004RelationMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * MQTT 调试台 F0/04 关系服务。
 *
 * <p>核心原则：调试平台只校验“当前 gatewayMac 与 childMac 的调试关系”，默认不把
 * h_device 入库、酒店/房间、正式拓扑、其它网关归属当作下发前置条件。相关正式校验入口
 * 仍保留为配置项，后续需要收紧时只打开开关，不需要重写协议逻辑。</p>
 */
@Slf4j
@Service
public class MqttDebugF004RelationService {

    public static final int STATUS_PENDING_BIND = 0;
    public static final int STATUS_BOUND = 1;
    public static final int STATUS_PENDING_UNBIND = 2;
    public static final int STATUS_UNBOUND = 3;
    public static final int STATUS_BIND_FAILED = 4;
    public static final int STATUS_UNBIND_FAILED = 5;

    private static final String SOURCE_DEBUG = "MQTT_DEBUG";
    private static final String SOURCE_BUSINESS_TOPOLOGY = "BUSINESS_TOPOLOGY";

    @Resource private SelfIotMqttDebugF004RelationMapper debugRelationMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;

    // 这些开关均默认 false：当前调试平台不执行真实业务/物理归属校验，只预留能力。
    @Value("${lkl.iot.gateway.debug.f004-validation.require-gateway-inventory:false}")
    private boolean requireGatewayInventory;
    @Value("${lkl.iot.gateway.debug.f004-validation.require-child-inventory:false}")
    private boolean requireChildInventory;
    @Value("${lkl.iot.gateway.debug.f004-validation.require-child-lock-type:false}")
    private boolean requireChildLockType;
    @Value("${lkl.iot.gateway.debug.f004-validation.require-child-room-bind:false}")
    private boolean requireChildRoomBind;
    @Value("${lkl.iot.gateway.debug.f004-validation.reject-other-gateway-binding:false}")
    private boolean rejectOtherGatewayBinding;

    /** 查询当前网关在“调试视图”里的有效关系；历史正式拓扑作为首次升级兼容来源。 */
    public List<BindingView> listCurrentBindings(String gatewayMac) {
        String gateway = normalizeAndRequireMac(gatewayMac, "gatewayMac");
        List<SelfIotMqttDebugF004RelationDO> debugRows = debugRelationMapper.selectByGateway(gateway);
        // 读修复：用于收敛升级前/多实例竞态遗留的“命令已C5成功，但关系仍PENDING”。
        // 只依据该关系自己记录的 lastCommandNo，且只接受同 gateway/child/action 的明确终态，
        // 不通过 h_device/酒店/房间做推断，因此不会改变当前调试平台的解耦原则。
        if (reconcilePendingTerminalCommands(gateway, debugRows) > 0) {
            debugRows = debugRelationMapper.selectByGateway(gateway);
        }
        Map<String, SelfIotMqttDebugF004RelationDO> debugByChild = new LinkedHashMap<>();
        for (SelfIotMqttDebugF004RelationDO row : debugRows) {
            String child = normalizeMac(row.getChildMac());
            if (child != null) debugByChild.put(child, row);
        }

        List<BindingView> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (SelfIotMqttDebugF004RelationDO row : debugRows) {
            if (!isActiveStatus(row.getStatus())) continue;
            BindingView view = fromDebug(row);
            result.add(view);
            seen.add(view.getChildMac());
        }

        // 兼容升级前调试页已经写入 h_self_iot_gateway_topology 的关系。
        // 一旦某 childMac 已有 debug 行（即使它已被调试解绑），debug 行就是覆盖层，不再把旧正式拓扑重新显示出来。
        for (SelfIotGatewayTopologyDO topology : topologyMapper.selectActiveChildrenByGatewayMac(gateway)) {
            String child = normalizeMac(topology.getChildMac());
            if (child == null || debugByChild.containsKey(child) || seen.contains(child)) continue;
            if (StrUtil.isNotBlank(topology.getLinkMode()) && !"BLE_DIRECT".equalsIgnoreCase(topology.getLinkMode())) continue;
            BindingView view = fromBusinessTopology(topology);
            result.add(view);
            seen.add(child);
        }

        result.sort((a, b) -> {
            int sa = a.getSlotNo() == null ? Integer.MAX_VALUE : a.getSlotNo();
            int sb = b.getSlotNo() == null ? Integer.MAX_VALUE : b.getSlotNo();
            if (sa != sb) return Integer.compare(sa, sb);
            return a.getChildMac().compareTo(b.getChildMac());
        });
        return result;
    }

    /** 页面输入校验；失败用 available=false 返回，便于行内提示，不制造 500。 */
    public PrecheckResult precheck(String gatewayMac, String childMac, Integer slotNo, boolean unbind) {
        String gateway = normalizeAndRequireMac(gatewayMac, "gatewayMac");
        String child = normalizeAndRequireMac(childMac, "childMac");

        PrecheckResult result = new PrecheckResult();
        result.setAvailable(false);
        result.setOperation(unbind ? "UNBIND" : "BIND");
        result.setGatewayMac(gateway);
        result.setChildMac(child);
        result.setBusinessValidationSkipped(!hasAnyReservedValidationEnabled());

        BindingView current = findCurrentBinding(gateway, child);
        result.setAlreadyBoundToCurrentGateway(current != null);
        result.setCurrentGatewayMac(current == null ? null : gateway);
        result.setRelationStatus(current == null ? null : current.getStatus());
        result.setRelationStatusName(current == null ? null : current.getStatusName());
        result.setRelationSource(current == null ? null : current.getRelationSource());

        String reservedValidationError = reservedBusinessValidationError(gateway, child);
        if (reservedValidationError != null) {
            result.setMessage(reservedValidationError);
            return result;
        }

        if (unbind) {
            if (current == null) {
                result.setMessage("当前网关未记录该门锁绑定关系，无法做关系解绑验证");
                return result;
            }
            if (current.getStatus() != null && current.getStatus() == STATUS_PENDING_BIND) {
                result.setMessage("该门锁仍处于绑定待回执状态，请等待绑定结果后再解绑");
                return result;
            }
            result.setAvailable(true);
            result.setSlotNo(current.getSlotNo());
            result.setMessage("校验通过：该门锁属于当前网关的调试关系，可下发解绑");
            return result;
        }

        if (slotNo == null || slotNo < 1 || slotNo > LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS) {
            result.setMessage("F0/04 槽位必须为1~" + LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS);
            return result;
        }
        result.setSlotNo(slotNo);

        if (current != null) {
            result.setMessage("当前网关已存在该门锁关系"
                    + (current.getSlotNo() == null ? "" : "（槽位" + current.getSlotNo() + "）")
                    + "，不能重复添加");
            return result;
        }

        BindingView occupied = findCurrentBindingBySlot(gateway, slotNo, child);
        if (occupied != null) {
            result.setMessage("当前网关槽位" + slotNo + "已被门锁" + occupied.getChildMac() + "占用，请更换槽位");
            return result;
        }

        result.setAvailable(true);
        result.setMessage("校验通过：当前网关尚无该门锁关系，可以下发绑定");
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void prepareBind(String gatewayMac, String childMac, Integer slotNo) {
        PrecheckResult check = precheck(gatewayMac, childMac, slotNo, false);
        if (!check.isAvailable()) throw new IllegalStateException(check.getMessage());
        try {
            upsertPending(check.getGatewayMac(), check.getChildMac(), slotNo, STATUS_PENDING_BIND,
                    "等待F0/04绑定真实回执");
        } catch (DuplicateKeyException ex) {
            throw new IllegalStateException("当前网关的门锁或槽位刚刚被其它绑定占用，请刷新关系列表后重试", ex);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Integer prepareUnbind(String gatewayMac, String childMac) {
        PrecheckResult check = precheck(gatewayMac, childMac, null, true);
        if (!check.isAvailable()) throw new IllegalStateException(check.getMessage());
        try {
            upsertPending(check.getGatewayMac(), check.getChildMac(), check.getSlotNo(), STATUS_PENDING_UNBIND,
                    "等待F0/04解绑真实回执");
        } catch (DuplicateKeyException ex) {
            throw new IllegalStateException("当前网关调试关系发生并发变化，请刷新关系列表后重试解绑", ex);
        }
        return check.getSlotNo();
    }

    @Transactional(rollbackFor = Exception.class)
    public void attachCommand(String gatewayMac, String childMac, SelfIotCommandDO command) {
        if (command == null) return;
        // 这里只补充命令标识，不做 updateById 整行覆盖。设备可能在 publish 返回前已经极快回 ACK，
        // 若拿着旧的 PENDING 行整行更新，会把已经落下的 C5/01/C5/02 真实终态覆盖回待回执。
        debugRelationMapper.updateCommandMeta(
                gatewayMac, childMac, command.getCommandNo(), command.getProtocolCommandId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void markDispatchFailed(String gatewayMac, String childMac, boolean unbind, String message) {
        debugRelationMapper.markDispatchFailed(
                gatewayMac,
                childMac,
                unbind ? STATUS_PENDING_UNBIND : STATUS_PENDING_BIND,
                unbind ? STATUS_UNBIND_FAILED : STATUS_BIND_FAILED,
                !unbind,
                unbind ? "debug_f004_unbind_dispatch_failed" : "debug_f004_bind_dispatch_failed",
                unbind ? "F0/04解绑下发失败" : "F0/04绑定下发失败",
                message);
    }

    /**
     * 调试 F0/04 ACK 只更新调试关系，不改 h_room_device_bind / h_self_iot_gateway_topology。
     * 这样即使测试 MAC 恰好也是正式酒店设备，也不会因调试动作改坏真实业务关系。
     *
     * <p>终态更新使用“pending状态 + commandNo”条件 UPDATE，而不是 select 后整行 updateById。
     * 这样重复 C5、多 MQTT consumer、多实例以及 ACK/attachCommand 乱序都只能做幂等收敛，
     * 不会让旧回执覆盖下一轮新操作。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void applyAck(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        if (command == null || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())) return;
        boolean bind = "bind_child".equals(command.getAction());
        boolean unbind = "unbind_child".equals(command.getAction());
        if (!bind && !unbind) return;

        String gateway = normalizeMac(command.getGatewayMac());
        String child = normalizeMac(command.getDeviceMac());
        if (!isMac(gateway) || !isMac(child)) {
            log.warn("[MQTT调试F004关系][ACK无法更新] gatewayMac={}, childMac={}, commandNo={}",
                    gateway, child, command.getCommandNo());
            return;
        }

        int expectedPendingStatus = bind ? STATUS_PENDING_BIND : STATUS_PENDING_UNBIND;
        int terminalStatus = bind
                ? (success ? STATUS_BOUND : STATUS_BIND_FAILED)
                : (success ? STATUS_UNBOUND : STATUS_UNBIND_FAILED);
        boolean releaseSlot = (bind && !success) || (unbind && success);
        Integer terminalSlotNo = bind && success ? extractSlot(command) : null;
        String resultCode = context == null
                ? normalizeCode(command.getResultCode())
                : context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        String resultMsg = context == null ? command.getResultMsg() : context.getEventName();
        String eventType = context == null ? terminalEventType(bind, success) : context.getCategory();
        String eventName = context == null ? terminalEventName(bind, success) : context.getEventName();
        LocalDateTime ackTime = LocalDateTime.now();

        SelfIotMqttDebugF004RelationDO row = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (row == null) {
            // 正常 publishService 会先 prepareBind/prepareUnbind；这里保留兜底，兼容 ACK 极快到达
            // 或历史版本没有预建调试关系的情况。
            SelfIotMqttDebugF004RelationDO created = new SelfIotMqttDebugF004RelationDO();
            created.setGatewayMac(gateway);
            created.setChildMac(child);
            created.setSlotNo(releaseSlot ? null : terminalSlotNo);
            created.setStatus(terminalStatus);
            created.setRelationSource(SOURCE_DEBUG);
            created.setLastCommandNo(command.getCommandNo());
            created.setLastProtocolCommandId(command.getProtocolCommandId());
            created.setLastResultCode(resultCode);
            created.setLastResultMsg(resultMsg);
            created.setLastEventType(eventType);
            created.setLastEventName(eventName);
            created.setLastAckTime(ackTime);
            created.setDeleted(false);
            try {
                debugRelationMapper.insert(created);
                log.info("[MQTT调试F004关系][ACK补建终态][gatewayMac={}, childMac={}, action={}, success={}, status={}, commandNo={}]",
                        gateway, child, command.getAction(), success, statusName(terminalStatus), command.getCommandNo());
                return;
            } catch (DuplicateKeyException ignored) {
                // 并发线程刚刚补建，继续走条件 UPDATE 做幂等收敛。
            }
        }

        int updated = debugRelationMapper.applyTerminalResult(
                gateway, child, expectedPendingStatus, terminalStatus, terminalSlotNo, releaseSlot,
                command.getCommandNo(), command.getProtocolCommandId(), resultCode, resultMsg,
                eventType, eventName, ackTime);
        if (updated > 0) {
            log.info("[MQTT调试F004关系][ACK更新][gatewayMac={}, childMac={}, action={}, success={}, status={}, commandNo={}]",
                    gateway, child, command.getAction(), success, statusName(terminalStatus), command.getCommandNo());
            return;
        }

        SelfIotMqttDebugF004RelationDO latest = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (latest != null && Objects.equals(latest.getStatus(), terminalStatus)) {
            log.info("[MQTT调试F004关系][ACK幂等已收敛][gatewayMac={}, childMac={}, action={}, status={}, commandNo={}, currentCommandNo={}]",
                    gateway, child, command.getAction(), statusName(terminalStatus), command.getCommandNo(), latest.getLastCommandNo());
            return;
        }
        log.warn("[MQTT调试F004关系][ACK忽略-关系已变化][gatewayMac={}, childMac={}, action={}, commandNo={}, expectedPending={}, targetStatus={}, currentStatus={}, currentCommandNo={}]",
                gateway, child, command.getAction(), command.getCommandNo(), statusName(expectedPendingStatus),
                statusName(terminalStatus), latest == null ? null : statusName(latest.getStatus()),
                latest == null ? null : latest.getLastCommandNo());
    }

    /**
     * 修复历史/多实例竞态造成的投影缺口：命令表已经是明确终态，但 F0/04 独立关系表仍停在 PENDING。
     * 这是调试关系的 read-repair，不依赖 h_device、房间或正式 topology。
     */
    private int reconcilePendingTerminalCommands(String gateway, List<SelfIotMqttDebugF004RelationDO> rows) {
        if (rows == null || rows.isEmpty()) return 0;
        int repaired = 0;
        for (SelfIotMqttDebugF004RelationDO row : rows) {
            if (row == null || row.getStatus() == null
                    || (row.getStatus() != STATUS_PENDING_BIND && row.getStatus() != STATUS_PENDING_UNBIND)
                    || StrUtil.isBlank(row.getLastCommandNo())) {
                continue;
            }
            SelfIotCommandDO command = commandMapper.selectByCommandNo(row.getLastCommandNo());
            if (!isSameDebugRelationCommand(gateway, row, command)) continue;
            if (command.getStatus() == null || (command.getStatus() != 2 && command.getStatus() != 3)) continue;

            boolean bind = row.getStatus() == STATUS_PENDING_BIND;
            String resultCode = normalizeCode(command.getResultCode());
            boolean success = command.getStatus() == 2;
            // 成功只接受真正物理终态：bind=C5/01，unbind=C5/02。C3/05 只是搜索过程事件。
            if (success && bind && !"C5/01".equals(resultCode)) continue;
            if (success && !bind && !"C5/02".equals(resultCode)) continue;

            applyAck(command, success, null);
            SelfIotMqttDebugF004RelationDO after = debugRelationMapper.selectByGatewayChild(gateway, row.getChildMac());
            int expectedTerminal = bind
                    ? (success ? STATUS_BOUND : STATUS_BIND_FAILED)
                    : (success ? STATUS_UNBOUND : STATUS_UNBIND_FAILED);
            if (after != null && Objects.equals(after.getStatus(), expectedTerminal)) {
                repaired++;
                log.warn("[MQTT调试F004关系][读修复完成][gatewayMac={}, childMac={}, commandNo={}, commandStatus={}, resultCode={}, relationStatus={}]",
                        gateway, row.getChildMac(), command.getCommandNo(), command.getStatus(), resultCode, statusName(after.getStatus()));
            }
        }
        return repaired;
    }

    private boolean isSameDebugRelationCommand(String gateway, SelfIotMqttDebugF004RelationDO row, SelfIotCommandDO command) {
        if (row == null || command == null) return false;
        if (!CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())) return false;
        if (!Objects.equals(gateway, normalizeMac(command.getGatewayMac()))) return false;
        if (!Objects.equals(normalizeMac(row.getChildMac()), normalizeMac(command.getDeviceMac()))) return false;
        if (row.getStatus() == STATUS_PENDING_BIND) return "bind_child".equals(command.getAction());
        if (row.getStatus() == STATUS_PENDING_UNBIND) return "unbind_child".equals(command.getAction());
        return false;
    }

    private String terminalEventType(boolean bind, boolean success) {
        if (bind) return success ? "BLE_LOCK" : "debug_f004_bind_failed";
        return success ? "BLE_LOCK" : "debug_f004_unbind_failed";
    }

    private String terminalEventName(boolean bind, boolean success) {
        if (bind) return success ? "BLE直连门锁连接成功" : "F0/04绑定失败";
        return success ? "BLE直连门锁断开成功" : "F0/04解绑失败";
    }

    private String normalizeCode(String code) {
        return code == null ? null : code.trim().toUpperCase();
    }

    private void upsertPending(String gateway, String child, Integer slotNo, int status, String message) {
        SelfIotMqttDebugF004RelationDO row = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (row == null) {
            row = new SelfIotMqttDebugF004RelationDO();
            row.setGatewayMac(gateway);
            row.setChildMac(child);
            row.setRelationSource(SOURCE_DEBUG);
            row.setDeleted(false);
        }
        row.setSlotNo(slotNo == null ? row.getSlotNo() : slotNo);
        row.setStatus(status);
        row.setLastResultCode("PENDING");
        row.setLastResultMsg(message);
        row.setLastEventType(status == STATUS_PENDING_BIND ? "debug_f004_bind_pending" : "debug_f004_unbind_pending");
        row.setLastEventName(status == STATUS_PENDING_BIND ? "F0/04绑定待回执" : "F0/04解绑待回执");
        row.setLastAckTime(null);
        if (row.getId() == null) debugRelationMapper.insert(row);
        else debugRelationMapper.updateById(row);
    }

    private BindingView findCurrentBinding(String gateway, String child) {
        SelfIotMqttDebugF004RelationDO debug = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (debug != null) {
            return isActiveStatus(debug.getStatus()) ? fromDebug(debug) : null;
        }
        SelfIotGatewayTopologyDO legacy = topologyMapper.selectActiveByGatewayChildMac(gateway, child);
        if (legacy == null) return null;
        if (StrUtil.isNotBlank(legacy.getLinkMode()) && !"BLE_DIRECT".equalsIgnoreCase(legacy.getLinkMode())) return null;
        return fromBusinessTopology(legacy);
    }

    private BindingView findCurrentBindingBySlot(String gateway, Integer slotNo, String exceptChildMac) {
        if (slotNo == null) return null;
        for (BindingView view : listCurrentBindings(gateway)) {
            if (Objects.equals(slotNo, view.getSlotNo())
                    && !Objects.equals(normalizeMac(exceptChildMac), normalizeMac(view.getChildMac()))) {
                return view;
            }
        }
        return null;
    }

    private BindingView fromDebug(SelfIotMqttDebugF004RelationDO row) {
        BindingView view = new BindingView();
        view.setId(row.getId());
        view.setGatewayMac(normalizeMac(row.getGatewayMac()));
        view.setChildMac(normalizeMac(row.getChildMac()));
        view.setSlotNo(row.getSlotNo());
        view.setStatus(row.getStatus());
        view.setStatusName(statusName(row.getStatus()));
        view.setRelationSource(StrUtil.blankToDefault(row.getRelationSource(), SOURCE_DEBUG));
        view.setLastCommandNo(row.getLastCommandNo());
        view.setLastProtocolCommandId(row.getLastProtocolCommandId());
        view.setLastResultCode(row.getLastResultCode());
        view.setLastResultMsg(row.getLastResultMsg());
        view.setUpdateTime(row.getUpdateTime());
        return view;
    }

    private BindingView fromBusinessTopology(SelfIotGatewayTopologyDO topology) {
        BindingView view = new BindingView();
        view.setId(topology.getId());
        view.setGatewayMac(normalizeMac(topology.getGatewayMac()));
        view.setChildMac(normalizeMac(topology.getChildMac()));
        view.setSlotNo(topology.getSlotNo());
        int status = Integer.valueOf(1).equals(topology.getConfiguredFlag()) ? STATUS_BOUND : STATUS_PENDING_BIND;
        view.setStatus(status);
        view.setStatusName(statusName(status));
        view.setRelationSource(SOURCE_BUSINESS_TOPOLOGY);
        view.setLastResultCode(topology.getLastEventType());
        view.setLastResultMsg(topology.getLastEventName());
        view.setUpdateTime(topology.getUpdateTime());
        return view;
    }

    /**
     * 预留的正式业务校验。默认所有开关均为 false；未来开启后也只返回行内校验消息，
     * 不改变 F0/04 协议组帧与 ACK 关系收敛代码。
     */
    private String reservedBusinessValidationError(String gatewayMac, String childMac) {
        if (!hasAnyReservedValidationEnabled()) return null;

        DeviceDO gateway = null;
        DeviceDO child = null;
        if (requireGatewayInventory || rejectOtherGatewayBinding) gateway = deviceMapper.selectByDeviceMac(gatewayMac);
        if (requireChildInventory || requireChildLockType || requireChildRoomBind || rejectOtherGatewayBinding) {
            child = deviceMapper.selectByDeviceMac(childMac);
        }
        if (requireGatewayInventory && (gateway == null || Boolean.TRUE.equals(gateway.getDeleted()))) {
            return "预留校验已开启：网关必须先入库：" + gatewayMac;
        }
        if (requireChildInventory && (child == null || Boolean.TRUE.equals(child.getDeleted()))) {
            return "预留校验已开启：门锁必须先入库：" + childMac;
        }
        if (requireChildLockType && child != null && !Integer.valueOf(1).equals(child.getDeviceType())) {
            return "预留校验已开启：childMac 对应设备必须为门锁(device_type=1)：" + childMac;
        }
        if (requireChildRoomBind && roomDeviceBindMapper.selectActiveByDeviceMac(childMac) == null) {
            return "预留校验已开启：门锁必须先绑定酒店/房间：" + childMac;
        }
        if (rejectOtherGatewayBinding && child != null) {
            SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(child.getId());
            if (topology != null && !Objects.equals(normalizeMac(topology.getGatewayMac()), gatewayMac)) {
                return "预留校验已开启：门锁已存在其它正式网关关系：" + topology.getGatewayMac();
            }
        }
        return null;
    }

    private boolean hasAnyReservedValidationEnabled() {
        return requireGatewayInventory || requireChildInventory || requireChildLockType
                || requireChildRoomBind || rejectOtherGatewayBinding;
    }

    private Integer extractSlot(SelfIotCommandDO command) {
        if (command == null || StrUtil.isBlank(command.getPayloadJson())) return null;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> payload = JsonUtils.parseObject(command.getPayloadJson(), Map.class);
            if (payload == null || payload.get("contentHex") == null) return null;
            String content = String.valueOf(payload.get("contentHex")).trim();
            if (content.length() < 2) return null;
            return Integer.parseInt(content.substring(0, 2), 16);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String normalizeAndRequireMac(String mac, String fieldName) {
        String normalized = normalizeMac(mac);
        if (!isMac(normalized)) throw new IllegalArgumentException(fieldName + " 必须为12位HEX MAC");
        return normalized;
    }

    private String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    private boolean isMac(String value) {
        return value != null && value.matches("^[0-9A-F]{12}$");
    }

    private boolean isActiveStatus(Integer status) {
        if (status == null) return false;
        return status == STATUS_PENDING_BIND || status == STATUS_BOUND
                || status == STATUS_PENDING_UNBIND || status == STATUS_UNBIND_FAILED;
    }

    public static String statusName(Integer status) {
        if (status == null) return "UNKNOWN";
        switch (status) {
            case STATUS_PENDING_BIND: return "绑定待回执";
            case STATUS_BOUND: return "已绑定";
            case STATUS_PENDING_UNBIND: return "解绑待回执";
            case STATUS_UNBOUND: return "已解绑";
            case STATUS_BIND_FAILED: return "绑定失败";
            case STATUS_UNBIND_FAILED: return "解绑失败/关系保留";
            default: return "UNKNOWN(" + status + ")";
        }
    }

    @Data
    public static class BindingView {
        private Long id;
        private String gatewayMac;
        private String childMac;
        private Integer slotNo;
        private Integer status;
        private String statusName;
        private String relationSource;
        private String lastCommandNo;
        private Long lastProtocolCommandId;
        private String lastResultCode;
        private String lastResultMsg;
        private LocalDateTime updateTime;
    }

    @Data
    public static class PrecheckResult {
        private boolean available;
        private String operation;
        private String gatewayMac;
        private String childMac;
        private Integer slotNo;
        private String currentGatewayMac;
        private boolean alreadyBoundToCurrentGateway;
        private Integer relationStatus;
        private String relationStatusName;
        private String relationSource;
        private boolean businessValidationSkipped;
        private String message;
    }
}
