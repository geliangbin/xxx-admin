package com.nexloko.lkl.module.openapi.controller.admin.openapiapp;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo.*;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.service.openapiapp.OpenApiAppService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

@Tag(name = "管理后台 - 第三方应用管理")
@RestController
@RequestMapping("/open-api/app")
@Validated
public class OpenApiAppController {

    @Resource
    private OpenApiAppService openApiAppService;

    @PostMapping("/create")
    @Operation(summary = "创建第三方应用")
    @PreAuthorize("@ss.hasPermission('open-api:app:create')")
    public CommonResult<Long> createApp(@Valid @RequestBody OpenApiAppCreateReqVO createReqVO) {
        return CommonResult.success(openApiAppService.createApp(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新第三方应用")
    @PreAuthorize("@ss.hasPermission('open-api:app:update')")
    public CommonResult<Boolean> updateApp(@Valid @RequestBody OpenApiAppUpdateReqVO updateReqVO) {
        openApiAppService.updateApp(updateReqVO);
        return CommonResult.success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除第三方应用")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('open-api:app:delete')")
    public CommonResult<Boolean> deleteApp(@RequestParam("id") Long id) {
        openApiAppService.deleteApp(id);
        return CommonResult.success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获取应用详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('open-api:app:query')")
    public CommonResult<OpenApiAppRespVO> getApp(@RequestParam("id") Long id) {
        OpenApiAppDO app = openApiAppService.getApp(id);
        return CommonResult.success(BeanUtils.toBean(app, OpenApiAppRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获取应用分页列表")
    @PreAuthorize("@ss.hasPermission('open-api:app:query')")
    public CommonResult<PageResult<OpenApiAppRespVO>> getAppPage(@Valid OpenApiAppPageReqVO pageReqVO) {
        PageResult<OpenApiAppDO> pageResult = openApiAppService.getAppPage(pageReqVO);
        return CommonResult.success(BeanUtils.toBean(pageResult, OpenApiAppRespVO.class));
    }

    @PutMapping("/reset-secret")
    @Operation(summary = "重置应用密钥")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('open-api:app:update')")
    public CommonResult<OpenApiAppResetSecretRespVO> resetAppSecret(@RequestParam("id") Long id) {
        return CommonResult.success(openApiAppService.resetAppSecret(id));
    }

    @PutMapping("/update-status")
    @Operation(summary = "更新应用状态")
    @PreAuthorize("@ss.hasPermission('open-api:app:update')")
    public CommonResult<Boolean> updateAppStatus(@Valid @RequestBody OpenApiAppUpdateStatusReqVO statusReqVO) {
        openApiAppService.updateAppStatus(statusReqVO);
        return CommonResult.success(true);
    }

    @GetMapping("/check-store-has-app")
    @Operation(summary = "检查门店是否已有应用")
    @Parameter(name = "storeId", description = "门店ID", required = true)
    @PreAuthorize("@ss.hasPermission('open-api:app:query')")
    public CommonResult<Boolean> checkStoreHasApp(@RequestParam("storeId") Long storeId) {
        return CommonResult.success(openApiAppService.checkStoreHasApp(storeId));
    }

}