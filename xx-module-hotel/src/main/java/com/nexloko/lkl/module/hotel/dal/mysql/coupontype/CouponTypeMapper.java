package com.nexloko.lkl.module.hotel.dal.mysql.coupontype;

import java.util.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupontype.CouponTypeDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo.*;

/**
 * 门店级权益券类型 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface CouponTypeMapper extends BaseMapperX<CouponTypeDO> {
    default PageResult<CouponTypeDO> selectPage(CouponTypePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<CouponTypeDO>()
                // 精确查询
                .eqIfPresent(CouponTypeDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(CouponTypeDO::getSort, reqVO.getSort())
                .eqIfPresent(CouponTypeDO::getStatus, reqVO.getStatus())
                .eqIfPresent(CouponTypeDO::getDelFlag, reqVO.getDelFlag())
                .betweenIfPresent(CouponTypeDO::getCreateTime, reqVO.getCreateTime())

                // 模糊查询
                .likeIfPresent(CouponTypeDO::getCode, reqVO.getCode())
                .likeIfPresent(CouponTypeDO::getName, reqVO.getName())
                .likeIfPresent(CouponTypeDO::getDescription, reqVO.getDescription())
                .likeIfPresent(CouponTypeDO::getCreateBy, reqVO.getCreateBy())
                .likeIfPresent(CouponTypeDO::getUpdateBy, reqVO.getUpdateBy())
                .likeIfPresent(CouponTypeDO::getRemark, reqVO.getRemark())

                .orderByDesc(CouponTypeDO::getId));
    }


    /**
     * 按门店 + 编码查询
     */
    default CouponTypeDO selectByStoreIdAndCode(Long storeId, String code) {
        return selectOne(new LambdaQueryWrapper<CouponTypeDO>()
                .eq(CouponTypeDO::getStoreId, storeId)
                .eq(CouponTypeDO::getCode, code)
                .last("LIMIT 1"));
    }

    /**
     * 按门店 + 名称查询
     */
    default CouponTypeDO selectByStoreIdAndName(Long storeId, String name) {
        return selectOne(new LambdaQueryWrapper<CouponTypeDO>()
                .eq(CouponTypeDO::getStoreId, storeId)
                .eq(CouponTypeDO::getName, name)
                .last("LIMIT 1"));
    }



    /**
     * 按条件查询类型列表，用于下拉框。
     */
    default List<CouponTypeDO> selectList(CouponTypePageReqVO reqVO) {
        if (reqVO == null) {
            reqVO = new CouponTypePageReqVO();
        }
        return selectList(new LambdaQueryWrapperX<CouponTypeDO>()
                .eqIfPresent(CouponTypeDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(CouponTypeDO::getStatus, reqVO.getStatus())
                .likeIfPresent(CouponTypeDO::getCode, reqVO.getCode())
                .likeIfPresent(CouponTypeDO::getName, reqVO.getName())
                .likeIfPresent(CouponTypeDO::getDescription, reqVO.getDescription())
                .orderByAsc(CouponTypeDO::getSort)
                .orderByDesc(CouponTypeDO::getId));
    }

}
