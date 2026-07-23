package com.nexloko.lkl.module.hotel.service.couponrecord;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.couponrecord.vo.CouponRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.couponrecord.CouponRecordDO;
import com.nexloko.lkl.module.hotel.dal.mysql.couponrecord.CouponRecordMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

/** 权益券核销记录 Service 实现 */
@Service
@Validated
public class CouponRecordServiceImpl implements CouponRecordService {

    @Resource
    private CouponRecordMapper couponRecordMapper;

    @Override
    public PageResult<CouponRecordDO> getCouponRecordPage(CouponRecordPageReqVO pageReqVO) {
        return couponRecordMapper.selectPage(pageReqVO);
    }

    @Override
    public List<CouponRecordDO> getCouponRecordList(CouponRecordPageReqVO pageReqVO) {
        return couponRecordMapper.selectList(pageReqVO);
    }
}
