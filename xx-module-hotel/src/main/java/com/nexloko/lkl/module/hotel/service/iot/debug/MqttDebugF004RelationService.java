package com.nexloko.lkl.module.hotel.service.iot.debug;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotMqttDebugF004RelationDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotMqttDebugF004RelationMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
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
 * <p>核心原则：调试平台只校验“当前 gatewayMac 与 childMac 的调试关系”，门锁是否
 * 已入库不作为下发前置条件；但只要云端已经匹配到 childMac，就必须确认它的设备类型
 * 是门锁，防止把网关/取电等设备写入 F0/04 关系。酒店/房间、正式拓扑、其它网关归属
 * 默认不作为下发前置条件，相关正式校验入口仍保留为配置项。</p>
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
    @Resource private SelfIotDeviceEventMapper eventMapper;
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

    /**
     * 默认关闭“正式 topology 兼容展示”。测试平台必须以独立调试关系为准，
     * 否则执行清空后，旧正式拓扑会再次被合并进页面，看起来像“历史数据没有清掉”。
     */
    @Value("${lkl.iot.gateway.debug.f004-validation.include-business-topology-compat:false}")
    private boolean includeBusinessTopologyCompat;

    /**
     * 查询当前网关“已确认”的调试绑定关系。
     *
     * <p>F0/04 新语义：只有收到 C5/01 连接成功后才算 BOUND；发起绑定、等待回执、
     * 下发失败、超时都不会出现在“当前已绑定关系”里。解绑同理，只有 C5/02 断开成功后
     * 才从当前绑定视图移除。</p>
     */
    public List<BindingView> listCurrentBindings(String gatewayMac) {
        String gateway = normalizeAndRequireMac(gatewayMac, "gatewayMac");
        List<SelfIotMqttDebugF004RelationDO> debugRows = debugRelationMapper.selectByGateway(gateway);
        if (normalizeLegacyRows(gateway, debugRows) > 0) {
            debugRows = debugRelationMapper.selectByGateway(gateway);
        }

        Map<String, SelfIotMqttDebugF004RelationDO> debugByChild = new LinkedHashMap<>();
        List<BindingView> result = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (SelfIotMqttDebugF004RelationDO row : debugRows) {
            String child = normalizeMac(row.getChildMac());
            if (child != null) debugByChild.put(child, row);
            if (!isStrictlyConfirmedBound(row)) continue;
            BindingView view = fromDebug(row);
            result.add(view);
            seen.add(view.getChildMac());
        }

        // 正式 topology 兼容展示默认关闭。仅 configuredFlag=1 的正式关系才属于“已确认绑定”。
        if (includeBusinessTopologyCompat) {
            for (SelfIotGatewayTopologyDO topology : topologyMapper.selectActiveChildrenByGatewayMac(gateway)) {
                String child = normalizeMac(topology.getChildMac());
                if (child == null || debugByChild.containsKey(child) || seen.contains(child)) continue;
                if (!Integer.valueOf(1).equals(topology.getConfiguredFlag())) continue;
                if (StrUtil.isNotBlank(topology.getLinkMode()) && !"BLE_DIRECT".equalsIgnoreCase(topology.getLinkMode())) continue;
                BindingView view = fromBusinessTopology(topology);
                result.add(view);
                seen.add(child);
            }
        }

        result.sort((a, b) -> {
            int sa = a.getSlotNo() == null ? Integer.MAX_VALUE : a.getSlotNo();
            int sb = b.getSlotNo() == null ? Integer.MAX_VALUE : b.getSlotNo();
            if (sa != sb) return Integer.compare(sa, sb);
            return a.getChildMac().compareTo(b.getChildMac());
        });
        return result;
    }

    /**
     * 清空指定网关的 F0/04 测试关系。
     *
     * <p>只清 h_self_iot_mqtt_debug_f004_relation，并把仍在等待回执的 DEBUG F0/04
     * 命令收敛为 DEBUG_F004_HISTORY_RESET；命令流水和上行事件流水全部保留，便于日志复盘。
     * 正式 h_self_iot_gateway_topology / h_room_device_bind / h_device 均不修改。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public ResetResult resetGatewayHistory(String gatewayMac) {
        String gateway = normalizeAndRequireMac(gatewayMac, "gatewayMac");
        String reason = "人工清空MQTT测试平台F0/04关系；保留命令/上行事件历史";
        int cancelledCommands = commandMapper.cancelPendingDebugF004ByGateway(gateway, reason);
        int deletedRelations = debugRelationMapper.hardDeleteByGateway(gateway);

        ResetResult result = new ResetResult();
        result.setGatewayMac(gateway);
        result.setPendingCommandsCancelled(cancelledCommands);
        result.setRelationRowsDeleted(deletedRelations);
        result.setCommandEventHistoryPreserved(true);
        result.setFormalBusinessDataTouched(false);
        result.setBusinessTopologyCompatEnabled(includeBusinessTopologyCompat);
        result.setMessage(includeBusinessTopologyCompat
                ? "调试关系已清空；当前配置仍开启正式拓扑兼容展示，旧正式BLE_DIRECT关系仍可能显示"
                : "调试关系已清空；命令/事件日志保留，正式业务绑定未修改");
        log.warn("[MQTT调试F004关系][人工清空][gatewayMac={}, cancelledPendingCommands={}, deletedRelations={}, businessTopologyCompat={}]",
                gateway, cancelledCommands, deletedRelations, includeBusinessTopologyCompat);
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

        // 类型校验与“是否入库”必须分离：
        // 1. h_device 中没有记录，允许继续，门锁可能尚未入库；
        // 2. h_device 中明确匹配到其它设备类型，必须阻止，避免把网关/取电等
        //    设备 MAC 当成门锁写入 F0/04 绑定或解绑关系；
        // 3. 逻辑删除记录按未入库处理，不作为强校验失败。
        DeviceDO childDevice = deviceMapper.selectByDeviceMac(child);
        if (childDevice != null
                && !Boolean.TRUE.equals(childDevice.getDeleted())
                && !DeviceTypeEnum.isDoorLock(childDevice.getDeviceType())) {
            result.setMessage("当前设备不是门锁：MAC " + child
                    + " 云端匹配为" + DeviceTypeEnum.ofType(childDevice.getDeviceType()).getName()
                    + "，请重新输入正确的门锁 MAC");
            return result;
        }

        String reservedValidationError = reservedBusinessValidationError(gateway, child);
        if (reservedValidationError != null) {
            result.setMessage(reservedValidationError);
            return result;
        }

        if (unbind) {
            // MQTT 测试平台允许“强制解绑/清理”：即使当前没有已确认关系，也允许继续下发 00+MAC。
            // 这样设备物理侧状态未知、后台刚清空测试关系、上一轮关系未建立等场景都能反复联调。
            result.setAvailable(true);
            result.setSlotNo(current == null ? null : current.getSlotNo());
            result.setMessage(current == null
                    ? "校验通过：当前没有已确认绑定关系；测试平台仍允许下发解绑清理，只有本轮C5/02严格匹配才确认解绑成功，未成功可继续重试"
                    : "校验通过：当前存在已确认绑定关系；只有本轮C5/02严格匹配后才正式解除，失败/超时可继续重试解绑");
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
        result.setMessage("校验通过：当前没有已确认绑定关系；只有收到C5/01后才正式建立，失败/超时可继续重试绑定");
        return result;
    }

    /**
     * 发起绑定：只登记“本轮操作意图”，不建立 BOUND 关系。
     *
     * <p>同一 gateway + child 可无限次重试。新一轮开始前旧 pending command 会被标记为
     * DEBUG_F004_SUPERSEDED，避免 C5 异步语义匹配出现多个候选。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void prepareBind(String gatewayMac, String childMac, Integer slotNo, Long protocolCommandId) {
        PrecheckResult check = precheck(gatewayMac, childMac, slotNo, false);
        if (!check.isAvailable()) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_280, check.getMessage());
        if (protocolCommandId == null) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_281);

        commandMapper.supersedePendingDebugF004ByTarget(check.getGatewayMac(), check.getChildMac(),
                "新的F0/04绑定重试已发起，旧待回执命令停止参与ACK匹配");
        registerAttemptIntent(check.getGatewayMac(), check.getChildMac(), STATUS_UNBOUND,
                protocolCommandId, "debug_f004_bind_attempt", "F0/04绑定已下发/待真实C5/01", false);
    }

    /**
     * 发起解绑：已确认关系仍保持 BOUND，不提前改成“解绑中/已解绑”。
     * 只有真实 C5/02 到达才把状态改成 UNBOUND；失败/超时后因此仍可继续重试。
     */
    @Transactional(rollbackFor = Exception.class)
    public Integer prepareUnbind(String gatewayMac, String childMac, Long protocolCommandId) {
        PrecheckResult check = precheck(gatewayMac, childMac, null, true);
        if (!check.isAvailable()) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_280, check.getMessage());
        if (protocolCommandId == null) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_282);

        commandMapper.supersedePendingDebugF004ByTarget(check.getGatewayMac(), check.getChildMac(),
                "新的F0/04解绑重试已发起，旧待回执命令停止参与ACK匹配");
        boolean hadConfirmedBound = check.isAlreadyBoundToCurrentGateway();
        registerAttemptIntent(check.getGatewayMac(), check.getChildMac(),
                hadConfirmedBound ? STATUS_BOUND : STATUS_UNBOUND,
                protocolCommandId, "debug_f004_unbind_attempt",
                hadConfirmedBound ? "F0/04解绑已下发/待真实C5/02" : "F0/04强制解绑清理已下发/待真实C5/02",
                hadConfirmedBound);
        return check.getSlotNo();
    }

    @Transactional(rollbackFor = Exception.class)
    public void attachCommand(String gatewayMac, String childMac, SelfIotCommandDO command) {
        if (command == null || command.getProtocolCommandId() == null) return;
        int updated = debugRelationMapper.attachCommandIfCurrent(
                gatewayMac, childMac, command.getProtocolCommandId(), command.getCommandNo());
        if (updated == 0) {
            int superseded = commandMapper.markDebugF004Superseded(command.getId(),
                    "F0/04命令创建期间已发起更新一轮重试，本命令已被取代，不再参与ACK匹配");
            log.warn("[MQTT调试F004关系][命令挂载跳过-已有更新意图][gatewayMac={}, childMac={}, commandNo={}, protocolCommandId={}, superseded={}]",
                    normalizeMac(gatewayMac), normalizeMac(childMac), command.getCommandNo(), command.getProtocolCommandId(), superseded);
        }
    }

    /** 下发失败只记录本轮结果，不改变最后一次已确认物理关系。 */
    @Transactional(rollbackFor = Exception.class)
    public void markDispatchFailed(String gatewayMac, String childMac, Long protocolCommandId,
                                   boolean unbind, String message) {
        debugRelationMapper.recordAttemptResultIfCurrent(
                gatewayMac, childMac, protocolCommandId, null,
                "DISPATCH_FAILED", message,
                unbind ? "debug_f004_unbind_dispatch_failed" : "debug_f004_bind_dispatch_failed",
                unbind ? "F0/04解绑下发失败；已确认绑定关系保持不变" : "F0/04绑定下发失败；未建立绑定关系",
                LocalDateTime.now());
    }

    /**
     * F0/04 终态是否具备“本轮下行 -> 本轮上行”的完整闭环证据。
     *
     * <p>这是本次修复最关键的 fail-closed 门禁。过去只要同一 gateway + child + slot
     * 出现 C5/01，就可能通过异步语义匹配把当前 BIND 判成功；但 C5/01 的 logId 在实机上
     * 可能与下行 commandId 不同，它也可能是迟到/周期性连接状态。现在必须满足：</p>
     * <ol>
     *   <li>relation 仍指向当前 commandId + commandNo；</li>
     *   <li>当前已确认状态符合操作前置：BIND 前为 UNBOUND；UNBIND 可从 BOUND 或 UNBOUND 发起（测试平台允许强制清理）；</li>
     *   <li>终态类型正确：BIND=C5/01，UNBIND=C5/02；</li>
     *   <li>并且终态本身严格回显 commandId，或同一 commandNo 已经有 C3/02 F0/04 回显证据。</li>
     * </ol>
     *
     * <p>因此“只有上行看起来像 C5/01”不再足以建关系；必须证明这条上行属于本轮真实下行。</p>
     */
    public boolean canAcceptTerminalAck(SelfIotCommandDO command, UplinkEventContext context) {
        if (command == null
                || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())
                || command.getProtocolCommandId() == null) {
            return false;
        }
        boolean bind = "bind_child".equals(command.getAction());
        boolean unbind = "unbind_child".equals(command.getAction());
        if (!bind && !unbind) return false;

        String gateway = normalizeMac(command.getGatewayMac());
        String child = normalizeMac(command.getDeviceMac());
        if (!isMac(gateway) || !isMac(child)) return false;

        String code = context == null
                ? normalizeCode(command.getResultCode())
                : context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        if (bind && !"C5/01".equals(code)) return false;
        if (unbind && !"C5/02".equals(code)) return false;

        SelfIotMqttDebugF004RelationDO row = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (row == null) return false;
        row = normalizeLegacyRow(gateway, row);
        if (row == null) return false;

        int targetConfirmedState = bind ? STATUS_BOUND : STATUS_UNBOUND;
        if (bind) {
            if (!Objects.equals(row.getStatus(), STATUS_UNBOUND)
                    && !Objects.equals(row.getStatus(), STATUS_BOUND)) return false;
        } else {
            // 测试平台允许从“已绑定”或“未绑定”发起强制解绑；无论起点如何，只有本轮C5/02闭环才算命令成功。
            if (!Objects.equals(row.getStatus(), STATUS_BOUND)
                    && !Objects.equals(row.getStatus(), STATUS_UNBOUND)) return false;
        }
        if (!Objects.equals(row.getLastProtocolCommandId(), command.getProtocolCommandId())) return false;
        if (StrUtil.isBlank(row.getLastCommandNo())
                || !Objects.equals(row.getLastCommandNo(), command.getCommandNo())) return false;

        // 最强证据：终态本身 logId 就等于本轮 commandId。解绑设备通常走这一形态。
        if (context != null && Objects.equals(context.getLogId(), command.getProtocolCommandId())) {
            return true;
        }

        // 异步 C5（尤其 BIND 的 C5/01）必须先有同一 commandNo 的 C3/02 F0/04 回显。
        // C3/02 是 CommandAckMatcher 已按完整 7B content 校验过后才会写 matchedCommandNo。
        return eventMapper.existsMatchedCommandEvent(command.getCommandNo(), "C3", "02");
    }

    /**
     * 调试 F0/04 ACK 只改变独立调试关系，不改正式酒店/房间拓扑。
     *
     * <p>核心状态机只有两个已确认状态：UNBOUND(3) 与 BOUND(1)。
     * bind_child 只有 C5/01 才允许 UNBOUND -> BOUND；
     * unbind_child 只有 C5/02 才允许 BOUND -> UNBOUND。
     * C3/06、发布失败、超时都只更新命令/尝试结果，不能改变已确认关系。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void applyAck(SelfIotCommandDO command, boolean success, UplinkEventContext context) {
        if (command == null || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())) return;
        boolean bind = "bind_child".equals(command.getAction());
        boolean unbind = "unbind_child".equals(command.getAction());
        if (!bind && !unbind) return;

        String gateway = normalizeMac(command.getGatewayMac());
        String child = normalizeMac(command.getDeviceMac());
        Long protocolCommandId = command.getProtocolCommandId();
        if (!isMac(gateway) || !isMac(child) || protocolCommandId == null) {
            log.warn("[MQTT调试F004关系][ACK无法更新][gatewayMac={}, childMac={}, commandNo={}, protocolCommandId={}]",
                    gateway, child, command.getCommandNo(), protocolCommandId);
            return;
        }

        String resultCode = context == null
                ? normalizeCode(command.getResultCode())
                : context.getLogTypeHex() + "/" + context.getLogSubTypeHex();
        String resultMsg = context == null ? command.getResultMsg() : context.getEventName();
        String eventType = context == null ? terminalEventType(bind, success) : context.getCategory();
        String eventName = context == null ? terminalEventName(bind, success) : context.getEventName();
        LocalDateTime ackTime = LocalDateTime.now();

        boolean physicalSuccess = success && ((bind && "C5/01".equals(resultCode))
                || (unbind && "C5/02".equals(resultCode)));
        if (physicalSuccess && !canAcceptTerminalAck(command, context)) {
            log.warn("[MQTT调试F004关系][终态拒绝-下行上行未形成完整闭环][gatewayMac={}, childMac={}, action={}, commandNo={}, protocolCommandId={}, eventLogId={}, resultCode={}]",
                    gateway, child, command.getAction(), command.getCommandNo(), protocolCommandId,
                    context == null ? null : context.getLogId(), resultCode);
            return;
        }
        if (!physicalSuccess) {
            debugRelationMapper.recordAttemptResultIfCurrent(
                    gateway, child, protocolCommandId, command.getCommandNo(), resultCode, resultMsg,
                    eventType, eventName, ackTime);
            log.info("[MQTT调试F004关系][ACK不改变确认关系][gatewayMac={}, childMac={}, action={}, success={}, resultCode={}, commandNo={}]",
                    gateway, child, command.getAction(), success, resultCode, command.getCommandNo());
            return;
        }

        SelfIotMqttDebugF004RelationDO row = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (row == null) {
            // fail-closed：没有 prepare 阶段登记的“当前意图”，任何迟到/重复 C5 都不得凭空补建关系。
            // 这同时保证“清空测试关系”以后旧 C5/01 不会把历史绑定重新复活。
            log.warn("[MQTT调试F004关系][成功ACK忽略-不存在当前意图][gatewayMac={}, childMac={}, action={}, commandNo={}, protocolCommandId={}, resultCode={}]",
                    gateway, child, command.getAction(), command.getCommandNo(), protocolCommandId, resultCode);
            return;
        }
        row = normalizeLegacyRow(gateway, row);
        if (row == null) return;
        int expectedState = bind ? STATUS_UNBOUND
                : (Objects.equals(row.getStatus(), STATUS_BOUND) ? STATUS_BOUND : STATUS_UNBOUND);
        int targetState = bind ? STATUS_BOUND : STATUS_UNBOUND;
        boolean releaseSlot = unbind;
        Integer slot = bind ? extractSlot(command) : null;

        if (Objects.equals(row.getStatus(), targetState)
                && Objects.equals(row.getLastProtocolCommandId(), protocolCommandId)
                && Objects.equals(row.getLastCommandNo(), command.getCommandNo())
                && Objects.equals(normalizeCode(row.getLastResultCode()), resultCode)) {
            log.info("[MQTT调试F004关系][成功ACK幂等已收敛][gatewayMac={}, childMac={}, action={}, status={}, commandNo={}]",
                    gateway, child, command.getAction(), statusName(targetState), command.getCommandNo());
            return;
        }
        if (!Objects.equals(row.getStatus(), expectedState)
                || !Objects.equals(row.getLastProtocolCommandId(), protocolCommandId)) {
            log.warn("[MQTT调试F004关系][成功ACK忽略-非当前意图][gatewayMac={}, childMac={}, action={}, commandNo={}, ackProtocolId={}, currentProtocolId={}, currentStatus={}, expectedStatus={}]",
                    gateway, child, command.getAction(), command.getCommandNo(), protocolCommandId,
                    row.getLastProtocolCommandId(), statusName(row.getStatus()), statusName(expectedState));
            return;
        }

        try {
            int updated = debugRelationMapper.applyConfirmedState(
                    gateway, child, expectedState, targetState, slot, releaseSlot,
                    command.getCommandNo(), protocolCommandId, resultCode, resultMsg,
                    eventType, eventName, ackTime);
            if (updated > 0) {
                log.info("[MQTT调试F004关系][真实成功回执确认关系][gatewayMac={}, childMac={}, action={}, from={}, to={}, slotNo={}, commandNo={}, resultCode={}]",
                        gateway, child, command.getAction(), statusName(expectedState), statusName(targetState),
                        releaseSlot ? null : slot, command.getCommandNo(), resultCode);
                return;
            }
        } catch (DuplicateKeyException ex) {
            log.error("[MQTT调试F004关系][确认关系唯一键冲突][gatewayMac={}, childMac={}, action={}, slotNo={}, commandNo={}]",
                    gateway, child, command.getAction(), slot, command.getCommandNo(), ex);
            throw ex;
        }

        SelfIotMqttDebugF004RelationDO latest = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (latest != null && Objects.equals(latest.getStatus(), targetState)
                && Objects.equals(latest.getLastProtocolCommandId(), protocolCommandId)) {
            log.info("[MQTT调试F004关系][成功ACK并发幂等命中][gatewayMac={}, childMac={}, action={}, status={}, commandNo={}]",
                    gateway, child, command.getAction(), statusName(targetState), command.getCommandNo());
            return;
        }
        log.error("[MQTT调试F004关系][严重异常-成功ACK未能推进确认状态][gatewayMac={}, childMac={}, action={}, commandNo={}, protocolCommandId={}, expected={}, target={}, currentStatus={}, currentProtocolId={}]",
                gateway, child, command.getAction(), command.getCommandNo(), protocolCommandId,
                statusName(expectedState), statusName(targetState),
                latest == null ? null : statusName(latest.getStatus()), latest == null ? null : latest.getLastProtocolCommandId());
    }

    /**
     * 兼容旧版本 PENDING/FAILED 数据，并收敛到“只保存已确认状态”的新语义。
     * PENDING_BIND/BIND_FAILED：没有 C5/01 则视为 UNBOUND；
     * PENDING_UNBIND/UNBIND_FAILED：没有 C5/02 则仍视为 BOUND。
     */
    private int normalizeLegacyRows(String gateway, List<SelfIotMqttDebugF004RelationDO> rows) {
        if (rows == null || rows.isEmpty()) return 0;
        int changed = 0;
        for (SelfIotMqttDebugF004RelationDO row : rows) {
            Integer before = row == null ? null : row.getStatus();
            SelfIotMqttDebugF004RelationDO normalized = normalizeLegacyRow(gateway, row);
            if (normalized != null && !Objects.equals(before, normalized.getStatus())) changed++;
        }
        return changed;
    }

    private SelfIotMqttDebugF004RelationDO normalizeLegacyRow(String gateway, SelfIotMqttDebugF004RelationDO row) {
        if (row == null || row.getStatus() == null
                || row.getStatus() == STATUS_BOUND || row.getStatus() == STATUS_UNBOUND) return row;

        int target;
        SelfIotCommandDO command = StrUtil.isBlank(row.getLastCommandNo())
                ? null : commandMapper.selectByCommandNo(row.getLastCommandNo());
        String resultCode = command == null ? null : normalizeCode(command.getResultCode());
        boolean commandSuccess = command != null && Integer.valueOf(2).equals(command.getStatus());
        if (row.getStatus() == STATUS_PENDING_BIND || row.getStatus() == STATUS_BIND_FAILED) {
            target = commandSuccess && "C5/01".equals(resultCode)
                    && hasPersistedRoundTripProof(command, "C5", "01")
                    ? STATUS_BOUND : STATUS_UNBOUND;
        } else {
            target = commandSuccess && "C5/02".equals(resultCode)
                    && hasPersistedRoundTripProof(command, "C5", "02")
                    ? STATUS_UNBOUND : STATUS_BOUND;
        }

        int beforeStatus = row.getStatus();
        row.setStatus(target);
        if (target == STATUS_UNBOUND) row.setSlotNo(null);
        row.setLastResultMsg(StrUtil.blankToDefault(row.getLastResultMsg(),
                target == STATUS_BOUND ? "旧状态已归一为已确认绑定" : "旧状态已归一为未绑定"));
        debugRelationMapper.updateById(row);
        log.warn("[MQTT调试F004关系][旧状态归一][gatewayMac={}, childMac={}, from={}, to={}, lastCommandNo={}, resultCode={}]",
                gateway, row.getChildMac(), statusName(beforeStatus), statusName(target), row.getLastCommandNo(), resultCode);
        return row;
    }

    /**
     * 登记本轮意图。status 不表示“进行中”，只保留最后一次已确认状态；
     * protocolCommandId 才是当前操作版本号。
     */
    private void registerAttemptIntent(String gateway, String child, int confirmedState,
                                       Long protocolCommandId, String eventType,
                                       String eventName, boolean keepSlot) {
        SelfIotMqttDebugF004RelationDO row = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (row == null) {
            row = new SelfIotMqttDebugF004RelationDO();
            row.setGatewayMac(gateway);
            row.setChildMac(child);
            row.setRelationSource(SOURCE_DEBUG);
            row.setDeleted(false);
            row.setStatus(confirmedState);
        } else {
            row = normalizeLegacyRow(gateway, row);
            if (row == null) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_283);
            row.setStatus(confirmedState);
        }
        if (!keepSlot) row.setSlotNo(null);
        row.setLastProtocolCommandId(protocolCommandId);
        row.setLastCommandNo(null);
        row.setLastResultCode("PENDING");
        row.setLastResultMsg(eventName);
        row.setLastEventType(eventType);
        row.setLastEventName(eventName);
        row.setLastAckTime(null);
        if (row.getId() == null) {
            try {
                debugRelationMapper.insert(row);
            } catch (DuplicateKeyException concurrentInsert) {
                // 同一 gateway+child 并发点击重试：另一线程已创建意图行，当前请求继续覆盖为自己的 commandId。
                SelfIotMqttDebugF004RelationDO current = debugRelationMapper.selectByGatewayChild(gateway, child);
                if (current == null) throw concurrentInsert;
                current = normalizeLegacyRow(gateway, current);
                current.setStatus(confirmedState);
                if (!keepSlot) current.setSlotNo(null);
                current.setLastProtocolCommandId(protocolCommandId);
                current.setLastCommandNo(null);
                current.setLastResultCode("PENDING");
                current.setLastResultMsg(eventName);
                current.setLastEventType(eventType);
                current.setLastEventName(eventName);
                current.setLastAckTime(null);
                debugRelationMapper.updateById(current);
            }
        } else {
            debugRelationMapper.updateById(row);
        }
    }

    /**
     * 已落库历史命令的严格闭环证明：必须先有该 commandNo 的真实终态事件，且终态要么
     * 自己用 commandId 回显，要么同 commandNo 之前已经有 C3/02 F0/04 回显。
     */
    private boolean hasPersistedRoundTripProof(SelfIotCommandDO command, String terminalType, String terminalSubType) {
        if (command == null || StrUtil.isBlank(command.getCommandNo()) || command.getProtocolCommandId() == null) {
            return false;
        }
        if (!eventMapper.existsMatchedCommandEvent(command.getCommandNo(), terminalType, terminalSubType)) {
            return false;
        }
        return eventMapper.existsMatchedCommandEvent(
                command.getCommandNo(), terminalType, terminalSubType, command.getProtocolCommandId())
                || eventMapper.existsMatchedCommandEvent(command.getCommandNo(), "C3", "02");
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

    /**
     * “已绑定”展示/校验必须由完整闭环证明，而不能只看 relation.status=1。
     *
     * <p>这样可以直接屏蔽旧版本已经误写成 BOUND、但实际上没有本轮下行回显 + C5/01
     * 成功证据的脏数据。真正的 C5/01 在事件落库完成后会自然通过本校验。</p>
     */
    private boolean isStrictlyConfirmedBound(SelfIotMqttDebugF004RelationDO row) {
        if (row == null || !Objects.equals(row.getStatus(), STATUS_BOUND) || StrUtil.isBlank(row.getLastCommandNo())) {
            return false;
        }
        SelfIotCommandDO command = commandMapper.selectByCommandNo(row.getLastCommandNo());
        if (command == null
                || !CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType())
                || !"bind_child".equals(command.getAction())
                || !Integer.valueOf(2).equals(command.getStatus())
                || !"C5/01".equals(normalizeCode(command.getResultCode()))
                || !Objects.equals(normalizeMac(command.getGatewayMac()), normalizeMac(row.getGatewayMac()))
                || !Objects.equals(normalizeMac(command.getDeviceMac()), normalizeMac(row.getChildMac()))
                || !Objects.equals(command.getProtocolCommandId(), row.getLastProtocolCommandId())) {
            return false;
        }
        return hasPersistedRoundTripProof(command, "C5", "01");
    }

    private BindingView findCurrentBinding(String gateway, String child) {
        SelfIotMqttDebugF004RelationDO debug = debugRelationMapper.selectByGatewayChild(gateway, child);
        if (debug != null) {
            debug = normalizeLegacyRow(gateway, debug);
            return debug != null && isStrictlyConfirmedBound(debug) ? fromDebug(debug) : null;
        }
        if (!includeBusinessTopologyCompat) return null;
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
        int status = STATUS_BOUND;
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
        if (!isMac(normalized)) throw exception(HOTEL_MQTT_DEBUG_F004_RELATION_284, fieldName);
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
        return Objects.equals(status, STATUS_BOUND);
    }

    public static String statusName(Integer status) {
        if (status == null) return "UNKNOWN";
        switch (status) {
            case STATUS_PENDING_BIND: return "绑定待回执";
            case STATUS_BOUND: return "已绑定";
            case STATUS_PENDING_UNBIND: return "解绑待回执";
            case STATUS_UNBOUND: return "未绑定";
            case STATUS_BIND_FAILED: return "绑定失败";
            case STATUS_UNBIND_FAILED: return "解绑失败/关系保留";
            default: return "UNKNOWN(" + status + ")";
        }
    }

    @Data
    public static class ResetResult {
        private String gatewayMac;
        private Integer pendingCommandsCancelled;
        private Integer relationRowsDeleted;
        private boolean commandEventHistoryPreserved;
        private boolean formalBusinessDataTouched;
        private boolean businessTopologyCompatEnabled;
        private String message;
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
