package com.nexloko.lkl.module.erp.service.customer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.customer.ErpCustomerDO;

import javax.validation.Valid;
import java.util.List;

/**
 * ERP 客户 Service 接口
 *
 * @author lkl
 */
public interface ErpCustomerService {

    /**
     * 创建客户
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createCustomer(@Valid ErpCustomerSaveReqVO createReqVO);

    /**
     * 更新客户
     *
     * @param updateReqVO 更新信息
     */
    void updateCustomer(@Valid ErpCustomerSaveReqVO updateReqVO);

    /**
     * 删除客户
     *
     * @param id 编号
     */
    void deleteCustomer(Long id);

    /**
     * 获得客户
     *
     * @param id 编号
     * @return 客户
     */
    ErpCustomerDO getCustomer(Long id);

    /**
     * 获得客户分页
     *
     * @param pageReqVO 分页查询
     * @return 客户分页
     */
    PageResult<ErpCustomerDO> getCustomerPage(ErpCustomerPageReqVO pageReqVO);

    /**
     * 获得客户列表
     *
     * @return 客户列表
     */
    List<ErpCustomerDO> getCustomerList();

}