package com.nexloko.lkl.module.erp.service.installer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installer.ErpInstallerDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 安装师傅 Service 接口
 *
 * @author lkl
 */
public interface ErpInstallerService {

    /**
     * 创建安装师傅
     */
    Long createInstaller(@Valid ErpInstallerSaveReqVO createReqVO);

    /**
     * 更新安装师傅
     */
    void updateInstaller(@Valid ErpInstallerSaveReqVO updateReqVO);

    /**
     * 删除安装师傅
     */
    void deleteInstaller(Long id);

    /**
     * 获得安装师傅
     */
    ErpInstallerDO getInstaller(Long id);

    /**
     * 获得安装师傅分页
     */
    PageResult<ErpInstallerDO> getInstallerPage(ErpInstallerPageReqVO pageReqVO);

    /**
     * 获得安装师傅列表
     */
    List<ErpInstallerDO> getInstallerList();

}