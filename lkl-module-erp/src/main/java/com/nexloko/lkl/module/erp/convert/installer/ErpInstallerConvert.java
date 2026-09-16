package com.nexloko.lkl.module.erp.convert.installer;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.installer.vo.ErpInstallerRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.installer.ErpInstallerDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpInstallerConvert {

    ErpInstallerConvert INSTANCE = Mappers.getMapper(ErpInstallerConvert.class);

    ErpInstallerRespVO convert(ErpInstallerDO bean);

    List<ErpInstallerRespVO> convertList(List<ErpInstallerDO> list);

    PageResult<ErpInstallerRespVO> convertPage(PageResult<ErpInstallerDO> page);

}