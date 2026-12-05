package com.nexloko.lkl.module.hotel.service.couponrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo.CouponRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord.CouponRecordDO;

import java.util.List;

/** 权益券核销记录 Service 接口 */
public interface CouponRecordService {

    PageResult<CouponRecordDO> getCouponRecordPage(CouponRecordPageReqVO pageReqVO);

    List<CouponRecordDO> getCouponRecordList(CouponRecordPageReqVO pageReqVO);
}
