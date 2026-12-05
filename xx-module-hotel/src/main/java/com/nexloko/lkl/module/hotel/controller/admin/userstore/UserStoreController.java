package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 用户门店授权")
@RestController
@RequestMapping("/hotel/user-store")
@Validated
public class UserStoreController {

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private AdminUserService adminUserService;

    @GetMapping("/store-simple-list")
    @Operation(summary = "获得可授权门店简单列表", description = "仅返回当前操作人权限内的门店，作为用户门店授权页面 Transfer 数据源")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:query') || @ss.hasPermission('hotel:user-store:update') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<List<UserStoreSimpleRespVO>> getAllStoreSimpleList() {
        return success(userStoreService.getAllStoreSimpleList());
    }

    @GetMapping("/authorized-store-ids")
    @Operation(summary = "获得指定用户已授权的门店ID集合")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:query') || @ss.hasPermission('hotel:user-store:update') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<List<Long>> getAuthorizedStoreIds(
            @RequestParam("userId") @NotNull(message = "用户ID不能为空") Long userId) {
        return success(userStoreService.getAuthorizedStoreIds(userId));
    }

    /**
     * 用户管理分页列表：一次获取本页所有用户的显式门店授权，避免 N+1。
     *
     * 先沿用 system/user/page 的可见用户查询逻辑过滤目标 ID；
     * 仅返回前端可见用户的数据，禁止通过任意 userIds 枚举其它用户的门店关系。
     */
    @GetMapping("/assigned-store-map")
    @Operation(summary = "批量获取用户显式分配的门店", description = "供用户列表的所属酒店悬停提示使用")
    @PreAuthorize("@ss.hasPermission('system:user:query') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<Map<Long, List<UserStoreSimpleRespVO>>> getAssignedStoreMap(
            @RequestParam("userIds") @Size(min = 1, max = 200, message = "单次最多查询200个用户") List<Long> userIds) {
        List<Long> distinctUserIds = userIds.stream()
                .filter(Objects::nonNull)
                .filter(id -> id > 0)
                .distinct()
                .collect(Collectors.toList());
        if (distinctUserIds.isEmpty()) {
            return success(java.util.Collections.emptyMap());
        }

        // 复用用户分页查询及现有的数据权限约束。请求数量上限与 PageParam 保持一致。
        UserPageReqVO pageReqVO = new UserPageReqVO();
        pageReqVO.setPageNo(1);
        pageReqVO.setPageSize(distinctUserIds.size());
        pageReqVO.setUserIds(distinctUserIds);
        List<Long> visibleUserIds = adminUserService.getUserPage(pageReqVO).getList().stream()
                .map(AdminUserDO::getId)
                .collect(Collectors.toList());
        return success(userStoreService.getAssignedStoreMap(visibleUserIds));
    }

    @PostMapping("/assign")
    @Operation(summary = "保存用户门店授权")
    @PreAuthorize("@ss.hasPermission('hotel:user-store:update') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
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