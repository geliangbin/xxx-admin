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
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.service.storeproduct.StoreProductService;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotProductManagementService;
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

    /**
     * 门店写卡配置允许查看/操作的角色。
     *
     * 允许：super_admin / platform_admin / platform_staff。
     * 禁止：store_manager / store_admin / store_staff 等门店层角色。
     */
    private static final String STORE_CARD_CONFIG_MANAGE_SUPER_ADMIN_ROLE = "super_admin";
    private static final String STORE_CARD_CONFIG_MANAGE_PLATFORM_ADMIN_ROLE = "platform_admin";
    private static final String STORE_CARD_CONFIG_MANAGE_PLATFORM_STAFF_ROLE = "platform_staff";

    @Resource
    private StoreService storeService;

    @Resource
    private StoreProductService storeProductService;

    @Resource
    private IotProductManagementService iotProductManagementService;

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
        maskStoreCardConfigIfNecessary(respVO);
        return success(respVO);
    }

    @GetMapping("/assignable-product/page")
    @Operation(summary = "获得门店可分配的硬件产品分页（产品页字段）")
    @PreAuthorize("@ss.hasPermission('hotel:store:assign-hardware')")
    public CommonResult<PageResult<IotProductRespVO>> getAssignableProductPage(@Valid IotProductPageReqVO reqVO) {
        // 产品 status：1=启用、0=停用（与 CommonStatusEnum 相反）。只展示启用产品。
        if (reqVO.getStatus() == null) {
            reqVO.setStatus(1);
        }
        return success(iotProductManagementService.getPage(reqVO));
    }

    @GetMapping("/assign-product/list")
    @Operation(summary = "获得门店已分配的硬件产品 ID 列表")
    @Parameter(name = "storeId", description = "门店编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:store:assign-hardware')")
    public CommonResult<List<Long>> getAssignedProductList(@RequestParam("storeId") Long storeId) {
        return success(storeProductService.getAssignedProductIds(storeId));
    }

    @PutMapping("/assign-product")
    @Operation(summary = "分配硬件产品给门店（全量替换）")
    @PreAuthorize("@ss.hasPermission('hotel:store:assign-hardware')")
    public CommonResult<Boolean> assignProduct(@Valid @RequestBody StoreProductAssignReqVO reqVO) {
        storeProductService.assign(reqVO.getStoreId(), reqVO.getProductIds());
        return success(true);
    }

    @GetMapping("/list")
    @Operation(summary = "获得门店列表")
    public CommonResult<List<StoreRespVO>> getStoreList(StorePageReqVO pageReqVO) {
        List<StoreDO> list = storeService.getStoreList();
        List<StoreRespVO> respList = BeanUtils.toBean(list, StoreRespVO.class);
        maskStoreCodeIfNecessary(respList);
        maskStoreCardConfigIfNecessary(respList);
        return success(respList);
    }

    @GetMapping("/page")
    @Operation(summary = "获得门店分页")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<PageResult<StoreRespVO>> getStorePage(@Valid StorePageReqVO pageReqVO) {
        PageResult<StoreDO> pageResult = storeService.getStorePage(pageReqVO);
        PageResult<StoreRespVO> respPageResult = BeanUtils.toBean(pageResult, StoreRespVO.class);
        maskStoreCodeIfNecessary(respPageResult);
        maskStoreCardConfigIfNecessary(respPageResult);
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
        maskStoreCardConfigIfNecessary(respList);
        // 导出 Excel
        ExcelUtils.write(response, "门店.xls", "数据", StoreRespVO.class, respList);
    }


    @GetMapping("/card-config")
    @ApiAccessLog(responseEnable = false)
    @Operation(summary = "获得门店写卡配置")
    @PreAuthorize("@ss.hasPermission('hotel:store:query') || @ss.hasAnyRoles('super_admin', 'platform_admin', 'platform_staff')")
    public CommonResult<StoreCardConfigRespVO> getStoreCardConfig(@RequestParam("storeId") Long storeId,
            @RequestParam(value = "cardNumber", required = false) String cardNumber, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return success(storeService.getStoreCardConfig(storeId, cardNumber));
    }

    @PutMapping("/card-config")
    @Operation(summary = "更新门店写卡配置")
    @PreAuthorize("@ss.hasPermission('hotel:store:update') || @ss.hasAnyRoles('super_admin', 'platform_admin', 'platform_staff')")
    public CommonResult<Boolean> updateStoreCardConfig(@Valid @RequestBody StoreCardConfigSaveReqVO reqVO) {
        storeService.updateStoreCardConfig(reqVO);
        return success(true);
    }

    @PostMapping("/card-config/generate-base-id")
    @Operation(summary = "生成并保存门店 baseId")
    @PreAuthorize("@ss.hasPermission('hotel:store:update') || @ss.hasAnyRoles('super_admin', 'platform_admin', 'platform_staff')")
    public CommonResult<StoreBaseIdGenerateRespVO> generateStoreBaseId(@Valid @RequestBody StoreBaseIdGenerateReqVO reqVO) {
        return success(storeService.generateStoreBaseId(reqVO));
    }

    @GetMapping("/get-basic-info")
    @Operation(summary = "获得门店基本信息")
    @PreAuthorize("@ss.hasPermission('hotel:store:query')")
    public CommonResult<StoreBasicInfoRespVO> getBasicInfo(
            @RequestParam(value = "storeId", required = false) Long storeId) {
        StoreBasicInfoRespVO respVO = storeService.getStoreBasicInfo(storeId);
        maskStoreCodeIfNecessary(respVO);
        maskStoreCardConfigIfNecessary(respVO);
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
     * 当前登录用户是否可以查看/维护门店写卡配置。
     *
     * 规则：当前启用角色中只要存在 super_admin / platform_admin / platform_staff，
     * 就允许查看和操作；门店角色全部不允许。
     */
    private boolean canManageStoreCardConfig() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();
        if (userId == null) {
            return false;
        }
        return permissionService.hasAnyRoles(userId,
                STORE_CARD_CONFIG_MANAGE_SUPER_ADMIN_ROLE,
                STORE_CARD_CONFIG_MANAGE_PLATFORM_ADMIN_ROLE,
                STORE_CARD_CONFIG_MANAGE_PLATFORM_STAFF_ROLE);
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

    /**
     * 单条门店写卡配置脱敏。
     */
    private void maskStoreCardConfigIfNecessary(StoreRespVO respVO) {
        if (respVO == null || canManageStoreCardConfig()) {
            return;
        }
        respVO.setCardSector(null);
        respVO.setCardSectorPwd(null);
        respVO.setBaseIdGeneral(null);
        respVO.setBaseIdCustomer(null);
        respVO.setBaseIdFloor(null);
        respVO.setBaseIdBuild(null);
    }

    /**
     * 当前门店基本信息中的写卡配置脱敏。
     */
    private void maskStoreCardConfigIfNecessary(StoreBasicInfoRespVO respVO) {
        if (respVO == null || canManageStoreCardConfig()) {
            return;
        }
        respVO.setCardSector(null);
        respVO.setCardSectorPwd(null);
        respVO.setBaseIdGeneral(null);
        respVO.setBaseIdCustomer(null);
        respVO.setBaseIdFloor(null);
        respVO.setBaseIdBuild(null);
    }

    /**
     * 门店列表写卡配置脱敏。
     */
    private void maskStoreCardConfigIfNecessary(List<StoreRespVO> respList) {
        if (respList == null || respList.isEmpty() || canManageStoreCardConfig()) {
            return;
        }

        for (StoreRespVO respVO : respList) {
            if (respVO != null) {
                respVO.setCardSector(null);
                respVO.setCardSectorPwd(null);
                respVO.setBaseIdGeneral(null);
                respVO.setBaseIdCustomer(null);
                respVO.setBaseIdFloor(null);
                respVO.setBaseIdBuild(null);
            }
        }
    }

    /**
     * 门店分页写卡配置脱敏。
     */
    private void maskStoreCardConfigIfNecessary(PageResult<StoreRespVO> pageResult) {
        if (pageResult == null) {
            return;
        }
        maskStoreCardConfigIfNecessary(pageResult.getList());
    }
}
