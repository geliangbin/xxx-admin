package com.nexloko.lkl.module.erp.service.returnexchange;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangePageReqVO;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangeSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.returnexchange.ErpReturnExchangeDO;
import com.nexloko.lkl.module.erp.dal.mysql.returnexchange.ErpReturnExchangeMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.RETURN_EXCHANGE_NOT_EXISTS;

/**
 * ERP 退换货记录 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpReturnExchangeServiceImpl implements ErpReturnExchangeService {

    @Resource
    private ErpReturnExchangeMapper returnExchangeMapper;

    @Override
    public Long createReturnExchange(ErpReturnExchangeSaveReqVO createReqVO) {
        ErpReturnExchangeDO returnExchange = ErpReturnExchangeDO.builder()
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .storeId(ErpStoreContext.getStoreId())
                .productId(createReqVO.getProductId())
                .productName(createReqVO.getProductName())
                .quantity(createReqVO.getQuantity())
                .type(createReqVO.getType())
                .applyDate(createReqVO.getApplyDate())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        returnExchangeMapper.insert(returnExchange);
        return returnExchange.getId();
    }

    @Override
    public void updateReturnExchange(ErpReturnExchangeSaveReqVO updateReqVO) {
        validateReturnExchangeExists(updateReqVO.getId());
        ErpReturnExchangeDO updateObj = ErpReturnExchangeDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .productId(updateReqVO.getProductId())
                .productName(updateReqVO.getProductName())
                .quantity(updateReqVO.getQuantity())
                .type(updateReqVO.getType())
                .applyDate(updateReqVO.getApplyDate())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        returnExchangeMapper.updateById(updateObj);
    }

    @Override
    public void deleteReturnExchange(Long id) {
        validateReturnExchangeExists(id);
        returnExchangeMapper.deleteById(id);
    }

    private void validateReturnExchangeExists(Long id) {
        if (returnExchangeMapper.selectById(id) == null) {
            throw exception(RETURN_EXCHANGE_NOT_EXISTS);
        }
    }

    @Override
    public ErpReturnExchangeDO getReturnExchange(Long id) {
        return returnExchangeMapper.selectById(id);
    }

    @Override
    public PageResult<ErpReturnExchangeDO> getReturnExchangePage(ErpReturnExchangePageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return returnExchangeMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpReturnExchangeDO> getReturnExchangeList() {
        return returnExchangeMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}