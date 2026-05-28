package com.nexloko.lkl.module.hotel.service.coupon;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 核销劵 Service 接口
 *
 * @author jack
 */
public interface CouponService {

    /**
     * 创建核销劵
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createCoupon(@Valid CouponSaveReqVO createReqVO);

    /**
     * 更新核销劵
     *
     * @param updateReqVO 更新信息
     */
    void updateCoupon(@Valid CouponSaveReqVO updateReqVO);

    /**
     * 删除核销劵
     *
     * @param id 编号
     */
    void deleteCoupon(Long id);

    /**
    * 批量删除核销劵
    *
    * @param ids 编号
    */
    void deleteCouponListByIds(List<Long> ids);

    /**
     * 获得核销劵
     *
     * @param id 编号
     * @return 核销劵
     */
    CouponDO getCoupon(Long id);

    /**
     * 获得核销劵分页
     *
     * @param pageReqVO 分页查询
     * @return 核销劵分页
     */
    PageResult<CouponDO> getCouponPage(CouponPageReqVO pageReqVO);

}