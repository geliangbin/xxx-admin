package com.nexloko.lkl.module.openapi.service.openapiroom;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderChangeRoomReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderContinueStayReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderGuestAddReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.openapi.controller.open.room.vo.*;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OpenApiRoomServiceImpl implements OpenApiRoomService {

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private LiveOrderService liveOrderService;

    @Resource
    private RoomService roomService;

    @Resource
    private OpenApiAppService openApiAppService;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private RoomTypeMapper roomTypeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private GuestsMapper guestsMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private com.nexloko.lkl.module.hotel.service.build.BuildService buildService;

    @Resource
    private com.nexloko.lkl.module.hotel.service.floor.FloorService floorService;

    @Resource
    private com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeService roomTypeService;


    @Override
    public CommonResult<Object> checkIn(CheckInReqVO reqVO) {
        if (StrUtil.isBlank(reqVO.getName())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_GUEST_NAME_EMPTY);
        }

        LocalDateTime liveInAt = reqVO.getLiveInAt() != null ? reqVO.getLiveInAt() : LocalDateTime.now();
        LocalDateTime liveOutAt = reqVO.getLiveOutAt();

        // 校验：同一房间同一时间段内只能有一个有效入住单
        boolean hasConflict = liveOrderMapper.existsConflictLiveOrder(
                reqVO.getStoreId(),
                reqVO.getRoomId(),
                liveInAt,
                liveOutAt
        );
        if (hasConflict) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_OCCUPIED);
        }

        // 生成订单编号
        String orderCode = "ORD" + System.currentTimeMillis();
        LocalDateTime now = LocalDateTime.now();

        LiveOrderSaveReqVO saveReqVO = new LiveOrderSaveReqVO();
        saveReqVO.setCode(orderCode);
        saveReqVO.setStoreId(reqVO.getStoreId());
        saveReqVO.setRoomId(reqVO.getRoomId());
        saveReqVO.setLiveInAt(liveInAt);
        saveReqVO.setLiveOutAt(liveOutAt);
        saveReqVO.setStatus(1);
        saveReqVO.setCreator("OpenAPI");
        saveReqVO.setUpdater("OpenAPI");

        Long orderId = liveOrderService.createLiveOrder(saveReqVO);

        // 创建入住人记录（与 /app-api/hotel/live/order/checkin 保持一致）
        GuestsDO guest = new GuestsDO();
        guest.setStoreId(reqVO.getStoreId());
        guest.setOrderId(orderId);
        guest.setName(StrUtil.trim(reqVO.getName()));
        guest.setPhone(StrUtil.trim(reqVO.getPhone()));
        guest.setLiveInAt(liveInAt);
        guest.setLiveOutAt(liveOutAt);
        guest.setIsMain(1);
        guest.setStatus(1);
        guest.setCreator("OpenAPI");
        guest.setUpdater("OpenAPI");
        guest.setCreateTime(now);
        guest.setUpdateTime(now);
        guest.setDeleted(false);

        guestsMapper.insert(guest);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", orderId);
//        result.put("orderCode", orderCode);
        result.put("roomId", reqVO.getRoomId());
        result.put("guestName", reqVO.getName());
