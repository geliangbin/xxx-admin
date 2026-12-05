package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.GatewayEmergencyUnbindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.GatewayEmergencyUnbindLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.GatewayEmergencyUnbindLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Only removes SERVER-SIDE relationships. Online gateways retain their device-side BLE pairing!
 * Separate permission, optimistic snapshot, typed MAC, row locks, cancellation of pending
 * business F0/04 commands, historical binding records, and a request-id audit table.
 */
@Service
public class GatewayEmergencyUnbindService {
    @Resource private RoomDeviceBindMapper bindMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceBindRecordMapper recordMapper;
    @Resource private RoomDeviceBindService roomDeviceBindService;
    @Resource private UserStoreService userStoreService;
    @Resource private GatewayEmergencyUnbindLogMapper emergencyUnbindLogMapper;

    private static final String CHILD_ONLY = "CHILD_ONLY";
    private static final String ROOM_CASCADE = "ROOM_CASCADE";
    private static final String POSITION_CASCADE = "POSITION_CASCADE";
    // 由服务端固定写入原因，不能信任客户端上传的审计原因。
    private static final String DEFAULT_REASON_TYPE = "OTHER";

    private static String defaultReason(String mode) {
        return POSITION_CASCADE.equals(mode)
                ? "管理员二次确认紧急移除固定位置网关及全部子设备的平台关系；未向设备下发MQTT解绑指令"
                : ROOM_CASCADE.equals(mode)
                ? "管理员二次确认紧急移除房间网关及全部子设备的平台关系；未向设备下发MQTT解绑指令"
                : "管理员二次确认紧急解除门锁与网关的平台关系；未向设备下发MQTT解绑指令";
    }

