package com.nexloko.lkl.module.hotel.service.coupon;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.module.hotel.dal.mysql.coupon.CouponMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 核销劵 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class CouponServiceImpl implements CouponService {

    @Resource
    private CouponMapper couponMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCoupon(CouponSaveReqVO createReqVO) {
        // 业务校验
        validateCouponForCreateOrUpdate(createReqVO);

        // 插入
        CouponDO coupon = BeanUtils.toBean(createReqVO, CouponDO.class);
        couponMapper.insert(coupon);

        // 返回主键
        return coupon.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCoupon(CouponSaveReqVO updateReqVO) {
        // 1. 参数校验
        if (updateReqVO.getId() == null) {
            throw exception(COUPON_ID_IS_NULL);
        }

        // 2. 存在性校验
        validateCouponExists(updateReqVO.getId());

        // 3. 业务校验
        validateCouponForCreateOrUpdate(updateReqVO);

        // 4. 更新
        CouponDO updateObj = BeanUtils.toBean(updateReqVO, CouponDO.class);
        couponMapper.updateById(updateObj);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCoupon(Long id) {
        // 参数校验
        if (id == null) {
            throw exception(COUPON_ID_IS_NULL);
        }
        // 存在性校验
        validateCouponExists(id);
        // 删除
        couponMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCouponListByIds(List<Long> ids) {
        // 参数校验
        if (CollUtil.isEmpty(ids)) {
            throw exception(COUPON_IDS_IS_EMPTY);
        }
        // 批量存在性校验
        validateCouponListExists(ids);
        // 批量删除
        couponMapper.deleteByIds(ids);
    }

    /**
     * 校验单个核销劵是否存在
     */
    private void validateCouponExists(Long id) {
        if (couponMapper.selectById(id) == null) {
            throw exception(COUPON_NOT_EXISTS);
        }
    }

    /**
     * 校验批量核销劵是否都存在
     */
    private void validateCouponListExists(List<Long> ids) {
        List<CouponDO> couponList = couponMapper.selectBatchIds(ids);
        List<Long> dbIds = convertList(couponList, CouponDO::getId);

        Set<Long> dbIdSet = new HashSet<>(dbIds);
        List<Long> diffIds = ids.stream()
                .filter(id -> !dbIdSet.contains(id))
                .collect(Collectors.toList());

        if (CollUtil.isNotEmpty(diffIds)) {
            throw exception(COUPON_NOT_EXISTS);
        }
    }

    /**
     * 创建/更新通用业务校验
     */
    private void validateCouponForCreateOrUpdate(CouponSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(COUPON_NOT_EXISTS);
        }

        // 类型不能为空
        if (StrUtil.isBlank(reqVO.getType())) {
            throw exception(COUPON_TYPE_IS_EMPTY);
        }

        // 开始时间不能为空
        if (reqVO.getBeginTime() == null) {
            throw exception(COUPON_BEGIN_TIME_IS_NULL);
        }

        // 截止时间不能为空
        if (reqVO.getEndTime() == null) {
            throw exception(COUPON_END_TIME_IS_NULL);
        }

        // 时间范围校验：开始时间不能晚于截止时间
        if (reqVO.getBeginTime().isAfter(reqVO.getEndTime())) {
            throw exception(COUPON_TIME_ILLEGAL);
        }

        // 使用状态不能为空
        if (reqVO.getStatus() == null) {
            throw exception(COUPON_STATUS_IS_NULL);
        }

        // 数量必须大于 0
        if (reqVO.getNumber() == null || reqVO.getNumber() <= 0) {
            throw exception(COUPON_NUMBER_ILLEGAL);
        }

        // 核销数量不能小于 0
        if (reqVO.getCouponCount() != null && reqVO.getCouponCount() < 0) {
            throw exception(COUPON_COUNT_ILLEGAL);
        }
    }

    @Override
    public CouponDO getCoupon(Long id) {
        if (id == null) {
            throw exception(COUPON_ID_IS_NULL);
        }
        return couponMapper.selectById(id);
    }

    @Override
    public PageResult<CouponDO> getCouponPage(CouponPageReqVO pageReqVO) {
        return couponMapper.selectPage(pageReqVO);
    }
}