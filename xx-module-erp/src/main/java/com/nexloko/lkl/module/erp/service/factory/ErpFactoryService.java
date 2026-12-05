package com.nexloko.lkl.module.erp.service.factory;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactorySaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 工厂 Service 接口
 *
 * @author lkl
 */
public interface ErpFactoryService {

    /**
     * 创建工厂
     */
    Long createFactory(@Valid ErpFactorySaveReqVO createReqVO);

    /**
     * 更新工厂
     */
    void updateFactory(@Valid ErpFactorySaveReqVO updateReqVO);

    /**
     * 删除工厂
     */
    void deleteFactory(Long id);

    /**
     * 获得工厂
     */
    ErpFactoryDO getFactory(Long id);

    /**
     * 获得工厂分页
     */
    PageResult<ErpFactoryDO> getFactoryPage(ErpFactoryPageReqVO pageReqVO);

    /**
     * 获得工厂列表
     */
    List<ErpFactoryDO> getFactoryList();

}