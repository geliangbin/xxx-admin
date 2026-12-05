package com.nexloko.lkl.module.hotel.service.coupontype;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo.CouponTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.coupontype.vo.CouponTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupontype.CouponTypeDO;
import com.nexloko.lkl.module.hotel.dal.mysql.coupontype.CouponTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.coupon.CouponMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.COUPON_TYPE_CODE_DUPLICATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.COUPON_TYPE_HAS_RELATED_DATA;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.COUPON_TYPE_NAME_DUPLICATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.COUPON_TYPE_NOT_EXISTS;

/**
 * 门店级权益券类型 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class CouponTypeServiceImpl implements CouponTypeService {

    @Resource
    private CouponTypeMapper couponTypeMapper;

    @Resource
    private CouponMapper couponMapper;

    @Override
    public Long createCouponType(CouponTypeSaveReqVO createReqVO) {
        // 1. 规范化字段，避免首尾空格造成脏数据
        normalizeReqVO(createReqVO);

        // 2. 校验编码唯一
        validateCouponTypeCodeUnique(null, createReqVO.getStoreId(), createReqVO.getCode());

        // 3. 校验名称唯一
        validateCouponTypeNameUnique(null, createReqVO.getStoreId(), createReqVO.getName());

        // 4. 插入
        CouponTypeDO couponType = BeanUtils.toBean(createReqVO, CouponTypeDO.class);
        couponTypeMapper.insert(couponType);

        // 5. 返回主键
        return couponType.getId();
    }

    @Override
    public void updateCouponType(CouponTypeSaveReqVO updateReqVO) {
        // 1. 校验存在
        validateCouponTypeExists(updateReqVO.getId());

        // 2. 规范化字段，避免首尾空格造成脏数据
        normalizeReqVO(updateReqVO);

        // 3. 校验编码唯一
        validateCouponTypeCodeUnique(updateReqVO.getId(), updateReqVO.getStoreId(), updateReqVO.getCode());

        // 4. 校验名称唯一
        validateCouponTypeNameUnique(updateReqVO.getId(), updateReqVO.getStoreId(), updateReqVO.getName());

        // 5. 更新
        CouponTypeDO updateObj = BeanUtils.toBean(updateReqVO, CouponTypeDO.class);
        couponTypeMapper.updateById(updateObj);
    }

    @Override
    public void deleteCouponType(Long id) {
        // 1. 校验存在
        validateCouponTypeExists(id);

        // 2. 校验是否被其他业务引用
        validateCouponTypeHasRelatedData(id);

        // 3. 删除
        couponTypeMapper.deleteById(id);
    }

    @Override
    public void deleteCouponTypeListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }

        // 逐个校验，避免直接批量删掉被引用的数据
        for (Long id : ids) {
            validateCouponTypeExists(id);
            validateCouponTypeHasRelatedData(id);
        }

        // 统一删除
        couponTypeMapper.deleteByIds(ids);
    }

    @Override
    public CouponTypeDO getCouponType(Long id) {
        return couponTypeMapper.selectById(id);
    }

    @Override
    public PageResult<CouponTypeDO> getCouponTypePage(CouponTypePageReqVO pageReqVO) {
        return couponTypeMapper.selectPage(pageReqVO);
    }

    @Override
    public List<CouponTypeDO> getCouponTypeList(CouponTypePageReqVO reqVO) {
        return couponTypeMapper.selectList(reqVO);
    }

    /**
     * 统一规范化请求参数
     * 主要处理首尾空格，避免：
     * 1. "VIP001" 和 " VIP001 " 被当成两条不同数据
     * 2. "会员券" 和 " 会员券 " 被当成两条不同数据
     */
    private void normalizeReqVO(CouponTypeSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setCode(StrUtil.trim(reqVO.getCode()));
        reqVO.setName(StrUtil.trim(reqVO.getName()));
        reqVO.setDescription(StrUtil.trim(reqVO.getDescription()));
        reqVO.setRemark(StrUtil.trim(reqVO.getRemark()));
        reqVO.setVerifyStartTime(StrUtil.trim(reqVO.getVerifyStartTime()));
        reqVO.setVerifyEndTime(StrUtil.trim(reqVO.getVerifyEndTime()));
    }

    /**
     * 校验权益券类型是否存在
     */
    private void validateCouponTypeExists(Long id) {
        if (id == null) {
            throw exception(COUPON_TYPE_NOT_EXISTS);
        }
        CouponTypeDO couponType = couponTypeMapper.selectById(id);
        if (couponType == null) {
            throw exception(COUPON_TYPE_NOT_EXISTS);
        }
    }

    /**
     * 校验权益券类型编码是否唯一
     *
     * 规则：
     * 1. 同一个门店下，编码不能重复
     * 2. 新增时 id 传 null
     * 3. 修改时排除自己
     */
    private void validateCouponTypeCodeUnique(Long id, Long storeId, String code) {
        if (storeId == null || StrUtil.isBlank(code)) {
            return;
        }

        CouponTypeDO dbCouponType = couponTypeMapper.selectByStoreIdAndCode(storeId, code);
        if (dbCouponType == null) {
            return;
        }

        // 新增：只要查到就是重复
        if (id == null) {
            throw exception(COUPON_TYPE_CODE_DUPLICATE);
        }

        // 修改：查到的不是自己，才算重复
        if (!ObjUtil.equal(dbCouponType.getId(), id)) {
            throw exception(COUPON_TYPE_CODE_DUPLICATE);
        }
    }

    /**
     * 校验权益券类型名称是否唯一
     *
     * 规则：
     * 1. 同一个门店下，名称不能重复
     * 2. 新增时 id 传 null
     * 3. 修改时排除自己
     */
    private void validateCouponTypeNameUnique(Long id, Long storeId, String name) {
        if (storeId == null || StrUtil.isBlank(name)) {
            return;
        }

        CouponTypeDO dbCouponType = couponTypeMapper.selectByStoreIdAndName(storeId, name);
        if (dbCouponType == null) {
            return;
        }

        // 新增：只要查到就是重复
        if (id == null) {
            throw exception(COUPON_TYPE_NAME_DUPLICATE);
        }

        // 修改：查到的不是自己，才算重复
        if (!ObjUtil.equal(dbCouponType.getId(), id)) {
            throw exception(COUPON_TYPE_NAME_DUPLICATE);
        }
    }

    /**
     * 校验是否被其他业务引用
     *
     * 当前按 coupon 表中的 type_id 是否引用该权益券类型判断
     */
    private void validateCouponTypeHasRelatedData(Long id) {
        Long count = couponMapper.selectCountByCouponTypeId(id);
        if (count != null && count > 0) {
            throw exception(COUPON_TYPE_HAS_RELATED_DATA);
        }
    }

}