package com.nexloko.lkl.module.erp.service.returnexchange;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangePageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangeSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.returnexchange.ErpReturnExchangeDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 退换货记录 Service 接口
 *
 * @author lkl
 */
public interface ErpReturnExchangeService {

    /**
     * 创建退换货记录
     */
    Long createReturnExchange(@Valid ErpReturnExchangeSaveReqVO createReqVO);

    /**
     * 更新退换货记录
     */
    void updateReturnExchange(@Valid ErpReturnExchangeSaveReqVO updateReqVO);

    /**
     * 删除退换货记录
     */
    void deleteReturnExchange(Long id);

    /**
     * 获得退换货记录
     */
    ErpReturnExchangeDO getReturnExchange(Long id);

    /**
     * 获得退换货记录分页
     */
    PageResult<ErpReturnExchangeDO> getReturnExchangePage(ErpReturnExchangePageReqVO pageReqVO);

    /**
     * 获得退换货记录列表
     */
    List<ErpReturnExchangeDO> getReturnExchangeList();

}