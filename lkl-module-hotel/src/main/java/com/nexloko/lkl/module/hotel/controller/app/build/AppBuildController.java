package com.nexloko.lkl.module.hotel.controller.app.build;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.build.vo.BuildSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.build.vo.AppBuildRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.service.build.BuildService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端 - 楼栋")
@RestController
@RequestMapping("/hotel/store/build")
@Validated
public class AppBuildController {

    @Resource
    private BuildService buildService;

    @GetMapping("/list")
    @Operation(summary = "获得当前门店楼栋列表")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "2")
    public CommonResult<List<AppBuildRespVO>> getBuildList(
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        List<BuildDO> list = buildService.getBuildList(storeId);
        return success(BeanUtils.toBean(list, AppBuildRespVO.class));
    }

    @PostMapping("/create")
    @Operation(summary = "创建楼栋")
    public CommonResult<Long> createBuild(@Valid @RequestBody BuildSaveReqVO createReqVO) {
        return success(buildService.createBuild(createReqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除楼栋")
    @Parameter(name = "id", description = "楼栋 ID", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    public CommonResult<Boolean> deleteBuild(
            @RequestParam("id") @NotNull(message = "楼栋 ID 不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        buildService.deleteBuild(id, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得楼栋")
    @Parameter(name = "id", description = "楼栋 ID", required = true, example = "1024")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "2")
    public CommonResult<BuildRespVO> getBuild(
            @RequestParam("id") @NotNull(message = "楼栋 ID 不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        BuildDO build = buildService.getBuild(id, storeId);
        return success(BeanUtils.toBean(build, BuildRespVO.class));
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除楼栋")
    @Parameter(name = "ids", description = "楼栋 ID 集合", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    public CommonResult<Boolean> deleteBuildList(
            @RequestParam("ids") @NotEmpty(message = "楼栋 ID 不能为空") List<Long> ids,
            @RequestParam("storeId") @NotNull(message = "门店 ID 不能为空") Long storeId) {
        buildService.deleteBuildListByIds(ids, storeId);
        return success(true);
    }

}