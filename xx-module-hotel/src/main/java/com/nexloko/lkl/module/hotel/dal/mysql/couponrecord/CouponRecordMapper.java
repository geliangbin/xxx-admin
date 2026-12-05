package com.nexloko.lkl.module.hotel.dal.mysql.couponrecord;

import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo.CouponRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord.CouponRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/** 权益券核销记录 Mapper */
@Mapper
public interface CouponRecordMapper extends BaseMapperX<CouponRecordDO> {

    default PageResult<CouponRecordDO> selectPage(CouponRecordPageReqVO reqVO) {
        return selectJoinPage(reqVO, CouponRecordDO.class, buildJoinWrapper(reqVO));
    }

    default List<CouponRecordDO> selectList(CouponRecordPageReqVO reqVO) {
        return selectJoinList(CouponRecordDO.class, buildJoinWrapper(reqVO));
    }

    default MPJLambdaWrapper<CouponRecordDO> buildJoinWrapper(CouponRecordPageReqVO reqVO) {
        if (reqVO == null) {
            reqVO = new CouponRecordPageReqVO();
        }
        MPJLambdaWrapper<CouponRecordDO> wrapper = new MPJLambdaWrapper<CouponRecordDO>()
                .selectAll(CouponRecordDO.class)
                .selectAs(StoreDO::getName, CouponRecordDO::getStoreName)
                .selectAs(LiveOrderDO::getCode, CouponRecordDO::getOrderCode)
                .leftJoin(StoreDO.class, on -> on
                        .eq(StoreDO::getId, CouponRecordDO::getStoreId)
                        .eq(StoreDO::getDeleted, false))
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, CouponRecordDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, CouponRecordDO::getStoreId)
                        .eq(LiveOrderDO::getDeleted, false))
                .eq(reqVO.getCouponId() != null, CouponRecordDO::getCouponId, reqVO.getCouponId())
                .eq(reqVO.getTypeId() != null, CouponRecordDO::getTypeId, reqVO.getTypeId())
                .eq(reqVO.getOrderId() != null, CouponRecordDO::getOrderId, reqVO.getOrderId())
                .like(reqVO.getOrderCode() != null && !reqVO.getOrderCode().isEmpty(), LiveOrderDO::getCode, reqVO.getOrderCode())
                .eq(reqVO.getStoreId() != null, CouponRecordDO::getStoreId, reqVO.getStoreId())
                .eq(reqVO.getVerifySource() != null, CouponRecordDO::getVerifySource, reqVO.getVerifySource())
                .like(reqVO.getType() != null && !reqVO.getType().isEmpty(), CouponRecordDO::getType, reqVO.getType())
                .like(reqVO.getCode() != null && !reqVO.getCode().isEmpty(), CouponRecordDO::getCode, reqVO.getCode())
                .like(reqVO.getVerifyUser() != null && !reqVO.getVerifyUser().isEmpty(), CouponRecordDO::getVerifyUser, reqVO.getVerifyUser());
        if (reqVO.getVerifyTime() != null && reqVO.getVerifyTime().length == 2) {
            wrapper.between(CouponRecordDO::getVerifyTime, reqVO.getVerifyTime()[0], reqVO.getVerifyTime()[1]);
        }
        wrapper.orderByDesc(CouponRecordDO::getId);
        return wrapper;
    }
}
