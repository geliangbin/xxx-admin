package com.nexloko.lkl.module.hotel.dal.mysql.brand;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.*;

/**
 * 品牌 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface BrandMapper extends BaseMapperX<BrandDO> {

    default PageResult<BrandDO> selectPage(BrandPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<BrandDO>()
                .eqIfPresent(BrandDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(BrandDO::getGroupId, reqVO.getGroupId())
                .likeIfPresent(BrandDO::getGroupName, reqVO.getGroupName())
                .likeIfPresent(BrandDO::getName, reqVO.getName())
                .eqIfPresent(BrandDO::getCode, reqVO.getCode())
                .eqIfPresent(BrandDO::getRegion, reqVO.getRegion())
                .eqIfPresent(BrandDO::getLogo, reqVO.getLogo())
                .eqIfPresent(BrandDO::getDescription, reqVO.getDescription())
                .eqIfPresent(BrandDO::getStatus, reqVO.getStatus())
                .eqIfPresent(BrandDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(BrandDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(BrandDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(BrandDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(BrandDO::getRemark, reqVO.getRemark())
                .eqIfPresent(BrandDO::getManagerId, reqVO.getManagerId())
                .orderByDesc(BrandDO::getId));
    }

    default List<BrandDO> selectListByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapperX<BrandDO>()
                .eqIfPresent(BrandDO::getStoreId, storeId)
                .orderByDesc(BrandDO::getId));
    }

}
