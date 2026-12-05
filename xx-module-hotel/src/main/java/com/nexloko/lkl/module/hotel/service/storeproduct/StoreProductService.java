package com.nexloko.lkl.module.hotel.service.storeproduct;

import java.util.List;

/**
 * 门店-可分配硬件产品 Service 接口
 */
public interface StoreProductService {

    /** 查询门店已分配的产品 ID 列表 */
    List<Long> getAssignedProductIds(Long storeId);

    /** 全量替换门店分配的产品（productIds 为空表示清空） */
    void assign(Long storeId, List<Long> productIds);

}
