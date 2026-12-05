package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.*;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppLockDetailRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.GatewaySubTypeEnum;
import com.nexloko.lkl.module.hotel.enums.RoomDeviceBindRoleEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastSnapshotService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import com.nexloko.lkl.module.hotel.util.HotelUniqueCodeUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 房间设备当前绑定 Service 实现类。
 *
 * 新设计：
 * 1. h_room 不再保存 device_id；
 * 2. 当前绑定关系保存到 h_room_device_bind；
 * 3. 绑定/解绑流水保存到 h_device_bind_record；
 * 4. 一个房间可以绑定多个设备，一个设备当前只能绑定一个房间。
 */
@Service
@Validated
public class RoomDeviceBindServiceImpl implements RoomDeviceBindService {

    private static final String MASTER_LOCK = "MASTER_LOCK";
    private static final DateTimeFormatter STORE_GATEWAY_BIND_TIME_FORMAT = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private DeviceBindRecordMapper deviceBindRecordMapper;

    @Resource
    private SelfIotGatewayTopologyMapper topologyMapper;

    @Resource
    private com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper selfIotCommandMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private UserStoreService userStoreService;

    @Override
    public Long createRoomDeviceBind(RoomDeviceBindSaveReqVO createReqVO) {
        RoomDeviceBindDO roomDeviceBind = BeanUtils.toBean(createReqVO, RoomDeviceBindDO.class);
        roomDeviceBindMapper.insert(roomDeviceBind);
        return roomDeviceBind.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomDeviceBind(RoomDeviceBindSaveReqVO updateReqVO) {
        RoomDeviceBindDO existing = roomDeviceBindMapper.selectById(updateReqVO.getId());
        if (existing == null)
            throw exception(ROOM_DEVICE_BIND_NOT_EXISTS);
        if (!hasStorePermission(existing.getStoreId()) || !hasStorePermission(updateReqVO.getStoreId())) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        boolean involvedGateway = Integer.valueOf(7).equals(existing.getDeviceType())
                || Integer.valueOf(7).equals(updateReqVO.getDeviceType())
                || "GATEWAY".equals(existing.getBindRole()) || "GATEWAY".equals(updateReqVO.getBindRole());
        if (involvedGateway && (!Objects.equals(existing.getRoomId(), updateReqVO.getRoomId())
                || !Objects.equals(existing.getStoreId(), updateReqVO.getStoreId())
                || !Objects.equals(existing.getDeviceId(), updateReqVO.getDeviceId())
                || !Objects.equals(existing.getDeviceMac(), updateReqVO.getDeviceMac())
                || !Objects.equals(existing.getBindRole(), updateReqVO.getBindRole())
                || !Objects.equals(existing.getDeviceType(), updateReqVO.getDeviceType()))) {
            throw exception(HOTEL_ROOM_DEVICE_BIND_166);
        }
        RoomDeviceBindDO updateObj = BeanUtils.toBean(updateReqVO, RoomDeviceBindDO.class);
        roomDeviceBindMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomDeviceBind(Long id) {
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectById(id);
        if (bind == null)
            throw exception(ROOM_DEVICE_BIND_NOT_EXISTS);
        if (!hasStorePermission(bind.getStoreId()))
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        // 兼容旧版通用删除接口：网关房间解绑同样不能绕过物理拓扑保护。
        ensureGatewayHasNoChildren(bind);
        // 统一进入带审计日志的正式业务解绑链路，不直接修改 deleted 字段。
        RoomUnbindDeviceReqVO req = new RoomUnbindDeviceReqVO();
        req.setBindId(bind.getId());
        req.setStoreId(bind.getStoreId());
        req.setRoomId(bind.getRoomId());
        req.setRemark("通用绑定关系删除接口转为受控解绑");
        unbindDevice(req);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomDeviceBindListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }
        for (Long id : ids) {
            deleteRoomDeviceBind(id);
        }
    }

    private void validateRoomDeviceBindExists(Long id) {
        if (id == null || roomDeviceBindMapper.selectById(id) == null) {
            throw exception(ROOM_DEVICE_BIND_NOT_EXISTS);
        }
    }

    @Override
    public RoomDeviceBindDO getRoomDeviceBind(Long id) {
        return roomDeviceBindMapper.selectById(id);
    }

    @Override
    public PageResult<RoomDeviceBindDO> getRoomDeviceBindPage(RoomDeviceBindPageReqVO pageReqVO) {
        return roomDeviceBindMapper.selectPage(pageReqVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindDevice(RoomBindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        Long roomId = reqVO.getRoomId();
        String deviceMac = normalizeMac(reqVO.getDeviceMac());
        String bindRole = StrUtil.blankToDefault(StrUtil.trim(reqVO.getBindRole()), MASTER_LOCK);
        Integer positionNo = reqVO.getPositionNo() == null ? 1 : reqVO.getPositionNo();
        Integer primaryFlag = reqVO.getPrimaryFlag() == null ? 0 : reqVO.getPrimaryFlag();
        boolean forceRebind = Boolean.TRUE.equals(reqVO.getForceRebind());

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (roomId == null) {
            throw exception(ROOM_ID_REQUIRED);
        }
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(ROOM_DEVICE_ID_REQUIRED);
        }
        if (StrUtil.isBlank(bindRole)) {
            throw exception(ROOM_DEVICE_BIND_ROLE_REQUIRED);
        }
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }

        String operator = getOperatorName();
        LocalDateTime now = LocalDateTime.now();

        // 锁定目标房间，避免并发换绑时同一个房间被重复绑定。
        RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(roomId, storeId);
        if (room == null) {
            throw exception(ROOM_NOT_EXISTS);
        }

        DeviceDO device = deviceMapper.selectByDeviceMac(deviceMac);
        if (device == null) {
            throw exception(DEVICE_NOT_EXISTS);
        }
        // 网关业务只能使用 GATEWAY 角色；禁止伪装成其它设备类型占用房间槽位。
        boolean gatewayRole = "GATEWAY".equals(bindRole);
        boolean gatewayDevice = Integer.valueOf(7).equals(device.getDeviceType());
        if (gatewayRole != gatewayDevice) {
            throw exception(HOTEL_ROOM_GATEWAY_550);
        }
        if (gatewayDevice) {
            if (GatewaySubTypeEnum.fromHardwareVersion(device.getHardwareVersion()) == null
                    || !deviceMac.matches("[0-9A-F]{12}")) {
                throw exception(HOTEL_ROOM_GATEWAY_546);
            }
            if (!Integer.valueOf(1).equals(positionNo)) {
                throw exception(HOTEL_ROOM_GATEWAY_551);
            }
            if (forceRebind) {
                throw exception(HOTEL_ROOM_GATEWAY_547);
            }
        }
        // 房间网关与固定位置网关共用设备行锁，防止跨入口并发争抢同一网关。
        // 锁定后再检查 h_room_device_bind 的真实有效关系。
        if (Integer.valueOf(7).equals(device.getDeviceType())
                && deviceMapper.lockGatewayForPhysicalBinding(device.getId()) == null) {
            throw exception(DEVICE_NOT_EXISTS);
        }

        // 1. 查询该设备当前是否已经绑定到其它房间。
        RoomDeviceBindDO existsDeviceBind = roomDeviceBindMapper.selectLatestActiveByDeviceIdentity(device.getId(), deviceMac);
        if (existsDeviceBind != null
                && Objects.equals(existsDeviceBind.getRoomId(), roomId)
                && Objects.equals(existsDeviceBind.getStoreId(), storeId)
                && StrUtil.equals(existsDeviceBind.getBindRole(), bindRole)
                && Objects.equals(existsDeviceBind.getPositionNo(), positionNo)) {
            return;
        }

        // 同房间仅允许一台网关；兼容历史 positionNo!=1 数据，不得绕过唯一槽位检查。
        if (gatewayDevice) {
            Long count = roomDeviceBindMapper.selectCount(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getStoreId, storeId)
                    .eq(RoomDeviceBindDO::getRoomId, roomId)
                    .eq(RoomDeviceBindDO::getBindRole, "GATEWAY")
                    .eq(RoomDeviceBindDO::getDeleted, false));
            if (count != null && count > 0) throw exception(HOTEL_ROOM_GATEWAY_551);
        }
        // 2. 目标房间同角色同位置已有设备时，不允许覆盖，避免一个房间出现两个主门锁。
        RoomDeviceBindDO existsRoleBind = roomDeviceBindMapper.selectActiveByRoomRolePosition(
                storeId, roomId, bindRole, positionNo);
        if (existsRoleBind != null) {
            throw exception(ROOM_ROLE_POSITION_ALREADY_BIND);
        }

        // 3. 设备已绑定其它房间时，必须同时满足：
        // 1）当前账号拥有“原绑定门店”的权限，才能看到绑定位置；
        // 2）前端二次确认后传 forceRebind=true，才能解除原绑定并换绑。
        // 如果没有原绑定门店权限，只提示“该门锁已经绑定”，不能泄露原门店/房间，也不能强制换绑。
        if (existsDeviceBind != null) {
            // 优先校验原门店数据权限，禁止通过子设备数量等差异侧信道泄露未授权网关状态。
            if (!hasStorePermission(existsDeviceBind.getStoreId())) {
                throw exception(ROOM_DEVICE_ALREADY_BIND_NO_PERMISSION);
            }
            if (!forceRebind) {
                throw exception(ROOM_DEVICE_ID_ALREADY_BIND, buildBindLocation(existsDeviceBind));
            }
            // “强制换绑”同样不能跳过现有子设备的物理解绑。
            ensureGatewayHasNoChildren(existsDeviceBind);

            int unbindRows = roomDeviceBindMapper.logicDeleteById(existsDeviceBind.getId(), operator);
            if (unbindRows <= 0) {
                throw exception(ROOM_UPDATE_FAILED);
            }
        }

        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setStoreId(storeId);
        bind.setRoomId(roomId);
        bind.setBuildId(room.getBuildId());
        bind.setFloorId(room.getFloorId());
        bind.setDeviceId(device.getId());
        bind.setDeviceMac(device.getDeviceMac());
        bind.setDeviceSn(device.getDeviceSn());
        bind.setDeviceType(device.getDeviceType());
        bind.setProductName(device.getProductName());
        bind.setModelId(device.getModelId());
        bind.setBindSource(1);
        bind.setControlChannel("MANUAL");
        bind.setBindRole(bindRole);
        bind.setPositionNo(positionNo);
        bind.setPrimaryFlag(primaryFlag);
        bind.setBindTime(now);
        bind.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        bind.setOperatorName(operator);
        bind.setOperatorPhone(null);
        bind.setRemark(reqVO.getRemark());
        bind.setCreator(operator);
        bind.setUpdater(operator);
        bind.setCreateTime(now);
        bind.setUpdateTime(now);
        bind.setDeleted(false);
        roomDeviceBindMapper.insert(bind);

        // 换绑后设备仍然是已绑定状态；新绑定也同样置为已绑定。
        deviceMapper.updateBindStatus(device.getId(), 1, operator);

        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(device.getId());
        record.setDeviceMac(device.getDeviceMac());
        record.setDeviceType(device.getDeviceType());
        record.setProductName(device.getProductName());
        record.setActionType(existsDeviceBind == null ? 1 : 3);
        record.setRelationType("ROOM");
        record.setOldBindId(existsDeviceBind == null ? null : existsDeviceBind.getId());
        record.setNewBindId(bind.getId());

        if (existsDeviceBind != null) {
            record.setOldStoreId(existsDeviceBind.getStoreId());
            record.setOldRoomId(existsDeviceBind.getRoomId());
            record.setOldBuildId(existsDeviceBind.getBuildId());
            record.setOldFloorId(existsDeviceBind.getFloorId());
        }

        record.setNewStoreId(storeId);
        record.setNewRoomId(roomId);
        record.setNewBuildId(room.getBuildId());
        record.setNewFloorId(room.getFloorId());
        record.setBindRole(bindRole);
        record.setPositionNo(positionNo);
        record.setPrimaryFlag(primaryFlag);
        record.setGatewayBindId(bind.getGatewayBindId());
        record.setGatewayDeviceId(bind.getGatewayDeviceId());
        record.setGatewayMac(bind.getGatewayMac());
        record.setBindSource(bind.getBindSource());
        record.setControlChannel(bind.getControlChannel());
        record.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        record.setOperatorName(operator);
        record.setOperatorPhone(null);
        record.setRemark(StrUtil.blankToDefault(
                reqVO.getRemark(),
                existsDeviceBind == null ? "后台房间管理绑定主门锁" : "后台房间管理换绑主门锁"));
        record.setCreator(operator);
        record.setUpdater(operator);
        record.setCreateTime(now);
        record.setUpdateTime(now);
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindDevice(RoomUnbindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }
        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }

