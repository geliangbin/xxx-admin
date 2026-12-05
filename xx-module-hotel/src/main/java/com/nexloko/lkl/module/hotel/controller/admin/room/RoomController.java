package com.nexloko.lkl.module.hotel.controller.admin.room;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.swagger.v3.oas.annotations.Parameters;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Target;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "管理后台 - 房间")
@RestController
@RequestMapping("/hotel/room")
@Validated
@Slf4j
public class RoomController {

    @Resource
    private RoomService roomService;

    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private LockBroadcastReadService lockBroadcastReadService;

    @PostMapping("/create")
    @Operation(summary = "创建房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:create')")
    public CommonResult<Long> createRoom(@Valid @RequestBody RoomSaveReqVO createReqVO) {
        return success(roomService.createRoom(createReqVO));
    }


    @PostMapping("/checkInRoom")
    @Operation(summary = "办理入住")
    public CommonResult<Long> checkInRoom(@Valid @RequestBody RoomCheckInReqVO reqVO) {
        log.info("[checkInRoom][开始办理入住，storeId={}, roomId={}, name={}, phone={}, liveInAt={}, liveOutAt={}]",
                reqVO.getStoreId(),
                reqVO.getRoomId(),
                reqVO.getName(),
                maskPhone(reqVO.getPhone()),
                reqVO.getLiveInAt(),
                reqVO.getLiveOutAt());

        try {
            Long liveOrderId = roomService.checkInRoom(reqVO);

            log.info("[checkInRoom][办理入住成功，storeId={}, roomId={}, liveOrderId={}]",
                    reqVO.getStoreId(),
                    reqVO.getRoomId(),
                    liveOrderId);

            return success(liveOrderId);
        } catch (Exception e) {
            log.error("[checkInRoom][办理入住失败，storeId={}, roomId={}, name={}, phone={}, liveInAt={}, liveOutAt={}]",
                    reqVO.getStoreId(),
                    reqVO.getRoomId(),
                    reqVO.getName(),
                    maskPhone(reqVO.getPhone()),
                    reqVO.getLiveInAt(),
                    reqVO.getLiveOutAt(),
                    e);
            throw e;
        }
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }


    @PostMapping("/batchAdd")
    @Operation(summary = "批量创建房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:batchcreate')")
    public CommonResult<RoomBatchAddRespVO> batchAddRoom(@Valid @RequestBody RoomBatchSaveReqVO batchReqVO) {
        return success(roomService.batchAddRoom(batchReqVO));
    }


