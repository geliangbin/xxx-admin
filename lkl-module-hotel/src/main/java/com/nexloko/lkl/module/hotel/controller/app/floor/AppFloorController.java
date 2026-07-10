package com.nexloko.lkl.module.hotel.controller.app.floor;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.floor.vo.FloorRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.service.app.floor.AppFloorService;
import com.nexloko.lkl.module.hotel.service.floor.FloorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端 - 楼层")
@RestController
@RequestMapping("/hotel/build/floor")
@Validated
public class AppFloorController {

    @Resource
    private AppFloorService floorService;

    @Resource
    private FloorService floorServiceBase;



    @GetMapping("/list")
    @Operation(summary = "根据门店id 获得酒店楼层列表")
    public CommonResult<List<FloorRespVO>> getFloorList(@Valid FloorPageReqVO pageReqVO) {
        List<FloorRespVO> floorListByStoreId = floorService.getFloorList(pageReqVO);
        return success(floorListByStoreId);
    }

    @PostMapping("/create")
    @Operation(summary = "新增酒店楼层")
    @PreAuthorize("@ss.hasPermission('hotel:floor:create')")
    public CommonResult<Long> createFloor(@Valid @RequestBody FloorCreateReqVO reqVO) {
        return success(floorService.createFloor(reqVO));
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除楼层")
    @Parameters({
            @Parameter(name = "id", description = "楼层编号", required = true, example = "1"),
            @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
    })
    public CommonResult<Boolean> deleteFloor(
            @RequestParam("id") Long id,
            @RequestParam("storeId") Long storeId) {
        floorServiceBase.deleteFloor(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除楼层")
    @Parameters({
            @Parameter(name = "ids", description = "楼层编号，支持英文逗号分隔", required = true),
            @Parameter(name = "storeId", description = "门店 ID", required = true, example = "35")
    })
    public CommonResult<Boolean> deleteFloorList(
            @RequestParam("ids") String ids,
            @RequestParam("storeId") Long storeId) {
        List<Long> idList = Arrays.stream(ids.split(","))
                .map(Long::parseLong)
                .collect(Collectors.toList());
        floorServiceBase.deleteFloorList(idList, storeId);
        return success(true);
    }

}