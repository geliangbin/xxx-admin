package com.nexloko.lkl.module.erp.convert.finance.account;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.finance.account.vo.ErpFinanceAccountRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.finance.account.ErpFinanceAccountDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpFinanceAccountConvert {

    ErpFinanceAccountConvert INSTANCE = Mappers.getMapper(ErpFinanceAccountConvert.class);

    ErpFinanceAccountRespVO convert(ErpFinanceAccountDO bean);

    List<ErpFinanceAccountRespVO> convertList(List<ErpFinanceAccountDO> list);

    PageResult<ErpFinanceAccountRespVO> convertPage(PageResult<ErpFinanceAccountDO> page);

}
