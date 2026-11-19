package com.nexloko.lkl.module.hotel.controller.admin.log;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogExportVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogWindowRespVO;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.LOCK_PARAM_ERROR;

@RestController
@RequestMapping("/lock/log")
@Validated
public class UnifiedLockLogController {

    private static final int EXPORT_LIMIT = 10_000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    @Resource
    private UnifiedLockLogService lockLogs;

    @GetMapping("/unified-page")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<PageResult<UnifiedLockLogRespVO>> page(@Valid UnifiedLockLogPageReqVO request) {
        // Keep the established route usable during rolling upgrades. Older clients
        // receive the normal page; count-only requests reuse the exact same policy.
        if (Boolean.TRUE.equals(request.getCountOnly())) {
            return success(new PageResult<>(List.of(), lockLogs.count(request)));
        }
        return success(lockLogs.page(request, 0));
    }

    @GetMapping("/unified-window")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<UnifiedLockLogWindowRespVO> window(@Valid UnifiedLockLogPageReqVO request) {
        return success(lockLogs.window(request));
    }

    @GetMapping("/unified-count")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<Long> count(@Valid UnifiedLockLogPageReqVO request) {
        return success(lockLogs.count(request));
    }

    @GetMapping("/unified-export-excel")
    @PreAuthorize("@ss.hasPermission('lock:log:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void export(@Valid UnifiedLockLogPageReqVO request, HttpServletResponse response) throws IOException {
        request.setPageSize(PageParam.PAGE_SIZE_NONE);
        PageResult<UnifiedLockLogRespVO> page = lockLogs.page(request, EXPORT_LIMIT);
        if (page.getTotal() > EXPORT_LIMIT) {
            throw exception(LOCK_PARAM_ERROR, "本次导出超过 10000 行，请缩小时间或门店范围");
        }
        List<UnifiedLockLogExportVO> rows = new ArrayList<>();
        for (UnifiedLockLogRespVO group : page.getList()) {
            if ("BROADCAST".equals(group.getLogKind())) {
                rows.add(exportRow(group, null, "广播"));
            } else {
                if (group.getSend() != null) rows.add(exportRow(group, group.getSend(), "下发"));
                if (group.getReply() != null) rows.add(exportRow(group, group.getReply(), "上报"));
                if (group.getAdditionalReplies() != null) {
                    for (var reply : group.getAdditionalReplies()) rows.add(exportRow(group, reply, "上报"));
                }
            }
            if (rows.size() > EXPORT_LIMIT) {
                throw exception(LOCK_PARAM_ERROR, "本次导出超过 10000 行，请缩小时间或门店范围");
            }
        }
        ExcelUtils.write(response, "门锁日志.xlsx", "门锁日志", UnifiedLockLogExportVO.class, rows);
    }

    private UnifiedLockLogExportVO exportRow(UnifiedLockLogRespVO group, UnifiedLockLogRespVO.Frame frame,
                                              String direction) {
        UnifiedLockLogExportVO row = new UnifiedLockLogExportVO();
        row.setDirection(direction);
        row.setMongoId(group.getId());
        row.setStoreId(group.getStoreId());
        row.setRoom(group.getRoom());
        row.setDeviceMac(group.getDeviceMac());
        row.setSourceClient(switch (Objects.toString(group.getSourceClient(), "")) {
            case "B" -> "B端";
            case "C" -> "C端";
            case "PC" -> "PC端";
            default -> "来源未知";
        });
        row.setTransport(switch (Objects.toString(group.getTransport(), "")) {
            case "BLE" -> "蓝牙直连";
            case "GATEWAY" -> "网关";
            default -> group.getTransport();
        });
        var at = frame == null ? group.getObservedAt() : frame.getObservedAt();
        row.setObservedAt(at == null ? null : TIME.format(at));
        if (frame == null) {
            row.setRawHex(group.getRawHex());
            row.setEntrypoint(group.getEntrypoint());
            row.setScanSessionId(group.getScanSessionId());
            row.setProtocol(group.getProtocol());
            row.setFirmware(group.getFirmware());
            row.setHardware(group.getHardware());
            row.setPower(group.getPower());
            row.setRssi(group.getRssi());
        } else {
            row.setMessageId(frame.getMessageId());
            row.setCommandCode(Objects.toString(frame.getCommandCode(), frame.getCmd()));
            row.setCommandName(frame.getCommandName());
            row.setResultName(frame.getResultName());
            row.setResultCode(frame.getResultCode());
            row.setRawHex(frame.getRawHex());
            row.setEntrypoint(frame.getEntrypoint());
            row.setExchangeId(group.getExchangeId());
            row.setPairStatus(switch (Objects.toString(group.getPairStatus(), "")) {
                case "PAIRED" -> "已配对";
                case "NO_REPLY" -> "未回包";
                case "UNMATCHED_REPLY" -> "独立回包";
                default -> null;
            });
        }
        return row;
    }
}
