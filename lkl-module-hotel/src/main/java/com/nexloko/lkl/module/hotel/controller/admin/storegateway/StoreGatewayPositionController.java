package com.nexloko.lkl.module.hotel.controller.admin.storegateway;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionSummaryVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayCandidateRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreBindReqVO;
import com.nexloko.lkl.module.hotel.service.storegateway.StoreGatewayPositionManageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 固定位置网关")
@RestController
@RequestMapping("/hotel/store-gateway")
@Validated
public class StoreGatewayPositionController {
    @Resource private StoreGatewayPositionManageService service;

    @GetMapping("/summary")
    @Operation(summary = "固定位置网关总览（门店级归属，不计入房间数）")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<StoreGatewayPositionSummaryVO> summary(@RequestParam("storeId") Long storeId) {
        return success(service.summary(storeId));
    }

    @GetMapping("/page")
    @Operation(summary = "固定位置网关分页（兼容 room_id=0/NULL）")
    @PreAuthorize("@ss.hasPermission('hotel:room:query')")
    public CommonResult<PageResult<StoreGatewayPositionRespVO>> page(@Valid StoreGatewayPositionPageReqVO req) {
        return success(service.page(req));
    }

    @GetMapping("/candidates")
    @Operation(summary = "模糊搜索网关设备（包含已绑定设备及占用位置），最多 50 条")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<List<StoreGatewayCandidateRespVO>> candidates(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "subType", required = false) String subType,
            @RequestParam("keyword") String keyword) {
        return success(service.candidates(storeId, subType, keyword));
    }

    @PostMapping("/bind")
    @Operation(summary = "平台为网关绑定固定位置")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> bind(@Valid @RequestBody GatewayStoreBindReqVO req) {
        service.bind(req);
        return success(true);
    }

    @DeleteMapping("/unbind")
    @Operation(summary = "解除固定位置网关归属；有效子设备未解绑时禁止")
    @PreAuthorize("@ss.hasPermission('hotel:room:update')")
    public CommonResult<Boolean> unbind(@RequestParam("storeId") Long storeId,
                                         @RequestParam("bindId") Long bindId) {
        service.unbind(storeId, bindId);
        return success(true);
    }
}
