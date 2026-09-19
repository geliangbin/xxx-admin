package com.nexloko.lkl.module.erp.service.acceptance;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptancePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptanceSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 验收记录 Service 接口
 *
 * @author lkl
 */
public interface ErpAcceptanceService {

    /**
     * 创建验收记录
     */
    Long createAcceptance(@Valid ErpAcceptanceSaveReqVO createReqVO);

    /**
     * 更新验收记录
     */
    void updateAcceptance(@Valid ErpAcceptanceSaveReqVO updateReqVO);

    /**
     * 删除验收记录
     */
    void deleteAcceptance(Long id);

    /**
     * 获得验收记录
     */
    ErpAcceptanceDO getAcceptance(Long id);

    /**
     * 获得验收记录分页
     */
    PageResult<ErpAcceptanceDO> getAcceptancePage(ErpAcceptancePageReqVO pageReqVO);

    /**
     * 获得验收记录列表
     */
    List<ErpAcceptanceDO> getAcceptanceList();

    /**
     * 按门店（酒店）获得验收记录列表
     *
     * @param storeId 门店编号，对应 h_store.id
     * @return 该门店下的验收记录列表
     */
    List<ErpAcceptanceDO> getAcceptanceListByStoreId(Long storeId);

    /**
     * 更新验收记录状态
     *
     * @param acceptanceId 验收记录编号
     * @param status 新状态
     */
    void updateAcceptanceStatus(Long acceptanceId, Integer status);

}