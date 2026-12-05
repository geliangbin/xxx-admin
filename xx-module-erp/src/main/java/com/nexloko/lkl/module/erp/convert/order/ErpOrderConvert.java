package com.nexloko.lkl.module.erp.convert.order;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.order.vo.ErpOrderRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.order.ErpOrderDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpOrderConvert {

    ErpOrderConvert INSTANCE = Mappers.getMapper(ErpOrderConvert.class);

    ErpOrderRespVO convert(ErpOrderDO bean);

    List<ErpOrderRespVO> convertList(List<ErpOrderDO> list);

    PageResult<ErpOrderRespVO> convertPage(PageResult<ErpOrderDO> page);

}