package com.nexloko.lkl.module.hotel.service.guests;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.guests.vo.GuestsPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.guests.vo.GuestsSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 入住人（客人） Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class GuestsServiceImpl implements GuestsService {

    @Resource
    private GuestsMapper guestsMapper;

    /**
     * 新增入住人（客人）
     *
     * @param createReqVO 新增请求参数
     * @return 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createGuests(GuestsSaveReqVO createReqVO) {
        // 1. 基础参数校验
        validateCreateParam(createReqVO);

        // 2. 转换对象
        GuestsDO guests = BeanUtils.toBean(createReqVO, GuestsDO.class);

        // 3. 插入
        guestsMapper.insert(guests);

        // 4. 返回主键
        return guests.getId();
    }

    /**
     * 修改入住人（客人）
     *
     * @param updateReqVO 修改请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateGuests(GuestsSaveReqVO updateReqVO) {
        // 1. 基础参数校验
        validateUpdateParam(updateReqVO);

        // 2. 校验记录是否存在
        validateGuestsExists(updateReqVO.getId());

        // 3. 转换对象
        GuestsDO updateObj = BeanUtils.toBean(updateReqVO, GuestsDO.class);

        // 4. 更新
        guestsMapper.updateById(updateObj);
    }

    /**
     * 删除单条入住人（客人）
     *
     * @param id 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGuests(Long id) {
        // 1. 校验ID
        validateId(id);

        // 2. 校验是否存在
        validateGuestsExists(id);

        // 3. 删除
        guestsMapper.deleteById(id);
    }

    /**
     * 批量删除入住人（客人）
     *
     * @param ids 主键ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteGuestsListByIds(List<Long> ids) {
        // 1. 校验ID列表
        List<Long> validIds = validateIds(ids);

        // 2. 逐个校验是否存在
        for (Long id : validIds) {
            validateGuestsExists(id);
        }

        // 3. 批量删除
        guestsMapper.deleteByIds(validIds);
    }

    /**
     * 查询入住人（客人）详情
     *
     * @param id 主键ID
     * @return 客人详情
     */
    @Override
    public GuestsDO getGuests(Long id) {
        validateId(id);
        return guestsMapper.selectById(id);
    }

    /**
     * 分页查询入住人（客人）
     *
     * @param pageReqVO 分页参数
     * @return 分页结果
     */
    @Override
    public PageResult<GuestsDO> getGuestsPage(GuestsPageReqVO pageReqVO) {
        validatePageParam(pageReqVO);
        return guestsMapper.selectPage(pageReqVO);
    }

    /**
     * 校验入住人（客人）是否存在
     *
     * @param id 主键ID
     */
    private void validateGuestsExists(Long id) {
        if (guestsMapper.selectById(id) == null) {
            throw exception(GUESTS_NOT_EXISTS);
        }
    }

    /**
     * 校验新增参数
     *
     * @param reqVO 请求参数
     */
    private void validateCreateParam(GuestsSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(GUESTS_PARAM_REQUIRED);
        }

        // 这里可以继续补充业务字段校验，例如：
        // if (!hasText(reqVO.getName())) {
        //     throw exception(GUESTS_NAME_REQUIRED);
        // }
        // if (!hasText(reqVO.getPhone())) {
        //     throw exception(GUESTS_PHONE_REQUIRED);
        // }
        // if (!hasText(reqVO.getIdCard())) {
        //     throw exception(GUESTS_ID_CARD_REQUIRED);
        // }
    }

    /**
     * 校验修改参数
     *
     * @param reqVO 请求参数
     */
    private void validateUpdateParam(GuestsSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(GUESTS_PARAM_REQUIRED);
        }
        if (reqVO.getId() == null) {
            throw exception(GUESTS_ID_REQUIRED);
        }

        // 这里也可以继续补充业务字段校验，例如：
        // if (!hasText(reqVO.getName())) {
        //     throw exception(GUESTS_NAME_REQUIRED);
        // }
    }

    /**
     * 校验单个ID
     *
     * @param id 主键ID
     */
    private void validateId(Long id) {
        if (id == null) {
            throw exception(GUESTS_ID_REQUIRED);
        }
    }

    /**
     * 校验ID列表
     *
     * @param ids ID列表
     * @return 过滤后的有效ID列表
     */
    private List<Long> validateIds(List<Long> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            throw exception(GUESTS_IDS_REQUIRED);
        }

        List<Long> validIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(validIds)) {
            throw exception(GUESTS_IDS_REQUIRED);
        }

        return validIds;
    }

    /**
     * 校验分页参数
     *
     * @param pageReqVO 分页参数
     */
    private void validatePageParam(GuestsPageReqVO pageReqVO) {
        if (pageReqVO == null) {
            throw exception(GUESTS_PARAM_REQUIRED);
        }
        if (pageReqVO.getPageNo() == null || pageReqVO.getPageNo() <= 0) {
            throw exception(GUESTS_PAGE_NO_INVALID);
        }
        if (pageReqVO.getPageSize() == null || pageReqVO.getPageSize() <= 0) {
            throw exception(GUESTS_PAGE_SIZE_INVALID);
        }
    }

    /**
     * 判断字符串是否有文本内容
     *
     * @param str 字符串
     * @return 是否有值
     */
    private boolean hasText(String str) {
        return str != null && !str.trim().isEmpty();
    }
}