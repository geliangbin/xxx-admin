package com.nexloko.lkl.module.hotel.controller.app.user;


import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeMultiReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddTokenReqVO;
import com.nexloko.lkl.module.hotel.service.app.auth.AppAuthService;
import com.nexloko.lkl.module.hotel.service.app.user.AppUserService;
import com.nexloko.lkl.module.infra.store.StorageService;
import com.nexloko.lkl.module.infra.store.vo.UploadRetVo;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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

    @Resource
    private StorageService storageService;

    @PostMapping(value = "/upload-avatar", produces = "application/json; charset=utf-8")
    @Operation(summary = "上传用户头像")
    public CommonResult<String> uploadAvatar(@RequestParam("file") MultipartFile file) {
        String fileName = buildFileName(file.getOriginalFilename());
        UploadRetVo retVo = storageService.uploadFile(file, fileName);
        return success(retVo.getUrl());
    }

    private String buildFileName(String originalFilename) {
        String suffix = "";
        if (StringUtils.isNotBlank(originalFilename) && originalFilename.contains(".")) {
            suffix = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        String time = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        String uuid = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return time + uuid + suffix;
    }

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
    public CommonResult<Map<String, Object>> getUserDetail(@RequestParam("id") Long id) {
        return success(appUserService.getUserDetail(id));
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

    @GetMapping("/authorized-stores")
    @Operation(summary = "获取当前登录用户可授权的门店列表")
    public CommonResult<List<UserStoreSimpleRespVO>> getAuthorizedStoreList() {
        return success(appUserService.getAuthorizedStoreList());
    }

    @PostMapping("/add-qrcode-multi")
    @Operation(summary = "生成多门店添加用户二维码")
    public CommonResult<LiveOrderQrcodeRespVO> generateMultiAddUserQrcode(@Valid @RequestBody UserQrcodeMultiReqVO reqVO) {
        return success(appUserService.generateMultiAddUserQrcode(reqVO));
    }

    @PostMapping("/scan-add-token")
    @Operation(summary = "扫码添加用户(Token方式)")
    @PermitAll
    public CommonResult<AppAuthLoginRespVO> scanAddUserByToken(@Valid @RequestBody UserScanAddTokenReqVO reqVO) {
        return success(appUserService.scanAddUserByToken(reqVO));
    }
}