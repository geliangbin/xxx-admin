package com.nexloko.lkl.module.hotel.controller.admin.log;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LockLogEventReqVO;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/internal/lock-log")
@Validated
@PermitAll
@TenantIgnore
public class InternalUnifiedLockLogController {

    @Resource
    private UnifiedLockLogService lockLogs;
    @Value("${lkl.lock-log.bridge-secret:${LKL_LOCK_LOG_BRIDGE_SECRET:}}")
    private String bridgeSecret;

    @ApiAccessLog(requestEnable = false)
    @PostMapping("/broadcast")
    public CommonResult<Boolean> broadcast(@RequestHeader(value = "X-Lock-Log-Token", required = false) String token,
                                            @Valid @RequestBody LockLogEventReqVO request) {
        return receive(token, request, true);
    }

    @ApiAccessLog(requestEnable = false)
    @PostMapping("/exchange")
    public CommonResult<Boolean> exchange(@RequestHeader(value = "X-Lock-Log-Token", required = false) String token,
                                           @Valid @RequestBody LockLogEventReqVO request) {
        return receive(token, request, false);
    }

    private CommonResult<Boolean> receive(String token, LockLogEventReqVO request, boolean broadcast) {
        byte[] trusted = bridgeSecret.getBytes(StandardCharsets.UTF_8);
        if (trusted.length < 32 || token == null || !MessageDigest.isEqual(trusted, token.getBytes(StandardCharsets.UTF_8))) {
            return CommonResult.error(403, "门锁日志桥接鉴权失败");
        }
        lockLogs.recordFromProfile(request, broadcast);
        return success(true);
    }
}
