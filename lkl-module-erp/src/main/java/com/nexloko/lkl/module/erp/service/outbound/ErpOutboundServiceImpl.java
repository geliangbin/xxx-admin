package com.nexloko.lkl.module.erp.service.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundSaveReqVO;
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

        if (createReqVO.getOrderId() != null) {
            orderService.updateOrderStatus(createReqVO.getOrderId(), 3);
        }
        if (createReqVO.getPurchaseId() != null) {
            purchaseService.updatePurchaseStatus(createReqVO.getPurchaseId(), 3);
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
    public void updateOutboundStatus(Long outboundId, Integer status) {
        ErpOutboundDO outbound = outboundMapper.selectById(outboundId);
        if (outbound != null) {
            outbound.setStatus(status);
            outboundMapper.updateById(outbound);
        }
    }

}