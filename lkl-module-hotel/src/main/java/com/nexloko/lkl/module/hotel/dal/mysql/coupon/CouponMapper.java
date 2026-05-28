package com.nexloko.lkl.module.hotel.dal.mysql.coupon;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import org.apache.ibatis.annotations.Mapper;

/**
 * 核销劵 Mapper
 *
 * @author jack
 */
@Mapper
public interface CouponMapper extends BaseMapperX<CouponDO> {

    default PageResult<CouponDO> selectPage(CouponPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<CouponDO>()
                // 精确查询
                .eqIfPresent(CouponDO::getTypeId, reqVO.getTypeId())
                .eqIfPresent(CouponDO::getStatus, reqVO.getStatus())
                .betweenIfPresent(CouponDO::getBeginTime, reqVO.getBeginTime())
                .betweenIfPresent(CouponDO::getEndTime, reqVO.getEndTime())
                .betweenIfPresent(CouponDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(CouponDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(CouponDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(CouponDO::getNumber, reqVO.getNumber())
                .eqIfPresent(CouponDO::getCouponCount, reqVO.getCouponCount())

                // 模糊查询
                .likeIfPresent(CouponDO::getType, reqVO.getType())
                .likeIfPresent(CouponDO::getCode, reqVO.getCode())
                .likeIfPresent(CouponDO::getUpdateBy, reqVO.getUpdateBy())

                // 排序
                .orderByDesc(CouponDO::getId));
    }

    /**
     * 统计引用指定权益券类型的券数量
     *
     * @param id 权益券类型ID
     * @return 引用数量
     */
    default Long selectCountByCouponTypeId(Long id) {
        if (id == null) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapperX<CouponDO>()
                .eq(CouponDO::getTypeId, id));
    }
}