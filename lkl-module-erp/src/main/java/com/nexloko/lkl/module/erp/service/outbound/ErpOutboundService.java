package com.nexloko.lkl.module.erp.service.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 出库单 Service 接口
 *
 * @author lkl
 */
public interface ErpOutboundService {

    /**
     * 创建出库单
     */
    Long createOutbound(@Valid ErpOutboundSaveReqVO createReqVO);

    /**
     * 更新出库单
     */
    void updateOutbound(@Valid ErpOutboundSaveReqVO updateReqVO);

    /**
     * 删除出库单
     */
    void deleteOutbound(Long id);

    /**
     * 获得出库单
     */
    ErpOutboundDO getOutbound(Long id);

    /**
     * 获得出库单分页
     */
    PageResult<ErpOutboundDO> getOutboundPage(ErpOutboundPageReqVO pageReqVO);

    /**
     * 获得出库单列表
     */
    List<ErpOutboundDO> getOutboundList();

    /**
     * 更新出库单状态
     *
     * @param outboundId 出库单编号
     * @param status 新状态
     */
    void updateOutboundStatus(Long outboundId, Integer status);

    /**
     * 按门店（酒店）获得出库单列表
     *
     * @param storeId 门店编号，对应 h_store.id
     * @return 该门店下的出库单列表
     */
    List<ErpOutboundDO> getOutboundListByStoreId(Long storeId);

}