//        result.put("liveInAt", liveInAt.format(DATE_TIME_FORMATTER));
//        result.put("liveOutAt", liveOutAt != null ? liveOutAt.format(DATE_TIME_FORMATTER) : null);

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> checkOut(CheckOutReqVO reqVO) {
        liveOrderService.checkOut(reqVO.getOrderId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", reqVO.getOrderId());
        result.put("storeId", reqVO.getStoreId());
        result.put("checkOutTime", LocalDateTime.now());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> changeRoom(ChangeRoomReqVO reqVO) {
        LiveOrderChangeRoomReqVO changeReqVO = new LiveOrderChangeRoomReqVO();
        changeReqVO.setOldOrderId(reqVO.getOrderId());
        changeReqVO.setNewRoomId(reqVO.getNewRoomId());
        changeReqVO.setStoreId(reqVO.getStoreId());

        Long newOrderId = liveOrderService.changeRoom(changeReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", newOrderId);
        result.put("oldRoomId", reqVO.getOldRoomId());
        result.put("newRoomId", reqVO.getNewRoomId());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> extendStay(ExtendStayReqVO reqVO) {
        LiveOrderContinueStayReqVO stayReqVO = new LiveOrderContinueStayReqVO();
        stayReqVO.setOrderId(reqVO.getOrderId());
        stayReqVO.setExtendStayTime(reqVO.getNewLiveOutAt());
        stayReqVO.setStoreId(reqVO.getStoreId());
        stayReqVO.setRoomId(reqVO.getRoomId());

        liveOrderService.continueStay(stayReqVO);

        Map<String, Object> result = new HashMap<>();
//        result.put("orderId", reqVO.getOrderId());
//        result.put("newLiveOutAt", reqVO.getNewLiveOutAt());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> addGuest(AddGuestReqVO reqVO) {
        LiveOrderGuestAddReqVO guestReqVO = new LiveOrderGuestAddReqVO();
        guestReqVO.setOrderId(reqVO.getOrderId());
        guestReqVO.setName(reqVO.getName());
        guestReqVO.setPhone(reqVO.getPhone());
        guestReqVO.setStoreId(reqVO.getStoreId());

        liveOrderService.addGuest(guestReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("orderId", reqVO.getOrderId());
        result.put("guestName", reqVO.getName());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> bindDevice(BindDeviceReqVO reqVO) {
        // 1. 校验设备是否已绑定
        RoomDeviceBindDO existingBind = roomDeviceBindMapper.selectActiveByDeviceMac(reqVO.getDeviceMac());
        if (existingBind != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_DEVICE_ALREADY_BOUND);
        }

        // 2. 校验房间是否存在
        RoomDO room = roomMapper.selectById(reqVO.getRoomId());
        if (room == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_NOT_EXISTS);
        }

        // 3. 校验设备是否存在
        com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO device = 
                deviceMapper.selectByDeviceMac(reqVO.getDeviceMac());
        if (device == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_DEVICE_NOT_EXISTS);
        }

        // 4. 校验房间同角色同位置是否已有设备
        RoomDeviceBindDO existsRoleBind = roomDeviceBindMapper.selectActiveByRoomRolePosition(
                reqVO.getStoreId(), reqVO.getRoomId(), "MASTER_LOCK", 1);
        if (existsRoleBind != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_DEVICE_ALREADY_BOUND);
        }

        // 5. 创建绑定记录
        LocalDateTime now = LocalDateTime.now();
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setStoreId(reqVO.getStoreId());
        bind.setRoomId(reqVO.getRoomId());
        bind.setBuildId(room.getBuildId());
        bind.setFloorId(room.getFloorId());
        bind.setDeviceId(device.getId());
        bind.setDeviceMac(device.getDeviceMac());
        bind.setDeviceSn(device.getDeviceSn());
        bind.setDeviceType(device.getDeviceType());
        bind.setProductName(device.getProductName());
        bind.setBindRole("MASTER_LOCK");
        bind.setPositionNo(1);
        bind.setPrimaryFlag(1);
        bind.setBindTime(now);
        bind.setCreator("OpenAPI");
        bind.setUpdater("OpenAPI");
        bind.setCreateTime(now);
        bind.setUpdateTime(now);
        bind.setDeleted(false);
        roomDeviceBindMapper.insert(bind);

        // 6. 更新设备绑定状态
        deviceMapper.updateBindStatus(device.getId(), 1, "OpenAPI");

        Map<String, Object> result = new HashMap<>();
        result.put("roomId", reqVO.getRoomId());
        result.put("deviceMac", reqVO.getDeviceMac());
//        result.put("bindId", bind.getId());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> unbindDevice(UnbindDeviceReqVO reqVO) {
        // 1. 校验房间是否存在活跃订单
        boolean hasActiveOrder = liveOrderMapper.existsActiveOrderInRoom(reqVO.getStoreId(), reqVO.getRoomId(), LocalDateTime.now());
        if (hasActiveOrder) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_HAS_ACTIVE_ORDER);
        }

        // 2. 查询房间绑定的主门锁设备
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByRoomRolePosition(
                reqVO.getStoreId(), reqVO.getRoomId(), "MASTER_LOCK", 1);
        if (bind == null) {
            // 没有绑定记录，直接返回成功
            Map<String, Object> result = new HashMap<>();
            result.put("roomId", reqVO.getRoomId());
//            result.put("storeId", reqVO.getStoreId());
            result.put("message", "未找到绑定记录");
            return CommonResult.success(result);
        }

        // 3. 逻辑删除绑定记录
        int rows = roomDeviceBindMapper.logicDeleteById(bind.getId(), "OpenAPI");
        if (rows <= 0) {
            throw ServiceExceptionUtil.exception(com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_UPDATE_FAILED);
        }

        // 4. 更新设备绑定状态为未绑定
        deviceMapper.updateBindStatus(bind.getDeviceId(), 0, "OpenAPI");

        Map<String, Object> result = new HashMap<>();
        result.put("roomId", reqVO.getRoomId());
//        result.put("storeId", reqVO.getStoreId());
        result.put("deviceMac", bind.getDeviceMac());

        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> getHotel(String appId) {
        OpenApiAppDO app = openApiAppService.getAppByAppId(appId);
        if (app == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }
        StoreDO storeDO = storeMapper.selectById(app.getStoreId());

        // 查询门店下所有楼栋
        LambdaQueryWrapper<BuildDO> buildQuery = new LambdaQueryWrapper<>();
        buildQuery.eq(BuildDO::getStoreId, app.getStoreId());
        buildQuery.eq(BuildDO::getDeleted, false);
        buildQuery.orderByAsc(BuildDO::getId);
        List<BuildDO> builds = buildMapper.selectList(buildQuery);

        // 查询所有楼层
        List<Long> buildIds = builds.stream().map(BuildDO::getId).collect(Collectors.toList());
        Map<Long, List<FloorDO>> floorMap;
        if (!buildIds.isEmpty()) {
            LambdaQueryWrapper<FloorDO> floorQuery = new LambdaQueryWrapper<>();
            floorQuery.in(FloorDO::getBuildId, buildIds);
            floorQuery.eq(FloorDO::getDeleted, false);
            floorQuery.orderByAsc(FloorDO::getFloorNumber);
            List<FloorDO> floors = floorMapper.selectList(floorQuery);
            floorMap = floors.stream().collect(Collectors.groupingBy(FloorDO::getBuildId));
        } else {
            floorMap = new HashMap<>();
        }

        // 构建楼栋楼层结构
        List<Map<String, Object>> buildingList = builds.stream().map(build -> {
            Map<String, Object> building = new HashMap<>();
            building.put("buildingId", build.getId());
            building.put("buildingName", build.getName());

            // 楼栋下的楼层列表
            List<FloorDO> floors = floorMap.getOrDefault(build.getId(), Collections.emptyList());
            List<Map<String, Object>> floorList = floors.stream().map(floor -> {
                Map<String, Object> floorMap2 = new HashMap<>();
                floorMap2.put("floorId", floor.getId());
                floorMap2.put("floorName", floor.getName());
                return floorMap2;
            }).collect(Collectors.toList());
            building.put("floors", floorList);

            return building;
        }).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("storeId", app.getStoreId());
        result.put("storeName", storeDO != null ? storeDO.getName() : "");
        result.put("buildings", buildingList);

        return CommonResult.success(result);
    }

    @Override
    public PageResult<RoomListRespVO> getRoomPage(RoomListReqVO reqVO) {
        // 使用 MyBatis-Plus 分页查询
        Page<RoomDO> page = new Page<>(reqVO.getPageNo(), reqVO.getPageSize());
        LambdaQueryWrapper<RoomDO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(RoomDO::getStoreId, reqVO.getStoreId());

        Page<RoomDO> pageResult = roomMapper.selectPage(page, queryWrapper);

        List<RoomListRespVO> respList = pageResult.getRecords().stream().map(room -> {
            RoomListRespVO resp = new RoomListRespVO();
            resp.setRoomId(room.getId());
            resp.setRoomNo(StrUtil.isNotBlank(room.getNickNum()) ? room.getNickNum() : room.getNum());
            resp.setRoomTypeId(room.getTypeId());

            if (room.getTypeId() != null) {
                RoomTypeDO roomType = roomTypeMapper.selectById(room.getTypeId());
                if (roomType != null) {
                    resp.setRoomTypeName(roomType.getName());
                }
            }

            // 补充楼栋信息
            if (room.getBuildId() != null) {
                BuildDO build = buildMapper.selectById(room.getBuildId());
                if (build != null) {
                    resp.setBuildingId(build.getId());
                    resp.setBuildingName(build.getName());
                }
            }

            // 补充楼层信息
            if (room.getFloorId() != null) {
                FloorDO floor = floorMapper.selectById(room.getFloorId());
                if (floor != null) {
                    resp.setFloorId(floor.getId());
                    resp.setFloorName(floor.getName());
                }
            }

            return resp;
        }).collect(Collectors.toList());

        PageResult<RoomListRespVO> result = new PageResult<>();
        result.setList(respList);
        result.setTotal(pageResult.getTotal());
        return result;
    }

    @Override
    public CommonResult<Object> getRoomInfo(RoomInfoReqVO reqVO) {
        RoomDO room = roomMapper.selectByIdAndStoreId(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_NOT_EXISTS);
        }

        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(
                reqVO.getStoreId(), reqVO.getRoomId());

        List<RoomInfoRespVO.LockDevice> lockDevices = binds.stream()
                .filter(bind -> bind.getDeviceType() != null && bind.getDeviceType() == 1)
                .map(bind -> {
                    RoomInfoRespVO.LockDevice device = new RoomInfoRespVO.LockDevice();
                    device.setDeviceId(bind.getDeviceId());
                    device.setDeviceMac(bind.getDeviceMac());
//                    device.setDeviceType(bind.getDeviceType());
                    return device;
                }).collect(Collectors.toList());

        RoomInfoRespVO resp = new RoomInfoRespVO();
        resp.setRoomId(room.getId());
        resp.setRoomName(StrUtil.isNotBlank(room.getNickNum()) ? room.getNickNum() : room.getName());
        resp.setLockDevices(lockDevices);

        return CommonResult.success(resp);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> createBuilding(CreateBuildingReqVO reqVO) {
        // 1. 校验楼栋名称是否重复
        BuildDO existingBuild = buildMapper.selectByStoreIdAndName(reqVO.getStoreId(), reqVO.getName());
        if (existingBuild != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_BUILDING_NAME_EXISTS);
        }

        // 2. 调用楼栋服务创建楼栋
        com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO buildSaveReqVO = 
                new com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO();
        buildSaveReqVO.setStoreId(reqVO.getStoreId());
        buildSaveReqVO.setName(reqVO.getName());
        buildSaveReqVO.setBitNumber(reqVO.getBitNumber());
        buildSaveReqVO.setDescription(reqVO.getDescription());
        buildSaveReqVO.setRemark(reqVO.getRemark());

        Long buildId = buildService.createBuild(buildSaveReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("buildingId", buildId);
        result.put("buildingName", reqVO.getName());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> createFloor(CreateFloorReqVO reqVO) {
        // 1. 校验楼栋是否存在
        BuildDO build = buildMapper.selectById(reqVO.getBuildId());
        if (build == null || !build.getStoreId().equals(reqVO.getStoreId())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_BUILDING_NOT_EXISTS);
        }

        // 2. 校验同楼栋下楼层号是否重复
        FloorDO existingFloor = floorMapper.selectByStoreIdAndBuildIdAndFloorNumber(
                reqVO.getStoreId(), reqVO.getBuildId(), reqVO.getFloorNumber());
        if (existingFloor != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_FLOOR_NUMBER_EXISTS);
        }

        // 3. 调用楼层服务创建楼层
        com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO floorCreateReqVO = 
                new com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO();
        floorCreateReqVO.setStoreId(reqVO.getStoreId());
        floorCreateReqVO.setBuildId(reqVO.getBuildId());
        floorCreateReqVO.setFloorNumber(reqVO.getFloorNumber());
        floorCreateReqVO.setBitNumber(reqVO.getBitNumber());
        floorCreateReqVO.setName(reqVO.getName());
        floorCreateReqVO.setDescription(reqVO.getDescription());
        floorCreateReqVO.setRemark(reqVO.getRemark());

        Long floorId = floorService.createFloor(floorCreateReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("floorId", floorId);
        result.put("floorNumber", reqVO.getFloorNumber());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> createRoom(CreateRoomReqVO reqVO) {
        // 1. 校验楼栋是否存在
        BuildDO build = buildMapper.selectById(reqVO.getBuildId());
        if (build == null || !build.getStoreId().equals(reqVO.getStoreId())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_BUILDING_NOT_EXISTS);
        }

        // 2. 校验楼层是否存在
        FloorDO floor = floorMapper.selectById(reqVO.getFloorId());
        if (floor == null || !floor.getStoreId().equals(reqVO.getStoreId()) || !floor.getBuildId().equals(reqVO.getBuildId())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_FLOOR_NOT_EXISTS);
        }

        // 3. 校验房间号是否重复
        RoomDO existingRoom = roomMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoomDO>()
                        .eq(RoomDO::getStoreId, reqVO.getStoreId())
                        .eq(RoomDO::getBuildId, reqVO.getBuildId())
                        .eq(RoomDO::getFloorId, reqVO.getFloorId())
                        .eq(RoomDO::getNum, reqVO.getRoomNo())
                        .eq(RoomDO::getDeleted, false)
                        .last("LIMIT 1"));
        if (existingRoom != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_NUMBER_EXISTS);
        }

        // 4. 创建房间
        LocalDateTime now = LocalDateTime.now();
        RoomDO room = new RoomDO();
        room.setStoreId(reqVO.getStoreId());
        room.setBuildId(reqVO.getBuildId());
        room.setFloorId(reqVO.getFloorId());
        room.setTypeId(reqVO.getTypeId());
        room.setNum(reqVO.getRoomNo());
        room.setNickNum(reqVO.getRoomNo());
        room.setName(StrUtil.isNotBlank(reqVO.getRoomName()) ? reqVO.getRoomName() : reqVO.getRoomNo());
        room.setStatus("1");
        room.setCleanState("干净房");
        room.setLiveStatus(2);
        room.setType(0);
        room.setDeleted(false);
        room.setRemark(reqVO.getRemark());
        room.setCreator("OpenAPI");
        room.setUpdater("OpenAPI");
        room.setCreateTime(now);
        room.setUpdateTime(now);

        roomMapper.insert(room);

        Map<String, Object> result = new HashMap<>();
        result.put("roomId", room.getId());
        result.put("roomNo", reqVO.getRoomNo());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> createRoomType(CreateRoomTypeReqVO reqVO) {
        // 1. 校验房型名称是否重复
        com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO existingRoomType = 
                roomTypeMapper.selectByStoreIdAndName(reqVO.getStoreId(), reqVO.getName());
        if (existingRoomType != null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_TYPE_NAME_EXISTS);
        }

        // 2. 如果传了编码，校验编码是否重复
        if (cn.hutool.core.util.StrUtil.isNotBlank(reqVO.getCode())) {
            com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO existingByCode = 
                    roomTypeMapper.selectByStoreIdAndCode(reqVO.getStoreId(), reqVO.getCode());
            if (existingByCode != null) {
                throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_ROOM_TYPE_CODE_EXISTS);
            }
        }

        // 3. 调用房型服务创建房型
        com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO roomTypeSaveReqVO = 
                new com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO();
        roomTypeSaveReqVO.setStoreId(reqVO.getStoreId());
        roomTypeSaveReqVO.setName(reqVO.getName());
        roomTypeSaveReqVO.setCode(reqVO.getCode());
        roomTypeSaveReqVO.setBedCount(reqVO.getBedCount());
        roomTypeSaveReqVO.setArea(reqVO.getArea());
        roomTypeSaveReqVO.setMaxPeople(reqVO.getMaxPeople());
        roomTypeSaveReqVO.setDescription(reqVO.getDescription());
        roomTypeSaveReqVO.setRemark(reqVO.getRemark());

        Long roomTypeId = roomTypeService.createRoomType(roomTypeSaveReqVO);

        Map<String, Object> result = new HashMap<>();
        result.put("roomTypeId", roomTypeId);
        result.put("roomTypeName", reqVO.getName());

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> deleteBuilding(DeleteBuildingReqVO reqVO) {
        // 调用楼栋服务删除（内部已包含关联楼层校验）
        buildService.deleteBuild(reqVO.getBuildingId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("buildingId", reqVO.getBuildingId());
        result.put("message", "删除成功");

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> deleteFloor(DeleteFloorReqVO reqVO) {
        // 调用楼层服务删除（内部已包含关联房间校验）
        floorService.deleteFloor(reqVO.getFloorId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("floorId", reqVO.getFloorId());
        result.put("message", "删除成功");

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> deleteRoom(DeleteRoomReqVO reqVO) {
        // 调用房间服务删除（内部已包含关联订单、设备校验）
        roomService.deleteRoom(reqVO.getRoomId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("roomId", reqVO.getRoomId());
        result.put("message", "删除成功");

        return CommonResult.success(result);
    }

    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public CommonResult<Object> deleteRoomType(DeleteRoomTypeReqVO reqVO) {
        // 调用房型服务删除（内部已包含关联房间校验）
        roomTypeService.deleteRoomType(reqVO.getRoomTypeId(), reqVO.getStoreId());

        Map<String, Object> result = new HashMap<>();
        result.put("roomTypeId", reqVO.getRoomTypeId());
        result.put("message", "删除成功");

        return CommonResult.success(result);
    }


}