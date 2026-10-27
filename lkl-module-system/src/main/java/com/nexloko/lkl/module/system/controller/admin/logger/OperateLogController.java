package com.nexloko.lkl.module.system.controller.admin.logger;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.security.core.service.SecurityFrameworkService;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogStoreScope;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import javax.servlet.http.HttpServletRequest;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.framework.translate.core.TranslateUtils;
import com.nexloko.lkl.module.system.controller.admin.logger.vo.operatelog.OperateLogPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.logger.vo.operatelog.OperateLogRespVO;
import com.nexloko.lkl.module.system.dal.dataobject.logger.OperateLogDO;
import com.nexloko.lkl.module.system.service.logger.OperateLogService;
import com.fhs.core.trans.anno.TransMethodResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 操作日志")
@RestController
@RequestMapping("/system/operate-log")
@Validated
public class OperateLogController {

    @Resource
    private OperateLogService operateLogService;

    @Autowired(required = false)
    private OperateLogStoreScope storeScope;

    @Resource
    private SecurityFrameworkService securityFrameworkService;

    /** No legacy missing-scope fallback: allow platform audits only with explicit permission. */
    private boolean requireGlobalPermission(String scopeType) {
        if (!"GLOBAL".equals(scopeType)) {
            if (scopeType != null && !"STORE".equals(scopeType)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的日志查看范围");
            }
            return false;
        }
        if (!securityFrameworkService.hasPermission("system:operate-log:global-query")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看平台级操作日志");
        }
        return true;
    }

    /** Store header is an untrusted selection: every read is checked against server-side authorization. */
    private Long requireAuthorizedStoreId() {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "缺少门店请求上下文");
        String storeHeader = request.getHeader("X-Store-Id");
        if (storeHeader == null || storeHeader.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先选择顶部门店");
        }
        Long storeId;
        try {
            storeId = Long.parseLong(storeHeader.trim());
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效门店编号");
        }
        if (storeId <= 0 || storeScope == null || !storeScope.hasStorePermission(storeId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看当前门店的操作日志");
        }
        return storeId;
    }

    @GetMapping("/get")
    @Operation(summary = "查看操作日志")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('system:operate-log:query')")
    public CommonResult<OperateLogRespVO> getOperateLog(@RequestParam("id") Long id,
                                                           @RequestParam(value = "scopeType", defaultValue = "STORE") String scopeType) {
        boolean global = requireGlobalPermission(scopeType);
        OperateLogDO operateLog = operateLogService.getOperateLog(id, global ? null : requireAuthorizedStoreId(), global);
        return success(BeanUtils.toBean(operateLog, OperateLogRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "查看操作日志分页列表")
    @PreAuthorize("@ss.hasPermission('system:operate-log:query')")
    @TransMethodResult
    public CommonResult<PageResult<OperateLogRespVO>> pageOperateLog(@Valid OperateLogPageReqVO pageReqVO) {
        boolean global = requireGlobalPermission(pageReqVO.getScopeType());
        pageReqVO.setScopeType(global ? "GLOBAL" : "STORE");
        pageReqVO.setStoreId(global ? null : requireAuthorizedStoreId());
        PageResult<OperateLogDO> pageResult = operateLogService.getOperateLogPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, OperateLogRespVO.class));
    }

    @Operation(summary = "导出操作日志")
    @GetMapping("/export-excel")
    @PreAuthorize("@ss.hasPermission('system:operate-log:export')")
    @TransMethodResult
    @ApiAccessLog(operateType = EXPORT)
    public void exportOperateLog(HttpServletResponse response, @Valid OperateLogPageReqVO exportReqVO) throws IOException {
        boolean global = requireGlobalPermission(exportReqVO.getScopeType());
        exportReqVO.setScopeType(global ? "GLOBAL" : "STORE");
        exportReqVO.setStoreId(global ? null : requireAuthorizedStoreId());
        exportReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<OperateLogDO> list = operateLogService.getOperateLogPage(exportReqVO).getList();
        ExcelUtils.write(response, "操作日志.xls", "数据列表", OperateLogRespVO.class,
                TranslateUtils.translate(BeanUtils.toBean(list, OperateLogRespVO.class)));
    }

}
