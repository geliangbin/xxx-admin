package com.nexloko.lkl.module.hotel.controller.app.log;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockLogEventReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/hotel/lock-log")
@Validated
public class AppUnifiedLockLogController {

    @Resource
    private UnifiedLockLogService lockLogs;

    @ApiAccessLog(requestEnable = false)
    @PostMapping("/broadcast")
    @PreAuthorize("isAuthenticated()")
    public CommonResult<Boolean> broadcast(@Valid @RequestBody LockLogEventReqVO request) {
        lockLogs.recordFromB(request, true);
        return success(true);
    }

    @ApiAccessLog(requestEnable = false)
    @PostMapping("/exchange")
    @PreAuthorize("isAuthenticated()")
    public CommonResult<Boolean> exchange(@Valid @RequestBody LockLogEventReqVO request) {
        lockLogs.recordFromB(request, false);
        return success(true);
    }

    @GetMapping("/unified-page")
    @PreAuthorize("@ss.hasPermission('lock:log:query') or @ss.hasPermission('hotel:live-order:query')")
    public CommonResult<PageResult<UnifiedLockLogRespVO>> page(@Valid UnifiedLockLogPageReqVO request) {
        return success(lockLogs.page(request, 0));
    }

    /**
     * 小程序 - 门锁日志（统一日志，收发配对/广播）。
     *
     * <p>与 /unified-page 复用同一套查询与配对逻辑，数据口径与 PC 端 /system/locklog 完全一致。
     * 门店隔离仍由 UnifiedLockLogService.prepareSearch 内的 hasStorePermission 完成，
     * </p>
     */
    @GetMapping("/app-page")
    public CommonResult<PageResult<UnifiedLockLogRespVO>> appPage(@Valid UnifiedLockLogPageReqVO request) {
        return success(lockLogs.page(request, 0));
    }
}
