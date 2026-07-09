package com.nexloko.lkl.module.hotel.controller.app.floor;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.service.app.floor.AppFloorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端 - 楼层")
@RestController
@RequestMapping("/hotel/build/floor")
@Validated
public class AppFloorController {

    @Resource
    private AppFloorService floorService;



    @GetMapping("/list")
    @Operation(summary = "根据门店id 获得酒店楼层列表")
    public CommonResult<List<FloorDO>> getFloorList(@Valid FloorPageReqVO pageReqVO) {
        List<FloorDO> floorListByStoreId = floorService.getFloorList(pageReqVO);
        return success(floorListByStoreId);
    }

    @PostMapping("/create")
    @Operation(summary = "新增酒店楼层")
    @PreAuthorize("@ss.hasPermission('hotel:floor:create')")
    public CommonResult<Long> createFloor(@Valid @RequestBody FloorCreateReqVO reqVO) {
        return success(floorService.createFloor(reqVO));
    }

}