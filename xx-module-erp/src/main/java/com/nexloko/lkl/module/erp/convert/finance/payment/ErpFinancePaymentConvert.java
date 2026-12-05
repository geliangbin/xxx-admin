package com.nexloko.lkl.module.erp.convert.finance.payment;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.payment.vo.ErpFinancePaymentRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.payment.ErpFinancePaymentDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpFinancePaymentConvert {

    ErpFinancePaymentConvert INSTANCE = Mappers.getMapper(ErpFinancePaymentConvert.class);

    ErpFinancePaymentRespVO convert(ErpFinancePaymentDO bean);

    List<ErpFinancePaymentRespVO> convertList(List<ErpFinancePaymentDO> list);

    PageResult<ErpFinancePaymentRespVO> convertPage(PageResult<ErpFinancePaymentDO> page);

}