        String operator = getOperatorName();
        LocalDateTime now = LocalDateTime.now();

        RoomDeviceBindDO bind;
        if (reqVO.getBindId() != null) {
            bind = roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getId, reqVO.getBindId())
                    .eq(RoomDeviceBindDO::getStoreId, storeId)
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .last("LIMIT 1"));
        } else {
            if (reqVO.getRoomId() == null) {
                throw exception(ROOM_ID_REQUIRED);
            }
            String bindRole = StrUtil.blankToDefault(StrUtil.trim(reqVO.getBindRole()), MASTER_LOCK);
            Integer positionNo = reqVO.getPositionNo() == null ? 1 : reqVO.getPositionNo();
            bind = roomDeviceBindMapper.selectActiveByRoomRolePosition(storeId, reqVO.getRoomId(), bindRole,
                    positionNo);
        }

        if (bind == null) {
            return;
        }
        // 带 bindId 的操作必须与当前房间及业务角色完全一致，禁止过期页面误删。
        if ((reqVO.getRoomId() != null && !Objects.equals(reqVO.getRoomId(), bind.getRoomId()))
                || (StrUtil.isNotBlank(reqVO.getBindRole())
                    && !reqVO.getBindRole().equals(bind.getBindRole()))) {
            throw exception(HOTEL_ROOM_GATEWAY_548);
        }

        // 如果传了 subType，需要校验设备的 hardware_version 是否匹配
        if (StrUtil.isNotBlank(reqVO.getSubType()) && bind.getDeviceId() != null) {
            DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
            if (device != null) {
                DeviceTypeEnum deviceTypeEnum = DeviceTypeEnum.ofType(bind.getDeviceType());
                List<String> hardwareVersions = deviceTypeEnum.getHardwareVersions(reqVO.getSubType());
                if (hardwareVersions != null && !hardwareVersions.isEmpty()) {
                    // 设备的 hardware_version 不在预期范围内，不解绑
                    if (!hardwareVersions.contains(device.getHardwareVersion())) {
                        return;
                    }
                }
            }
        }

        // 先查拓扑，再改变房间归属；即使从通用 bindId 入口也不能绕过保护。
        ensureGatewayHasNoChildren(bind);
        int rows = roomDeviceBindMapper.logicDeleteById(bind.getId(), operator);
        if (rows <= 0) {
            throw exception(ROOM_UPDATE_FAILED);
        }

        deviceMapper.updateBindStatus(bind.getDeviceId(), 0, operator);

        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(bind.getDeviceId());
        record.setDeviceMac(bind.getDeviceMac());
        record.setDeviceType(bind.getDeviceType());
        record.setProductName(bind.getProductName());
        record.setActionType(2);
        record.setRelationType("ROOM");
        record.setOldBindId(bind.getId());
        record.setOldStoreId(bind.getStoreId());
        record.setOldRoomId(bind.getRoomId());
        record.setOldBuildId(bind.getBuildId());
        record.setOldFloorId(bind.getFloorId());
        record.setBindRole(bind.getBindRole());
        record.setPositionNo(bind.getPositionNo());
        record.setPrimaryFlag(bind.getPrimaryFlag());
        record.setGatewayBindId(bind.getGatewayBindId());
        record.setGatewayDeviceId(bind.getGatewayDeviceId());
        record.setGatewayMac(bind.getGatewayMac());
        record.setBindSource(bind.getBindSource());
        record.setControlChannel(bind.getControlChannel());
        record.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        record.setOperatorName(operator);
        record.setOperatorPhone(null);
        record.setRemark(reqVO.getRemark());
        record.setCreator(operator);
        record.setUpdater(operator);
        record.setCreateTime(now);
        record.setUpdateTime(now);
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }

    /**
     * 网关与房间解绑的最终服务端保护。两张表分别存储“网关→子设备”与“房间→设备”，
     * 必须同时确认没有仍生效的物理拓扑与从属房间绑定。
     * 不按 roomId 判断拓扑：子设备允许跨房间、甚至尚未绑定房间。
     * deleted=0（包括配置待确认状态）全部阻断；物理解绑 ACK 成功后方可继续。
     */
    private void ensureGatewayHasNoChildren(RoomDeviceBindDO bind) {
        if (bind == null || (!Integer.valueOf(7).equals(bind.getDeviceType())
                && !"GATEWAY".equals(bind.getBindRole())))
            return;
        if (bind.getDeviceId() == null) {
            throw exception(GATEWAY_DEVICE_ID_REQUIRED);
        }
        // 正式物理命令与本操作均以 h_device 网关行为事务锁，降低并发绑定/解绑窗口。
        Long lockedGatewayId = deviceMapper.lockGatewayForPhysicalBinding(bind.getDeviceId());
        if (lockedGatewayId == null) {
            throw exception(GATEWAY_DEVICE_NOT_EXISTS);
        }
        List<SelfIotGatewayTopologyDO> active = topologyMapper.selectGatewayChildrenForUpdate(bind.getDeviceId());
        Long linkedCount = roomDeviceBindMapper.selectCount(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                // 不将网关自己的房间归属记录误判为从属子设备。
                .ne(RoomDeviceBindDO::getId, bind.getId())
                .and(w -> w.eq(RoomDeviceBindDO::getGatewayBindId, bind.getId())
                        .or().eq(RoomDeviceBindDO::getGatewayDeviceId, bind.getDeviceId())));
        long linkedRoomChildren = linkedCount == null ? 0L : linkedCount;
        if (!active.isEmpty() || linkedRoomChildren > 0) {
            throw exception(GATEWAY_UNBIND_HAS_CHILDREN, active.size(), linkedRoomChildren);
        }
        // 与固定位置网关相同：在途 BUSINESS F0/04 子设备操作同样阻止解除房间归属。
        Long pending = selfIotCommandMapper.selectCount(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayDeviceId, bind.getDeviceId())
                .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .and(w -> w.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, LocalDateTime.now()))
                .eq(SelfIotCommandDO::getDeleted, false));
        if (pending != null && pending > 0) {
            throw exception(HOTEL_ROOM_GATEWAY_549);
        }
    }

    @Override
    public List<RoomDeviceBindInfoRespVO> getRoomDeviceBindList(Long storeId, Long roomId) {
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        List<RoomDeviceBindDO> list = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyList();
        }
        return list.stream().map(this::buildInfoRespVO).collect(Collectors.toList());
    }

    @Override
    public RoomDeviceBindInfoRespVO getDeviceBindInfoByDeviceMac(String deviceMac) {
        String normalizedDeviceMac = normalizeMac(deviceMac);
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(normalizedDeviceMac);
        if (bind == null) {
            return null;
        }
        return hasStorePermission(bind.getStoreId()) ? buildInfoRespVO(bind)
                : buildHiddenBoundRespVO(normalizedDeviceMac);
    }

    @Override
    public List<RoomDeviceBindInfoRespVO> getGlobalBoundDeviceList() {
        List<RoomDeviceBindDO> list = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getId));
        if (CollUtil.isEmpty(list)) {
            return Collections.emptyList();
        }
        return list.stream()
                .map(bind -> hasStorePermission(bind.getStoreId()) ? buildInfoRespVO(bind)
                        : buildHiddenBoundRespVO(bind.getDeviceMac()))
                .collect(Collectors.toList());
    }

    private boolean hasStorePermission(Long storeId) {
        return storeId != null && userStoreService != null && userStoreService.hasStorePermission(storeId);
    }

    private RoomDeviceBindInfoRespVO buildHiddenBoundRespVO(String deviceMac) {
        RoomDeviceBindInfoRespVO respVO = new RoomDeviceBindInfoRespVO();
        respVO.setDeviceMac(normalizeMac(deviceMac));
        respVO.setBound(true);
        respVO.setCanRebind(false);
        respVO.setPermissionDenied(true);
        respVO.setBindMessage("该门锁已经绑定");
        return respVO;
    }

    private RoomDeviceBindInfoRespVO buildInfoRespVO(RoomDeviceBindDO bind) {
        RoomDeviceBindInfoRespVO respVO = new RoomDeviceBindInfoRespVO();
        respVO.setBindId(bind.getId());
        respVO.setStoreId(bind.getStoreId());
        respVO.setRoomId(bind.getRoomId());
        respVO.setBuildId(bind.getBuildId());
        respVO.setFloorId(bind.getFloorId());
        respVO.setDeviceId(bind.getDeviceId());
        respVO.setDeviceMac(bind.getDeviceMac());
        respVO.setDeviceSn(bind.getDeviceSn());
        respVO.setDeviceType(bind.getDeviceType());
        respVO.setProductName(bind.getProductName());
        respVO.setBindRole(bind.getBindRole());
        respVO.setBindRoleName(resolveBindRoleName(bind.getBindRole()));
        respVO.setPositionNo(bind.getPositionNo());
        respVO.setPrimaryFlag(bind.getPrimaryFlag());
        respVO.setBindTime(bind.getBindTime());
        respVO.setBound(true);
        respVO.setCanRebind(true);
        respVO.setPermissionDenied(false);

        RoomDO room = bind.getRoomId() == null || bind.getStoreId() == null
                ? null
                : roomMapper.selectByIdAndStoreId(bind.getRoomId(), bind.getStoreId());
        if (room != null) {
            respVO.setRoomNum(room.getNum());
            respVO.setRoomNickNum(room.getNickNum());
            respVO.setBuildId(room.getBuildId());
            respVO.setFloorId(room.getFloorId());
        }

        StoreDO store = bind.getStoreId() == null ? null : storeMapper.selectById(bind.getStoreId());
        if (store != null) {
            respVO.setStoreName(store.getName());
        }
        BuildDO build = respVO.getBuildId() == null ? null : buildMapper.selectById(respVO.getBuildId());
        if (build != null) {
            respVO.setBuildName(build.getName());
        }
        FloorDO floor = respVO.getFloorId() == null ? null : floorMapper.selectById(respVO.getFloorId());
        if (floor != null) {
            respVO.setFloorName(StrUtil.blankToDefault(floor.getName(),
                    floor.getFloorNumber() == null ? null : floor.getFloorNumber() + "层"));
        }

        return respVO;
    }

    private String buildBindLocation(RoomDeviceBindDO bind) {
        RoomDeviceBindInfoRespVO info = buildInfoRespVO(bind);
        String storeText = StrUtil.blankToDefault(info.getStoreName(),
                info.getStoreId() == null ? "未知门店" : "门店ID：" + info.getStoreId());
        String buildText = StrUtil.blankToDefault(info.getBuildName(),
                info.getBuildId() == null ? "未知楼栋" : "楼栋ID：" + info.getBuildId());
        String floorText = StrUtil.blankToDefault(info.getFloorName(),
                info.getFloorId() == null ? "未知楼层" : "楼层ID：" + info.getFloorId());
        String roomText = StrUtil.blankToDefault(info.getRoomNickNum(), StrUtil.blankToDefault(info.getRoomNum(),
                info.getRoomId() == null ? "未知房间" : "房间ID：" + info.getRoomId()));
        return storeText + " / " + buildText + " / " + floorText + " / " + roomText;
    }

    private String resolveBindRoleName(String bindRole) {
        if ("MASTER_LOCK".equals(bindRole))
            return "主门锁";
        if ("POWER_SWITCH".equals(bindRole))
            return "取电开关";
        if ("GATEWAY".equals(bindRole))
            return "网关";
        if ("ACCESS_CONTROL".equals(bindRole))
            return "门禁";
        if ("ELEVATOR".equals(bindRole))
            return "梯禁";
        if ("BLE_485".equals(bindRole))
            return "蓝牙485模块";
        if ("DRY_CONTACT".equals(bindRole))
            return "干接点模块";
        if ("DOOR_LOCK_MODULE".equals(bindRole))
            return "门锁模块";
        return "其他";
    }

    private String getOperatorName() {
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        String displayName = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isNotBlank(displayName)) {
            return displayName;
        }
        return loginUserId == null ? "system" : String.valueOf(loginUserId);
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    @Override
    public List<RoomDeviceBindDO> listActiveByRoomId(Long roomId) {
        return roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getDeviceType)
                .orderByAsc(RoomDeviceBindDO::getPositionNo)
                .orderByAsc(RoomDeviceBindDO::getId));
    }

    @Override
    public AppLockDetailRespVO getLockDetail(Long storeId, Long roomId) {
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        RoomDeviceBindDO lockBind = roomDeviceBindMapper.selectMasterLockByRoomId(storeId, roomId);
        if (lockBind == null) {
            return null;
        }
        DeviceDO device = deviceMapper.selectById(lockBind.getDeviceId());
        if (device == null) {
            return null;
        }
        RoomDO roomDO = roomMapper.selectByIdAndStoreId(roomId, storeId);
        AppLockDetailRespVO respVO = new AppLockDetailRespVO();
        respVO.setBindId(lockBind.getId());
        respVO.setDeviceId(device.getId());
        respVO.setDeviceMac(device.getDeviceMac());
        respVO.setDeviceSn(device.getDeviceSn());
        respVO.setDeviceName(device.getDeviceName());
        respVO.setProductName(device.getProductName());
        respVO.setDeviceType(device.getDeviceType());
        respVO.setBindRole(lockBind.getBindRole());
        respVO.setLockStatus(device.getLockStatus());
        // 电量取room表
        respVO.setPower((Objects.isNull(roomDO) || StringUtils.isBlank(roomDO.getPower())) ? device.getPower()
                : Integer.valueOf(roomDO.getPower()));
        respVO.setOnlineStatus(device.getOnlineStatus());
        respVO.setActivationStatus(device.getActivationStatus());
        respVO.setBindTime(lockBind.getBindTime());
        respVO.setOperatorName(lockBind.getOperatorName());
        respVO.setFirmwareVersion(device.getFirmwareVersion());
        respVO.setHardwareVersion(device.getHardwareVersion());
        respVO.setLastBroadcastTime(LockBroadcastSnapshotService.observedTime(device));
        return respVO;
    }

    @Override
    public AppLockDetailRespVO getDeviceDetail(Long storeId, Long roomId, Long deviceType, String subType) {
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        if (deviceType == null) {
            return null;
        }
        RoomDeviceBindRoleEnum bindRoleEnum = RoomDeviceBindRoleEnum.ofDeviceType(deviceType.intValue());
        if (bindRoleEnum == null) {
            return null;
        }
        String bindRole = bindRoleEnum.getRole();

        RoomDeviceBindDO deviceBindDo = roomDeviceBindMapper.selectDevcieByRoomId(storeId, roomId, bindRole);
        if (deviceBindDo == null) {
            return null;
        }
        DeviceDO device = deviceMapper.selectById(deviceBindDo.getDeviceId());
        if (device == null) {
            return null;
        }

        // 如果传了 subType，需要校验设备的 hardware_version 是否匹配
        if (StrUtil.isNotBlank(subType)) {
            DeviceTypeEnum deviceTypeEnum = DeviceTypeEnum.ofType(deviceType.intValue());
            List<String> hardwareVersions = deviceTypeEnum.getHardwareVersions(subType);
            if (hardwareVersions != null && !hardwareVersions.isEmpty()) {
                // 设备的 hardware_version 不在预期范围内，返回 null
                if (!hardwareVersions.contains(device.getHardwareVersion())) {
                    return null;
                }
            }
        }

        RoomDO roomDO = roomMapper.selectByIdAndStoreId(roomId, storeId);
        AppLockDetailRespVO respVO = new AppLockDetailRespVO();
        respVO.setBindId(deviceBindDo.getId());
        respVO.setDeviceId(device.getId());
        respVO.setDeviceMac(device.getDeviceMac());
        respVO.setDeviceSn(device.getDeviceSn());
        respVO.setDeviceName(device.getDeviceName());
        respVO.setProductName(device.getProductName());
        respVO.setDeviceType(device.getDeviceType());
        respVO.setBindRole(deviceBindDo.getBindRole());
        respVO.setLockStatus(device.getLockStatus());
        respVO.setFirmwareVersion(device.getFirmwareVersion());
        respVO.setHardwareVersion(device.getHardwareVersion());
        if (DeviceTypeEnum.isDoorLock(device.getDeviceType())) {
            respVO.setLastBroadcastTime(LockBroadcastSnapshotService.observedTime(device));
        }
        // 电量取room表
        respVO.setPower((Objects.isNull(roomDO) || StringUtils.isBlank(roomDO.getPower())) ? device.getPower()
                : Integer.valueOf(roomDO.getPower()));
        respVO.setOnlineStatus(device.getOnlineStatus());
        respVO.setActivationStatus(device.getActivationStatus());
        respVO.setBindTime(deviceBindDo.getBindTime());
        respVO.setOperatorName(deviceBindDo.getOperatorName());
        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindGatewayToStore(Long storeId, Long deviceId, String deviceMac, String subType, String position) {
        // 1. 校验参数
        if (storeId == null || deviceId == null || StrUtil.isBlank(deviceMac) || StrUtil.isBlank(subType)
                || StrUtil.isBlank(position) || position.trim().length() > 100) {
            throw exception(GATEWAY_BIND_PARAM_ERROR);
        }

        // PC 和 B 端共用本方法：业务层必须校验门店，不能只依赖某个 Controller。
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        // 同一设备的房间绑定、位置绑定和物理绑定必须争用相同的行锁。
        // 先锁后检查当前有效绑定，避免两个管理员并发通过“未绑定”校验。
        if (deviceMapper.lockGatewayForPhysicalBinding(deviceId) == null) {
            throw exception(DEVICE_NOT_EXISTS);
        }

        // 2. 根据 subType 获取 hardware_version
        DeviceTypeEnum deviceTypeEnum = DeviceTypeEnum.GATEWAY;
        List<String> hardwareVersions = deviceTypeEnum.getHardwareVersions(subType);
        if (hardwareVersions == null || hardwareVersions.isEmpty()) {
            throw exception(GATEWAY_SUBTYPE_NOT_SUPPORTED, subType);
        }

        // 3. 校验设备是否已绑定
        String normalizedMac = normalizeMac(deviceMac);
        // 物理 MAC 为 6 字节，在管理系统中使用 12 位十六进制字符表达。
        if (!normalizedMac.matches("[0-9A-F]{12}")) {
            throw exception(GATEWAY_BIND_PARAM_ERROR);
        }
        RoomDeviceBindDO existingBind = roomDeviceBindMapper.selectActiveByDeviceMac(normalizedMac);
        if (existingBind != null) {
            // 设备已绑定到其他位置
            throw exception(GATEWAY_ALREADY_BOUND);
        }

        // 4. 查询设备信息，获取 model_id 等字段
        DeviceDO device = deviceMapper.selectById(deviceId);
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            throw exception(DEVICE_NOT_EXISTS);
        }
        if (!Integer.valueOf(7).equals(device.getDeviceType())
                || !normalizedMac.equals(normalizeMac(device.getDeviceMac()))
                || !hardwareVersions.contains(device.getHardwareVersion())) {
            throw exception(GATEWAY_BIND_PARAM_ERROR);
        }
        if (storeMapper.selectById(storeId) == null) {
            throw exception(STORE_NOT_EXISTS);
        }
        // 不能仅依赖 MAC；设备 ID 必须没有其它当前归属（包括历史异常 MAC）。
        if (roomDeviceBindMapper.selectActiveByDeviceId(deviceId) != null) {
            throw exception(GATEWAY_ALREADY_BOUND);
        }

        // 5. DB constraint preflight: legacy uk_active_room_role_position reserves
        // only one slot (0, GATEWAY, 1) across the whole database, unrelated to
        // device occupancy. Fail with an actionable error rather than raw SQL 500.
        if (roomDeviceBindMapper.countLegacyPositionSlotIndex() > 0
                && roomDeviceBindMapper.countLegacyPositionSlotOccupancy() > 0) {
            throw exception(GATEWAY_POSITION_INDEX_NEEDS_UPGRADE);
        }

        RoomDeviceBindDO bind = RoomDeviceBindDO.builder()
                .storeId(storeId)
                .roomId(0L)
                .deviceId(deviceId)
                .deviceMac(normalizedMac)
                .deviceType(7)
                .deviceSn(device.getDeviceSn())
                .productName(device.getProductName())
                .modelId(device.getModelId())
                .bindRole("GATEWAY")
                .position(position.trim())
                .bindTime(LocalDateTime.now())
                .operatorName(getOperatorName())
                .build();
        try {
            roomDeviceBindMapper.insert(bind);
        } catch (DuplicateKeyException duplicate) {
            // A simultaneous request may bind this device after our previous read.
            // Preserve the database as the final arbiter; do not insert a record.
            if (HotelUniqueCodeUtils.isDuplicateForIndex(duplicate, "uk_active_room_role_position")) {
                throw exception(GATEWAY_POSITION_INDEX_NEEDS_UPGRADE);
            }
            if (HotelUniqueCodeUtils.isDuplicateForIndex(duplicate, "uk_active_device_id")
                    || HotelUniqueCodeUtils.isDuplicateForIndex(duplicate, "uk_active_device_mac")) {
                throw exception(GATEWAY_ALREADY_BOUND);
            }
            throw duplicate;
        }

        // 6. 记录绑定流水
        DeviceBindRecordDO record = DeviceBindRecordDO.builder()
                .newStoreId(storeId)
                .newRoomId(0L)
                .newBindId(bind.getId())
                .relationType("ROOM")
                .deviceId(deviceId)
                .deviceMac(normalizedMac)
                .deviceType(7)
                .productName(device.getProductName())
                .bindRole("GATEWAY")
                .positionNo(0)
                .position(position.trim())
                .actionType(1)
                .build();
        record.setCreateTime(LocalDateTime.now());
        record.setOperatorName(getOperatorName());
        deviceBindRecordMapper.insert(record);

        // 7. 更新设备状态为已绑定
        deviceMapper.updateBindStatus(deviceId, 1, getOperatorName());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindGatewayFromStore(Long bindId) {
        if (bindId == null) {
            throw exception(GATEWAY_UNBIND_PARAM_ERROR);
        }

        // 1. 查询绑定记录
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectById(bindId);
        if (bind == null || bind.getDeleted()) {
            throw exception(GATEWAY_BIND_NOT_FOUND);
        }

        // 校验是否为门店级网关绑定（room_id 为 0）
        if (bind.getRoomId() != null && bind.getRoomId() != 0L) {
            throw exception(GATEWAY_UNBIND_ROOM_ERROR);
        }

        if (!Integer.valueOf(7).equals(bind.getDeviceType()) || !"GATEWAY".equals(bind.getBindRole())) {
            throw exception(GATEWAY_UNBIND_ROOM_ERROR);
        }
        // B 端只有 bindId 入参，同样必须校验该 bindId 所属门店是否授权。
        if (!hasStorePermission(bind.getStoreId())) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }
        Long deviceId = bind.getDeviceId();
        String deviceMac = bind.getDeviceMac();
        // 检查并锁定有效拓扑/子设备房间关联，避免删除父绑定后留下无主关系。
        if (deviceId != null) {
            if (deviceMapper.lockGatewayForPhysicalBinding(deviceId) == null) {
                throw exception(DEVICE_NOT_EXISTS);
            }
            // 加锁后重新确认未被并发请求删除/换绑，否则会产生重复解绑流水。
            RoomDeviceBindDO lockedBind = roomDeviceBindMapper.selectById(bindId);
            if (lockedBind == null || Boolean.TRUE.equals(lockedBind.getDeleted())
                    || !Objects.equals(lockedBind.getDeviceId(), deviceId)
                    || !Objects.equals(lockedBind.getStoreId(), bind.getStoreId())) {
                throw exception(GATEWAY_BIND_NOT_FOUND);
            }
            if (!selfIotCommandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                    .eq(SelfIotCommandDO::getGatewayDeviceId, deviceId)
                    .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                    .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                    .in(SelfIotCommandDO::getStatus, 0, 1)
                    .and(w -> w.isNull(SelfIotCommandDO::getExpireTime)
                            .or().ge(SelfIotCommandDO::getExpireTime, LocalDateTime.now()))
                    .eq(SelfIotCommandDO::getDeleted, false)).isEmpty()
                    || !topologyMapper.selectGatewayChildrenForUpdate(deviceId).isEmpty()
                    || !roomDeviceBindMapper.selectGatewayChildRoomRoutesForUpdate(deviceId, bindId).isEmpty()) {
                throw exception(HOTEL_ROOM_DEVICE_BIND_167);
            }
        }

        // 2. 逻辑删除绑定记录
        if (roomDeviceBindMapper.logicDeleteById(bindId, getOperatorName()) != 1) {
            throw exception(GATEWAY_BIND_NOT_FOUND);
        }

        // 3. 记录解绑流水
        DeviceBindRecordDO record = DeviceBindRecordDO.builder()
                .oldStoreId(bind.getStoreId())
                .oldRoomId(0L)
                .oldBindId(bind.getId())
                .relationType("ROOM")
                .deviceId(deviceId)
                .deviceMac(deviceMac)
                .deviceType(7)
                .productName(bind.getProductName())
                .bindRole("GATEWAY")
                .positionNo(0)
                .position(bind.getPosition())
                .actionType(2)
                .build();
        record.setCreateTime(LocalDateTime.now());
        record.setOperatorName(getOperatorName());
        deviceBindRecordMapper.insert(record);

        // 4. 更新设备状态为未绑定
        if (deviceId != null) {
            deviceMapper.updateBindStatus(deviceId, 0, getOperatorName());
        }
    }

    /**
     * 小程序：查询门店在固定位置已绑定的指定类型网关。
     *
     * <p>
     * 绑定口径与 PC 端一致：room_id = 0 / NULL、bind_role = GATEWAY、未删除。
     * 子类型映射使用 DeviceTypeEnum 的既有规则，避免在本方法硬编码硬件版本。
     * </p>
     * <p>
     * 数据库访问固定为两次：一次查位置绑定，一次批量查设备（杜绝 N+1 查询）。
     * </p>
     */
    @Override
    public List<GatewayStoreRespVO> getStoreGatewayList(Long storeId, String subType) {
        if (storeId == null || storeId <= 0) {
            throw exception(GATEWAY_BIND_PARAM_ERROR);
        }
        GatewaySubTypeEnum requestedType = GatewaySubTypeEnum.fromCode(subType);
        if (requestedType == null || requestedType.getHardwareVersions().isEmpty()) {
            throw exception(GATEWAY_SUBTYPE_NOT_SUPPORTED, subType);
        }
        // 与 PC 端位置管理保持一致：当前登录用户只能读取自己有权限的门店。
        if (!hasStorePermission(storeId)) {
            throw exception(ROOM_STORE_PERMISSION_DENIED);
        }

        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveStoreGateways(storeId);
        if (CollUtil.isEmpty(binds)) {
            return Collections.emptyList();
        }

        // 先根据门店绑定范围收集 ID，再在数据库中按网关类型、型号和有效状态筛选，
        // 不扫描全平台设备，也不在 stream 中调用 selectById。
        Set<Long> deviceIds = binds.stream()
                .map(RoomDeviceBindDO::getDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deviceIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<DeviceDO> devices = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                .in(DeviceDO::getId, deviceIds)
                .eq(DeviceDO::getDeviceType, DeviceTypeEnum.GATEWAY.getType())
                .in(DeviceDO::getHardwareVersion, requestedType.getHardwareVersions())
                .eq(DeviceDO::getDeleted, false));
        if (CollUtil.isEmpty(devices)) {
            return Collections.emptyList();
        }
        Map<Long, DeviceDO> deviceById = devices.stream().collect(Collectors.toMap(
                DeviceDO::getId, Function.identity(), (first, ignored) -> first));

        return binds.stream()
                .map(bind -> {
                    DeviceDO device = deviceById.get(bind.getDeviceId());
                    if (device == null) {
                        return null;
                    }
                    // 以项目现有设备类型映射回填实际类型，防止返回值和筛选条件不一致。
                    GatewaySubTypeEnum actualType = GatewaySubTypeEnum.fromHardwareVersion(device.getHardwareVersion());
                    if (actualType != requestedType) {
                        return null;
                    }
                    GatewayStoreRespVO vo = new GatewayStoreRespVO();
                    vo.setBindId(bind.getId());
                    vo.setDeviceId(bind.getDeviceId());
                    vo.setDeviceMac(bind.getDeviceMac());
                    vo.setPosition(bind.getPosition());
                    vo.setBindTime(bind.getBindTime() == null ? null
                            : bind.getBindTime().format(STORE_GATEWAY_BIND_TIME_FORMAT));
                    vo.setDeviceName(device.getDeviceName());
                    vo.setHardwareVersion(device.getHardwareVersion());
                    vo.setOnlineStatus(Integer.valueOf(1).equals(device.getOnlineStatus()) ? "在线" : "离线");
                    vo.setSubType(actualType.getCode());
                    vo.setSubTypeName(actualType.getDisplayName());
                    return vo;
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

}
