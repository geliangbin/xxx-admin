package com.nexloko.lkl.module.erp.service.delivery;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliverySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.delivery.ErpDeliveryDO;
import com.nexloko.lkl.module.erp.dal.mysql.delivery.ErpDeliveryMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import com.nexloko.lkl.module.erp.service.outbound.ErpOutboundService;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.DELIVERY_NOT_EXISTS;

/**
 * ERP 发货单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpDeliveryServiceImpl implements ErpDeliveryService {

    @Resource
    private ErpDeliveryMapper deliveryMapper;

    @Resource
    private ErpOrderService orderService;

    @Resource
    private ErpOutboundService outboundService;

    @Override
    public Long createDelivery(ErpDeliverySaveReqVO createReqVO) {
        ErpDeliveryDO delivery = ErpDeliveryDO.builder()
                .deliveryNo(generateDeliveryNo())
                .outboundId(createReqVO.getOutboundId())
                .outboundNo(resolveOutboundNo(createReqVO.getOutboundId(), createReqVO.getOutboundNo()))
                .orderId(createReqVO.getOrderId())
                .orderNo(resolveOrderNo(createReqVO.getOrderId(), createReqVO.getOrderNo()))
                .storeId(ErpStoreContext.getStoreId())
                .logisticsCompany(createReqVO.getLogisticsCompany())
                .logisticsNo(createReqVO.getLogisticsNo())
                .deliveryDate(createReqVO.getDeliveryDate())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        deliveryMapper.insert(delivery);

        // 发货单创建：推进销售订单到 待发货(4)
        if (createReqVO.getOrderId() != null) {
            orderService.advanceOrderStatus(createReqVO.getOrderId(), 4);
        }

        // 已发货(2)：联动出库单置为已出库（进而联动采购单完成）
        if (createReqVO.getStatus() != null && createReqVO.getStatus() == 2
                && createReqVO.getOutboundId() != null) {
            outboundService.updateOutboundStatus(createReqVO.getOutboundId(), 2);
        }

        return delivery.getId();
    }

    @Override
    public void updateDelivery(ErpDeliverySaveReqVO updateReqVO) {
        validateDeliveryExists(updateReqVO.getId());
        ErpDeliveryDO updateObj = ErpDeliveryDO.builder()
                .id(updateReqVO.getId())
                .outboundId(updateReqVO.getOutboundId())
                .outboundNo(resolveOutboundNo(updateReqVO.getOutboundId(), updateReqVO.getOutboundNo()))
                .orderId(updateReqVO.getOrderId())
                .orderNo(resolveOrderNo(updateReqVO.getOrderId(), updateReqVO.getOrderNo()))
                .logisticsCompany(updateReqVO.getLogisticsCompany())
                .logisticsNo(updateReqVO.getLogisticsNo())
                .deliveryDate(updateReqVO.getDeliveryDate())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        deliveryMapper.updateById(updateObj);
    }

    @Override
    public void deleteDelivery(Long id) {
        validateDeliveryExists(id);
        deliveryMapper.deleteById(id);
    }

    private void validateDeliveryExists(Long id) {
        if (deliveryMapper.selectById(id) == null) {
            throw exception(DELIVERY_NOT_EXISTS);
        }
    }

    private String generateDeliveryNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String seq = String.valueOf(System.currentTimeMillis() % 1000000);
        return "DL" + dateStr + seq;
    }

    @Override
    public ErpDeliveryDO getDelivery(Long id) {
        return deliveryMapper.selectById(id);
    }

    @Override
    public PageResult<ErpDeliveryDO> getDeliveryPage(ErpDeliveryPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return deliveryMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpDeliveryDO> getDeliveryList() {
        return deliveryMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

    @Override
    public void updateDeliveryStatus(Long deliveryId, Integer status) {
        ErpDeliveryDO delivery = deliveryMapper.selectById(deliveryId);
        if (delivery != null) {
            delivery.setStatus(status);
            deliveryMapper.updateById(delivery);
        }
    }

    /**
     * 解析出库单号：优先使用传入的出库单号，若为空则根据出库单ID查询
     */
    private String resolveOutboundNo(Long outboundId, String outboundNo) {
        if (outboundNo != null && !outboundNo.isEmpty()) {
            return outboundNo;
        }
        if (outboundId != null) {
            var outbound = outboundService.getOutbound(outboundId);
            if (outbound != null) {
                return outbound.getOutboundNo();
            }
        }
        return null;
    }

    /**
     * 解析订单号：优先使用传入的订单号，若为空则根据订单ID查询
     */
    private String resolveOrderNo(Long orderId, String orderNo) {
        if (orderNo != null && !orderNo.isEmpty()) {
            return orderNo;
        }
        if (orderId != null) {
            var order = orderService.getOrder(orderId);
            if (order != null) {
                return order.getOrderNo();
            }
        }
        return null;
    }

}