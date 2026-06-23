package com.nexloko.lkl.module.hotel.controller.admin.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import com.nexloko.lkl.module.hotel.service.alert.AlertReceiverService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 飞房/异常告警接收人")
@RestController
@RequestMapping("/hotel/alert-receiver")
@Validated
public class AlertReceiverController {

    @Resource
    private AlertReceiverService alertReceiverService;

    @PostMapping("/create")
    @Operation(summary = "创建告警接收人")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:create')")
    public CommonResult<Long> createReceiver(@Valid @RequestBody AlertReceiverSaveReqVO createReqVO) {
        return success(alertReceiverService.createReceiver(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新告警接收人")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:update')")
    public CommonResult<Boolean> updateReceiver(@Valid @RequestBody AlertReceiverSaveReqVO updateReqVO) {
        alertReceiverService.updateReceiver(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除告警接收人")
    @Parameter(name = "id", description = "接收人ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:delete')")
    public CommonResult<Boolean> deleteReceiver(@RequestParam("id") Long id) {
        alertReceiverService.deleteReceiver(id);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得告警接收人")
    @Parameter(name = "id", description = "接收人ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:query')")
    public CommonResult<AlertReceiverRespVO> getReceiver(@RequestParam("id") Long id) {
        AlertReceiverDO receiver = alertReceiverService.getReceiver(id);
        return success(BeanUtils.toBean(receiver, AlertReceiverRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得告警接收人分页")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:query')")
    public CommonResult<PageResult<AlertReceiverRespVO>> getReceiverPage(@Valid AlertReceiverPageReqVO pageReqVO) {
        PageResult<AlertReceiverDO> pageResult = alertReceiverService.getReceiverPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, AlertReceiverRespVO.class));
    }
}
