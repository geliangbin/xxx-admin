package com.nexloko.lkl.module.system.controller.admin.dept;

import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptListReqVO;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptRespVO;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptSimpleRespVO;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.datapermission.core.util.DataPermissionUtils;
import java.util.Set;
import java.util.HashSet;
import java.util.stream.Collectors;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 部门")
@RestController
@RequestMapping("/system/dept")
@Validated
public class DeptController {

    @Resource
    private DeptService deptService;
    @Resource
    private UserAdministrationScope administrationScope;

    @PostMapping("create")
    @Operation(summary = "创建部门")
    @PreAuthorize("@ss.hasPermission('system:dept:create')")
    public CommonResult<Long> createDept(@Valid @RequestBody DeptSaveReqVO createReqVO) {
        administrationScope.assertPlatformOperation();
        Long deptId = deptService.createDept(createReqVO);
        return success(deptId);
    }

    @PutMapping("update")
    @Operation(summary = "更新部门")
    @PreAuthorize("@ss.hasPermission('system:dept:update')")
    public CommonResult<Boolean> updateDept(@Valid @RequestBody DeptSaveReqVO updateReqVO) {
        administrationScope.assertPlatformOperation();
        deptService.updateDept(updateReqVO);
        return success(true);
    }

    @DeleteMapping("delete")
    @Operation(summary = "删除部门")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('system:dept:delete')")
    public CommonResult<Boolean> deleteDept(@RequestParam("id") Long id) {
        administrationScope.assertPlatformOperation();
        deptService.deleteDept(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除部门")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @PreAuthorize("@ss.hasPermission('system:dept:delete')")
    public CommonResult<Boolean> deleteDeptList(@RequestParam("ids") List<Long> ids) {
        administrationScope.assertPlatformOperation();
        deptService.deleteDeptList(ids);
        return success(true);
    }

    @GetMapping("/list")
    @Operation(summary = "获取部门列表")
    @PreAuthorize("@ss.hasPermission('system:dept:query')")
    public CommonResult<List<DeptRespVO>> getDeptList(DeptListReqVO reqVO) {
        List<DeptDO> list = scopedDepartments(reqVO);
        return success(BeanUtils.toBean(list, DeptRespVO.class));
    }

    @GetMapping(value = {"/list-all-simple", "/simple-list"})
    @Operation(summary = "获取部门精简信息列表", description = "只包含被开启的部门，主要用于前端的下拉选项")
    public CommonResult<List<DeptSimpleRespVO>> getSimpleDeptList() {
        List<DeptDO> list = scopedDepartments(
                new DeptListReqVO().setStatus(CommonStatusEnum.ENABLE.getStatus()));
        return success(BeanUtils.toBean(list, DeptSimpleRespVO.class));
    }

    @GetMapping("/get")
    @Operation(summary = "获得部门信息")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('system:dept:query')")
    public CommonResult<DeptRespVO> getDept(@RequestParam("id") Long id) {
        List<Long> visible = administrationScope.getVisibleDeptIds();
        if (visible != null && !visible.contains(id)) {
            throw new ServiceException(403, "无权访问当前门店部门");
        }
        DeptDO dept = visible == null ? deptService.getDept(id)
                : DataPermissionUtils.executeIgnore(() -> deptService.getDept(id));
        return success(BeanUtils.toBean(dept, DeptRespVO.class));
    }

    private List<DeptDO> scopedDepartments(DeptListReqVO reqVO) {
        List<Long> visible = administrationScope.getVisibleDeptIds();
        if (visible == null) {
            return deptService.getDeptList(reqVO);
        }
        if (visible.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        Set<Long> allowed = new HashSet<>(visible);
        List<DeptDO> departments = DataPermissionUtils.executeIgnore(() -> deptService.getDeptList(reqVO));
        return departments.stream().filter(dept -> allowed.contains(dept.getId())).collect(Collectors.toList());
    }

}
