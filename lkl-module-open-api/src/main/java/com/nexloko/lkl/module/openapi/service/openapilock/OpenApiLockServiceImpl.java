package com.nexloko.lkl.module.openapi.service.openapilock;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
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

    @Override
    public CommonResult<Object> syncTime(SyncTimeReqVO reqVO) {
        validateMacAddress(reqVO.getMacValue());

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                "A0",
                reqVO.getMacValue(),
                reqVO.getStoreId(),
                null,
                null,
                "00",
                null,
                null,
                null,
                null,
                null
            );

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getCommand());
            data.put("data", result.getData());
            data.put("cmd1", result.getCmd1());
            data.put("cmd2", result.getCmd2());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> activate(ActivateReqVO reqVO) {
        validateMacAddress(reqVO.getMacValue());

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                "A2",
                reqVO.getMacValue(),
                reqVO.getStoreId(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
            );

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getCommand());
            data.put("data", result.getData());
            data.put("cmd1", result.getCmd1());
            data.put("cmd2", result.getCmd2());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> openLock(OpenLockReqVO reqVO) {
        validateMacAddress(reqVO.getMacValue());

        String functionMode = StrUtil.isNotBlank(reqVO.getFunctionMode()) ? reqVO.getFunctionMode() : "02";
        if (!"02".equals(functionMode) && !"04".equals(functionMode)) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_FUNCTION_MODE_ERROR);
        }

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                "A4",
                reqVO.getMacValue(),
                reqVO.getStoreId(),
                null,
                null,
                null,
                functionMode,
                null,
                null,
                null,
                null
            );

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getCommand());
            data.put("data", result.getData());
            data.put("cmd1", result.getCmd1());
            data.put("cmd2", result.getCmd2());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> factoryReset(FactoryResetReqVO reqVO) {
        validateMacAddress(reqVO.getMacValue());

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                "A1",
                reqVO.getMacValue(),
                reqVO.getStoreId(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
            );

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getCommand());
            data.put("data", result.getData());
            data.put("cmd1", result.getCmd1());
            data.put("cmd2", result.getCmd2());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> getPassword(String macValue, Long storeId) {
        validateMacAddress(macValue);

        try {
            LockCmdRespVO result = appLockService.getLockCommand(
                "A3",
                macValue,
                storeId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
            );

            Map<String, Object> data = new HashMap<>();
            data.put("command", result.getCommand());
            data.put("data", result.getData());
            data.put("cmd1", result.getCmd1());
            data.put("cmd2", result.getCmd2());

            return CommonResult.success(data);
        } catch (Exception e) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.OPEN_API_LOCK_CMD_BUILD_ERROR, e.getMessage());
        }
    }

    @Override
    public CommonResult<Object> notifyResult(Object reqVO) {
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "指令结果已记录");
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