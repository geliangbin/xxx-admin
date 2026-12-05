package com.nexloko.lkl.module.system.controller.admin.user;

import cn.hutool.core.collection.CollUtil;
import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.*;
import com.nexloko.lkl.module.system.convert.user.UserConvert;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.enums.common.SexEnum;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.dal.mysql.permission.UserRoleMapper;
import com.nexloko.lkl.module.system.dal.dataobject.permission.UserRoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.datapermission.core.util.DataPermissionUtils;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;

@Tag(name = "管理后台 - 用户")
@RestController
@RequestMapping("/system/user")
@Validated
public class UserController {

    @Resource
    private AdminUserService userService;
    @Resource
    private DeptService deptService;
    @Resource @Lazy
    private UserAdministrationScope administrationScope;
    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;
    @Resource
    private UserRoleMapper userRoleMapper;

    @PostMapping("/create")
    @Operation(summary = "新增用户")
    @PreAuthorize("@ss.hasPermission('system:user:create') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<Long> createUser(@Valid @RequestBody UserSaveReqVO reqVO) {
        assertAssignmentPermissions(reqVO);
        Long id = userService.createUser(reqVO);
        return success(id);
    }

    @PutMapping("update")
    @Operation(summary = "修改用户")
    @PreAuthorize("@ss.hasPermission('system:user:update') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<Boolean> updateUser(@Valid @RequestBody UserSaveReqVO reqVO) {
        assertAssignmentPermissions(reqVO);
        userService.updateUser(reqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除用户")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('system:user:delete') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Boolean> deleteUser(@RequestParam("id") Long id) {
        userService.deleteUser(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @Operation(summary = "批量删除用户")
    @PreAuthorize("@ss.hasPermission('system:user:delete') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Boolean> deleteUserList(@RequestParam("ids") List<Long> ids) {
        userService.deleteUserList(ids);
        return success(true);
    }

    @PutMapping("/update-password")
    @Operation(summary = "重置用户密码")
    @PreAuthorize("@ss.hasPermission('system:user:update-password') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Boolean> updateUserPassword(@Valid @RequestBody UserUpdatePasswordReqVO reqVO) {
        userService.updateUserPassword(reqVO.getId(), reqVO.getPassword());
        return success(true);
    }

    @PutMapping("/update-status")
    @Operation(summary = "修改用户状态")
    @PreAuthorize("@ss.hasPermission('system:user:update') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    public CommonResult<Boolean> updateUserStatus(@Valid @RequestBody UserUpdateStatusReqVO reqVO) {
        userService.updateUserStatus(reqVO.getId(), reqVO.getStatus());
        return success(true);
    }

    @GetMapping("/page")
    @Operation(summary = "获得用户分页列表")
    @PreAuthorize("@ss.hasPermission('system:user:query') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<PageResult<UserRespVO>> getUserPage(@Valid UserPageReqVO pageReqVO) {
        // 获得用户分页列表
        PageResult<AdminUserDO> pageResult = userService.getUserPage(pageReqVO);
        if (CollUtil.isEmpty(pageResult.getList())) {
            return success(new PageResult<>(pageResult.getTotal()));
        }
        // 拼接数据
        Map<Long, DeptDO> deptMap = deptService.getDeptMap(
                convertList(pageResult.getList(), AdminUserDO::getDeptId));
        List<UserRespVO> result = UserConvert.INSTANCE.convertList(pageResult.getList(), deptMap);
        enrichRoles(result);
        return success(new PageResult<>(result, pageResult.getTotal()));
    }

    @GetMapping({"/list-all-simple", "/simple-list"})
    @Operation(summary = "获取用户精简信息列表", description = "只包含被开启的用户，主要用于前端的下拉选项")
    public CommonResult<List<UserSimpleRespVO>> getSimpleUserList() {
        List<Long> visibleIds = administrationScope.getVisibleUserIds(null);
        List<AdminUserDO> list;
        if (visibleIds == null) {
            list = userService.getUserListByStatus(CommonStatusEnum.ENABLE.getStatus());
        } else if (visibleIds.isEmpty()) {
            list = Collections.emptyList();
        } else {
            list = DataPermissionUtils.executeIgnore(() -> userService.getUserList(visibleIds));
            list.removeIf(user -> !CommonStatusEnum.ENABLE.getStatus().equals(user.getStatus()));
        }
        // 拼接数据
        Map<Long, DeptDO> deptMap = deptService.getDeptMap(
                convertList(list, AdminUserDO::getDeptId));
        List<UserSimpleRespVO> result = UserConvert.INSTANCE.convertSimpleList(list, deptMap);
        List<Long> visibleDepts = administrationScope.getVisibleDeptIds();
        if (visibleDepts != null) {
            Set<Long> allowed = new HashSet<>(visibleDepts);
            result.forEach(user -> {
                if (!allowed.contains(user.getDeptId())) {
                    user.setDeptId(null);
                    user.setDeptName(null);
                }
            });
        }
        return success(result);
    }

    @GetMapping("/get")
    @Operation(summary = "获得用户详情")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('system:user:query') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator() || (@hotelUserAdministrationScope.isStoreAdministrator() && !@hotelUserAdministrationScope.isPlatformOperator())")
    public CommonResult<UserRespVO> getUser(@RequestParam("id") Long id) {
        administrationScope.assertReadable(id);
        AdminUserDO user = administrationScope.isPlatformOperator() ? userService.getUser(id)
                : DataPermissionUtils.executeIgnore(() -> userService.getUser(id));
        if (user == null) {
            return success(null);
        }
        // 拼接数据
        DeptDO dept = deptService.getDept(user.getDeptId());
        UserRespVO result = UserConvert.INSTANCE.convert(user, dept);
        enrichRoles(Collections.singletonList(result));
        return success(result);
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出用户")
    @PreAuthorize("@ss.hasPermission('system:user:export') || @hotelUserAdministrationScope.isStoreScopedPlatformAdministrator()")
    @ApiAccessLog(operateType = EXPORT)
    public void exportUserList(@Validated UserPageReqVO exportReqVO,
                               HttpServletResponse response) throws IOException {
        exportReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<AdminUserDO> list = userService.getUserPage(exportReqVO).getList();
        // 输出 Excel
        Map<Long, DeptDO> deptMap = deptService.getDeptMap(
                convertList(list, AdminUserDO::getDeptId));
        List<UserRespVO> result = UserConvert.INSTANCE.convertList(list, deptMap);
        enrichRoles(result);
        ExcelUtils.write(response, "用户数据.xls", "数据", UserRespVO.class, result);
    }

    @GetMapping("/get-import-template")
    @Operation(summary = "获得导入用户模板")
    public void importTemplate(HttpServletResponse response) throws IOException {
        // 手动创建导出 demo
        List<UserImportExcelVO> list = Arrays.asList(
                UserImportExcelVO.builder().username("yunai").deptId(1L).email("yunai@iocoder.cn").mobile("15601691300")
                        .nickname("耐客斯").status(CommonStatusEnum.ENABLE.getStatus()).sex(SexEnum.MALE.getSex()).build(),
                UserImportExcelVO.builder().username("yuanma").deptId(2L).email("yuanma@iocoder.cn").mobile("15601701300")
                        .nickname("源码").status(CommonStatusEnum.DISABLE.getStatus()).sex(SexEnum.FEMALE.getSex()).build()
        );
        // 输出
        ExcelUtils.write(response, "用户导入模板.xls", "用户列表", UserImportExcelVO.class, list);
    }

    @PostMapping("/import")
    @Operation(summary = "导入用户")
    @Parameters({
            @Parameter(name = "file", description = "Excel 文件", required = true),
            @Parameter(name = "updateSupport", description = "是否支持更新，默认为 false", example = "true")
    })
    @PreAuthorize("@ss.hasPermission('system:user:import')")
    public CommonResult<UserImportRespVO> importExcel(@RequestParam("file") MultipartFile file,
                                                      @RequestParam(value = "updateSupport", required = false, defaultValue = "false") Boolean updateSupport) throws Exception {
        List<UserImportExcelVO> list = ExcelUtils.read(file, UserImportExcelVO.class);
        return success(userService.importUserList(list, updateSupport));
    }

    private void assertAssignmentPermissions(UserSaveReqVO reqVO) {
        // 门店管理员可以在原子化用户创建/编辑流程中分配门店级角色与受控门店；
        // HotelUserAdministrationScope.validateSave() 会再次校验角色、门店和目标账号。
        // 不给门店管理员开放独立的跨用户角色/门店授权接口。
        if (administrationScope.isStoreScopedPlatformAdministrator()
                || (administrationScope.isStoreAdministrator() && !administrationScope.isPlatformOperator())) {
            return;
        }
        Long operatorId = SecurityFrameworkUtils.getLoginUserId();
        if (reqVO.getRoleIds() != null && !permissionService.hasAnyPermissions(operatorId,
                "system:permission:assign-user-role")) {
            throw new AccessDeniedException("没有分配用户角色的权限");
        }
        if (reqVO.getStoreIds() != null && !permissionService.hasAnyPermissions(operatorId,
                "hotel:user-store:update")) {
            throw new AccessDeniedException("没有分配用户门店的权限");
        }
    }

    private void enrichRoles(List<UserRespVO> users) {
        if (users.isEmpty()) {
            return;
        }
        Set<Long> userIds = users.stream().map(UserRespVO::getId).collect(Collectors.toSet());
        List<UserRoleDO> bindings = userRoleMapper.selectList(UserRoleDO::getUserId, userIds);
        Set<Long> roleIds = bindings.stream().map(UserRoleDO::getRoleId).collect(Collectors.toSet());
        List<RoleDO> roles = roleIds.isEmpty() ? Collections.emptyList() : roleService.getRoleList(roleIds);
        Map<Long, RoleDO> roleMap = roles.stream().collect(Collectors.toMap(RoleDO::getId, role -> role));
        Map<Long, Set<Long>> assigned = new HashMap<>();
        bindings.forEach(binding -> assigned.computeIfAbsent(binding.getUserId(), key -> new HashSet<>())
                .add(binding.getRoleId()));
        List<Long> visibleDeptIds = administrationScope.getVisibleDeptIds();
        Set<Long> allowedDepts = visibleDeptIds == null ? null : new HashSet<>(visibleDeptIds);
        Comparator<RoleDO> order = Comparator.comparing(RoleDO::getSort, Comparator.nullsLast(Integer::compareTo))
                .thenComparing(RoleDO::getId);
        for (UserRespVO user : users) {
            if (allowedDepts != null && !allowedDepts.contains(user.getDeptId())) {
                user.setDeptId(null);
                user.setDeptName(null);
            }
            List<RoleDO> actual = assigned.getOrDefault(user.getId(), Collections.emptySet()).stream()
                    .map(roleMap::get).filter(Objects::nonNull).sorted(order).collect(Collectors.toList());
            user.setRoleIds(actual.stream().map(RoleDO::getId).collect(Collectors.toList()));
            user.setRoleNames(actual.stream().map(RoleDO::getName).collect(Collectors.toList()));
            user.setRoleCodes(actual.stream().map(RoleDO::getCode).collect(Collectors.toList()));
        }
    }

}
