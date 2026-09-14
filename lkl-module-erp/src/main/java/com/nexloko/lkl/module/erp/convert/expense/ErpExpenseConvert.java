package com.nexloko.lkl.module.erp.convert.expense;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.expense.vo.ErpExpenseRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.expense.ErpExpenseDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpExpenseConvert {

    ErpExpenseConvert INSTANCE = Mappers.getMapper(ErpExpenseConvert.class);

    ErpExpenseRespVO convert(ErpExpenseDO bean);

    List<ErpExpenseRespVO> convertList(List<ErpExpenseDO> list);

    PageResult<ErpExpenseRespVO> convertPage(PageResult<ErpExpenseDO> page);

}