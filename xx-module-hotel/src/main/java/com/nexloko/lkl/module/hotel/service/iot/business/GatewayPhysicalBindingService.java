package com.nexloko.lkl.module.hotel.service.iot.business;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotCommandRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.Data;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 正式设备管理F0/04门锁物理绑定/解绑应用服务。
 * 仅编排与校验；复用已有管理服务 -> SelfIotDeviceService -> GatewayCommandService -> MQTT Dispatcher。
 * 本服务绝不调用MqttDebugF004RelationService，也绝不将Broker ACK认作物理成功。
 */
@Service
public class GatewayPhysicalBindingService {

    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceModelMapper modelMapper;
    @Resource private RoomDeviceBindMapper roomBindMapper;
    @Resource private IotDeviceAuthMapper authMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotDeviceService selfIotDeviceService;
    @Resource private GatewayOnlineGuardService onlineGuard;
    @Resource private StorePermissionHelper storePermissionHelper;

    /** 固件搜索可持续 300 秒，另给 BLE 建连、MQTT 上行和事务提交 30 秒余量。 */
    public static final int F004_BUSINESS_TIMEOUT_SECONDS = 330;

    @Transactional(rollbackFor = Exception.class)
    public List<Submission> bind(Long gatewayDeviceId, List<Long> childDeviceIds) {
        return submit(gatewayDeviceId, childDeviceIds, true);
    }

    @Transactional(rollbackFor = Exception.class)
    public List<Submission> unbind(Long gatewayDeviceId, List<Long> childDeviceIds) {
        return submit(gatewayDeviceId, childDeviceIds, false);
    }

