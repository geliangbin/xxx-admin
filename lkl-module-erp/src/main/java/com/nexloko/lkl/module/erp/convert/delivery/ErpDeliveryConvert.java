package com.nexloko.lkl.module.erp.convert.delivery;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.delivery.vo.ErpDeliveryRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.delivery.ErpDeliveryDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpDeliveryConvert {

    ErpDeliveryConvert INSTANCE = Mappers.getMapper(ErpDeliveryConvert.class);

    ErpDeliveryRespVO convert(ErpDeliveryDO bean);

    List<ErpDeliveryRespVO> convertList(List<ErpDeliveryDO> list);

    PageResult<ErpDeliveryRespVO> convertPage(PageResult<ErpDeliveryDO> page);

}