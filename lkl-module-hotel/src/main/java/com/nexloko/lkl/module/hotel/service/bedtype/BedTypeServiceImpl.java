package com.nexloko.lkl.module.hotel.service.bedtype;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo.BedTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bedtype.vo.BedTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bedtype.BedTypeDO;
import com.nexloko.lkl.module.hotel.dal.mysql.bedtype.BedTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtypebed.RoomTypeBedMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_ID_LIST_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_IN_USE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_NAME_DUPLICATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_NAME_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_WIDTH_INVALID;

/**
 * 床位类型 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class BedTypeServiceImpl implements BedTypeService {

    @Resource
    private BedTypeMapper bedTypeMapper;

    @Resource
    private RoomTypeBedMapper roomTypeBedMapper;

    @Override
    public Long createBedType(BedTypeSaveReqVO createReqVO) {
        // 1. 参数规范化
        normalizeReqVO(createReqVO);

        // 2. 业务校验
        validateForCreateOrUpdate(createReqVO, null);

        // 3. 插入
        BedTypeDO bedType = BeanUtils.toBean(createReqVO, BedTypeDO.class);
        bedTypeMapper.insert(bedType);

        // 4. 返回主键
        return bedType.getId();
    }

    @Override
    public void updateBedType(BedTypeSaveReqVO updateReqVO) {
        // 1. ID 必须存在
        validateBedTypeExists(updateReqVO.getId());

        // 2. 参数规范化
        normalizeReqVO(updateReqVO);

        // 3. 业务校验
        validateForCreateOrUpdate(updateReqVO, updateReqVO.getId());

        // 4. 更新
        BedTypeDO updateObj = BeanUtils.toBean(updateReqVO, BedTypeDO.class);
        bedTypeMapper.updateById(updateObj);
    }

    @Override
    public void deleteBedType(Long id) {
        // 1. 校验存在
        validateBedTypeExists(id);

        // 2. 校验是否被关联使用
        validateBedTypeNotUsed(id);

        // 3. 删除
        bedTypeMapper.deleteById(id);
    }

    @Override
    public void deleteBedTypeListByIds(List<Long> ids) {
        // 1. 列表不能为空
        if (CollUtil.isEmpty(ids)) {
            throw exception(BED_TYPE_ID_LIST_EMPTY);
        }

        // 2. 逐个校验存在
        for (Long id : ids) {
            validateBedTypeExists(id);
            validateBedTypeNotUsed(id);
        }

        // 3. 批量删除
        bedTypeMapper.deleteByIds(ids);
    }

    @Override
    public BedTypeDO getBedType(Long id) {
        return bedTypeMapper.selectById(id);
    }

    @Override
    public PageResult<BedTypeDO> getBedTypePage(BedTypePageReqVO pageReqVO) {
        return bedTypeMapper.selectPage(pageReqVO);
    }

    /**
     * 新增/修改公共业务校验
     *
     * @param reqVO 业务参数
     * @param selfId 当前记录ID，新增时传 null，修改时传自身ID
     */
    private void validateForCreateOrUpdate(BedTypeSaveReqVO reqVO, Long selfId) {
        validateName(reqVO.getName());
        validateWidth(reqVO.getWidth());
        validateBedTypeNameUnique(reqVO.getName(), selfId);
    }

    /**
     * 校验床位类型名称
     */
    private void validateName(String name) {
        if (StrUtil.isBlank(name)) {
            throw exception(BED_TYPE_NAME_EMPTY);
        }
    }

    /**
     * 校验床位宽度
     * 说明：
     * 1. 如果允许为空，则只在非空时校验
     * 2. 如果业务要求必填，可改成 if (width == null || width.compareTo(BigDecimal.ZERO) <= 0)
     */
    private void validateWidth(BigDecimal width) {
        if (width != null && width.compareTo(BigDecimal.ZERO) <= 0) {
            throw exception(BED_TYPE_WIDTH_INVALID);
        }
    }

    /**
     * 校验名称唯一
     */
    private void validateBedTypeNameUnique(String name, Long selfId) {
        BedTypeDO exist = bedTypeMapper.selectByName(name);
        if (exist == null) {
            return;
        }
        if (selfId == null || !exist.getId().equals(selfId)) {
            throw exception(BED_TYPE_NAME_DUPLICATE);
        }
    }

    /**
     * 校验床位类型是否存在
     */
    private void validateBedTypeExists(Long id) {
        if (id == null || bedTypeMapper.selectById(id) == null) {
            throw exception(BED_TYPE_NOT_EXISTS);
        }
    }

    /**
     * 校验床位类型是否被房间类型-床位类型关联使用
     */
    private void validateBedTypeNotUsed(Long bedTypeId) {
        Long count = roomTypeBedMapper.selectCountByBedTypeId(bedTypeId);
        if (count != null && count > 0) {
            throw exception(BED_TYPE_IN_USE);
        }
    }

    /**
     * 参数规范化：去除首尾空格
     */
    private void normalizeReqVO(BedTypeSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setName(StrUtil.trim(reqVO.getName()));
        reqVO.setDescription(StrUtil.trim(reqVO.getDescription()));
        reqVO.setRemark(StrUtil.trim(reqVO.getRemark()));
    }
}