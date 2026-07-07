package com.nexloko.lkl.module.hotel.controller.app.room;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomCleanedReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;


@Tag(name = "企业端 - 房间")
@RestController
@RequestMapping("/hotel/room")
@Validated
@Slf4j
public class AppRoomController {

    @Resource
    private RoomService roomService;

    @GetMapping("/page")
    @Operation(summary = "根据门店ID获得房态列表")
    @Parameter(name = "storeId", description = "门店ID", required = true, example = "1")
    public CommonResult<List<RoomStatusRespVO>> getRoomStatusListByStoreId(@RequestParam("storeId") Long storeId) {
        return success(roomService.getRoomStatusListByStoreId(storeId));
    }

    @PutMapping("/cleaned")
    @Operation(summary = "切换房间清洁状态")
    public CommonResult<Boolean> cleaned(@Valid @RequestBody RoomCleanedReqVO reqVO) {
        roomService.cleaned(reqVO);
        return success(true);
    }

}