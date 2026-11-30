package com.nexloko.lkl.module.hotel.controller.admin.writecard;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.service.sectorpassword.CardKeyVerificationService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@RestController
@RequestMapping("/hotel/write-card/sector-password")
@PreAuthorize("@physicalCardPasswordPermission.isGranted()")
public class CardKeyVerificationController {
    @Resource private CardKeyVerificationService verification;

    @PostMapping("/verify-prepare")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<WriteCardPasswordPrepareRespVO> prepare(@Valid @RequestBody WriteCardPasswordPrepareReqVO req) {
        return success(verification.prepare(req));
    }

    @PostMapping("/verify-result")
    @ApiAccessLog(requestEnable = false, responseEnable = false)
    public CommonResult<Boolean> confirm(@Valid @RequestBody WriteCardPasswordResultReqVO req) {
        return success(verification.confirm(req));
    }
}
