package com.nexloko.lkl.module.hotel.controller.admin.operationlog;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import cn.idev.excel.FastExcelFactory;
import com.nexloko.lkl.framework.common.util.http.HttpUtils;
import com.nexloko.lkl.framework.excel.core.handler.ColumnWidthMatchStyleStrategy;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogExportRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogPageRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationTypeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.operationlog.OperationLogDO;
import com.nexloko.lkl.module.hotel.enums.OperationType;
import com.nexloko.lkl.module.hotel.service.operationlog.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 入住订单操作日志")
@RestController
@RequestMapping("/hotel/operation-log")
@Validated
public class OperationLogController {

    private static final long MAX_EXPORT_ROWS = 20000L;

    @Resource
    private OperationLogService operationLogService;

    /**
     * 创建入住订单操作日志
     *
     * 前端请求体需要携带 storeId。
     * 后端会根据 storeId 校验 orderId 是否属于当前门店。
     */
    @PostMapping("/create")
    @Operation(summary = "创建入住订单操作日志")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:create')")
    public CommonResult<Long> createOperationLog(@Valid @RequestBody OperationLogSaveReqVO createReqVO) {
        return success(operationLogService.createOperationLog(createReqVO));
    }

    /**
     * 更新入住订单操作日志
     *
     * 前端请求体需要携带 storeId。
     * 后端会根据 storeId 校验这条日志是否属于当前门店。
     */
    @PutMapping("/update")
    @Operation(summary = "更新入住订单操作日志")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:update')")
    public CommonResult<Boolean> updateOperationLog(@Valid @RequestBody OperationLogSaveReqVO updateReqVO) {
        operationLogService.updateOperationLog(updateReqVO);
        return success(true);
    }

    /**
     * 删除入住订单操作日志
     *
     * 删除也接收 storeId，避免跨门店删除数据。
     *
     * 请求示例：
     * DELETE /hotel/operation-log/delete?id=1&storeId=2
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除入住订单操作日志")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:delete')")
    public CommonResult<Boolean> deleteOperationLog(@RequestParam("id") Long id,
                                                    @RequestParam(value = "storeId", required = false) Long storeId) {
        operationLogService.deleteOperationLog(id, storeId);
        return success(true);
    }

    /**
     * 批量删除入住订单操作日志
     *
     * 请求示例：
     * DELETE /hotel/operation-log/delete-list?ids=1,2,3&storeId=2
     */
    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除入住订单操作日志")
    @Parameter(name = "ids", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:delete')")
    public CommonResult<Boolean> deleteOperationLogList(@RequestParam("ids") List<Long> ids,
                                                        @RequestParam(value = "storeId", required = false) Long storeId) {
        operationLogService.deleteOperationLogListByIds(ids, storeId);
        return success(true);
    }

    /**
     * 获得入住订单操作日志
     *
     * 详情也接收 storeId，避免跨门店查看。
     *
     * 请求示例：
     * GET /hotel/operation-log/get?id=1&storeId=2
     */
    @GetMapping("/get")
    @Operation(summary = "获得入住订单操作日志")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:query')")
    public CommonResult<OperationLogRespVO> getOperationLog(@RequestParam("id") Long id,
                                                            @RequestParam(value = "storeId", required = false) Long storeId) {
        OperationLogDO operationLog = operationLogService.getOperationLog(id, storeId);
        OperationLogRespVO respVO = BeanUtils.toBean(operationLog, OperationLogRespVO.class);
        OperationType operationType = OperationType.resolveForLog(
                respVO.getOperationType(), respVO.getOperationDesc(),
                respVO.getOperatorName(), respVO.getCreator());
        if (operationType != null) {
            respVO.setOperationType(operationType.getCode());
            respVO.setOperationTypeName(operationType.getName());
            respVO.setOperationTypeCategory(operationType.getCategory());
            respVO.setOperationTypeTagType(operationType.getTagType());
        }
        return success(respVO);
    }

    /**
     * 获得全部入住订单操作类型。
     *
     * <p>前端下拉框和标签样式统一读取该接口，避免页面硬编码多套类型。</p>
     */
    @GetMapping("/type-list")
    @Operation(summary = "获得入住订单操作类型列表")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:query')")
    public CommonResult<List<OperationTypeRespVO>> getOperationTypeList() {
        return success(operationLogService.getOperationTypeList());
    }

    /**
     * 获得入住订单操作日志分页
     *
     * 前端请求示例：
     * GET /hotel/operation-log/page?pageNo=1&pageSize=10&storeId=2
     *
     * 最终 SQL 应该出现：
     * AND t1.store_id = ?
     */
    @GetMapping("/page")
    @Operation(summary = "获得入住订单操作日志分页")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:query')")
    public CommonResult<PageResult<OperationLogPageRespVO>> getOperationLogPage(@Valid OperationLogPageReqVO pageReqVO) {
        return success(operationLogService.getOperationLogPage(pageReqVO));
    }

    /**
     * 导出入住订单操作日志 Excel
     *
     * 导出也必须携带 storeId。
     */
    @GetMapping("/export-excel")
    @Operation(summary = "导出入住订单操作日志 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:operation-log:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportOperationLogExcel(@Valid OperationLogPageReqVO pageReqVO,
                                        HttpServletResponse response) throws IOException {
        // 先检查规模，避免 -1 全量查询导致内存压力。且必须在写响应流前校验权限和数据。
        pageReqVO.setPageNo(1);
        pageReqVO.setPageSize(1);
        PageResult<OperationLogPageRespVO> preview = operationLogService.getOperationLogPage(pageReqVO);
        if (preview.getTotal() > MAX_EXPORT_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "导出记录超过 " + MAX_EXPORT_ROWS + " 条，请先通过订单ID或操作类型缩小范围");
        }

        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<OperationLogPageRespVO> rows = operationLogService.getOperationLogPage(pageReqVO).getList();
        // 与首轮计数之间可能新增日志；二次检查避免竞态下出现意外超量。
        if (rows.size() > MAX_EXPORT_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "导出记录超过 " + MAX_EXPORT_ROWS + " 条，请缩小筛选范围");
        }
        List<OperationLogExportRespVO> exportRows = rows.stream()
                .map(OperationLogExportRespVO::from).collect(Collectors.toList());

        // 先在临时文件中生成有效 XLSX，成功后再写 Servlet 响应；避免损坏的半截 Excel。
        Path tempFile = Files.createTempFile("hotel-operation-log-", ".xlsx");
        try {
            try (OutputStream output = Files.newOutputStream(tempFile)) {
                FastExcelFactory.write(output, OperationLogExportRespVO.class)
                        .autoCloseStream(false)
                        .registerWriteHandler(new ColumnWidthMatchStyleStrategy())
                        .sheet("数据").doWrite(exportRows);
            }
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setHeader("Content-Disposition", "attachment;filename=" +
                    HttpUtils.encodeUtf8("入住订单操作日志.xlsx"));
            response.setContentLengthLong(Files.size(tempFile));
            Files.copy(tempFile, response.getOutputStream());
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }

}