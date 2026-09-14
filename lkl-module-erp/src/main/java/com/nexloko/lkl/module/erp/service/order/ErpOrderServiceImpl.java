package com.nexloko.lkl.module.erp.service.order;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderItemDO;
import com.nexloko.lkl.module.erp.dal.mysql.order.ErpOrderItemMapper;
import com.nexloko.lkl.module.erp.dal.mysql.order.ErpOrderMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.ORDER_NOT_EXISTS;

/**
 * ERP 订单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpOrderServiceImpl implements ErpOrderService {

    @Resource
    private ErpOrderMapper orderMapper;

    @Resource
    private ErpOrderItemMapper orderItemMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOrder(ErpOrderSaveReqVO createReqVO) {
        ErpOrderDO order = ErpOrderDO.builder()
                .orderNo(generateOrderNo())
                .customerId(createReqVO.getCustomerId())
                .customerName(createReqVO.getCustomerName())
                .storeId(createReqVO.getStoreId())
                .storeName(createReqVO.getStoreName())
                .orderDate(createReqVO.getOrderDate())
                .expectedInstallDate(createReqVO.getExpectedInstallDate())
                .totalAmount(createReqVO.getTotalAmount())
                .paymentType(createReqVO.getPaymentType())
                .prepaidAmount(createReqVO.getPrepaidAmount())
                .finalAmount(createReqVO.getFinalAmount())
                .paidAmount(createReqVO.getPaidAmount())
                .paymentStatus(createReqVO.getPaymentStatus())
                .status(createReqVO.getStatus() != null ? createReqVO.getStatus() : 1)
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        orderMapper.insert(order);

        if (createReqVO.getItems() != null) {
            for (ErpOrderSaveReqVO.ErpOrderItemSaveReqVO itemReqVO : createReqVO.getItems()) {
                ErpOrderItemDO item = ErpOrderItemDO.builder()
                        .orderId(order.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .price(itemReqVO.getUnitPrice())
                        .amount(itemReqVO.getTotalPrice())
                        .build();
                orderItemMapper.insert(item);
            }
        }

        return order.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrder(ErpOrderSaveReqVO updateReqVO) {
        validateOrderExists(updateReqVO.getId());
        ErpOrderDO updateObj = ErpOrderDO.builder()
                .id(updateReqVO.getId())
                .customerId(updateReqVO.getCustomerId())
                .customerName(updateReqVO.getCustomerName())
                .storeId(updateReqVO.getStoreId())
                .storeName(updateReqVO.getStoreName())
                .orderDate(updateReqVO.getOrderDate())
                .expectedInstallDate(updateReqVO.getExpectedInstallDate())
                .totalAmount(updateReqVO.getTotalAmount())
                .paymentType(updateReqVO.getPaymentType())
                .prepaidAmount(updateReqVO.getPrepaidAmount())
                .finalAmount(updateReqVO.getFinalAmount())
                .paidAmount(updateReqVO.getPaidAmount())
                .paymentStatus(updateReqVO.getPaymentStatus())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        orderMapper.updateById(updateObj);

        if (updateReqVO.getItems() != null) {
            orderItemMapper.deleteByOrderId(updateReqVO.getId());
            for (ErpOrderSaveReqVO.ErpOrderItemSaveReqVO itemReqVO : updateReqVO.getItems()) {
                ErpOrderItemDO item = ErpOrderItemDO.builder()
                        .orderId(updateReqVO.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .price(itemReqVO.getUnitPrice())
                        .amount(itemReqVO.getTotalPrice())
                        .build();
                orderItemMapper.insert(item);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOrder(Long id) {
        validateOrderExists(id);
        orderMapper.deleteById(id);
        orderItemMapper.deleteByOrderId(id);
    }

    private void validateOrderExists(Long id) {
        if (orderMapper.selectById(id) == null) {
            throw exception(ORDER_NOT_EXISTS);
        }
    }

    private String generateOrderNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String seq = String.valueOf(System.currentTimeMillis() % 1000000);
        return "ORD" + dateStr + seq;
    }

    @Override
    public ErpOrderDO getOrder(Long id) {
        return orderMapper.selectById(id);
    }

    @Override
    public PageResult<ErpOrderDO> getOrderPage(ErpOrderPageReqVO pageReqVO) {
        return orderMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpOrderDO> getOrderList() {
        return orderMapper.selectList();
    }

    @Override
    public void updateOrderStatus(Long orderId, Integer status) {
        ErpOrderDO order = orderMapper.selectById(orderId);
        if (order != null) {
            order.setStatus(status);
            orderMapper.updateById(order);
        }
    }

}