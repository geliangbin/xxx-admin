package com.nexloko.lkl.module.hotel.service.app.store;


import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.app.store.vo.AppStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;

import java.util.List;

/**
 * 小程序门店 Service 接口
 */
public interface AppStoreService {

    /**
     * 获取门店列表
     * @param name 门店名称（可选，模糊搜索）
     * @return 门店列表
     */
    List<StoreDO> getStoreList(String name);

    /**
     * 获取门店已分配且启用的硬件产品列表（供小程序按门店展示硬件）。
     *
     * @param storeId 门店 ID
     * @return 已分配且 status=1 的产品 VO 列表；无权限或为空时返回空列表
     */
    List<IotProductRespVO> getStoreProducts(Long storeId);

}