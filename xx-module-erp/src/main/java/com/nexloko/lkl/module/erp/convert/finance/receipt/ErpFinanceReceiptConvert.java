package com.nexloko.lkl.module.erp.convert.finance.receipt;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.receipt.vo.ErpFinanceReceiptRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt.ErpFinanceReceiptDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpFinanceReceiptConvert {

    ErpFinanceReceiptConvert INSTANCE = Mappers.getMapper(ErpFinanceReceiptConvert.class);

    ErpFinanceReceiptRespVO convert(ErpFinanceReceiptDO bean);

    List<ErpFinanceReceiptRespVO> convertList(List<ErpFinanceReceiptDO> list);

    PageResult<ErpFinanceReceiptRespVO> convertPage(PageResult<ErpFinanceReceiptDO> page);

}
