package com.nexloko.lkl.module.hotel.controller.app.build;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.app.build.vo.AppBuildRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.service.build.BuildService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.constraints.NotNull;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 楼栋")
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

}