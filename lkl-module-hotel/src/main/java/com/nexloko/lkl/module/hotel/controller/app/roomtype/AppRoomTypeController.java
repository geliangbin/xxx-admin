package com.nexloko.lkl.module.hotel.controller.app.roomtype;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.service.roomtype.RoomTypeService;
import io.swagger.v3.oas.annotations.Operation;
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

@Tag(name = "管理后台 - 房型")
@RestController
@RequestMapping("/hotel/room/type")
@Validated
public class AppRoomTypeController {

    @Resource
    private RoomTypeService roomTypeService;

    @GetMapping("/list")
    @Operation(summary = "获得当前门店房型列表")
    public CommonResult<List<RoomTypeRespVO>> getRoomTypeList(
            @RequestParam("storeId") @NotNull(message = "所属门店不能为空") Long storeId) {
        List<RoomTypeDO> list = roomTypeService.getRoomTypeList(storeId);
        return success(BeanUtils.toBean(list, RoomTypeRespVO.class));
    }

}