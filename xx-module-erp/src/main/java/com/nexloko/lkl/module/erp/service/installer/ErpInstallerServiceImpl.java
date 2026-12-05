package com.nexloko.lkl.module.erp.service.installer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installer.ErpInstallerDO;
import com.nexloko.lkl.module.erp.dal.mysql.installer.ErpInstallerMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.INSTALLER_NOT_EXISTS;

/**
 * ERP 安装师傅 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpInstallerServiceImpl implements ErpInstallerService {

    @Resource
    private ErpInstallerMapper installerMapper;

    @Override
    public Long createInstaller(ErpInstallerSaveReqVO createReqVO) {
        ErpInstallerDO installer = ErpInstallerDO.builder()
                .name(createReqVO.getName())
                .phone(createReqVO.getPhone())
                .idCard(createReqVO.getIdCard())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        installerMapper.insert(installer);
        return installer.getId();
    }

    @Override
    public void updateInstaller(ErpInstallerSaveReqVO updateReqVO) {
        validateInstallerExists(updateReqVO.getId());
        ErpInstallerDO updateObj = ErpInstallerDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .phone(updateReqVO.getPhone())
                .idCard(updateReqVO.getIdCard())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        installerMapper.updateById(updateObj);
    }

    @Override
    public void deleteInstaller(Long id) {
        validateInstallerExists(id);
        installerMapper.deleteById(id);
    }

    private void validateInstallerExists(Long id) {
        if (installerMapper.selectById(id) == null) {
            throw exception(INSTALLER_NOT_EXISTS);
        }
    }

    @Override
    public ErpInstallerDO getInstaller(Long id) {
        return installerMapper.selectById(id);
    }

    @Override
    public PageResult<ErpInstallerDO> getInstallerPage(ErpInstallerPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return installerMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpInstallerDO> getInstallerList() {
        return installerMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}