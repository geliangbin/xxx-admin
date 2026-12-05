package com.nexloko.lkl.module.hotel.controller.app.store;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.app.store.AppStoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 小程序 - 门店
 * <p>
 * 提供小程序门店相关接口
 */
@Tag(name = "企业端 - 门店")
@RestController
@RequestMapping("/hotel/store")
@Validated
@Slf4j
public class AppStoreController {

    @Resource
    private AppStoreService appStoreService;


    @GetMapping("/list")
    @Operation(summary = "获取门店列表")
    public CommonResult<List<StoreDO>> getStoreList(String name) {
        return success(appStoreService.getStoreList(name));
    }

    @GetMapping("/store-products")
    @Operation(summary = "获取门店已分配且启用的硬件产品列表")
    public CommonResult<List<IotProductRespVO>> getStoreProducts(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "roomId", required = false) Long roomId) {
        return success(appStoreService.getStoreProducts(storeId, roomId));
    }
}