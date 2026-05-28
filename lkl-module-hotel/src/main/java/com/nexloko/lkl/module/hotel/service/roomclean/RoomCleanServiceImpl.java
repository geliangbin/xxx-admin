package com.nexloko.lkl.module.hotel.service.roomclean;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo.RoomCleanPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo.RoomCleanSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomclean.RoomCleanDO;
import com.nexloko.lkl.module.hotel.dal.mysql.roomclean.RoomCleanMapper;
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
 * 酒店房间打扫记录 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class RoomCleanServiceImpl implements RoomCleanService {

    @Resource
    private RoomCleanMapper roomCleanMapper;

    /**
     * 新增房间打扫记录
     *
     * @param createReqVO 新增请求参数
     * @return 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRoomClean(RoomCleanSaveReqVO createReqVO) {
        // 1. 基础参数校验
        validateCreateParam(createReqVO);

        // 2. 转换对象
        RoomCleanDO roomClean = BeanUtils.toBean(createReqVO, RoomCleanDO.class);

        // 3. 插入
        roomCleanMapper.insert(roomClean);

        // 4. 返回主键
        return roomClean.getId();
    }

    /**
     * 修改房间打扫记录
     *
     * @param updateReqVO 修改请求参数
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomClean(RoomCleanSaveReqVO updateReqVO) {
        // 1. 基础参数校验
        validateUpdateParam(updateReqVO);

        // 2. 校验记录存在
        validateRoomCleanExists(updateReqVO.getId());

        // 3. 转换对象
        RoomCleanDO updateObj = BeanUtils.toBean(updateReqVO, RoomCleanDO.class);

        // 4. 更新
        roomCleanMapper.updateById(updateObj);
    }

    /**
     * 删除单条房间打扫记录
     *
     * @param id 主键ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomClean(Long id) {
        // 1. 校验ID
        validateId(id);

        // 2. 校验是否存在
        validateRoomCleanExists(id);

        // 3. 删除
        roomCleanMapper.deleteById(id);
    }

    /**
     * 批量删除房间打扫记录
     *
     * @param ids 主键ID列表
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomCleanListByIds(List<Long> ids) {
        // 1. 校验ID列表
        List<Long> validIds = validateIds(ids);

        // 2. 逐个校验是否存在
        for (Long id : validIds) {
            validateRoomCleanExists(id);
        }

        // 3. 批量删除
        roomCleanMapper.deleteByIds(validIds);
    }

    /**
     * 查询房间打扫记录详情
     *
     * @param id 主键ID
     * @return 打扫记录详情
     */
    @Override
    public RoomCleanDO getRoomClean(Long id) {
        validateId(id);
        return roomCleanMapper.selectById(id);
    }

    /**
     * 分页查询房间打扫记录
     *
     * @param pageReqVO 分页参数
     * @return 分页结果
     */
    @Override
    public PageResult<RoomCleanDO> getRoomCleanPage(RoomCleanPageReqVO pageReqVO) {
        validatePageParam(pageReqVO);
        return roomCleanMapper.selectPage(pageReqVO);
    }

    /**
     * 校验房间打扫记录是否存在
     *
     * @param id 主键ID
     */
    private void validateRoomCleanExists(Long id) {
        if (roomCleanMapper.selectById(id) == null) {
            throw exception(ROOM_CLEAN_NOT_EXISTS);
        }
    }

    /**
     * 校验新增参数
     *
     * @param reqVO 请求参数
     */
    private void validateCreateParam(RoomCleanSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_CLEAN_PARAM_REQUIRED);
        }

        // 这里可以继续补充业务字段校验，例如：
        // if (reqVO.getRoomId() == null) {
        //     throw exception(ROOM_CLEAN_ROOM_ID_REQUIRED);
        // }
        // if (!hasText(reqVO.getCleanStatus())) {
        //     throw exception(ROOM_CLEAN_STATUS_REQUIRED);
        // }
        // if (reqVO.getCleanTime() == null) {
        //     throw exception(ROOM_CLEAN_TIME_REQUIRED);
        // }
    }

    /**
     * 校验修改参数
     *
     * @param reqVO 请求参数
     */
    private void validateUpdateParam(RoomCleanSaveReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_CLEAN_PARAM_REQUIRED);
        }
        if (reqVO.getId() == null) {
            throw exception(ROOM_CLEAN_ID_REQUIRED);
        }

        // 这里也可以继续补充业务字段校验
        // if (reqVO.getRoomId() == null) {
        //     throw exception(ROOM_CLEAN_ROOM_ID_REQUIRED);
        // }
    }

    /**
     * 校验单个ID
     *
     * @param id 主键ID
     */
    private void validateId(Long id) {
        if (id == null) {
            throw exception(ROOM_CLEAN_ID_REQUIRED);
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
            throw exception(ROOM_CLEAN_IDS_REQUIRED);
        }

        List<Long> validIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollectionUtils.isEmpty(validIds)) {
            throw exception(ROOM_CLEAN_IDS_REQUIRED);
        }

        return validIds;
    }

    /**
     * 校验分页参数
     *
     * @param pageReqVO 分页参数
     */
    private void validatePageParam(RoomCleanPageReqVO pageReqVO) {
        if (pageReqVO == null) {
            throw exception(ROOM_CLEAN_PARAM_REQUIRED);
        }
        if (pageReqVO.getPageNo() == null || pageReqVO.getPageNo() <= 0) {
            throw exception(ROOM_CLEAN_PAGE_NO_INVALID);
        }
        if (pageReqVO.getPageSize() == null || pageReqVO.getPageSize() <= 0) {
            throw exception(ROOM_CLEAN_PAGE_SIZE_INVALID);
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