    private List<Submission> submit(Long gatewayId, List<Long> ids, boolean bind) {
        if (gatewayId == null || ids == null || ids.isEmpty() || ids.size() > 20) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_318);
        }
        LinkedHashSet<Long> children = new LinkedHashSet<>(ids);
        if (children.size() != ids.size()) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_319);
        DeviceDO gateway = requireDevice(gatewayId, 7);
        RoomDeviceBindDO gatewayOwnership = requireOwnership(gatewayId, "网关");
        IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(gatewayId);
        if (auth == null || StrUtil.isBlank(auth.getProductKey()) || !Integer.valueOf(1).equals(auth.getAuthStatus())) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_320);
        }
        onlineGuard.requireOnline(auth.getProductKey(), normalizeMac(gateway.getDeviceMac()));

        // 在整个事务内按设备ID升序持有行锁，防止两台网关同时通过“未绑定”预检。
        // 该锁只约束本正式业务写入口；历史写入口仍须统一走同样的锁协议。
        List<Long> sortedIds = new ArrayList<>(children);
        Collections.sort(sortedIds);
        for (Long childId : sortedIds) {
            if (deviceMapper.lockChildForPhysicalBinding(childId) == null) {
                throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_321, childId);
            }
        }

        // 预检全部门锁，避免因第N把不合法导致前N把被下发而数据库事务回滚。
        for (Long childId : sortedIds) {
            if (Objects.equals(childId, gatewayId)) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_322);
            DeviceDO child = requireDevice(childId, 1);
            RoomDeviceBindDO childOwnership = requireOwnership(childId, "门锁");
            if (!Objects.equals(gatewayOwnership.getStoreId(), childOwnership.getStoreId())) {
                throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_323);
            }
            SelfIotGatewayTopologyDO existing = topologyMapper.selectActiveByChildForUpdate(childId);
            if (bind) {
                if (existing != null && !Objects.equals(existing.getGatewayDeviceId(), gatewayId)) {
                    throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_324, child.getDeviceMac());
                }
                if (existing != null && Integer.valueOf(1).equals(existing.getConfiguredFlag())) {
                    throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_325, child.getDeviceMac());
                }
                if (existing != null && !"BLE_DIRECT".equals(existing.getLinkMode())) {
                    throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_326, child.getDeviceMac());
                }
                if (childOwnership.getGatewayDeviceId() != null && !Objects.equals(childOwnership.getGatewayDeviceId(), gatewayId)) {
                    throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_327, child.getDeviceMac());
                }
            } else if (existing == null || !Objects.equals(existing.getGatewayDeviceId(), gatewayId)
                    || !"BLE_DIRECT".equals(existing.getLinkMode())
                    || !Integer.valueOf(1).equals(existing.getConfiguredFlag())) {
                throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_328, child.getDeviceMac());
            }
            // 多台网关绑定同一门锁：不能只检查当前网关的 pending，否则新流程没有占位拓扑。
            for (SelfIotCommandDO pending : commandMapper.selectPendingPhysicalByChildForUpdate(childId, LocalDateTime.now())) {
                throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_329, pending.getGatewayMac(), pending.getCommandNo());
            }
            // 两种方向都防止正在执行的旧命令被新命令覆盖。
            for (String action : Arrays.asList("bind_child", "unbind_child")) {
                for (SelfIotCommandDO pending : commandMapper.selectPendingByGatewayMacAndAction(
                        normalizeMac(gateway.getDeviceMac()), action, LocalDateTime.now(), 100)) {
                    if (Objects.equals(normalizeMac(pending.getDeviceMac()), normalizeMac(child.getDeviceMac()))) {
                        throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_330, pending.getCommandNo());
                    }
                }
            }
        }

        // 不再调用 managementService.bindGateway：它会提前把 configured=0 的关系写入正式拓扑！
        // 此处只在命令 payload 中预留槽位；真实关系由 CommandAckMatcher 在本轮 C5/01 后创建。
        if (deviceMapper.lockGatewayForPhysicalBinding(gatewayId) == null) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_331);
        }
        boolean[] reservedSlots = new boolean[LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS];
        for (SelfIotGatewayTopologyDO row : topologyMapper.selectGatewayChildrenForUpdate(gatewayId)) {
            if ("BLE_DIRECT".equals(row.getLinkMode())) reserveSlot(reservedSlots, row.getSlotNo());
        }
        // 另一把锁的未确认命令也必须占槽；这里在同一网关行锁内串行分配。
        if (bind) {
            for (SelfIotCommandDO pending : commandMapper.selectPendingBindReservationsForUpdate(
                    normalizeMac(gateway.getDeviceMac()), LocalDateTime.now())) {
                Map<String, Object> payload = parsePayload(pending.getPayloadJson());
                Integer pendingSlot = asInteger(payload.get("positionNo"));
                if (pendingSlot == null || pendingSlot < 1 || pendingSlot > reservedSlots.length) {
                    throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_332, pending.getCommandNo());
                }
                reserveSlot(reservedSlots, pendingSlot);
            }
        }

        // 在任何MQTT下发之前，预分配并验证本批次全部槽位；槽位不足必须整批拒绝，
        // 不能先下发第1把锁、再因第N把无槽位导致数据库回滚。
        Map<Long, Integer> slots = new LinkedHashMap<>();
        for (Long childId : sortedIds) {
            SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildForUpdate(childId);
            if (bind && topology != null && Integer.valueOf(0).equals(topology.getConfiguredFlag())) {
                // 对升级前遗留的待确认占位采用原槽位重试，避免换槽后新C5/01与旧记录不一致。
                slots.put(childId, requirePendingSlot(topology));
            } else {
                slots.put(childId, bind ? allocateSlot(reservedSlots) : requireConfirmedSlot(topology));
            }
        }

        List<Submission> result = new ArrayList<>();
        for (Long childId : sortedIds) {
            DeviceDO child = requireDevice(childId, 1);
            RoomDeviceBindDO ownership = requireOwnership(childId, "门锁");
            SelfIotGatewayTopologyDO topology = bind ? null : topologyMapper.selectActiveByChildForUpdate(childId);
            int slot = slots.get(childId);
            Map<String, Object> config = new LinkedHashMap<>();
            config.put("gatewayMac", normalizeMac(gateway.getDeviceMac()));
            config.put("targetMac", normalizeMac(child.getDeviceMac()));
            config.put("childMac", normalizeMac(child.getDeviceMac()));
            config.put("deviceType", child.getDeviceType());
            config.put("positionNo", slot);
            config.put("directIndex", slot - 1);
            config.put("configProtocol", bind ? "F004_SLOT+MAC" : "F004_00+MAC");
            if (!bind) config.put("topologyId", topology.getId());
            SelfIotCommandRespVO cmd = bind
                    ? selfIotDeviceService.requestGatewayBind(ownership.getId(), gatewayId, config, F004_BUSINESS_TIMEOUT_SECONDS)
                    : selfIotDeviceService.requestGatewayUnbind(ownership.getId(), gatewayId, config, F004_BUSINESS_TIMEOUT_SECONDS);
            if (cmd == null || StrUtil.isBlank(cmd.getCommandNo()) || cmd.getProtocolCommandId() == null) {
                throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_333);
            }
            Submission item = new Submission();
            item.setChildDeviceId(childId);
            item.setCommandNo(cmd.getCommandNo());
            item.setProtocolCommandId(cmd.getProtocolCommandId());
            item.setState("AWAITING_DEVICE_ACK");
            item.setAction(bind ? "bind_child" : "unbind_child");
            result.add(item);
        }
        return result;
    }

    private static void reserveSlot(boolean[] reserved, Integer slot) {
        if (slot == null || slot < 1 || slot > reserved.length) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_334);
        }
        reserved[slot - 1] = true;
    }

    private static int allocateSlot(boolean[] reserved) {
        for (int i = 0; i < reserved.length; i++) {
            if (!reserved[i]) {
                reserved[i] = true;
                return i + 1;
            }
        }
        throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_335, reserved.length);
    }

    private static int requireConfirmedSlot(SelfIotGatewayTopologyDO topology) {
        if (topology == null || !Integer.valueOf(1).equals(topology.getConfiguredFlag())
                || topology.getSlotNo() == null || topology.getSlotNo() < 1
                || topology.getSlotNo() > LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_336);
        }
        return topology.getSlotNo();
    }

    private static int requirePendingSlot(SelfIotGatewayTopologyDO topology) {
        if (topology == null || !"BLE_DIRECT".equals(topology.getLinkMode())
                || !Integer.valueOf(0).equals(topology.getConfiguredFlag())
                || topology.getSlotNo() == null || topology.getSlotNo() < 1
                || topology.getSlotNo() > LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_337);
        }
        return topology.getSlotNo();
    }

    private static Map<String, Object> parsePayload(String json) {
        if (StrUtil.isBlank(json)) return Collections.emptyMap();
        try {
            Map<String, Object> data = JsonUtils.parseObject(json, Map.class);
            return data == null ? Collections.emptyMap() : data;
        } catch (Exception e) {
            throw exceptionWithCause(HOTEL_GATEWAY_PHYSICAL_BINDING_338, e);
        }
    }

    private static Integer asInteger(Object input) {
        if (input instanceof Number) return ((Number) input).intValue();
        if (input == null) return null;
        try { return Integer.parseInt(String.valueOf(input)); }
        catch (NumberFormatException e) { return null; }
    }

    public CommandStatus status(String commandNo) {
        SelfIotCommandDO cmd = commandMapper.selectByCommandNo(commandNo);
        if (cmd == null || !"BUSINESS".equalsIgnoreCase(cmd.getSourceType())
                || !("bind_child".equals(cmd.getAction()) || "unbind_child".equals(cmd.getAction()))) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_339);
        }
        if (cmd.getStoreId() == null || !storePermissionHelper.hasStorePermission(cmd.getStoreId())) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_340);
        }
        CommandStatus status = new CommandStatus();
        status.setCommandNo(cmd.getCommandNo());
        status.setAction(cmd.getAction());
        status.setStatus(cmd.getStatus());
        status.setResultCode(cmd.getResultCode());
        status.setResultMsg(cmd.getResultMsg());
        status.setAckTime(cmd.getAckTime());
        return status;
    }

    /** 重开弹窗时恢复未完成命令，不依赖待确认拓扑占位记录。 */
    public List<Submission> pending(Long gatewayDeviceId) {
        DeviceDO gateway = requireDevice(gatewayDeviceId, 7);
        requireOwnership(gatewayDeviceId, "网关");
        List<Submission> result = new ArrayList<>();
        for (String action : Arrays.asList("bind_child", "unbind_child")) {
            for (SelfIotCommandDO command : commandMapper.selectPendingByGatewayMacAndAction(
                    normalizeMac(gateway.getDeviceMac()), action, LocalDateTime.now(), 100)) {
                if (!"BUSINESS".equalsIgnoreCase(command.getSourceType())
                        || !Objects.equals(command.getGatewayDeviceId(), gatewayDeviceId)) continue;
                Submission item = new Submission();
                item.setChildDeviceId(command.getDeviceId());
                item.setCommandNo(command.getCommandNo());
                item.setProtocolCommandId(command.getProtocolCommandId());
                item.setState("AWAITING_DEVICE_ACK");
                item.setAction(action);
                result.add(item);
            }
        }
        return result;
    }

    private DeviceDO requireDevice(Long id, int type) {
        DeviceDO d = deviceMapper.selectById(id);
        if (d == null || Boolean.TRUE.equals(d.getDeleted()) || !Integer.valueOf(type).equals(d.getDeviceType())) {
            throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_341, type == 7 ? "网关不存在或类型错误" : "门锁不存在或类型错误");
        }
        if (!normalizeMac(d.getDeviceMac()).matches("[0-9A-F]{12}")) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_342);
        DeviceModelDO model = d.getModelId() == null ? null : modelMapper.selectById(d.getModelId());
        if (model == null || !Integer.valueOf(1).equals(model.getStatus())) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_343);
        return d;
    }

    private RoomDeviceBindDO requireOwnership(Long deviceId, String label) {
        RoomDeviceBindDO bind = roomBindMapper.selectActiveByDeviceId(deviceId);
        // roomId非必填：可归属门店、楼栋、楼层或房间；但不能是全未归属库存设备。
        if (bind == null || bind.getStoreId() == null) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_344, label);
        if (!storePermissionHelper.hasStorePermission(bind.getStoreId())) throw exception(HOTEL_GATEWAY_PHYSICAL_BINDING_345, label);
        return bind;
    }

    private String normalizeMac(String mac) {
        return mac == null ? "" : mac.replace(":", "").replace("-", "").trim().toUpperCase(Locale.ROOT);
    }

    @Data public static class Submission {
        private Long childDeviceId;
        private String commandNo;
        private Long protocolCommandId;
        private String state;
        private String action;
    }
    @Data public static class CommandStatus {
        private String commandNo;
        private String action;
        private Integer status;
        private String resultCode;
        private String resultMsg;
        private LocalDateTime ackTime;
    }
}
