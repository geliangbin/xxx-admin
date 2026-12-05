package com.nexloko.lkl.module.hotel.controller.admin.roomextension;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.module.hotel.controller.admin.roomextension.dto.RoomExtensionApproveDTO;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.service.roomextension.RoomExtensionService;

@Tag(name = "管理后台 - 续房")
@RestController
@RequestMapping("/hotel/room-extension")
@Validated
public class RoomExtensionController {

    @Resource
    private RoomExtensionService roomExtensionService;

    @PostMapping("/create")
    @Operation(summary = "创建续房")
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:create')")
    public CommonResult<Long> createRoomExtension(@Valid @RequestBody RoomExtensionSaveReqVO createReqVO) {
        return success(roomExtensionService.createRoomExtension(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新续房")
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:update')")
    public CommonResult<Boolean> updateRoomExtension(@Valid @RequestBody RoomExtensionSaveReqVO updateReqVO) {
        roomExtensionService.updateRoomExtension(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除续房")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:delete')")
    public CommonResult<Boolean> deleteRoomExtension(@RequestParam("id") Long id) {
        roomExtensionService.deleteRoomExtension(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除续房")
                @PreAuthorize("@ss.hasPermission('hotel:room-extension:delete')")
    public CommonResult<Boolean> deleteRoomExtensionList(@RequestParam("ids") List<Long> ids) {
        roomExtensionService.deleteRoomExtensionListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得续房")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:query')")
    public CommonResult<RoomExtensionRespVO> getRoomExtension(@RequestParam("id") Long id) {
        RoomExtensionDO roomExtension = roomExtensionService.getRoomExtension(id);
        return success(BeanUtils.toBean(roomExtension, RoomExtensionRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得续房分页")
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:query')")
    public CommonResult<PageResult<RoomExtensionRespVO>> getRoomExtensionPage(@Valid RoomExtensionPageReqVO pageReqVO) {
        PageResult<RoomExtensionDO> pageResult = roomExtensionService.getRoomExtensionPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, RoomExtensionRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出续房 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:room-extension:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportRoomExtensionExcel(@Valid RoomExtensionPageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<RoomExtensionDO> list = roomExtensionService.getRoomExtensionPage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "续房.xls", "数据", RoomExtensionRespVO.class,
                        BeanUtils.toBean(list, RoomExtensionRespVO.class));
    }


    /**
     * 完结续房申请
     *
     * 同时更改：
     * 1. 续房申请表状态
     * 2. 聊天消息表状态
     *
     * @param approveReqVOList 完结续房申请参数集合
     * @return 操作结果
     */
    @PostMapping("/approve")
    @Operation(summary = "完结续房申请")
//    @PreAuthorize("@ss.hasPermission('hotel:room-extension:approve')")
    public CommonResult<Boolean> approveRoomExtension(@Valid @RequestBody List<RoomExtensionApproveReqVO> approveReqVOList) {
        if (approveReqVOList == null || approveReqVOList.isEmpty()) {
            throw exception(HOTEL_ROOM_EXTENSION_030);
        }

        for (RoomExtensionApproveReqVO approveReqVO : approveReqVOList) {
            if (approveReqVO == null) {
                throw exception(HOTEL_ROOM_EXTENSION_030);
            }
            roomExtensionService.approve(
                    approveReqVO.getRequestId(),
                    approveReqVO.getChatId(),
                    approveReqVO.getStoreId()
            );
        }

        return success(true);
    }


    /**
     * 拒绝续房申请
     *
     * @param rejectReqVOList 拒绝续房申请参数集合
     * @return 是否成功
     */
    @PostMapping("/reject")
    @Operation(summary = "拒绝续房申请")
//    @PreAuthorize("@ss.hasPermission('hotel:room-extension:reject')")
    public CommonResult<Boolean> rejectRoomExtension(@Valid @RequestBody List<RoomExtensionRejectReqVO> rejectReqVOList) {
        if (rejectReqVOList == null || rejectReqVOList.isEmpty()) {
            throw exception(HOTEL_ROOM_EXTENSION_031);
        }

        for (RoomExtensionRejectReqVO rejectReqVO : rejectReqVOList) {
            if (rejectReqVO == null) {
                throw exception(HOTEL_ROOM_EXTENSION_031);
            }
            roomExtensionService.rejectRequest(
                    rejectReqVO.getRequestId(),
                    rejectReqVO.getChatId(),
                    rejectReqVO.getStoreId(),
                    rejectReqVO.getReason()
            );
        }

        return success(true);
    }

}