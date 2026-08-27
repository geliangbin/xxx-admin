package com.nexloko.lkl.module.hotel.controller.app.coupon;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyRespVO;
import com.nexloko.lkl.module.hotel.service.coupon.CouponService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "B小程序后台 - 权益券/核销券")
@RestController
@RequestMapping("/hotel/coupon")
@Validated
@Slf4j
public class AppCouponController {

    @Resource
    private CouponService couponService;

    @Resource
    private AdminUserApi adminUserApi;


    @PostMapping("/verify")
    @Operation(summary = "公共核销权益券（PC后台/B端小程序传同样参数）")
    public CommonResult<CouponVerifyRespVO> verifyCoupon(@Valid @RequestBody CouponVerifyReqVO reqVO) {
        String operatorNickname = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                operatorNickname = user.getUsername();
                reqVO.setVerifyUser(operatorNickname);
            }
        }

        return success(couponService.verifyCoupon(reqVO));
    }
}
