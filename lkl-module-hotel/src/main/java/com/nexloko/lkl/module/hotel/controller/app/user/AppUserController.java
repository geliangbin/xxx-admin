package com.nexloko.lkl.module.hotel.controller.app.user;


import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.hotel.service.app.auth.AppAuthService;
import com.nexloko.lkl.module.hotel.service.app.user.AppUserService;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.util.Map;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "B端小程序 - 用户")
@RestController
@RequestMapping("/hotel/user")
@Validated
public class AppUserController {

    @Resource
    private AppUserService appUserService;

    @Resource
    private AdminUserService userService;

    @Resource
    private AppAuthService appAuthService;

    @PostMapping("/create")
    @Operation(summary = "新增用户")
    public CommonResult<Long> createUser(@Valid @RequestBody UserSaveReqVO reqVO) {
        return success(userService.createUser(reqVO));
    }

    @GetMapping("/page")
    @Operation(summary = "获得用户分页列表")
    public CommonResult<PageResult<Map<String, Object>>> getUserPage(@Valid UserPageReqVO pageReqVO) {
        return success(appUserService.getUserPage(pageReqVO));
    }

    @GetMapping("/get")
    @Operation(summary = "获得用户详情")
    public CommonResult<Map<String, Object>> getUserDetail(@RequestParam("id") Long id, 
                                                            @RequestParam(value = "storeId", required = false) Long storeId) {
        return success(userService.getAppUserDetail(id, storeId));
    }

    @PutMapping("/update-role")
    @Operation(summary = "修改用户角色")
    public CommonResult<Boolean> updateUserRole(@RequestParam("id") Long id, 
                                                 @RequestParam("role") String role,
                                                 @RequestParam(value = "storeId", required = false) Long storeId) {
        userService.updateUserRole(id, role, storeId);
        return success(true);
    }

    @PostMapping("/add-qrcode")
    @Operation(summary = "生成添加用户二维码")
    public CommonResult<LiveOrderQrcodeRespVO> generateAddUserQrcode(@Valid @RequestBody UserQrcodeReqVO reqVO) {
        return success(appUserService.generateAddUserQrcode(reqVO));
    }

    @PostMapping("/scan-add")
    @Operation(summary = "扫码添加用户") 
    @PermitAll
    public CommonResult<AppAuthLoginRespVO> scanAddUser(@Valid @RequestBody UserScanAddReqVO reqVO) {
        return success(appUserService.scanAddUser(reqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除用户")
    public CommonResult<Boolean> deleteUser(@RequestParam("id") Long id, @RequestParam("storeId") Long storeId) {
        // 软删除用户
        appUserService.deleteUser(id);
        //删除token
        appAuthService.kickOutUser(id);
        return success(true);
    }
}