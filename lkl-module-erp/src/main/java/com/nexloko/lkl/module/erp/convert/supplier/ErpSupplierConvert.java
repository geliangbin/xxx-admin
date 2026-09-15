package com.nexloko.lkl.module.erp.convert.supplier;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierRespVO;
import com.nexloko.lkl.module.erp.controller.admin.supplier.vo.ErpSupplierSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.supplier.ErpSupplierDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpSupplierConvert {

    ErpSupplierConvert INSTANCE = Mappers.getMapper(ErpSupplierConvert.class);

    ErpSupplierDO convert(ErpSupplierSaveReqVO bean);

    ErpSupplierRespVO convert(ErpSupplierDO bean);

    List<ErpSupplierRespVO> convertList(List<ErpSupplierDO> list);

    PageResult<ErpSupplierRespVO> convertPage(PageResult<ErpSupplierDO> page);

}