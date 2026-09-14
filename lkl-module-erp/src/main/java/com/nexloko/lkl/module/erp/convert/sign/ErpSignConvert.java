package com.nexloko.lkl.module.erp.convert.sign;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.sign.vo.ErpSignRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.sign.ErpSignDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpSignConvert {

    ErpSignConvert INSTANCE = Mappers.getMapper(ErpSignConvert.class);

    ErpSignRespVO convert(ErpSignDO bean);

    List<ErpSignRespVO> convertList(List<ErpSignDO> list);

    PageResult<ErpSignRespVO> convertPage(PageResult<ErpSignDO> page);

}