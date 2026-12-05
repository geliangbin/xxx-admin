    package com.nexloko.lkl.module.erp.service.purchase;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchasePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchaseSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseDO;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseItemDO;
import com.nexloko.lkl.module.erp.dal.mysql.purchase.ErpPurchaseItemMapper;
import com.nexloko.lkl.module.erp.dal.mysql.purchase.ErpPurchaseMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.PURCHASE_NOT_EXISTS;

/**
 * ERP 采购单 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpPurchaseServiceImpl implements ErpPurchaseService {

    @Resource
    private ErpPurchaseMapper purchaseMapper;

    @Resource
    private ErpPurchaseItemMapper purchaseItemMapper;

    @Resource
    private ErpOrderService orderService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPurchase(ErpPurchaseSaveReqVO createReqVO) {
        ErpPurchaseDO purchase = ErpPurchaseDO.builder()
                .purchaseNo(generatePurchaseNo())
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .storeId(ErpStoreContext.getStoreId())
                .factoryId(createReqVO.getFactoryId())
                .factoryName(createReqVO.getFactoryName())
                .purchaseDate(createReqVO.getPurchaseDate())
                .expectedDeliveryDate(createReqVO.getExpectedDeliveryDate())
                .totalAmount(createReqVO.getTotalAmount())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        purchaseMapper.insert(purchase);

        if (createReqVO.getItems() != null) {
            for (ErpPurchaseSaveReqVO.ErpPurchaseItemSaveReqVO itemReqVO : createReqVO.getItems()) {
                ErpPurchaseItemDO item = ErpPurchaseItemDO.builder()
                        .purchaseId(purchase.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .price(itemReqVO.getUnitPrice())
                        .amount(itemReqVO.getTotalPrice())
                        .build();
                purchaseItemMapper.insert(item);
            }
        }

        // 采购单创建：推进销售订单到 已确认(2)
        if (createReqVO.getOrderId() != null) {
            orderService.advanceOrderStatus(createReqVO.getOrderId(), 2);
        }

        return purchase.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePurchase(ErpPurchaseSaveReqVO updateReqVO) {
        validatePurchaseExists(updateReqVO.getId());
        ErpPurchaseDO updateObj = ErpPurchaseDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .factoryId(updateReqVO.getFactoryId())
                .factoryName(updateReqVO.getFactoryName())
                .purchaseDate(updateReqVO.getPurchaseDate())
                .expectedDeliveryDate(updateReqVO.getExpectedDeliveryDate())
                .totalAmount(updateReqVO.getTotalAmount())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        purchaseMapper.updateById(updateObj);

        if (updateReqVO.getItems() != null) {
            purchaseItemMapper.deleteByPurchaseId(updateReqVO.getId());
            for (ErpPurchaseSaveReqVO.ErpPurchaseItemSaveReqVO itemReqVO : updateReqVO.getItems()) {
                ErpPurchaseItemDO item = ErpPurchaseItemDO.builder()
                        .purchaseId(updateReqVO.getId())
                        .productId(itemReqVO.getProductId())
                        .productName(itemReqVO.getProductName())
                        .quantity(itemReqVO.getQuantity())
                        .price(itemReqVO.getUnitPrice())
                        .amount(itemReqVO.getTotalPrice())
                        .build();
                purchaseItemMapper.insert(item);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePurchase(Long id) {
        validatePurchaseExists(id);
        purchaseMapper.deleteById(id);
        purchaseItemMapper.deleteByPurchaseId(id);
    }

    private void validatePurchaseExists(Long id) {
        if (purchaseMapper.selectById(id) == null) {
            throw exception(PURCHASE_NOT_EXISTS);
        }
    }

    private String generatePurchaseNo() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String seq = String.valueOf(System.currentTimeMillis() % 1000000);
        return "PO" + dateStr + seq;
    }

    @Override
    public ErpPurchaseDO getPurchase(Long id) {
        return purchaseMapper.selectById(id);
    }

    @Override
    public PageResult<ErpPurchaseDO> getPurchasePage(ErpPurchasePageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return purchaseMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpPurchaseDO> getPurchaseList() {
        return purchaseMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

    @Override
    public void updatePurchaseStatus(Long purchaseId, Integer status) {
        ErpPurchaseDO purchase = purchaseMapper.selectById(purchaseId);
        if (purchase != null) {
            purchase.setStatus(status);
            purchaseMapper.updateById(purchase);
        }
    }

}