package com.nexloko.lkl.module.erp.convert.factory;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.factory.vo.ErpFactoryRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.factory.ErpFactoryDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpFactoryConvert {

    ErpFactoryConvert INSTANCE = Mappers.getMapper(ErpFactoryConvert.class);

    ErpFactoryRespVO convert(ErpFactoryDO bean);

    List<ErpFactoryRespVO> convertList(List<ErpFactoryDO> list);

    PageResult<ErpFactoryRespVO> convertPage(PageResult<ErpFactoryDO> page);

}