package com.nexloko.lkl.module.erp.convert.returnexchange;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.returnexchange.vo.ErpReturnExchangeRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.returnexchange.ErpReturnExchangeDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpReturnExchangeConvert {

    ErpReturnExchangeConvert INSTANCE = Mappers.getMapper(ErpReturnExchangeConvert.class);

    ErpReturnExchangeRespVO convert(ErpReturnExchangeDO bean);

    List<ErpReturnExchangeRespVO> convertList(List<ErpReturnExchangeDO> list);

    PageResult<ErpReturnExchangeRespVO> convertPage(PageResult<ErpReturnExchangeDO> page);

}