    private Map<String, Object> previousResult(GatewayEmergencyUnbindReqVO req) {
        GatewayEmergencyUnbindLogDO prior = emergencyUnbindLogMapper.selectById(req.getRequestId());
        if (prior == null) return null;
        if (!Objects.equals(prior.getStoreId(), req.getStoreId())
                || !Objects.equals(prior.getGatewayDeviceId(), req.getGatewayDeviceId())
                || !Objects.equals(prior.getMode(), req.getMode())
                || !Objects.equals(prior.getChildDeviceId(), req.getChildDeviceId())
                || !Objects.equals(prior.getSnapshotHash(), req.getSnapshot())
                || (ROOM_CASCADE.equals(req.getMode()) && !Objects.equals(prior.getRoomId(), req.getRoomId()))) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_141);
        }
        return outcome(prior.getChildCount(), prior.getRoomRouteCount(), req.getMode(), true);
    }

    /** Preview is non-mutating; snapshot is checked again after locking during commit. */
    public Map<String, Object> preview(Long storeId, Long gatewayDeviceId, String mode,
                                        Long childDeviceId, Long roomId, Long positionBindId) {
        return snapshot(storeId, gatewayDeviceId, mode, childDeviceId, roomId, positionBindId, false).asMap();
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> execute(GatewayEmergencyUnbindReqVO req) {
        if (req == null || req.getRequestId() == null || !req.getRequestId().matches("[0-9a-fA-F-]{36}")) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_142);
        }
        // 重试幂等：原房间关系可能已经删除，查询审计前仍须校验调用者当前门店权限。
        if (req.getStoreId() != null && userStoreService.hasStorePermission(req.getStoreId())) {
            Map<String, Object> prior = previousResult(req);
            if (prior != null) return prior;
        }
        // Derive ownership from an active gateway ROOM binding, never from client-provided child/store alone.
        Snapshot before = snapshot(req.getStoreId(), req.getGatewayDeviceId(), req.getMode(),
                req.getChildDeviceId(), req.getRoomId(), req.getPositionBindId(), false);
        if (!Objects.equals(before.fingerprint, req.getSnapshot())) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_143);
        }

        // Formal physical binding locks child rows first, then gateway row. Preserve the same order.
        for (Long id : before.targetIds) {
            if (deviceMapper.lockChildForPhysicalBinding(id) == null) {
                throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_144, id);
            }
        }
        if (deviceMapper.lockGatewayForPhysicalBinding(req.getGatewayDeviceId()) == null) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_145);
        }
        // ACK also changes command status before touching topology. Follow command -> topology order.
        // 位置级联必须覆盖尚未形成拓扑/路由的在途绑定命令，防止“残留指令”阻塞父网关解绑。
        int cancelled = POSITION_CASCADE.equals(req.getMode())
                ? cancelPendingGatewayCommands(req.getGatewayDeviceId())
                : cancelPendingCommands(req.getGatewayDeviceId(), before.gatewayMac, before.targetIds);
        Snapshot locked = snapshot(req.getStoreId(), req.getGatewayDeviceId(), req.getMode(),
                req.getChildDeviceId(), req.getRoomId(), req.getPositionBindId(), true);
        if (!Objects.equals(before.fingerprint, locked.fingerprint)) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_146);
        }
        Map<String, Object> priorAfterLock = previousResult(req);
        if (priorAfterLock != null) return priorAfterLock;

        int topologyCount = 0;
        int routeCount = 0;
        String operator = "user:" + SecurityFrameworkUtils.getLoginUserId();
        for (Long childId : locked.targetIds) {
            DeviceDO child = deviceMapper.selectById(childId);
            SelfIotGatewayTopologyDO topology = locked.topologies.stream()
                    .filter(row -> Objects.equals(row.getChildDeviceId(), childId)).findFirst().orElse(null);
            RoomDeviceBindDO childBind = locked.routes.stream()
                    .filter(row -> Objects.equals(row.getDeviceId(), childId)).findFirst().orElse(null);

            if (topology != null) {
                int changed = topologyMapper.logicDeleteByIdAndGateway(topology.getId(), locked.gatewayDeviceId, childId, operator);
                if (changed != 1) throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_147, childId);
                topologyCount += changed;
            }
            if (childBind != null) {
                int changed = bindMapper.clearGatewayRelation(childBind.getId(),
                        childBind.getGatewayDeviceId(), childBind.getGatewayBindId());
                if (changed != 1) throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_148, childId);
                routeCount += changed;
            }
            saveChildAudit(locked, child, childBind, topology, req, operator);
        }
        if (POSITION_CASCADE.equals(req.getMode())) {
            // 依赖同一事务内已清理的拓扑、路由、待处理指令，走现有门店级解绑与审计流程。
            roomDeviceBindService.unbindGatewayFromStore(locked.gatewayBind.getId());
        }
        if (ROOM_CASCADE.equals(req.getMode())) {
            RoomUnbindDeviceReqVO roomReq = new RoomUnbindDeviceReqVO();
            roomReq.setBindId(locked.gatewayBind.getId());
            roomReq.setStoreId(locked.storeId);
            roomReq.setRoomId(locked.roomId);
            roomReq.setRemark("[平台强制移除网关][无MQTT] " + DEFAULT_REASON_TYPE + ": " +
                    abbreviate(defaultReason(req.getMode()), 120) + " requestId=" + req.getRequestId());
            // Reuse normal room-detach pathway (device.bind_status + ROOM audit).
            roomDeviceBindService.unbindDevice(roomReq);
        }
        GatewayEmergencyUnbindLogDO log = new GatewayEmergencyUnbindLogDO();
        log.setRequestId(req.getRequestId());
        log.setStoreId(locked.storeId);
        log.setRoomId(locked.roomId);
        log.setGatewayDeviceId(locked.gatewayDeviceId);
        log.setGatewayMac(locked.gatewayMac);
        log.setChildDeviceId(req.getChildDeviceId());
        log.setMode(req.getMode());
        log.setReasonType(DEFAULT_REASON_TYPE);
        log.setReasonDetail(defaultReason(req.getMode()));
        log.setSnapshotHash(req.getSnapshot());
        log.setChildCount(locked.targetIds.size());
        log.setTopologyCount(topologyCount);
        log.setRoomRouteCount(routeCount);
        log.setCancelledCommandCount(cancelled);
        log.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        log.setOperatorName(operator);
        log.setCreateTime(LocalDateTime.now());
        if (emergencyUnbindLogMapper.insert(log) != 1) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_149);
        }
        return outcome(locked.targetIds.size(), routeCount, req.getMode(), false);
    }

    private Map<String, Object> outcome(int childCount, int routeCount, String mode, boolean duplicate) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", mode);
        result.put("affectedChildren", childCount);
        result.put("clearedRoomRoutes", routeCount);
        result.put("roomGatewayRemoved", ROOM_CASCADE.equals(mode));
        result.put("positionGatewayRemoved", POSITION_CASCADE.equals(mode));
        result.put("duplicateRequest", duplicate);
        result.put("deviceSideChanged", false);
        return result;
    }

    /** 位置级联：取消当前网关全部待完成的业务绑定/解绑命令（包括尚无有效拓扑的目标）。 */
    private int cancelPendingGatewayCommands(Long gatewayId) {
        int cancelled = 0;
        List<SelfIotCommandDO> commands = commandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayDeviceId, gatewayId)
                .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false));
        for (SelfIotCommandDO cmd : commands) {
            cancelled += commandMapper.update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                    .set(SelfIotCommandDO::getStatus, 4)
                    .set(SelfIotCommandDO::getResultCode, "PLATFORM_FORCE_UNBIND")
                    .set(SelfIotCommandDO::getResultMsg, "固定位置网关强制移除，等待指令已终止")
                    .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                    .eq(SelfIotCommandDO::getId, cmd.getId())
                    .in(SelfIotCommandDO::getStatus, 0, 1)
                    .eq(SelfIotCommandDO::getDeleted, false));
        }
        return cancelled;
    }

    /** Command status CAS happens before topology FOR UPDATE to follow ACK's lock order. */
    private int cancelPendingCommands(Long gatewayId, String gatewayMac, List<Long> children) {
        int cancelled = 0;
        for (Long childId : children) {
            List<SelfIotCommandDO> commands = commandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                    .eq(SelfIotCommandDO::getDeviceId, childId)
                    .and(w -> w.eq(SelfIotCommandDO::getGatewayDeviceId, gatewayId)
                            .or().eq(SelfIotCommandDO::getGatewayMac, gatewayMac))
                    .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                    .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                    .in(SelfIotCommandDO::getStatus, 0, 1)
                    .eq(SelfIotCommandDO::getDeleted, false));
            for (SelfIotCommandDO command : commands) {
                cancelled += commandMapper.update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                        .set(SelfIotCommandDO::getStatus, 4)
                        .set(SelfIotCommandDO::getResultCode, "PLATFORM_FORCE_UNBIND")
                        .set(SelfIotCommandDO::getResultMsg, "管理员强制解除平台关系，原指令终止等待")
                        .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                        .eq(SelfIotCommandDO::getId, command.getId())
                        .in(SelfIotCommandDO::getStatus, 0, 1)
                        .eq(SelfIotCommandDO::getDeleted, false));
            }
        }
        return cancelled;
    }

    private Snapshot snapshot(Long storeId, Long gatewayId, String mode, Long childId, Long roomId,
                              Long positionBindId, boolean currentRead) {
        if (storeId == null || gatewayId == null || (!CHILD_ONLY.equals(mode) && !ROOM_CASCADE.equals(mode) && !POSITION_CASCADE.equals(mode))) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_150);
        }
        if (userStoreService == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_151);
        }
        DeviceDO gateway = deviceMapper.selectById(gatewayId);
        if (gateway == null || !Integer.valueOf(7).equals(gateway.getDeviceType())) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_152);
        }
        RoomDeviceBindDO gatewayBind;
        if (currentRead) {
            List<RoomDeviceBindDO> activeGatewayBinds = bindMapper.selectActiveGatewayRowsForUpdate(gatewayId);
            if (activeGatewayBinds.size() != 1) {
                throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_153);
            }
            gatewayBind = activeGatewayBinds.get(0);
        } else {
            gatewayBind = bindMapper.selectActiveByDeviceId(gatewayId);
        }
        if (gatewayBind == null || !Objects.equals(gatewayBind.getStoreId(), storeId)) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_154);
        }
        if (!Integer.valueOf(7).equals(gatewayBind.getDeviceType()) || !"GATEWAY".equals(gatewayBind.getBindRole())) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_155);
        }
        if (POSITION_CASCADE.equals(mode) &&
                (positionBindId == null || !Objects.equals(positionBindId, gatewayBind.getId())
                        || (gatewayBind.getRoomId() != null && gatewayBind.getRoomId() != 0L))) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_156);
        }
        if (ROOM_CASCADE.equals(mode) && (roomId == null || roomId <= 0L || !Objects.equals(roomId, gatewayBind.getRoomId()))) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_157);
        }
        if (CHILD_ONLY.equals(mode) && childId == null) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_158);
        }
        List<SelfIotGatewayTopologyDO> allTopologies = currentRead
                ? topologyMapper.selectGatewayChildrenForUpdate(gatewayId)
                : topologyMapper.selectList(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                    .eq(SelfIotGatewayTopologyDO::getGatewayDeviceId, gatewayId)
                    .eq(SelfIotGatewayTopologyDO::getDeleted, false));
        List<RoomDeviceBindDO> allRoutes = currentRead
                ? bindMapper.selectGatewayChildRoomRoutesForUpdate(gatewayId, gatewayBind.getId())
                : bindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .ne(RoomDeviceBindDO::getId, gatewayBind.getId())
                    .and(w -> w.eq(RoomDeviceBindDO::getGatewayDeviceId, gatewayId)
                            .or().eq(RoomDeviceBindDO::getGatewayBindId, gatewayBind.getId())));
        // Detect cross-store and duplicate active rows before any mutation.
        for (SelfIotGatewayTopologyDO t : allTopologies) {
            if (!Objects.equals(t.getStoreId(), storeId) || t.getChildDeviceId() == null) {
                throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_159);
            }
        }
        for (RoomDeviceBindDO route : allRoutes) {
            if (!Objects.equals(route.getStoreId(), storeId) || route.getDeviceId() == null) {
                throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_160);
            }
        }
        List<SelfIotGatewayTopologyDO> topologies = allTopologies.stream()
                .filter(t -> !CHILD_ONLY.equals(mode) || Objects.equals(t.getChildDeviceId(), childId))
                .collect(Collectors.toList());
        List<RoomDeviceBindDO> routes = allRoutes.stream()
                .filter(r -> !CHILD_ONLY.equals(mode) || Objects.equals(r.getDeviceId(), childId))
                .collect(Collectors.toList());
        Set<Long> ids = new TreeSet<>();
        for (SelfIotGatewayTopologyDO t : topologies) {
            if (!ids.add(t.getChildDeviceId())) throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_161);
        }
        Set<Long> seenRoomRoutes = new HashSet<>();
        for (RoomDeviceBindDO r : routes) {
            if (!seenRoomRoutes.add(r.getDeviceId())) {
                throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_162);
            }
            ids.add(r.getDeviceId());
        }
        if (CHILD_ONLY.equals(mode) && !ids.contains(childId)) {
            throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_163);
        }
        // Fingerprint includes both sides of the relation; request is invalidated by concurrent rebind.
        String base = storeId + "|" + gatewayId + "|" + gatewayBind.getId() + ":" + gatewayBind.getRoomId()
                + ":" + gatewayBind.getDeviceMac() + ":" + gatewayBind.getPosition() + "|" + mode + "|" +
                (childId == null ? "-" : childId) + "|" +
                topologies.stream().map(t -> t.getId() + ":" + t.getChildDeviceId() + ":" + t.getGatewayMac()
                        + ":" + t.getChildMac() + ":" + t.getConfiguredFlag() + ":" + t.getRoomId()).sorted().collect(Collectors.joining(",")) + "|" +
                routes.stream().map(r -> r.getId() + ":" + r.getDeviceId() + ":" + r.getGatewayDeviceId()
                        + ":" + r.getGatewayBindId() + ":" + r.getRoomId() + ":" + r.getDeviceMac()).sorted().collect(Collectors.joining(","));
        Snapshot out = new Snapshot();
        out.storeId = storeId; out.roomId = gatewayBind.getRoomId(); out.gatewayDeviceId = gatewayId;
        out.gatewayMac = normalize(gateway.getDeviceMac()); out.gatewayBind = gatewayBind;
        out.targetIds = new ArrayList<>(ids); out.topologies = topologies; out.routes = routes;
        out.fingerprint = sha256(base);
        return out;
    }

    private void saveChildAudit(Snapshot snap, DeviceDO child, RoomDeviceBindDO route,
                                SelfIotGatewayTopologyDO topology, GatewayEmergencyUnbindReqVO req, String operator) {
        if (child == null) throw exception(HOTEL_GATEWAY_EMERGENCY_UNBIND_164);
        DeviceBindRecordDO audit = new DeviceBindRecordDO();
        audit.setDeviceId(child.getId());
        audit.setDeviceMac(child.getDeviceMac());
        audit.setDeviceType(child.getDeviceType());
        audit.setProductName(child.getProductName());
        audit.setActionType(2);
        audit.setRelationType("GATEWAY");
        audit.setOldBindId(route != null ? route.getId() : topology == null ? null : topology.getChildBindId());
        audit.setOldStoreId(snap.storeId);
        audit.setOldRoomId(route != null ? route.getRoomId() : topology == null ? null : topology.getRoomId());
        audit.setOldBuildId(route == null ? null : route.getBuildId());
        audit.setOldFloorId(route == null ? null : route.getFloorId());
        audit.setBindRole(route == null ? topology == null ? null : topology.getBindRole() : route.getBindRole());
        audit.setGatewayBindId(snap.gatewayBind.getId());
        audit.setGatewayDeviceId(snap.gatewayDeviceId);
        audit.setGatewayMac(snap.gatewayMac);
        audit.setBindSource(route == null ? 1 : route.getBindSource());
        audit.setControlChannel(route == null ? "MANUAL" : route.getControlChannel());
        audit.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        audit.setOperatorName(operator);
        audit.setRemark("[平台强制解绑][设备侧未操作] " + DEFAULT_REASON_TYPE + ": " +
                abbreviate(defaultReason(req.getMode()), 110) + " requestId=" + req.getRequestId());
        audit.setCreator(operator); audit.setUpdater(operator);
        audit.setCreateTime(LocalDateTime.now()); audit.setUpdateTime(LocalDateTime.now());
        audit.setDeleted(false);
        recordMapper.insert(audit);
    }

    private static String abbreviate(String value, int max) {
        return value == null ? "" : value.substring(0, Math.min(value.length(), max));
    }

    private static String normalize(String mac) {
        return mac == null ? "" : mac.replaceAll("[^0-9a-fA-F]", "").toUpperCase(Locale.ROOT);
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (byte b : hash) s.append(String.format("%02x", b & 0xff));
            return s.toString();
        } catch (Exception e) { throw exceptionWithCause(HOTEL_GATEWAY_EMERGENCY_UNBIND_165, e); }
    }

    private static class Snapshot {
        Long storeId, roomId, gatewayDeviceId;
        String gatewayMac, fingerprint;
        RoomDeviceBindDO gatewayBind;
        List<Long> targetIds;
        List<SelfIotGatewayTopologyDO> topologies;
        List<RoomDeviceBindDO> routes;
        Map<String, Object> asMap() {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("storeId", storeId); result.put("roomId", roomId);
            result.put("gatewayDeviceId", gatewayDeviceId); result.put("gatewayMac", gatewayMac);
            result.put("position", gatewayBind.getPosition()); result.put("positionBindId", gatewayBind.getId());
            result.put("childCount", targetIds.size());
            result.put("topologyCount", topologies.size()); result.put("roomRouteCount", routes.size());
            result.put("childDeviceIds", targetIds); result.put("snapshot", fingerprint);
            result.put("deviceOnlineRequired", false); result.put("willSendMqtt", false);
            return result;
        }
    }
}
