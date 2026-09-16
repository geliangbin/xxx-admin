package com.nexloko.lkl.module.erp.convert.outbound;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.outbound.vo.ErpOutboundRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.outbound.ErpOutboundDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpOutboundConvert {

    ErpOutboundConvert INSTANCE = Mappers.getMapper(ErpOutboundConvert.class);

    ErpOutboundRespVO convert(ErpOutboundDO bean);

    List<ErpOutboundRespVO> convertList(List<ErpOutboundDO> list);

    PageResult<ErpOutboundRespVO> convertPage(PageResult<ErpOutboundDO> page);

}