package com.nexloko.lkl.module.erp.service.installation;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installation.ErpInstallationDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 安装记录 Service 接口
 *
 * @author lkl
 */
public interface ErpInstallationService {

    /**
     * 创建安装记录
     */
    Long createInstallation(@Valid ErpInstallationSaveReqVO createReqVO);

    /**
     * 更新安装记录
     */
    void updateInstallation(@Valid ErpInstallationSaveReqVO updateReqVO);

    /**
     * 删除安装记录
     */
    void deleteInstallation(Long id);

    /**
     * 获得安装记录
     */
    ErpInstallationDO getInstallation(Long id);

    /**
     * 获得安装记录分页
     */
    PageResult<ErpInstallationDO> getInstallationPage(ErpInstallationPageReqVO pageReqVO);

    /**
     * 获得安装记录列表
     */
    List<ErpInstallationDO> getInstallationList();

    /**
     * 更新安装记录状态
     *
     * @param installationId 安装记录编号
     * @param status 新状态
     */
    void updateInstallationStatus(Long installationId, Integer status);

}