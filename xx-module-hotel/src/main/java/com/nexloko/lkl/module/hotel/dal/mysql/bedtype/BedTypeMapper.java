package com.nexloko.lkl.module.hotel.dal.mysql.bedtype;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.bedtype.BedTypeDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo.*;

/**
 * 床位类型 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface BedTypeMapper extends BaseMapperX<BedTypeDO> {

    default PageResult<BedTypeDO> selectPage(BedTypePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<BedTypeDO>()
                .likeIfPresent(BedTypeDO::getName, reqVO.getName())
                .eqIfPresent(BedTypeDO::getWidth, reqVO.getWidth())
                .eqIfPresent(BedTypeDO::getDescription, reqVO.getDescription())
                .eqIfPresent(BedTypeDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(BedTypeDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(BedTypeDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(BedTypeDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(BedTypeDO::getRemark, reqVO.getRemark())
                .orderByDesc(BedTypeDO::getId));
    }

    /**
     * 根据名称查询床位类型
     */
    default BedTypeDO selectByName(String name) {
        return selectOne(new LambdaQueryWrapperX<BedTypeDO>()
                .eq(BedTypeDO::getName, name)
                .last("LIMIT 1"));
    }

}