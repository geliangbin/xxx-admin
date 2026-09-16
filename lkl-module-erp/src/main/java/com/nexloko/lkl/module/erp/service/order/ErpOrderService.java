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

    /**
     * 取消订单（置状态为 0-已取消）
     *
     * @param orderId 订单编号
     */
    void cancelOrder(Long orderId);

    /**
     * 确认订单（待确认 1 -> 已确认 2）
     *
     * @param orderId 订单编号
     */
    void confirmOrder(Long orderId);

    /**
     * 子单据推进订单状态（单调递增，不回退）
     *
     * 规则：
     * 1. 订单编号、目标状态为空时直接返回；
     * 2. 已取消(0)、已完成(10) 属于终态，不再被推进；
     * 3. 仅当目标状态大于当前状态时才更新，避免子单据乱序创建导致状态倒退。
     *
     * @param orderId 订单编号
     * @param status 目标状态
     */
    void advanceOrderStatus(Long orderId, Integer status);

}