    @PutMapping("/update")
    @Operation(summary = "更新房间")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> updateRoom(@Valid @RequestBody RoomSaveReqVO updateReqVO) {
        roomService.updateRoom(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除房间")
    @Parameters({
            @Parameter(name = "id", description = "房间编号", required = true, example = "1"),
            @Parameter(name = "storeId", description = "所属门店 ID", required = true, example = "35")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:delete')")
    public CommonResult<Boolean> deleteRoom(
            @RequestParam("id") Long id,
            @RequestParam("storeId") Long storeId) {

        roomService.deleteRoom(id, storeId);
        return success(true);
    }


    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除房间")
    @Parameters({
            @Parameter(name = "ids", description = "房间编号，支持英文逗号分隔", required = true),
            @Parameter(name = "storeId", description = "所属门店 ID", required = true, example = "35")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:delete')")
    public CommonResult<Boolean> deleteRoomList(@RequestParam("ids") List<Long> ids,
                                                @RequestParam("storeId") Long storeId) {
        roomService.deleteRoomListByIds(ids, storeId);
        return success(true);
    }


    @GetMapping("/get")
    @Operation(summary = "获得房间")
    @Parameters({
            @Parameter(name = "id", description = "房间编号", required = true, example = "1024"),
            @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
    })
    public CommonResult<RoomRespVO> getRoom(@RequestParam("id") Long id,
                                            @RequestParam("storeId") Long storeId) {
        RoomDO room = roomService.getRoom(id, storeId);
        RoomRespVO response = BeanUtils.toBean(room, RoomRespVO.class);
        addLockBroadcasts(storeId, Collections.singletonList(response));
        return success(response);
    }



    @GetMapping("/list-by-store-id")
    @Operation(summary = "根据门店ID获得房间列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<RoomRespVO>> getRoomListByStoreId(@RequestParam("storeId") Long storeId) {
        List<RoomDO> list = roomService.getRoomListByStoreId(storeId);
        return success(BeanUtils.toBean(list, RoomRespVO.class));
    }

    /**
     * 根据门锁ID(deviceId)获取房间信息
     */
    @GetMapping("/getMacByDeviceId")
    @Operation(summary = "根据门锁ID获取房间信息")
    @Parameter(name = "deviceId", description = "门锁ID", required = true, example = "LOCK_10001")
    public CommonResult<RoomRespVO> getRoomLockMacByDeviceId(
            @RequestParam("deviceId")
            @NotBlank(message = "deviceId 不能为空")
            String deviceId) {

        RoomDO room = roomService.getRoomByDeviceId(deviceId);

        if (room == null) {
            // 这里你也可以改成抛业务异常
            return success(null);
        }

        RoomRespVO respVO = new RoomRespVO();
        BeanUtils.copyProperties(room, respVO);
        return success(respVO);
    }


    @GetMapping("/page")
    @Operation(summary = "获得房间分页")
    public CommonResult<PageResult<RoomRespVO>> getRoomPage(@Valid RoomPageReqVO pageReqVO) {
        PageResult<RoomDO> pageResult = roomService.getRoomPage(pageReqVO);
        PageResult<RoomRespVO> response = BeanUtils.toBean(pageResult, RoomRespVO.class);
        addLockBroadcasts(pageReqVO.getStoreId(), response.getList());
        return success(response);
    }

    @GetMapping("/lock-broadcasts")
    @Operation(summary = "批量读取房间已绑门锁的最新广播")
    public CommonResult<Map<Long, List<LockBroadcastRespVO>>> getLockBroadcasts(
            @RequestParam("storeId") Long storeId,
            @RequestParam("roomIds") @Size(min = 1, max = 200) List<Long> roomIds) {
        List<RoomRespVO> targets = roomService.getBoundLockTargets(storeId, roomIds);
        addLockBroadcasts(storeId, targets);
        Map<Long, List<LockBroadcastRespVO>> result = new HashMap<>();
        for (RoomRespVO row : targets) {
            if (row.getLockBroadcast() != null) {
                result.computeIfAbsent(row.getId(), key -> new ArrayList<>()).add(row.getLockBroadcast());
            }
        }
        return success(result);
    }

    private void addLockBroadcasts(Long storeId, List<RoomRespVO> rooms) {
        if (rooms == null || rooms.isEmpty()) {
            return;
        }
        Set<Long> deviceIds = new HashSet<>();
        Set<String> deviceMacs = new HashSet<>();
        Set<Long> roomIds = new HashSet<>();
        for (RoomRespVO room : rooms) {
            if (room == null) {
                continue;
            }
            if (room.getMasterLockDeviceId() != null) {
                deviceIds.add(room.getMasterLockDeviceId());
                roomIds.add(room.getId());
            }
            String mac = DeviceMapper.normalizeMac(room.getMasterLockDeviceMac());
            if (mac != null && !mac.isEmpty()) {
                deviceMacs.add(mac);
                roomIds.add(room.getId());
            }
        }
        if (deviceIds.isEmpty() && deviceMacs.isEmpty()) {
            return;
        }
        Map<Long, Map<String, RoomDeviceBindDO>> bindsByRoom = new HashMap<>();
        if (!roomIds.isEmpty()) {
            var query = new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .in(RoomDeviceBindDO::getRoomId, roomIds)
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .eq(RoomDeviceBindDO::getDeviceType, DeviceTypeEnum.DOOR_LOCK.getType())
                    .and(scope -> scope.eq(RoomDeviceBindDO::getStoreId, storeId).or().isNull(RoomDeviceBindDO::getStoreId))
                    .orderByDesc(RoomDeviceBindDO::getId);
            for (RoomDeviceBindDO bind : roomDeviceBindMapper.selectList(query)) {
                bindsByRoom.computeIfAbsent(bind.getRoomId(), ignored -> new HashMap<>())
                        .putIfAbsent(DeviceMapper.normalizeMac(bind.getDeviceMac()), bind);
            }
        }
        Map<Long, DeviceDO> byId = new HashMap<>();
        Map<String, DeviceDO> byMac = new HashMap<>();
        for (DeviceDO device : deviceMapper.selectActiveByIdsOrMacs(deviceIds, deviceMacs)) {
            byId.put(device.getId(), device);
            String mac = DeviceMapper.normalizeMac(device.getDeviceMac());
            if (mac != null && !mac.isEmpty()) {
                byMac.put(mac, device);
            }
        }
        Map<RoomRespVO, Target> byRoom = new IdentityHashMap<>();
        for (RoomRespVO room : rooms) {
            if (room == null) {
                continue;
            }
            String mac = DeviceMapper.normalizeMac(room.getMasterLockDeviceMac());
            DeviceDO device = byId.get(room.getMasterLockDeviceId());
            if (device == null || (mac != null && !mac.equals(DeviceMapper.normalizeMac(device.getDeviceMac())))) {
                device = byMac.get(mac);
            }
            String lockMac = mac == null && device != null ? DeviceMapper.normalizeMac(device.getDeviceMac()) : mac;
            RoomDeviceBindDO bind = bindsByRoom.getOrDefault(room.getId(), Collections.emptyMap()).get(lockMac);
            byRoom.put(room, new Target(storeId, room.getId(), room.getNum(), room.getNickNum(), bind, device));
        }
        var latest = lockBroadcastReadService.latest(byRoom.values());
        byRoom.forEach((room, target) ->
                room.setLockBroadcast(LockBroadcastRespVO.fromLatest(target.device(), latest.get(target))));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出房间 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomExcel(@Valid RoomPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomDO> list = roomService.getRoomPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "房间.xls", "数据", RoomRespVO.class,
                        BeanUtils.toBean(list, RoomRespVO.class));
    }

    @GetMapping("/download-template")
    @Operation(summary = "下载房间导入模板")
    public void downloadTemplate(HttpServletResponse response) throws Exception {
        List<RoomImportExcelVO> list = new ArrayList<>();

        // 示例数据1
        RoomImportExcelVO example1 = new RoomImportExcelVO();
        example1.setStoreName("南山汉庭酒店");
        example1.setBuildName("1栋");
        example1.setFloorName("1楼");
        example1.setTypeName("单人间");
        example1.setNum("101");
        example1.setNickNum("101房");
        example1.setDeviceId("123456");
        list.add(example1);

        // 示例数据2
        RoomImportExcelVO example2 = new RoomImportExcelVO();
        example2.setStoreName("南山汉庭酒店");
        example2.setBuildName("1栋");
        example2.setFloorName("1楼");
        example2.setTypeName("单人间");
        example2.setNum("102");
        example2.setNickNum("102房");
        example2.setDeviceId("123456");
        list.add(example2);

        ExcelUtils.write(response, "房间导入模板.xlsx", "房间数据", RoomImportExcelVO.class, list);
    }

    @PostMapping("/import")
    @Operation(summary = "导入房间")
    @Parameters({
            @Parameter(name = "file", description = "Excel 文件", required = true),
            @Parameter(name = "storeId", description = "所属门店ID", required = true, example = "1"),
            @Parameter(name = "updateSupport", description = "是否支持更新，默认为 false", example = "true")
    })
    @PreAuthorize("@ss.hasPermission('hotel:room:import')")
    public CommonResult<String> importExcel(@RequestParam("file") MultipartFile file,
                                            @RequestParam("storeId") Long storeId,
                                            @RequestParam(value = "updateSupport", required = false, defaultValue = "false") Boolean updateSupport) throws Exception {
        List<RoomImportExcelVO> list = ExcelUtils.read(file, RoomImportExcelVO.class);
        String result = roomService.importRoomList(list, storeId, updateSupport);
        return success(result);
    }


    @GetMapping("/status-list-by-store-id")
    @Operation(summary = "根据门店ID获得房态列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<RoomStatusRespVO>> getRoomStatusListByStoreId(@RequestParam("storeId") Long storeId) {
        return success(roomService.getRoomStatusListByStoreId(storeId));
    }

    @GetMapping("/status-page")
    @Operation(summary = "分页查询房态列表")
    public CommonResult<PageResult<RoomStatusRespVO>> getRoomStatusPage(@Valid RoomStatusPageReqVO pageReqVO) {
        return success(roomService.getRoomStatusPage(pageReqVO));
    }

    /**
     * 仅供 PC 房态卡片页面使用：返回当前门店符合筛选条件的全部房间。
     *
     * 注意：
     * 1. 服务层复用原分页接口的筛选规则、门店权限校验与批量状态组装；
     * 2. -1 只能由服务端在 @Valid 参数校验通过后设置，客户端不必传递分页参数；
     * 3. 原 /status-page 和小程序 /app-api/hotel/room/page 均不做修改。
     */
    @GetMapping("/status-all")
    @Operation(summary = "PC 房态管理 - 查询当前门店全部房间（无分页）")
    public CommonResult<List<RoomStatusRespVO>> getRoomStatusAll(@Valid RoomStatusPageReqVO reqVO) {
        reqVO.setPageNo(1);
        reqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        return success(roomService.getRoomStatusPage(reqVO).getList());
    }

    /**
     * 根据设备ID全局查询绑定房间
     *
     * 注意：
     * 1. 这里不接收 storeId
     * 2. 后端不能按当前门店查
     * 3. 必须按 device_id 全局查询
     */
    @GetMapping("/get-by-device-id")
    @Operation(summary = "根据设备ID全局查询已绑定房间")
    @Parameter(name = "deviceId", description = "设备ID / 门锁ID", required = true, example = "LOCK001")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<RoomDeviceBindInfoRespVO> getByDeviceId(
            @RequestParam("deviceId") @NotBlank(message = "设备ID不能为空") String deviceId) {
        return success(roomService.getDeviceBindInfoByDeviceId(deviceId));
    }


    @GetMapping("/get-by-device-mac")
    @Operation(summary = "根据设备MAC全局查询已绑定房间")
    @Parameter(name = "deviceMac", description = "设备MAC / 门锁MAC", required = true, example = "C51EFC2C8902")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<RoomDeviceBindInfoRespVO> getByDeviceMac(
            @RequestParam("deviceMac") @NotBlank(message = "设备MAC不能为空") String deviceMac) {
        return success(roomService.getDeviceBindInfoByDeviceId(deviceMac));
    }

    /**
     * 房间绑定设备
     */
    @PutMapping("/bind-device")
    @Operation(summary = "房间绑定设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> bindDevice(@Valid @RequestBody RoomBindDeviceReqVO reqVO) {
        roomService.bindDevice(reqVO);
        return success(true);
    }

    /**
     * 房间解绑设备
     */
    @PutMapping("/unbind-device")
    @Operation(summary = "房间解绑设备")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> unbindDevice(@Valid @RequestBody RoomUnbindDeviceReqVO reqVO) {
        roomService.unbindDevice(reqVO);
        return success(true);
    }

    @GetMapping("/global-bound-device-list")
    @Operation(summary = "查询全局已绑定设备列表")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<List<RoomDeviceBindInfoRespVO>> getGlobalBoundDeviceList() {
        return success(roomService.getGlobalBoundDeviceList());
    }

    @GetMapping("/device/bind-stat")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    @Operation(summary = "按设备类型统计房间绑定情况（已绑定/未绑定房间列表）")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<DeviceBindStatRespVO>> getDeviceBindStat(@RequestParam("storeId") Long storeId) {
        return success(roomService.getDeviceBindStat(storeId));
    }

    @PostMapping("/cleaned")
    @Operation(summary = "切换房间清洁状态")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> cleaned(@Valid @RequestBody RoomCleanedReqVO reqVO) {
        roomService.cleaned(reqVO);
        return success(true);
    }

}
