package com.nexloko.lkl.module.hotel.dal.mysql.bill;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import org.apache.ibatis.annotations.Mapper;


/**
 * 酒店发票管理 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface BillMapper extends BaseMapperX<BillDO> {

    default PageResult<BillDO> selectPage(BillPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<BillDO>()
                .eqIfPresent(BillDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(BillDO::getDeptId, reqVO.getDeptId())
                .eqIfPresent(BillDO::getPhone, reqVO.getPhone())
                .eqIfPresent(BillDO::getType, reqVO.getType())
                .eqIfPresent(BillDO::getMail, reqVO.getMail())
                .eqIfPresent(BillDO::getFormat, reqVO.getFormat())
                .eqIfPresent(BillDO::getCompanyId, reqVO.getCompanyId())
                .eqIfPresent(BillDO::getRemark, reqVO.getRemark())
                .eqIfPresent(BillDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(BillDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(BillDO::getId));
    }

}