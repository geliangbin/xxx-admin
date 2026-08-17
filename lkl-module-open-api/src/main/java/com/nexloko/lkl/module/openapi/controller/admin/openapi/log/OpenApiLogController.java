package com.nexloko.lkl.module.openapi.controller.admin.openapi.log;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.dal.mongo.dataobject.OpenApiLogDO;
import com.nexloko.lkl.module.openapi.service.openapilog.OpenApiLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - API日志")
@RestController
@RequestMapping("/open-api/log")
@Validated
public class OpenApiLogController {

    @Resource
    private OpenApiLogService logService;

    @GetMapping("/get")
    @Operation(summary = "获得日志详情")
    @Parameter(name = "id", description = "日志ID", required = true)
    @PreAuthorize("@ss.hasPermission('open-api:log:query')")
    public CommonResult<OpenApiLogDO> getLog(@RequestParam String id) {
        return success(logService.getLog(id));
    }

    @GetMapping("/page")
    @Operation(summary = "获得日志分页列表")
    @PreAuthorize("@ss.hasPermission('open-api:log:query')")
    public CommonResult<PageResult<OpenApiLogDO>> getLogPage(
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) String appId,
            @RequestParam(required = false) String interfacePath,
            @RequestParam(required = false) Integer resultCode,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(defaultValue = "1") Integer pageNo,
            @RequestParam(defaultValue = "10") Integer pageSize) {
        return success(logService.getLogPage(storeId, appId, interfacePath, resultCode, startTime, endTime, pageNo, pageSize));
    }

}