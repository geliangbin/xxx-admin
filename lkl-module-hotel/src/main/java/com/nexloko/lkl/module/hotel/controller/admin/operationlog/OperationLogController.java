package com.nexloko.lkl.module.hotel.controller.admin.operationlog;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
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
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 入住订单操作日志")
@RestController
@RequestMapping("/hotel/operation-log")
@Validated
public class OperationLogController {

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
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<OperationLogPageRespVO> list = operationLogService.getOperationLogPage(pageReqVO).getList();
        ExcelUtils.write(response, "入住订单操作日志.xls", "数据", OperationLogPageRespVO.class, list);
    }

}