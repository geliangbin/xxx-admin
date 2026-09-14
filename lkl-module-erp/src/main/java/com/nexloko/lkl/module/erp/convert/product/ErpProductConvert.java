package com.nexloko.lkl.module.erp.convert.product;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.product.vo.ErpProductRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.product.ErpProductDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpProductConvert {

    ErpProductConvert INSTANCE = Mappers.getMapper(ErpProductConvert.class);

    ErpProductRespVO convert(ErpProductDO bean);

    List<ErpProductRespVO> convertList(List<ErpProductDO> list);

    PageResult<ErpProductRespVO> convertPage(PageResult<ErpProductDO> page);

}