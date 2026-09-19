package com.nexloko.lkl.module.erp.service.sign;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;
import com.nexloko.lkl.module.erp.dal.mysql.sign.ErpSignMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.SIGN_NOT_EXISTS;

/**
 * ERP 签收记录 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpSignServiceImpl implements com.nexloko.lkl.module.erp.service.sign.ErpSignService {

    @Resource
    private ErpSignMapper signMapper;

    @Resource
    private ErpOrderService orderService;

    @Override
    public Long createSign(ErpSignSaveReqVO createReqVO) {
        ErpSignDO sign = ErpSignDO.builder()
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .storeId(ErpStoreContext.getStoreId())
                .deliveryId(createReqVO.getDeliveryId())
                .deliveryNo(createReqVO.getDeliveryNo())
                .signDate(createReqVO.getSignDate())
                .signPerson(createReqVO.getSignPerson())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        signMapper.insert(sign);

        // 签收单创建：推进销售订单到 待签收(5)
        if (createReqVO.getOrderId() != null) {
            orderService.advanceOrderStatus(createReqVO.getOrderId(), 5);
        }

        return sign.getId();
    }

    @Override
    public void updateSign(ErpSignSaveReqVO updateReqVO) {
        validateSignExists(updateReqVO.getId());
        ErpSignDO updateObj = ErpSignDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .deliveryId(updateReqVO.getDeliveryId())
                .deliveryNo(updateReqVO.getDeliveryNo())
                .signDate(updateReqVO.getSignDate())
                .signPerson(updateReqVO.getSignPerson())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        signMapper.updateById(updateObj);
    }

    @Override
    public void deleteSign(Long id) {
        validateSignExists(id);
        signMapper.deleteById(id);
    }

    private void validateSignExists(Long id) {
        if (signMapper.selectById(id) == null) {
            throw exception(SIGN_NOT_EXISTS);
        }
    }

    @Override
    public ErpSignDO getSign(Long id) {
        return signMapper.selectById(id);
    }

    @Override
    public PageResult<ErpSignDO> getSignPage(ErpSignPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return signMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpSignDO> getSignList() {
        return signMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

    @Override
    public List<ErpSignDO> getSignListByStoreId(Long storeId) {
        if (storeId == null) {
            return new ArrayList<>();
        }
        return signMapper.selectListByStoreId(storeId);
    }

    @Override
    public void updateSignStatus(Long signId, Integer status) {
        ErpSignDO sign = signMapper.selectById(signId);
        if (sign != null) {
            sign.setStatus(status);
            signMapper.updateById(sign);
        }
    }

}