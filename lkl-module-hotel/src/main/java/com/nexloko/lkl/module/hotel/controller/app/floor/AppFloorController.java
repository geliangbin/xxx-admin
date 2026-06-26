package com.nexloko.lkl.module.hotel.controller.app.floor;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.floor.vo.FloorPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.service.app.floor.AppFloorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 楼层")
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

}