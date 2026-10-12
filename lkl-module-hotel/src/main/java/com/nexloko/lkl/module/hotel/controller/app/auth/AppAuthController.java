package com.nexloko.lkl.module.hotel.controller.app.auth;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.security.config.SecurityProperties;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthPasswordLoginReqVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthWeixinLoginReqVO;
import com.nexloko.lkl.module.hotel.service.app.auth.AppAuthService;
import com.nexloko.lkl.module.system.controller.admin.user.vo.profile.UserProfileUpdateReqVO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils.getLoginUserId;

@Tag(name = "企业端 - 认证")
@RestController
@RequestMapping("/hotel/auth")
@Validated
@Slf4j
public class AppAuthController {


    @Resource
    private AppAuthService appAuthService;
    @Resource
    private SecurityProperties securityProperties;
    @Resource
    private AdminUserService userService;

    @PostMapping("/wechat-login")
    @PermitAll
    @Operation(summary = "微信授权登录")
    public CommonResult<AppAuthLoginRespVO> weixinLogin(@RequestBody @Valid AppAuthWeixinLoginReqVO reqVO) {
        return success(appAuthService.weixinLogin(reqVO));
    }

    @PostMapping("/password-login")
    @PermitAll
    @Operation(summary = "账号密码登录")
    public CommonResult<AppAuthLoginRespVO> passwordLogin(@RequestBody @Valid AppAuthPasswordLoginReqVO reqVO) {
        return success(appAuthService.passwordLogin(reqVO));
    }

    @PostMapping("/refresh-token")
    @PermitAll
    @Operation(summary = "刷新令牌")
    @Parameter(name = "refreshToken", description = "刷新令牌", required = true)
    public CommonResult<AppAuthLoginRespVO> refreshToken(@RequestParam("refreshToken") String refreshToken) {
        return success(appAuthService.refreshToken(refreshToken));
    }

    @PostMapping("/logout")
    @PermitAll
    @Operation(summary = "登出系统")
    public CommonResult<Boolean> logout(HttpServletRequest request) {
        String token = SecurityFrameworkUtils.obtainAuthorization(request,
                securityProperties.getTokenHeader(), securityProperties.getTokenParameter());
        if (StrUtil.isNotBlank(token)) {
            appAuthService.logout(token);
        }
        return success(true);
    }

    @PutMapping("/update")
    @Operation(summary = "修改用户个人信息")
    public CommonResult<Boolean> updateUserProfile(@Valid @RequestBody UserProfileUpdateReqVO reqVO) {
        userService.updateUserProfile(getLoginUserId(), reqVO);
        return success(true);
    }

}