package com.nexloko.lkl.module.hotel.controller.app.erp.outbound;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.app.erp.outbound.vo.AppErpUnionRespVO;
import com.nexloko.lkl.module.hotel.service.app.erp.AppErpOutboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 酒店端 - ERP 出库单 / 签收 / 验收 统一列表
 *
 * <p>聚合逻辑下沉到 {@link AppErpOutboundService}，本控制器仅做参数接收与结果返回。</p>
 */
@Tag(name = "酒店端 - ERP 出库单/签收/验收")
@RestController
@RequestMapping("/hotel/erp-outbound")
@Validated
public class AppErpOutboundController {

    @Resource
    private AppErpOutboundService appErpOutboundService;

    @GetMapping("/list")
    @Operation(summary = "按门店获取出库单/签收/验收统一列表（含附件）")
    @Parameter(name = "storeId", description = "门店编号，对应 h_store.id", required = true, example = "1")
    public CommonResult<List<AppErpUnionRespVO>> getUnionListByStoreId(Long storeId) {
        return success(appErpOutboundService.getUnionListByStoreId(storeId));
    }

}
