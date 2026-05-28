package com.nexloko.lkl.module.hotel.service.roomtypebed;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo.RoomTypeBedPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo.RoomTypeBedSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bedtype.BedTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtypebed.RoomTypeBedDO;
import com.nexloko.lkl.module.hotel.dal.mysql.bedtype.BedTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtypebed.RoomTypeBedMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.BED_TYPE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_BED_TYPE_ID_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_DUPLICATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_ID_LIST_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_QUANTITY_INVALID;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_BED_ROOM_TYPE_ID_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.ROOM_TYPE_NOT_EXISTS;

/**
 * 房间类型-床位类型关联 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class RoomTypeBedServiceImpl extends ServiceImpl<RoomTypeBedMapper, RoomTypeBedDO> implements RoomTypeBedService {

    @Resource
    private RoomTypeBedMapper roomTypeBedMapper;

    @Resource
    private RoomTypeMapper roomTypeMapper;

    @Resource
    private BedTypeMapper bedTypeMapper;

    @Override
    public Long createRoomTypeBed(RoomTypeBedSaveReqVO createReqVO) {
        // 1. 参数规范化
        normalizeReqVO(createReqVO);

        // 2. 业务校验
        validateForCreateOrUpdate(createReqVO, null);

        // 3. 插入
        RoomTypeBedDO roomTypeBed = BeanUtils.toBean(createReqVO, RoomTypeBedDO.class);
        roomTypeBedMapper.insert(roomTypeBed);

        // 4. 返回
        return roomTypeBed.getId();
    }

    @Override
    public void updateRoomTypeBed(RoomTypeBedSaveReqVO updateReqVO) {
        // 1. 校验主键存在
        validateRoomTypeBedExists(updateReqVO.getId());

        // 2. 参数规范化
        normalizeReqVO(updateReqVO);

        // 3. 业务校验
        validateForCreateOrUpdate(updateReqVO, updateReqVO.getId());

        // 4. 更新
        RoomTypeBedDO updateObj = BeanUtils.toBean(updateReqVO, RoomTypeBedDO.class);
        roomTypeBedMapper.updateById(updateObj);
    }

    @Override
    public void deleteRoomTypeBed(Long id) {
        // 1. 校验存在
        validateRoomTypeBedExists(id);

        // 2. 删除
        roomTypeBedMapper.deleteById(id);
    }

    @Override
    public void deleteRoomTypeBedListByIds(List<Long> ids) {
        // 1. 参数校验
        if (CollUtil.isEmpty(ids)) {
            throw exception(ROOM_TYPE_BED_ID_LIST_EMPTY);
        }

        // 2. 逐个校验存在
        for (Long id : ids) {
            validateRoomTypeBedExists(id);
        }

        // 3. 批量删除
        roomTypeBedMapper.deleteByIds(ids);
    }

    @Override
    public RoomTypeBedDO getRoomTypeBed(Long id) {
        return roomTypeBedMapper.selectById(id);
    }

    @Override
    public List<RoomTypeBedDO> getRoomTypeBedList() {
        return roomTypeBedMapper.selectList();
    }

    @Override
    public PageResult<RoomTypeBedDO> getRoomTypeBedPage(RoomTypeBedPageReqVO pageReqVO) {
        return roomTypeBedMapper.selectPage(pageReqVO);
    }

    /**
     * 新增/修改公共业务校验
     */
    private void validateForCreateOrUpdate(RoomTypeBedSaveReqVO reqVO, Long selfId) {
        validateRoomTypeId(reqVO.getRoomTypeId());
        validateBedTypeId(reqVO.getBedTypeId());
        validateQuantity(reqVO.getQuantity());

        validateRoomTypeExists(reqVO.getRoomTypeId());
        validateBedTypeExists(reqVO.getBedTypeId());

        validateRoomTypeBedUnique(reqVO.getRoomTypeId(), reqVO.getBedTypeId(), selfId);
    }

    /**
     * 校验房间类型ID
     */
    private void validateRoomTypeId(Long roomTypeId) {
        if (roomTypeId == null) {
            throw exception(ROOM_TYPE_BED_ROOM_TYPE_ID_EMPTY);
        }
    }

    /**
     * 校验床位类型ID
     */
    private void validateBedTypeId(Long bedTypeId) {
        if (bedTypeId == null) {
            throw exception(ROOM_TYPE_BED_BED_TYPE_ID_EMPTY);
        }
    }

    /**
     * 校验床位数量
     */
    private void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw exception(ROOM_TYPE_BED_QUANTITY_INVALID);
        }
    }

    /**
     * 校验房型是否存在
     */
    private void validateRoomTypeExists(Long roomTypeId) {
        RoomTypeDO roomType = roomTypeMapper.selectById(roomTypeId);
        if (roomType == null) {
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }
    }

    /**
     * 校验床位类型是否存在
     */
    private void validateBedTypeExists(Long bedTypeId) {
        BedTypeDO bedType = bedTypeMapper.selectById(bedTypeId);
        if (bedType == null) {
            throw exception(BED_TYPE_NOT_EXISTS);
        }
    }

    /**
     * 校验同一房型下床位类型不能重复
     */
    private void validateRoomTypeBedUnique(Long roomTypeId, Long bedTypeId, Long selfId) {
        RoomTypeBedDO exist = roomTypeBedMapper.selectByRoomTypeIdAndBedTypeId(roomTypeId, bedTypeId);
        if (exist == null) {
            return;
        }
        if (selfId == null || !exist.getId().equals(selfId)) {
            throw exception(ROOM_TYPE_BED_DUPLICATE);
        }
    }

    /**
     * 校验关联记录存在
     */
    private void validateRoomTypeBedExists(Long id) {
        if (id == null || roomTypeBedMapper.selectById(id) == null) {
            throw exception(ROOM_TYPE_BED_NOT_EXISTS);
        }
    }

    /**
     * 参数规范化
     */
    private void normalizeReqVO(RoomTypeBedSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setRemark(StrUtil.trim(reqVO.getRemark()));
    }
}