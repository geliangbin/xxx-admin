package com.nexloko.lkl.module.erp.convert.productcategory;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.productcategory.vo.ErpProductCategoryRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductCategoryDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpProductCategoryConvert {

    ErpProductCategoryConvert INSTANCE = Mappers.getMapper(ErpProductCategoryConvert.class);

    ErpProductCategoryRespVO convert(ErpProductCategoryDO bean);

    List<ErpProductCategoryRespVO> convertList(List<ErpProductCategoryDO> list);

    PageResult<ErpProductCategoryRespVO> convertPage(PageResult<ErpProductCategoryDO> page);

}