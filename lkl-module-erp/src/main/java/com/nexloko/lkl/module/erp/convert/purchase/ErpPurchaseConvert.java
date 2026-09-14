package com.nexloko.lkl.module.erp.convert.purchase;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.erp.controller.admin.purchase.vo.ErpPurchaseRespVO;
import com.nexloko.lkl.module.erp.dal.dataobject.purchase.ErpPurchaseDO;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;

import java.util.List;

@Mapper
public interface ErpPurchaseConvert {

    ErpPurchaseConvert INSTANCE = Mappers.getMapper(ErpPurchaseConvert.class);

    ErpPurchaseRespVO convert(ErpPurchaseDO bean);

    List<ErpPurchaseRespVO> convertList(List<ErpPurchaseDO> list);

    PageResult<ErpPurchaseRespVO> convertPage(PageResult<ErpPurchaseDO> page);

}