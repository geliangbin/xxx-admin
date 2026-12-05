package com.nexloko.lkl.module.hotel.service.coupontype;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupontype.CouponTypeDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 门店级权益券类型 Service 接口
 *
 * @author jack
 */
public interface CouponTypeService {

    /**
     * 创建门店级权益券类型
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createCouponType(@Valid CouponTypeSaveReqVO createReqVO);

    /**
     * 更新门店级权益券类型
     *
     * @param updateReqVO 更新信息
     */
    void updateCouponType(@Valid CouponTypeSaveReqVO updateReqVO);

    /**
     * 删除门店级权益券类型
     *
     * @param id 编号
     */
    void deleteCouponType(Long id);

    /**
    * 批量删除门店级权益券类型
    *
    * @param ids 编号
    */
    void deleteCouponTypeListByIds(List<Long> ids);

    /**
     * 获得门店级权益券类型
     *
     * @param id 编号
     * @return 门店级权益券类型
     */
    CouponTypeDO getCouponType(Long id);

    /**
     * 获得门店级权益券类型分页
     *
     * @param pageReqVO 分页查询
     * @return 门店级权益券类型分页
     */
    PageResult<CouponTypeDO> getCouponTypePage(CouponTypePageReqVO pageReqVO);

    /**
     * 获取列表
     * @return
     */
    List<CouponTypeDO> getCouponTypeList(CouponTypePageReqVO reqVO);
}