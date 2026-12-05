package com.nexloko.lkl.module.hotel.service.coupon;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponVerifyRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 权益券 Service 接口
 *
 * <p>PC 后台核销、B 端小程序核销都应该走 {@link #verifyCoupon(CouponVerifyReqVO)}，保证同一套校验、同一套记录。</p>
 *
 * @author jack
 */
public interface CouponService {

    Long createCoupon(@Valid CouponSaveReqVO createReqVO);

    void updateCoupon(@Valid CouponSaveReqVO updateReqVO);

    void deleteCoupon(Long id);

    void deleteCouponListByIds(List<Long> ids);

    CouponDO getCoupon(Long id);

    PageResult<CouponDO> getCouponPage(CouponPageReqVO pageReqVO);

    List<CouponDO> getCouponList(CouponPageReqVO pageReqVO);

    /**
     * 公共核销接口：PC 端、B 端小程序传同样参数即可核销。
     */
    CouponVerifyRespVO verifyCoupon(@Valid CouponVerifyReqVO reqVO);
}
