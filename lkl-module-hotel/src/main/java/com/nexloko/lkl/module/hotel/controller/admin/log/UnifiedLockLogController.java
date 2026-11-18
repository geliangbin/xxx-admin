package com.nexloko.lkl.module.hotel.controller.admin.log;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogExportVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.LOCK_PARAM_ERROR;

@RestController
@RequestMapping("/lock/log")
@Validated
public class UnifiedLockLogController {

    private static final int EXPORT_LIMIT = 10_000;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private UnifiedLockLogService lockLogs;

    @GetMapping("/unified-page")
    @PreAuthorize("@ss.hasPermission('lock:log:query')")
    public CommonResult<PageResult<UnifiedLockLogRespVO>> page(@Valid UnifiedLockLogPageReqVO request) {
        return success(lockLogs.page(request, 0));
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
        ExcelUtils.write(response, "门锁日志.xlsx", "门锁日志", UnifiedLockLogExportVO.class,
                page.getList().stream().map(this::exportRow).toList());
    }

    private UnifiedLockLogExportVO exportRow(UnifiedLockLogRespVO value) {
        UnifiedLockLogExportVO row = new UnifiedLockLogExportVO();
        row.setStoreId(value.getStoreId());
        row.setRoom(value.getRoom());
        row.setDeviceMac(value.getDeviceMac());
        row.setLogKind("BROADCAST".equals(value.getLogKind()) ? "广播" : "指令交互");
        row.setSourceClient(switch (value.getSourceClient()) {
            case "B" -> "B端";
            case "C" -> "C端";
            case "PC" -> "PC端";
            default -> "来源未知";
        });
        row.setTransport(value.getTransport());
        row.setObservedAt(format(value.getObservedAt()));
        row.setExchangeId(value.getExchangeId());
        row.setPairStatus(value.getPairStatus());
        row.setBroadcastHex(value.getRawHex());
        row.setFirmware(value.getFirmware());
        row.setHardware(value.getHardware());
        row.setPower(value.getPower());
        row.setRssi(value.getRssi());
        if (value.getSend() != null) {
            row.setSendHex(value.getSend().getRawHex());
            row.setSendCode(value.getSend().getCommandCode());
            row.setSendTime(format(value.getSend().getObservedAt()));
        }
        if (value.getReply() != null) {
            row.setReplyHex(value.getReply().getRawHex());
            row.setReplyCode(value.getReply().getCommandCode());
            row.setReplyTime(format(value.getReply().getObservedAt()));
        }
        if (value.getAdditionalReplies() != null) {
            row.setAdditionalReplies(value.getAdditionalReplies().stream()
                    .map(frame -> frame.getCommandCode() + " " + format(frame.getObservedAt()) + " " + frame.getRawHex())
                    .collect(Collectors.joining("\n")));
        }
        return row;
    }

    private String format(LocalDateTime time) {
        return time == null ? null : time.format(TIME);
    }
}
