package com.nexloko.lkl.module.openapi.service.openapilock;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.app.lock.AppLockService;
import com.nexloko.lkl.module.openapi.controller.open.lock.vo.*;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

@Service
public class OpenApiLockServiceImpl implements OpenApiLockService {

    @Resource
    private AppLockService appLockService;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private DeviceMapper deviceMapper;

    /**
     * 根据roomId获取门锁mac地址
     * 
     * @param roomId
     * @return
     */
    private String getMacByRoomId(Long roomId) {
        if (roomId == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_MAC_EMPTY);
        }
        RoomDO room = roomMapper.selectById(roomId);
        if (room == null || room.getDeleted()) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_ROOM_NOT_EXISTS);
        }
        RoomDeviceBindDO roomDeviceBindDO = roomDeviceBindMapper.selectDevcieByRoomId(room.getStoreId(), room.getId(),
                "MASTER_LOCK");
        if (roomDeviceBindDO == null || StrUtil.isBlank(roomDeviceBindDO.getDeviceMac())) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_ROOM_NOT_EXISTS);
        }
        String mac = roomDeviceBindDO.getDeviceMac();
        if (StrUtil.isBlank(mac)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_MAC_EMPTY);
        }
        return mac;
    }

    /**
     * 根据storeId获取storeCode
     * 
     * @param storeId
     * @return
     */
    private String getStoreCodeByStoreId(Long storeId) {
        if (storeId == null) {
            return null;
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            return null;
        }
        return store.getCode();
    }

    @Override
    public CommonResult<Object> syncTime(SyncTimeReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        validateMacAddress(macValue);

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                    "A0",
                    macValue,
                    reqVO.getStoreId(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    LockLogPlatformConstants.PLATFORM_OPEN_API);

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getData());
            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> activate(ActivateReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        validateMacAddress(macValue);
        // 激活需要 storeCode
        String storeCode = getStoreCodeByStoreId(reqVO.getStoreId());

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                    "A2",
                    macValue,
                    reqVO.getStoreId(),
                    storeCode,
                    null,
                    storeCode,
                    "09",
                    null,
                    null,
                    null,
                    null,
                    LockLogPlatformConstants.PLATFORM_OPEN_API);

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getData());
            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> openLock(OpenLockReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        validateMacAddress(macValue);
        // 开锁需要 baseIdCustomer
        String storeCode = getStoreCodeByStoreId(reqVO.getStoreId());

        String functionMode = StrUtil.isNotBlank(reqVO.getFunctionMode()) ? reqVO.getFunctionMode() : "02";
        if (!"01".equals(functionMode) && !"02".equals(functionMode)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_FUNCTION_MODE_ERROR);
        }

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                    "A4",
                    macValue,
                    reqVO.getStoreId(),
                    storeCode,
                    null,
                    null,
                    functionMode,
                    null,
                    null,
                    null,
                    null,
                    LockLogPlatformConstants.PLATFORM_OPEN_API);

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getData());
            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> factoryReset(FactoryResetReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        validateMacAddress(macValue);

        try {
            String storeCode = getStoreCodeByStoreId(reqVO.getStoreId());
            LockCmdRespVO result = appLockService.getLockCommand(
                    "A1",
                    macValue,
                    reqVO.getStoreId(),
                    storeCode,
                    null,
                    null,
                    "0A",
                    null,
                    null,
                    null,
                    null,
                    LockLogPlatformConstants.PLATFORM_OPEN_API);

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getData());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> getPassword(ActivateReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        validateMacAddress(macValue);

        Integer validMinutes = reqVO.getValidMinutes();
        Integer validSeconds = (validMinutes != null && validMinutes > 0) ? validMinutes * 60 : null;

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                    "PWD",
                    macValue,
                    reqVO.getStoreId(),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    validSeconds,
                    LockLogPlatformConstants.PLATFORM_OPEN_API);

            Map<String, String> data = new HashMap<>();
            data.put("password", result.getPassword());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> notifyResult(LockNotifyReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());
        String storeCode = getStoreCodeByStoreId(reqVO.getStoreId());

        appLockService.reportLockReply(
                reqVO.getRoomId(),
                reqVO.getStoreId(),
                storeCode,
                macValue,
                null, // phone
                reqVO.getContent(),
                LockLogPlatformConstants.PLATFORM_OPEN_API);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "指令结果已记录");
        return CommonResult.success(result);
    }

    @Override
    public CommonResult<Object> getPower(ActivateReqVO reqVO) {
        String macValue = getMacByRoomId(reqVO.getRoomId());

        DeviceDO device = deviceMapper.selectByDeviceMac(macValue);
        if (device == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_NOT_BOUND);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("power", device.getPower());
        return CommonResult.success(result);
    }

    private void validateMacAddress(String macValue) {
        if (StrUtil.isBlank(macValue)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_MAC_EMPTY);
        }
        if (!macValue.matches("^[0-9A-Fa-f]{12}$")) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_MAC_FORMAT_ERROR);
        }
    }

}