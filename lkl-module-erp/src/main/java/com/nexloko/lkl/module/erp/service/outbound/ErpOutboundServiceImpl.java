package com.nexloko.lkl.module.erp.service.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundItemDO;
import com.nexloko.lkl.module.erp.dal.mysql.outbound.ErpOutboundItemMapper;
import com.nexloko.lkl.module.erp.dal.mysql.outbound.ErpOutboundMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import com.nexloko.lkl.module.erp.service.purchase.ErpPurchaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.OUTBOUND_NOT_EXISTS;

/**
 * ERP 出库单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpOutboundServiceImpl implements ErpOutboundService {

    @Resource
    private ErpOutboundMapper outboundMapper;

    @Resource
    private ErpOutboundItemMapper outboundItemMapper;

    @Resource
    private ErpOrderService orderService;

    @Resource
    private ErpPurchaseService purchaseService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createOutbound(ErpOutboundSaveReqVO createReqVO) {
        ErpOutboundDO outbound = ErpOutboundDO.builder()
                .outboundNo(generateOutboundNo())
                .purchaseId(createReqVO.getPurchaseId())
                .purchaseNo(createReqVO.getPurchaseNo())
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .factoryId(createReqVO.getFactoryId())
                .factoryName(createReqVO.getFactoryName())
                .outboundDate(createReqVO.getOutboundDate())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .build();
        // 从关联销售订单冗余门店信息，供按门店维度查询
        fillStoreInfo(outbound, createReqVO.getOrderId());
        outboundMapper.insert(outbound);

        if (createReqVO.getItems() != null) {
            for (ErpOutboundSaveReqVO.ErpOutboundItemSaveReqVO itemReqVO : createReqVO.getItems()) {
                ErpOutboundItemDO item = ErpOutboundItemDO.builder()
                        .outboundId(outbound.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .build();
                outboundItemMapper.insert(item);
            }
        }

        // 出库单创建：推进销售订单到 待出库(3)
        if (createReqVO.getOrderId() != null) {
            orderService.advanceOrderStatus(createReqVO.getOrderId(), 3);
        }

        if (createReqVO.getPurchaseId() != null) {
            syncPurchaseStatus(createReqVO.getPurchaseId(), createReqVO.getStatus());
        }

        return outbound.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOutbound(ErpOutboundSaveReqVO updateReqVO) {
        validateOutboundExists(updateReqVO.getId());
        ErpOutboundDO updateObj = ErpOutboundDO.builder()
                .id(updateReqVO.getId())
                .purchaseId(updateReqVO.getPurchaseId())
                .purchaseNo(updateReqVO.getPurchaseNo())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .factoryId(updateReqVO.getFactoryId())
                .factoryName(updateReqVO.getFactoryName())
                .outboundDate(updateReqVO.getOutboundDate())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        // 从关联销售订单冗余门店信息，供按门店维度查询
        fillStoreInfo(updateObj, updateReqVO.getOrderId());
        outboundMapper.updateById(updateObj);

        if (updateReqVO.getItems() != null) {
            outboundItemMapper.deleteByOutboundId(updateReqVO.getId());
            for (ErpOutboundSaveReqVO.ErpOutboundItemSaveReqVO itemReqVO : updateReqVO.getItems()) {
                ErpOutboundItemDO item = ErpOutboundItemDO.builder()
                        .outboundId(updateReqVO.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .build();
                outboundItemMapper.insert(item);
            }
        }

        // 编辑时也按出库状态联动采购单
        if (updateReqVO.getPurchaseId() != null) {
            syncPurchaseStatus(updateReqVO.getPurchaseId(), updateReqVO.getStatus());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteOutbound(Long id) {
        validateOutboundExists(id);
        outboundMapper.deleteById(id);
        outboundItemMapper.deleteByOutboundId(id);
    }

    private void validateOutboundExists(Long id) {
        if (outboundMapper.selectById(id) == null) {
            throw exception(OUTBOUND_NOT_EXISTS);
        }
    }

    /**
     * 从关联销售订单填充门店信息
     *
     * @param outbound 出库单
     * @param orderId 关联销售订单编号
     */
    private void fillStoreInfo(ErpOutboundDO outbound, Long orderId) {
        if (orderId == null) {
            return;
        }
        ErpOrderDO order = orderService.getOrder(orderId);
        if (order != null) {
            outbound.setStoreId(order.getStoreId());
            outbound.setStoreName(order.getStoreName());
        }
    }

    private String generateOutboundNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String seq = String.valueOf(System.currentTimeMillis() % 1000000);
        return "OB" + dateStr + seq;
    }

    @Override
    public ErpOutboundDO getOutbound(Long id) {
        return outboundMapper.selectById(id);
    }

    @Override
    public PageResult<ErpOutboundDO> getOutboundPage(ErpOutboundPageReqVO pageReqVO) {
        return outboundMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpOutboundDO> getOutboundList() {
        return outboundMapper.selectList();
    }

    @Override
    public List<ErpOutboundDO> getOutboundListByStoreId(Long storeId) {
        if (storeId == null) {
            return new ArrayList<>();
        }
        return outboundMapper.selectListByStoreId(storeId);
    }

    @Override
    public void updateOutboundStatus(Long outboundId, Integer status) {
        ErpOutboundDO outbound = outboundMapper.selectById(outboundId);
        if (outbound != null) {
            outbound.setStatus(status);
            outboundMapper.updateById(outbound);
            // 已出库(2)：联动采购单置为已完成(3)
            if (status != null && status == 2 && outbound.getPurchaseId() != null) {
                purchaseService.updatePurchaseStatus(outbound.getPurchaseId(), 3);
            }
        }
    }

    /**
     * 根据出库单状态联动采购单状态
     *
     * @param purchaseId 采购单编号
     * @param outboundStatus 出库单状态：1-待出库 -> 采购中(2)；2-已出库 -> 已完成(3)
     */
    private void syncPurchaseStatus(Long purchaseId, Integer outboundStatus) {
        if (purchaseId == null || outboundStatus == null) {
            return;
        }
        if (outboundStatus == 1) {
            purchaseService.updatePurchaseStatus(purchaseId, 2);
        } else if (outboundStatus == 2) {
            purchaseService.updatePurchaseStatus(purchaseId, 3);
        }
    }

}