package com.nexloko.lkl.module.hotel.controller.admin.log;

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

import com.nexloko.lkl.module.hotel.controller.admin.log.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.service.log.LogService;

@Tag(name = "管理后台 - 日志记录")
@RestController
@RequestMapping("/lock/log")
@Validated
public class LogController {

    @Resource
    private LogService logService;

    @PostMapping("/create")
    @Operation(summary = "创建日志记录")
    @PreAuthorize("@ss.hasPermission('lock:log:create')")
    public CommonResult<Long> createLog(@Valid @RequestBody LogSaveReqVO createReqVO) {
        return success(logService.createLog(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新日志记录")
    @PreAuthorize("@ss.hasPermission('lock:log:update')")
    public CommonResult<Boolean> updateLog(@Valid @RequestBody LogSaveReqVO updateReqVO) {
        logService.updateLog(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除日志记录")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('lock:log:delete')")
    public CommonResult<Boolean> deleteLog(@RequestParam("id") Long id) {
        logService.deleteLog(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除日志记录")
                @PreAuthorize("@ss.hasPermission('lock:log:delete')")
    public CommonResult<Boolean> deleteLogList(@RequestParam("ids") List<Long> ids) {
        logService.deleteLogListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得日志记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<LogRespVO> getLog(@RequestParam("id") Long id) {
        LogDO log = logService.getLog(id);
        return success(BeanUtils.toBean(log, LogRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得日志记录分页")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<PageResult<LogRespVO>> getLogPage(@Valid LogPageReqVO pageReqVO) {
        PageResult<LogDO> pageResult = logService.getLogPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, LogRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出日志记录 Excel")
    @PreAuthorize("@ss.hasPermission('lock:log:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportLogExcel(@Valid LogPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<LogDO> list = logService.getLogPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "日志记录.xls", "数据", LogRespVO.class,
                        BeanUtils.toBean(list, LogRespVO.class));
    }

}