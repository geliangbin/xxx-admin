package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 用户门店授权")
@RestController
@RequestMapping("/hotel/user-store")
@Validated
public class UserStoreController {

    @Resource
    private UserStoreService userStoreService;

    @GetMapping("/store-simple-list")
    @Operation(summary = "获得所有门店简单列表", description = "用于用户门店授权页面 Transfer 数据源")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:query') || @ss.hasPermission('hotel:user-store:update')")
    public CommonResult<List<UserStoreSimpleRespVO>> getAllStoreSimpleList() {
        return success(userStoreService.getAllStoreSimpleList());
    }

    @GetMapping("/authorized-store-ids")
    @Operation(summary = "获得指定用户已授权的门店ID集合")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:query') || @ss.hasPermission('hotel:user-store:update')")
    public CommonResult<List<Long>> getAuthorizedStoreIds(
            @RequestParam("userId") @NotNull(message = "用户ID不能为空") Long userId) {
        return success(userStoreService.getAuthorizedStoreIds(userId));
    }

    @PostMapping("/assign")
    @Operation(summary = "保存用户门店授权")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:update')")
    public CommonResult<Boolean> assignUserStores(@Valid @RequestBody UserStoreAssignReqVO reqVO) {
        userStoreService.assignUserStores(reqVO);
        return success(true);
    }

    @GetMapping("/login-authorized-store-list")
    @Operation(summary = "获得当前登录用户已授权的门店列表", description = "顶部 StoreVisit 门店下拉框使用")
    public CommonResult<List<UserStoreSimpleRespVO>> getLoginAuthorizedStoreList() {
        return success(userStoreService.getLoginAuthorizedStoreList());
    }

}