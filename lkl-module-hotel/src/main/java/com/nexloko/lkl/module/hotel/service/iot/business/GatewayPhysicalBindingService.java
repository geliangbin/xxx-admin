package com.nexloko.lkl.module.hotel.service.iot.business;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotGatewayBindReqVO;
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
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceManagementService;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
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
    @Resource private IotDeviceManagementService managementService;
    @Resource private GatewayOnlineGuardService onlineGuard;
    @Resource private StorePermissionHelper storePermissionHelper;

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
            throw new IllegalArgumentException("请选择网关和1~20把门锁");
        }
        LinkedHashSet<Long> children = new LinkedHashSet<>(ids);
        if (children.size() != ids.size()) throw new IllegalArgumentException("门锁设备ID不能重复");
        DeviceDO gateway = requireDevice(gatewayId, 7);
        RoomDeviceBindDO gatewayOwnership = requireOwnership(gatewayId, "网关");
        IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(gatewayId);
        if (auth == null || StrUtil.isBlank(auth.getProductKey()) || !Integer.valueOf(1).equals(auth.getAuthStatus())) {
            throw new IllegalStateException("网关缺少有效MQTT认证身份，不能建立物理关系");
        }
        onlineGuard.requireOnline(auth.getProductKey(), normalizeMac(gateway.getDeviceMac()));

        // 在整个事务内按设备ID升序持有行锁，防止两台网关同时通过“未绑定”预检。
        // 该锁只约束本正式业务写入口；历史写入口仍须统一走同样的锁协议。
        List<Long> sortedIds = new ArrayList<>(children);
        Collections.sort(sortedIds);
        for (Long childId : sortedIds) {
            if (deviceMapper.lockChildForPhysicalBinding(childId) == null) {
                throw new IllegalStateException("门锁不存在或已删除：" + childId);
            }
        }

        // 预检全部门锁，避免因第N把不合法导致前N把被下发而数据库事务回滚。
        for (Long childId : sortedIds) {
            if (Objects.equals(childId, gatewayId)) throw new IllegalArgumentException("网关不能绑定自己");
            DeviceDO child = requireDevice(childId, 1);
            RoomDeviceBindDO childOwnership = requireOwnership(childId, "门锁");
            if (!Objects.equals(gatewayOwnership.getStoreId(), childOwnership.getStoreId())) {
                throw new IllegalArgumentException("网关和门锁必须归属同一门店");
            }
            SelfIotGatewayTopologyDO existing = topologyMapper.selectActiveByChildDeviceId(childId);
            if (bind) {
                if (existing != null && !Objects.equals(existing.getGatewayDeviceId(), gatewayId)) {
                    throw new IllegalStateException("门锁已经属于其它网关：" + child.getDeviceMac());
                }
                if (existing != null && Integer.valueOf(1).equals(existing.getConfiguredFlag())) {
                    throw new IllegalStateException("门锁已与当前网关完成绑定，请勿重复绑定：" + child.getDeviceMac());
                }
                if (childOwnership.getGatewayDeviceId() != null && !Objects.equals(childOwnership.getGatewayDeviceId(), gatewayId)) {
                    throw new IllegalStateException("门锁房间路由已关联其它网关：" + child.getDeviceMac());
                }
            } else if (existing == null || !Objects.equals(existing.getGatewayDeviceId(), gatewayId)
                    || !"BLE_DIRECT".equals(existing.getLinkMode())
                    || !Integer.valueOf(1).equals(existing.getConfiguredFlag())) {
                throw new IllegalStateException("未找到当前网关的已确认BLE门锁关系，不允许解绑：" + child.getDeviceMac());
            }
            // 两种方向都防止正在执行的旧命令被新命令覆盖。
            for (String action : Arrays.asList("bind_child", "unbind_child")) {
                for (SelfIotCommandDO pending : commandMapper.selectPendingByGatewayMacAndAction(
                        normalizeMac(gateway.getDeviceMac()), action, LocalDateTime.now(), 100)) {
                    if (Objects.equals(normalizeMac(pending.getDeviceMac()), normalizeMac(child.getDeviceMac()))) {
                        throw new IllegalStateException("门锁已有未结束的F0/04操作：" + pending.getCommandNo());
                    }
                }
            }
        }

        // 每个子设备独立下发，复用原有正式业务命令表、slot分配和回执拓扑投影。
        // 请求返回 SUBMITTED/PENDING，不表示已经绑定/解绑成功。
        List<Submission> result = new ArrayList<>();
        for (Long childId : sortedIds) {
            IotGatewayBindReqVO req = new IotGatewayBindReqVO();
            req.setGatewayId(gatewayId);
            req.setSubIds(Collections.singletonList(childId));
            req.setSendConfigCommand(true);
            req.setForcePlatformOnly(false);
            if (bind) managementService.bindGateway(req);
            else managementService.unbindGateway(req);
            SelfIotCommandDO cmd = commandMapper.selectOne(new LambdaQueryWrapper<SelfIotCommandDO>()
                    .eq(SelfIotCommandDO::getGatewayDeviceId, gatewayId)
                    .eq(SelfIotCommandDO::getDeviceId, childId)
                    .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                    .eq(SelfIotCommandDO::getAction, bind ? "bind_child" : "unbind_child")
                    .eq(SelfIotCommandDO::getDeleted, false)
                    .orderByDesc(SelfIotCommandDO::getId).last("LIMIT 1"));
            if (cmd == null || cmd.getExpireTime() == null || cmd.getExpireTime().isBefore(LocalDateTime.now())) {
                throw new IllegalStateException("未生成可追踪的正式MQTT命令，禁止报告成功");
            }
            Submission item = new Submission();
            item.setChildDeviceId(childId);
            item.setCommandNo(cmd.getCommandNo());
            item.setProtocolCommandId(cmd.getProtocolCommandId());
            item.setState("AWAITING_DEVICE_ACK");
            result.add(item);
        }
        return result;
    }

    public CommandStatus status(String commandNo) {
        SelfIotCommandDO cmd = commandMapper.selectByCommandNo(commandNo);
        if (cmd == null || !"BUSINESS".equalsIgnoreCase(cmd.getSourceType())
                || !("bind_child".equals(cmd.getAction()) || "unbind_child".equals(cmd.getAction()))) {
            throw new IllegalArgumentException("正式门锁绑定命令不存在");
        }
        if (cmd.getStoreId() == null || !storePermissionHelper.hasStorePermission(cmd.getStoreId())) {
            throw new IllegalStateException("无权查看当前绑定命令");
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

    private DeviceDO requireDevice(Long id, int type) {
        DeviceDO d = deviceMapper.selectById(id);
        if (d == null || Boolean.TRUE.equals(d.getDeleted()) || !Integer.valueOf(type).equals(d.getDeviceType())) {
            throw new IllegalArgumentException(type == 7 ? "网关不存在或类型错误" : "门锁不存在或类型错误");
        }
        if (!normalizeMac(d.getDeviceMac()).matches("[0-9A-F]{12}")) throw new IllegalArgumentException("设备MAC必须是12位HEX");
        DeviceModelDO model = d.getModelId() == null ? null : modelMapper.selectById(d.getModelId());
        if (model == null || !Integer.valueOf(1).equals(model.getStatus())) throw new IllegalStateException("设备型号不存在或被禁用");
        return d;
    }

    private RoomDeviceBindDO requireOwnership(Long deviceId, String label) {
        RoomDeviceBindDO bind = roomBindMapper.selectActiveByDeviceId(deviceId);
        // roomId非必填：可归属门店、楼栋、楼层或房间；但不能是全未归属库存设备。
        if (bind == null || bind.getStoreId() == null) throw new IllegalStateException(label + "尚未建立有效的业务归属绑定");
        if (!storePermissionHelper.hasStorePermission(bind.getStoreId())) throw new IllegalStateException(label + "不在当前用户门店权限内");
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
