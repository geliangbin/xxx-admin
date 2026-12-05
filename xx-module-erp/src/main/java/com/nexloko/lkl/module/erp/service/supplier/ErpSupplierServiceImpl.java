package com.nexloko.lkl.module.erp.service.supplier;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierPageReqVO;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.supplier.ErpSupplierDO;
import com.nexloko.lkl.module.erp.dal.mysql.supplier.ErpSupplierMapper;
import com.nexloko.lkl.module.erp.util.ErpStoreContext;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.erp.enums.ErrorCodeConstants.SUPPLIER_NOT_EXISTS;

/**
 * ERP 供应商 Service 实现类
 *
 * @author lkl
 */
@Service
@Validated
public class ErpSupplierServiceImpl implements ErpSupplierService {

    @Resource
    private ErpSupplierMapper supplierMapper;

    @Override
    public Long createSupplier(ErpSupplierSaveReqVO createReqVO) {
        ErpSupplierDO supplier = ErpSupplierDO.builder()
                .name(createReqVO.getName())
                .contact(createReqVO.getContact())
                .phone(createReqVO.getPhone())
                .address(createReqVO.getAddress())
                .status(createReqVO.getStatus())
                .remark(createReqVO.getRemark())
                .storeId(ErpStoreContext.getStoreId())
                .build();
        supplierMapper.insert(supplier);
        return supplier.getId();
    }

    @Override
    public void updateSupplier(ErpSupplierSaveReqVO updateReqVO) {
        validateSupplierExists(updateReqVO.getId());
        ErpSupplierDO updateObj = ErpSupplierDO.builder()
                .id(updateReqVO.getId())
                .name(updateReqVO.getName())
                .contact(updateReqVO.getContact())
                .phone(updateReqVO.getPhone())
                .address(updateReqVO.getAddress())
                .status(updateReqVO.getStatus())
                .remark(updateReqVO.getRemark())
                .build();
        supplierMapper.updateById(updateObj);
    }

    @Override
    public void deleteSupplier(Long id) {
        validateSupplierExists(id);
        supplierMapper.deleteById(id);
    }

    private void validateSupplierExists(Long id) {
        if (supplierMapper.selectById(id) == null) {
            throw exception(SUPPLIER_NOT_EXISTS);
        }
    }

    @Override
    public ErpSupplierDO getSupplier(Long id) {
        return supplierMapper.selectById(id);
    }

    @Override
    public PageResult<ErpSupplierDO> getSupplierPage(ErpSupplierPageReqVO pageReqVO) {
        if (pageReqVO.getStoreId() == null) {
            pageReqVO.setStoreId(ErpStoreContext.getStoreId());
        }
        return supplierMapper.selectPage(pageReqVO);
    }

    @Override
    public List<ErpSupplierDO> getSupplierList() {
        return supplierMapper.selectListByStoreId(ErpStoreContext.getStoreId());
    }

}