package com.nexloko.lkl.module.erp.convert.acceptance;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.acceptance.vo.ErpAcceptanceRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.acceptance.ErpAcceptanceDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpAcceptanceConvert {

    ErpAcceptanceConvert INSTANCE = Mappers.getMapper(ErpAcceptanceConvert.class);

    ErpAcceptanceRespVO convert(ErpAcceptanceDO bean);

    List<ErpAcceptanceRespVO> convertList(List<ErpAcceptanceDO> list);

    PageResult<ErpAcceptanceRespVO> convertPage(PageResult<ErpAcceptanceDO> page);

}