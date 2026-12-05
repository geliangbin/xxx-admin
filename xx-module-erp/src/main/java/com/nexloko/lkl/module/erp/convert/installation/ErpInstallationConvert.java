package com.nexloko.lkl.module.erp.convert.installation;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installation.vo.ErpInstallationRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installation.ErpInstallationDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpInstallationConvert {

    ErpInstallationConvert INSTANCE = Mappers.getMapper(ErpInstallationConvert.class);

    ErpInstallationRespVO convert(ErpInstallationDO bean);

    List<ErpInstallationRespVO> convertList(List<ErpInstallationDO> list);

    PageResult<ErpInstallationRespVO> convertPage(PageResult<ErpInstallationDO> page);

}