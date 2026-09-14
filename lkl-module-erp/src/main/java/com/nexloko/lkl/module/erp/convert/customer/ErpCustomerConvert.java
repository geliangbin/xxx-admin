package com.nexloko.lkl.module.erp.convert.customer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerRespVO;
import com.nexloko.lkl.module.erp.controller.admin.customer.vo.ErpCustomerSaveReqVO;
import com.nexloko.lkl.module.erp.dal.dataobject.customer.ErpCustomerDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpCustomerConvert {

    ErpCustomerConvert INSTANCE = Mappers.getMapper(ErpCustomerConvert.class);

    ErpCustomerRespVO convert(ErpCustomerDO bean);

    List<ErpCustomerRespVO> convertList(List<ErpCustomerDO> list);

    PageResult<ErpCustomerRespVO> convertPage(PageResult<ErpCustomerDO> page);

}