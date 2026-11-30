package com.nexloko.lkl.module.hotel.service.store;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 门店 Service 接口
 *
 * @author 耐克斯
 */
public interface StoreService {

    /**
     * 创建门店
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createStore(@Valid StoreSaveReqVO createReqVO);

    /**
     * 更新门店
     *
     * @param updateReqVO 更新信息
     */
    void updateStore(@Valid StoreSaveReqVO updateReqVO);

    /**
     * 删除门店
     *
     * @param id 编号
     */
    void deleteStore(Long id);

    /**
    * 批量删除门店
    *
    * @param ids 编号
    */
    void deleteStoreListByIds(List<Long> ids);

    /**
     * 获得门店
     *
     * @param id 编号
     * @return 门店
     */
    StoreDO getStore(Long id);

    /**
     * 获得门店分页
     *
     * @param pageReqVO 分页查询
     * @return 门店分页
     */
    PageResult<StoreDO> getStorePage(StorePageReqVO pageReqVO);

    /**
     * 获取酒店
     * @return
     */
    List<StoreDO> getStoreList();


    /**
     * 获得门店基本信息
     *
     * 逻辑：
     * 1. 如果传入 storeId，则查询指定门店
     * 2. 如果没有传 storeId，则查询当前租户最新的一条门店
     *
     * @param storeId 门店ID，可为空
     * @return 门店基本信息
     */
    StoreBasicInfoRespVO getStoreBasicInfo(Long storeId);


    /**
     * 获得门店写卡配置。
     */
    default StoreCardConfigRespVO getStoreCardConfig(Long storeId) {
        return getStoreCardConfig(storeId, null);
    }

    StoreCardConfigRespVO getStoreCardConfig(Long storeId, String cardNumber);

    /**
     * 更新门店写卡配置。
     */
    void updateStoreCardConfig(@Valid StoreCardConfigSaveReqVO reqVO);

    /**
     * 后端生成并回写门店 baseId。
     */
    StoreBaseIdGenerateRespVO generateStoreBaseId(@Valid StoreBaseIdGenerateReqVO reqVO);


    /**
     * 获得当前登录用户可访问的门店简单列表
     *
     * 规则：
     * 1. 超级管理员 / 租户管理员：返回当前租户下全部门店
     * 2. 普通用户：返回用户被授权的门店
     *
     * @return 门店简单列表
     */
    List<StoreSimpleRespVO> getVisitStoreSimpleList();


    /**
     * 获得当前登录用户可见的门店 ID 集合
     *
     * 返回规则：
     * 1. 返回 null：表示管理员，可以看当前租户下全部门店
     * 2. 返回空集合：表示普通员工没有授权任何门店
     * 3. 返回非空集合：表示普通员工只能访问这些门店
     */
    List<Long> getCurrentUserVisibleStoreIds();

    /**
     * 校验当前登录用户是否可以访问指定门店
     *
     * @param storeId 门店ID
     */
    void validateCurrentUserCanAccessStore(Long storeId);



}