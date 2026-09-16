package com.nexloko.lkl.module.hotel.controller.app.erp.outbound;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import com.nexloko.lkl.module.erp.service.outbound.ErpOutboundService;
import com.nexloko.lkl.module.hotel.controller.app.erp.outbound.vo.AppErpOutboundRespVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 酒店端 - ERP 出库单
 *
 * <p>按门店（h_store.id）查询该门店下的出库单信息。</p>
 */
@Tag(name = "酒店端 - ERP 出库单")
@RestController
@RequestMapping("/hotel/erp-outbound")
@Validated
@Slf4j
public class AppErpOutboundController {

    @Resource
    private ErpOutboundService erpOutboundService;

    @GetMapping("/list")
    @Operation(summary = "按门店获取出库单列表")
    @Parameter(name = "storeId", description = "门店编号，对应 h_store.id", required = true, example = "1")
    public CommonResult<List<AppErpOutboundRespVO>> getOutboundListByStoreId(Long storeId) {
        if (storeId == null) {
            return success(Collections.emptyList());
        }
        List<ErpOutboundDO> list = erpOutboundService.getOutboundListByStoreId(storeId);
        return success(BeanUtils.toBean(list, AppErpOutboundRespVO.class));
    }

}
