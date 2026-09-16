package com.nexloko.lkl.module.erp.service.delivery;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliverySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.delivery.ErpDeliveryDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 发货单 Service 接口
 *
 * @author lkl
 */
public interface ErpDeliveryService {

    /**
     * 创建发货单
     */
    Long createDelivery(@Valid ErpDeliverySaveReqVO createReqVO);

    /**
     * 更新发货单
     */
    void updateDelivery(@Valid ErpDeliverySaveReqVO updateReqVO);

    /**
     * 删除发货单
     */
    void deleteDelivery(Long id);

    /**
     * 获得发货单
     */
    ErpDeliveryDO getDelivery(Long id);

    /**
     * 获得发货单分页
     */
    PageResult<ErpDeliveryDO> getDeliveryPage(ErpDeliveryPageReqVO pageReqVO);

    /**
     * 获得发货单列表
     */
    List<ErpDeliveryDO> getDeliveryList();

    /**
     * 更新发货单状态
     *
     * @param deliveryId 发货单编号
     * @param status 新状态
     */
    void updateDeliveryStatus(Long deliveryId, Integer status);

}