package com.nexloko.lkl.module.erp.service.acceptance;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptancePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptanceSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;
import com.nexloko.lkl.module.erp.dal.mysql.acceptance.ErpAcceptanceMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.ACCEPTANCE_NOT_EXISTS;

/**
 * ERP 验收记录 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpAcceptanceServiceImpl implements ErpAcceptanceService {

    @Resource
    private ErpAcceptanceMapper acceptanceMapper;

    @Resource
    private ErpOrderService orderService;

    @Override
    public Long createAcceptance(ErpAcceptanceSaveReqVO createReqVO) {
        ErpAcceptanceDO acceptance = ErpAcceptanceDO.builder()
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .acceptanceDate(createReqVO.getAcceptanceDate())
                .acceptancePerson(createReqVO.getAcceptancePerson())
                .status(createReqVO.getStatus())
                .result(createReqVO.getResult())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        acceptanceMapper.insert(acceptance);

        if (createReqVO.getOrderId() != null && createReqVO.getResult() != null && createReqVO.getResult().equals("1")) {
            orderService.updateOrderStatus(createReqVO.getOrderId(), 7);
        }

        return acceptance.getId();
    }

    @Override
    public void updateAcceptance(ErpAcceptanceSaveReqVO updateReqVO) {
        validateAcceptanceExists(updateReqVO.getId());
        ErpAcceptanceDO updateObj = ErpAcceptanceDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .acceptanceDate(updateReqVO.getAcceptanceDate())
                .acceptancePerson(updateReqVO.getAcceptancePerson())
                .status(updateReqVO.getStatus())
                .result(updateReqVO.getResult())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        acceptanceMapper.updateById(updateObj);
    }

    @Override
    public void deleteAcceptance(Long id) {
        validateAcceptanceExists(id);
        acceptanceMapper.deleteById(id);
    }

    private void validateAcceptanceExists(Long id) {
        if (acceptanceMapper.selectById(id) == null) {
            throw exception(ACCEPTANCE_NOT_EXISTS);
        }
    }

    @Override
    public ErpAcceptanceDO getAcceptance(Long id) {
        return acceptanceMapper.selectById(id);
    }

    @Override
    public PageResult<ErpAcceptanceDO> getAcceptancePage(ErpAcceptancePageReqVO pageReqVO) {
        return acceptanceMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpAcceptanceDO> getAcceptanceList() {
        return acceptanceMapper.selectList();
    }

    @Override
    public void updateAcceptanceStatus(Long acceptanceId, Integer status) {
        ErpAcceptanceDO acceptance = acceptanceMapper.selectById(acceptanceId);
        if (acceptance != null) {
            acceptance.setStatus(status);
            acceptanceMapper.updateById(acceptance);
        }
    }

}