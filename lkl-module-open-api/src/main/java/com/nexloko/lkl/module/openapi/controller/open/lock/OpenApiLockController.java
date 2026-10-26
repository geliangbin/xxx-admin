package com.nexloko.lkl.module.openapi.controller.open.lock;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.openapi.controller.open.lock.vo.*;
import com.nexloko.lkl.module.openapi.controller.open.lock.vo.LockNotifyReqVO;
import com.nexloko.lkl.module.openapi.framework.permission.annotation.ApiLevel;
import com.nexloko.lkl.module.openapi.framework.signature.annotation.OpenApiSignature;
import com.nexloko.lkl.module.openapi.service.openapilock.OpenApiLockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;

@Tag(name = "第三方API - 门锁功能")
@RestController
@RequestMapping("/open-api/v1/lock")
@Validated
@PermitAll
public class OpenApiLockController {

    @Resource
    private OpenApiLockService lockService;

    @PostMapping("/sync-time")
    @Operation(summary = "门锁对时")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> syncTime(@RequestBody @Valid SyncTimeReqVO reqVO) {
        return lockService.syncTime(reqVO);
    }

    @PostMapping("/activate")
    @Operation(summary = "激活门锁")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> activate(@RequestBody @Valid ActivateReqVO reqVO) {
        return lockService.activate(reqVO);
    }

    @PostMapping("/open")
    @Operation(summary = "开锁")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> openLock(@RequestBody @Valid OpenLockReqVO reqVO) {
        return lockService.openLock(reqVO);
    }

    @PostMapping("/factory-reset")
    @Operation(summary = "恢复出厂设置")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> factoryReset(@RequestBody @Valid FactoryResetReqVO reqVO) {
        return lockService.factoryReset(reqVO);
    }

    @PostMapping("/password")
    @Operation(summary = "获取密码")
    @OpenApiSignature
    @ApiLevel("premium")
    public CommonResult<Object> getPassword(@RequestBody @Valid ActivateReqVO reqVO) {
        return lockService.getPassword(reqVO);
    }

    @PostMapping("/notify")
    @Operation(summary = "门锁指令结果上报")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> notifyResult(@RequestBody @Valid LockNotifyReqVO reqVO) {
        return lockService.notifyResult(reqVO);
    }

    @PostMapping("/power")
    @Operation(summary = "获取门锁电量")
    @OpenApiSignature
    @ApiLevel("basic")
    public CommonResult<Object> getPower(@RequestBody @Valid ActivateReqVO reqVO) {
        return lockService.getPower(reqVO);
    }

}