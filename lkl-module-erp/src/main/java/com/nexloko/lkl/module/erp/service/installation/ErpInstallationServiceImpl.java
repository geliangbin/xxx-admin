package com.nexloko.lkl.module.erp.service.installation;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installation.ErpInstallationDO;
import com.nexloko.lkl.module.erp.dal.mysql.installation.ErpInstallationMapper;
import com.nexloko.lkl.module.erp.service.order.ErpOrderService;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.INSTALLATION_NOT_EXISTS;

/**
 * ERP 安装记录 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpInstallationServiceImpl implements ErpInstallationService {

    @Resource
    private ErpInstallationMapper installationMapper;

    @Resource
    private ErpOrderService orderService;

    @Override
    public Long createInstallation(ErpInstallationSaveReqVO createReqVO) {
        ErpInstallationDO installation = ErpInstallationDO.builder()
                .orderId(createReqVO.getOrderId())
                .orderNo(createReqVO.getOrderNo())
                .storeId(ErpStoreContext.getStoreId())
                .installerId(createReqVO.getInstallerId())
                .installerName(createReqVO.getInstallerName())
                .installationDate(createReqVO.getInstallationDate())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .attachments(createReqVO.getAttachments())
                .build();
        installationMapper.insert(installation);

        // 安装单创建：推进销售订单到 待安装(6)
        if (createReqVO.getOrderId() != null) {
            orderService.advanceOrderStatus(createReqVO.getOrderId(), 6);
        }

        return installation.getId();
    }

    @Override
    public void updateInstallation(ErpInstallationSaveReqVO updateReqVO) {
        validateInstallationExists(updateReqVO.getId());
        ErpInstallationDO updateObj = ErpInstallationDO.builder()
                .id(updateReqVO.getId())
                .orderId(updateReqVO.getOrderId())
                .orderNo(updateReqVO.getOrderNo())
                .installerId(updateReqVO.getInstallerId())
                .installerName(updateReqVO.getInstallerName())
                .installationDate(updateReqVO.getInstallationDate())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .attachments(updateReqVO.getAttachments())
                .build();
        installationMapper.updateById(updateObj);
    }

    @Override
    public void deleteInstallation(Long id) {
        validateInstallationExists(id);
        installationMapper.deleteById(id);
    }

    private void validateInstallationExists(Long id) {
        if (installationMapper.selectById(id) == null) {
            throw exception(INSTALLATION_NOT_EXISTS);
        }
    }

    @Override
    public ErpInstallationDO getInstallation(Long id) {
        return installationMapper.selectById(id);
    }

    @Override
    public PageResult<ErpInstallationDO> getInstallationPage(ErpInstallationPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return installationMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpInstallationDO> getInstallationList() {
        return installationMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

    @Override
    public void updateInstallationStatus(Long installationId, Integer status) {
        ErpInstallationDO installation = installationMapper.selectById(installationId);
        if (installation != null) {
            installation.setStatus(status);
            installationMapper.updateById(installation);
        }
    }

}