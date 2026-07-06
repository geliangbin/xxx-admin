package com.nexloko.lkl.module.hotel.controller.admin.store;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Set;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 门店")
@RestController
@RequestMapping("/hotel/store")
@Validated
public class StoreController {

    /**
     * 可以查看门店标识 code 的角色规则。
     *
     * 1. super_admin 超级管理员可以展示；
     * 2. 角色编码以 platform 开头可以展示，例如 platform_admin、platform_staff；
     * 3. 其它角色全部隐藏，例如 admin、system_admin、store_manager、store_staff、hotel_manager。
     */
    private static final String STORE_CODE_VISIBLE_ROLE_PREFIX = "platform";
    private static final String STORE_CODE_VISIBLE_SUPER_ADMIN_ROLE = "super_admin";

    @Resource
    private StoreService storeService;

    @Resource
    private PermissionService permissionService;

    @Resource
    private RoleService roleService;

    @PostMapping("/create")
    @Operation(summary = "创建门店")
    @PreAuthorize("@ss.hasPermission('hotel:store:create')")
    public CommonResult<Long> createStore(@Valid @RequestBody StoreSaveReqVO createReqVO) {
        return success(storeService.createStore(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新门店")
    @PreAuthorize("@ss.hasPermission('hotel:store:update')")
    public CommonResult<Boolean> updateStore(@Valid @RequestBody StoreSaveReqVO updateReqVO) {
        storeService.updateStore(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除门店")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:store:delete')")
    public CommonResult<Boolean> deleteStore(@RequestParam("id") Long id) {
        storeService.deleteStore(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除门店")
    @PreAuthorize("@ss.hasPermission('hotel:store:delete')")
    public CommonResult<Boolean> deleteStoreList(@RequestParam("ids") List<Long> ids) {
        storeService.deleteStoreListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得门店")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<StoreRespVO> getStore(@RequestParam("id") Long id) {
        StoreDO store = storeService.getStore(id);
        StoreRespVO respVO = BeanUtils.toBean(store, StoreRespVO.class);
        maskStoreCodeIfNecessary(respVO);
        return success(respVO);
    }

    @GetMapping("/list")
    @Operation(summary = "获得门店列表")
    public CommonResult<List<StoreRespVO>> getStoreList(StorePageReqVO pageReqVO) {
        List<StoreDO> list = storeService.getStoreList();
        List<StoreRespVO> respList = BeanUtils.toBean(list, StoreRespVO.class);
        maskStoreCodeIfNecessary(respList);
        return success(respList);
    }

    @GetMapping("/page")
    @Operation(summary = "获得门店分页")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<PageResult<StoreRespVO>> getStorePage(@Valid StorePageReqVO pageReqVO) {
        PageResult<StoreDO> pageResult = storeService.getStorePage(pageReqVO);
        PageResult<StoreRespVO> respPageResult = BeanUtils.toBean(pageResult, StoreRespVO.class);
        maskStoreCodeIfNecessary(respPageResult);
        return success(respPageResult);
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出门店 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:store:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportStoreExcel(@Valid StorePageReqVO pageReqVO,
                                 HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<StoreDO> list = storeService.getStorePage(pageReqVO).getList();
        List<StoreRespVO> respList = BeanUtils.toBean(list, StoreRespVO.class);
        maskStoreCodeIfNecessary(respList);
        // 导出 Excel
        ExcelUtils.write(response, "门店.xls", "数据", StoreRespVO.class, respList);
    }

    @GetMapping("/get-basic-info")
    @Operation(summary = "获得门店基本信息")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<StoreBasicInfoRespVO> getBasicInfo(
            @RequestParam(value = "storeId", required = false) Long storeId) {
        StoreBasicInfoRespVO respVO = storeService.getStoreBasicInfo(storeId);
        maskStoreCodeIfNecessary(respVO);
        return success(respVO);
    }

    @GetMapping("/visit-simple-list")
    @Operation(summary = "获得当前登录用户可访问的门店简单列表")
    public CommonResult<List<StoreSimpleRespVO>> getVisitStoreSimpleList() {
        return success(storeService.getVisitStoreSimpleList());
    }

    /**
     * 当前登录用户是否可以查看门店标识。
     *
     * 规则：当前启用角色中，只要存在 super_admin 或 platform 开头角色，就允许查看。
     */
    private boolean canViewStoreCode() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId == null) {
            return false;
        }

        Set<Long> roleIds = permissionService.getUserRoleIdListByUserIdFromCache(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            return false;
        }

        List<RoleDO> roles = roleService.getRoleListFromCache(roleIds);
        if (roles == null || roles.isEmpty()) {
            return false;
        }

        for (RoleDO role : roles) {
            if (role == null) {
                continue;
            }
            if (!CommonStatusEnum.ENABLE.getStatus().equals(role.getStatus())) {
                continue;
            }

            String roleCode = role.getCode();
            if (roleCode == null) {
                continue;
            }
            roleCode = roleCode.trim();
            if (STORE_CODE_VISIBLE_SUPER_ADMIN_ROLE.equals(roleCode)
                    || roleCode.startsWith(STORE_CODE_VISIBLE_ROLE_PREFIX)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 单条门店响应脱敏。
     */
    private void maskStoreCodeIfNecessary(StoreRespVO respVO) {
        if (respVO == null || canViewStoreCode()) {
            return;
        }
        respVO.setCode(null);
    }

    /**
     * 门店基本信息响应脱敏。
     */
    private void maskStoreCodeIfNecessary(StoreBasicInfoRespVO respVO) {
        if (respVO == null || canViewStoreCode()) {
            return;
        }
        respVO.setCode(null);
    }

    /**
     * 门店列表响应脱敏。
     */
    private void maskStoreCodeIfNecessary(List<StoreRespVO> respList) {
        if (respList == null || respList.isEmpty() || canViewStoreCode()) {
            return;
        }

        for (StoreRespVO respVO : respList) {
            if (respVO != null) {
                respVO.setCode(null);
            }
        }
    }

    /**
     * 门店分页响应脱敏。
     */
    private void maskStoreCodeIfNecessary(PageResult<StoreRespVO> pageResult) {
        if (pageResult == null) {
            return;
        }
        maskStoreCodeIfNecessary(pageResult.getList());
    }
}
