package com.nexloko.lkl.module.erp.service.order;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 订单 Service 接口
 *
 * @author lkl
 */
public interface ErpOrderService {

    /**
     * 创建订单
     */
    Long createOrder(@Valid ErpOrderSaveReqVO createReqVO);

    /**
     * 更新订单
     */
    void updateOrder(@Valid ErpOrderSaveReqVO updateReqVO);

    /**
     * 删除订单
     */
    void deleteOrder(Long id);

    /**
     * 获得订单
     */
    ErpOrderDO getOrder(Long id);

    /**
     * 获得订单分页
     */
    PageResult<ErpOrderDO> getOrderPage(ErpOrderPageReqVO pageReqVO);

    /**
     * 获得订单列表
     */
    List<ErpOrderDO> getOrderList();

    /**
     * 更新订单状态
     *
     * @param orderId 订单编号
     * @param status 新状态
     */
    void updateOrderStatus(Long orderId, Integer status);

}