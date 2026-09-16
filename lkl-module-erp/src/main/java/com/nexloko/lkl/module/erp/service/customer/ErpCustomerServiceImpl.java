package com.nexloko.lkl.module.erp.service.customer;

import cn.hutool.core.collection.CollUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.customer.ErpCustomerDO;
import com.nexloko.lkl.module.erp.dal.mysql.customer.ErpCustomerMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.CUSTOMER_NOT_EXISTS;

/**
 * ERP 客户 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpCustomerServiceImpl implements ErpCustomerService {

    @Resource
    private ErpCustomerMapper customerMapper;

    @Override
    public Long createCustomer(ErpCustomerSaveReqVO createReqVO) {
        // 插入
        ErpCustomerDO customer = ErpCustomerDO.builder()
                .name(createReqVO.getName())
                .contact(createReqVO.getContact())
                .phone(createReqVO.getPhone())
                .address(createReqVO.getAddress())
                .storeId(createReqVO.getStoreId())
                .storeName(createReqVO.getStoreName())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .build();
        customerMapper.insert(customer);
        return customer.getId();
    }

    @Override
    public void updateCustomer(ErpCustomerSaveReqVO updateReqVO) {
        // 校验存在
        validateCustomerExists(updateReqVO.getId());
        // 更新
        ErpCustomerDO updateObj = ErpCustomerDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .contact(updateReqVO.getContact())
                .phone(updateReqVO.getPhone())
                .address(updateReqVO.getAddress())
                .storeId(updateReqVO.getStoreId())
                .storeName(updateReqVO.getStoreName())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        customerMapper.updateById(updateObj);
    }

    @Override
    public void deleteCustomer(Long id) {
        // 校验存在
        validateCustomerExists(id);
        // 删除
        customerMapper.deleteById(id);
    }

    private void validateCustomerExists(Long id) {
        if (customerMapper.selectById(id) == null) {
            throw exception(CUSTOMER_NOT_EXISTS);
        }
    }

    @Override
    public ErpCustomerDO getCustomer(Long id) {
        return customerMapper.selectById(id);
    }

    @Override
    public PageResult<ErpCustomerDO> getCustomerPage(ErpCustomerPageReqVO pageReqVO) {
        return customerMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpCustomerDO> getCustomerList() {
        return customerMapper.selectList();
    }

}