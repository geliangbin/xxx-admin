package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.GatewayEmergencyUnbindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Resource private JdbcTemplate jdbcTemplate;

    private static final String CHILD_ONLY = "CHILD_ONLY";
    private static final String ROOM_CASCADE = "ROOM_CASCADE";
    private static final Set<String> REASONS = new HashSet<>(Arrays.asList("DAMAGED", "WRONG_BIND", "REPLACEMENT", "OTHER"));

    /** Preview is non-mutating; snapshot is checked again after locking during commit. */
    public Map<String, Object> preview(Long storeId, Long gatewayDeviceId, String mode,
                                        Long childDeviceId, Long roomId) {
        return snapshot(storeId, gatewayDeviceId, mode, childDeviceId, roomId, false).asMap();
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> execute(GatewayEmergencyUnbindReqVO req) {
        if (req == null || !REASONS.contains(req.getReasonType())) {
            throw new IllegalArgumentException("请选择有效的强制解绑原因");
        }
        if (req.getReason().trim().length() < 8) {
            throw new IllegalArgumentException("操作说明至少8个字符，须填写工单或现场情况");
        }
        if (!req.getRequestId().matches("[0-9a-fA-F-]{36}")) {
            throw new IllegalArgumentException("操作请求ID不合法");
        }
        // A repeated request must be readable even after its original gateway-room binding was removed.
        // Still require the CURRENT caller to have access to the original store.
        if (req.getStoreId() != null && userStoreService.hasStorePermission(req.getStoreId())) {
            List<Map<String, Object>> prior = jdbcTemplate.queryForList(
                    "SELECT store_id, gateway_device_id, mode, child_count, room_route_count FROM h_gateway_emergency_unbind_log WHERE request_id = ?",
                    req.getRequestId());
            if (!prior.isEmpty()) {
                Map<String, Object> item = prior.get(0);
                if (!Objects.equals(((Number) item.get("store_id")).longValue(), req.getStoreId())
                        || !Objects.equals(((Number) item.get("gateway_device_id")).longValue(), req.getGatewayDeviceId())
                        || !Objects.equals(item.get("mode"), req.getMode())) {
                    throw new IllegalStateException("请求ID已用于其他操作，不允许复用");
                }
                return outcome(((Number) item.get("child_count")).intValue(),
                        ((Number) item.get("room_route_count")).intValue(), req.getMode(), true);
            }
        }
        // Derive ownership from an active gateway ROOM binding, never from client-provided child/store alone.
        Snapshot before = snapshot(req.getStoreId(), req.getGatewayDeviceId(), req.getMode(),
                req.getChildDeviceId(), req.getRoomId(), false);
        if (!normalize(req.getConfirmMac()).equals(before.gatewayMac)) {
            throw new IllegalArgumentException("请输入完整且正确的网关MAC以确认强制解绑");
        }
        if (!Objects.equals(before.fingerprint, req.getSnapshot())) {
            throw new IllegalStateException("绑定关系已变化，请重新打开确认窗口并检查影响范围");
        }

        // Formal physical binding locks child rows first, then gateway row. Preserve the same order.
        for (Long id : before.targetIds) {
            if (deviceMapper.lockChildForPhysicalBinding(id) == null) {
                throw new IllegalStateException("目标子设备已经删除，拒绝部分执行：" + id);
            }
        }
        if (deviceMapper.lockGatewayForPhysicalBinding(req.getGatewayDeviceId()) == null) {
            throw new IllegalStateException("网关不存在，禁止强制解绑");
        }
        // ACK also changes command status before touching topology. Follow command -> topology order.
        int cancelled = cancelPendingCommands(req.getGatewayDeviceId(), before.gatewayMac, before.targetIds);
        Snapshot locked = snapshot(req.getStoreId(), req.getGatewayDeviceId(), req.getMode(),
                req.getChildDeviceId(), req.getRoomId(), true);
        if (!Objects.equals(before.fingerprint, locked.fingerprint)) {
            throw new IllegalStateException("绑定关系正在变化，未进行任何修改；请刷新后重试");
        }
        List<Map<String, Object>> previous = jdbcTemplate.queryForList(
                "SELECT store_id, gateway_device_id, mode, child_count, room_route_count FROM h_gateway_emergency_unbind_log WHERE request_id = ?",
                req.getRequestId());
        if (!previous.isEmpty()) {
            Map<String, Object> item = previous.get(0);
            if (!Objects.equals(((Number) item.get("store_id")).longValue(), req.getStoreId())
                    || !Objects.equals(((Number) item.get("gateway_device_id")).longValue(), req.getGatewayDeviceId())
                    || !Objects.equals(item.get("mode"), req.getMode())) {
                throw new IllegalStateException("请求ID已用于其他操作，不允许复用");
            }
            return outcome(((Number) item.get("child_count")).intValue(),
                    ((Number) item.get("room_route_count")).intValue(), req.getMode(), true);
        }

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
                if (changed != 1) throw new IllegalStateException("子设备拓扑关系变更，事务已回滚：" + childId);
                topologyCount += changed;
            }
            if (childBind != null) {
                int changed = bindMapper.clearGatewayRelation(childBind.getId(),
                        childBind.getGatewayDeviceId(), childBind.getGatewayBindId());
                if (changed != 1) throw new IllegalStateException("子设备房间路由变更，事务已回滚：" + childId);
                routeCount += changed;
            }
            saveChildAudit(locked, child, childBind, topology, req, operator);
        }
        if (ROOM_CASCADE.equals(req.getMode())) {
            RoomUnbindDeviceReqVO roomReq = new RoomUnbindDeviceReqVO();
            roomReq.setBindId(locked.gatewayBind.getId());
            roomReq.setStoreId(locked.storeId);
            roomReq.setRoomId(locked.roomId);
            roomReq.setRemark("[平台强制移除网关][无MQTT] " + req.getReasonType() + ": " +
                    abbreviate(req.getReason(), 120) + " requestId=" + req.getRequestId());
            // Reuse normal room-detach pathway (device.bind_status + ROOM audit).
            roomDeviceBindService.unbindDevice(roomReq);
        }
        jdbcTemplate.update("INSERT INTO h_gateway_emergency_unbind_log " +
                        "(request_id, store_id, room_id, gateway_device_id, gateway_mac, child_device_id, mode, " +
                        "reason_type, reason_detail, snapshot_hash, child_count, topology_count, room_route_count, cancelled_command_count, " +
                        "operator_id, operator_name, create_time) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                req.getRequestId(), locked.storeId, locked.roomId, locked.gatewayDeviceId, locked.gatewayMac,
                req.getChildDeviceId(), req.getMode(), req.getReasonType(), req.getReason(), req.getSnapshot(),
                locked.targetIds.size(), topologyCount, routeCount, cancelled,
                SecurityFrameworkUtils.getLoginUserId(), operator, LocalDateTime.now());
        return outcome(locked.targetIds.size(), routeCount, req.getMode(), false);
    }

    private Map<String, Object> outcome(int childCount, int routeCount, String mode, boolean duplicate) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("mode", mode);
        result.put("affectedChildren", childCount);
        result.put("clearedRoomRoutes", routeCount);
        result.put("roomGatewayRemoved", ROOM_CASCADE.equals(mode));
        result.put("duplicateRequest", duplicate);
        result.put("deviceSideChanged", false);
        return result;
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
                              boolean currentRead) {
        if (storeId == null || gatewayId == null || (!CHILD_ONLY.equals(mode) && !ROOM_CASCADE.equals(mode))) {
            throw new IllegalArgumentException("请提供门店、网关和有效操作模式");
        }
        if (userStoreService == null || !userStoreService.hasStorePermission(storeId)) {
            throw new IllegalStateException("没有当前门店的访问权限");
        }
        DeviceDO gateway = deviceMapper.selectById(gatewayId);
        if (gateway == null || !Integer.valueOf(7).equals(gateway.getDeviceType())) {
            throw new IllegalArgumentException("目标设备不是有效网关");
        }
        RoomDeviceBindDO gatewayBind;
        if (currentRead) {
            List<RoomDeviceBindDO> activeGatewayBinds = bindMapper.selectActiveGatewayRowsForUpdate(gatewayId);
            if (activeGatewayBinds.size() != 1) {
                throw new IllegalStateException("网关不存在唯一有效的房间绑定，无法执行强制解绑");
            }
            gatewayBind = activeGatewayBinds.get(0);
        } else {
            gatewayBind = bindMapper.selectActiveByDeviceId(gatewayId);
        }
        if (gatewayBind == null || !Objects.equals(gatewayBind.getStoreId(), storeId)) {
            throw new IllegalStateException("当前网关未绑定到所选门店的房间，不允许从该入口操作");
        }
        if (!Integer.valueOf(7).equals(gatewayBind.getDeviceType()) && !"GATEWAY".equals(gatewayBind.getBindRole())) {
            throw new IllegalStateException("当前房间绑定并非网关，拒绝执行");
        }
        if (ROOM_CASCADE.equals(mode) && (roomId == null || !Objects.equals(roomId, gatewayBind.getRoomId()))) {
            throw new IllegalStateException("房间网关关系已变化，请刷新统计后再操作");
        }
        if (CHILD_ONLY.equals(mode) && childId == null) {
            throw new IllegalArgumentException("请指定需要解除的门锁设备ID");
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
                throw new IllegalStateException("检测到跨门店或缺少子设备ID的有效拓扑，请先处理异常数据");
            }
        }
        for (RoomDeviceBindDO route : allRoutes) {
            if (!Objects.equals(route.getStoreId(), storeId) || route.getDeviceId() == null) {
                throw new IllegalStateException("检测到跨门店或缺少子设备ID的关联路由，禁止批量解除");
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
            if (!ids.add(t.getChildDeviceId())) throw new IllegalStateException("同一子设备存在重复有效拓扑，拒绝强制操作");
        }
        Set<Long> seenRoomRoutes = new HashSet<>();
        for (RoomDeviceBindDO r : routes) {
            if (!seenRoomRoutes.add(r.getDeviceId())) {
                throw new IllegalStateException("同一子设备存在多条有效网关房间路由，拒绝强制操作");
            }
            ids.add(r.getDeviceId());
        }
        if (CHILD_ONLY.equals(mode) && !ids.contains(childId)) {
            throw new IllegalStateException("当前网关已不存在此门锁的有效平台关系，请刷新页面");
        }
        // Fingerprint includes both sides of the relation; request is invalidated by concurrent rebind.
        String base = storeId + "|" + gatewayId + "|" + gatewayBind.getId() + ":" + gatewayBind.getRoomId()
                + ":" + gatewayBind.getDeviceMac() + "|" + mode + "|" +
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
        if (child == null) throw new IllegalStateException("子设备数据不存在，事务回滚");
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
        audit.setRemark("[平台强制解绑][设备侧未操作] " + req.getReasonType() + ": " +
                abbreviate(req.getReason(), 110) + " requestId=" + req.getRequestId());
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
        } catch (Exception e) { throw new IllegalStateException("无法计算关系快照", e); }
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
            result.put("childCount", targetIds.size());
            result.put("topologyCount", topologies.size()); result.put("roomRouteCount", routes.size());
            result.put("childDeviceIds", targetIds); result.put("snapshot", fingerprint);
            result.put("deviceOnlineRequired", false); result.put("willSendMqtt", false);
            return result;
        }
    }
}
