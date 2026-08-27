package com.nexloko.lkl.module.hotel.service.roomtype;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.roomtype.vo.RoomTypeWithRoomsRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 房型 Service 实现类
 *
 * 核心原则：
 * 1. 新增必须带 storeId。
 * 2. 修改必须按 id + storeId 修改。
 * 3. 删除必须按 id + storeId 删除。
 * 4. 详情必须按 id + storeId 查询。
 * 5. 列表、分页、导出必须带 storeId。
 */
@Service
@Validated
public class RoomTypeServiceImpl implements RoomTypeService {

    @Resource
    private RoomTypeMapper roomTypeMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRoomType(RoomTypeSaveReqVO createReqVO) {
        // 1. 校验门店
        validateStoreId(createReqVO.getStoreId());

        // 2. 规范化字段
        normalizeSaveReqVO(createReqVO);

        // 3. 校验房型名称是否重复
        validateRoomTypeNameUnique(null, createReqVO.getStoreId(), createReqVO.getName());

        // 4. 校验房型编码是否重复
        validateRoomTypeCodeUnique(null, createReqVO.getStoreId(), createReqVO.getCode());

        // 5. 转换并插入
        RoomTypeDO roomType = BeanUtils.toBean(createReqVO, RoomTypeDO.class);

        try {
            int insert = roomTypeMapper.insert(roomType);
            if (insert <= 0) {
                throw exception(ROOM_TYPE_CREATE_FAILED);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw exception(ROOM_TYPE_CREATE_FAILED);
        }

        return roomType.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoomType(RoomTypeSaveReqVO updateReqVO) {
        // 1. 校验 id + storeId
        validateRoomTypeExists(updateReqVO.getId(), updateReqVO.getStoreId());

        // 2. 规范化字段
        normalizeSaveReqVO(updateReqVO);

        // 3. 校验房型名称是否重复
        validateRoomTypeNameUnique(updateReqVO.getId(), updateReqVO.getStoreId(), updateReqVO.getName());

        // 4. 校验房型编码是否重复
        validateRoomTypeCodeUnique(updateReqVO.getId(), updateReqVO.getStoreId(), updateReqVO.getCode());

        // 5. 修改时强制使用 id + storeId 条件
        RoomTypeDO updateObj = BeanUtils.toBean(updateReqVO, RoomTypeDO.class);

        try {
            int update = roomTypeMapper.updateByIdAndStoreId(updateObj);
            if (update <= 0) {
                throw exception(ROOM_TYPE_UPDATE_FAILED);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw exception(ROOM_TYPE_UPDATE_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomType(Long id, Long storeId) {
        // 1. 校验房型 ID
        if (id == null) {
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }

        // 2. 校验门店 ID
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        // 3. 校验 id + storeId 是否存在，防止跨门店删除
        validateRoomTypeExists(id, storeId);

        // 4. 校验房型是否已经被房间使用
        validateRoomTypeCanDelete(id, storeId);

        // 5. 删除时必须带 id + storeId
        try {
            int delete = roomTypeMapper.deleteByIdAndStoreId(id, storeId);
            if (delete <= 0) {
                throw exception(ROOM_TYPE_DELETE_FAILED);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw exception(ROOM_TYPE_DELETE_FAILED);
        }
    }





    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomTypeListByIds(List<Long> ids, Long storeId) {
        // 1. 参数判空
        if (CollUtil.isEmpty(ids)) {
            throw exception(ROOM_TYPE_BATCH_DELETE_FAILED);
        }

        // 2. 校验门店
        validateStoreId(storeId);

        // 3. 校验 ids 是否全部属于当前门店
        List<RoomTypeDO> roomTypeList = roomTypeMapper.selectListByIdsAndStoreId(ids, storeId);
        if (CollUtil.isEmpty(roomTypeList) || roomTypeList.size() != ids.size()) {
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }
        //4. 校验房型是否已经被房间使用
        validateRoomTypesCanDelete(ids, storeId);

        // 5. 批量删除时必须带 storeId
        try {
            int deleteCount = roomTypeMapper.deleteByIdsAndStoreId(ids, storeId);
            if (deleteCount <= 0) {
                throw exception(ROOM_TYPE_BATCH_DELETE_FAILED);
            }
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            throw exception(ROOM_TYPE_BATCH_DELETE_FAILED);
        }
    }

    @Override
    public RoomTypeDO getRoomType(Long id, Long storeId) {
        return validateRoomTypeExists(id, storeId);
    }

    @Override
    public PageResult<RoomTypeDO> getRoomTypePage(RoomTypePageReqVO pageReqVO) {
        validateStoreId(pageReqVO.getStoreId());
        return roomTypeMapper.selectPage(pageReqVO);
    }

    @Override
    public List<RoomTypeDO> getRoomTypeListByStoreId(Long storeId) {
        validateStoreId(storeId);
        return roomTypeMapper.selectListByStoreId(storeId);
    }

    @Override
    public List<RoomTypeDO> getRoomTypeList(Long storeId) {
        validateStoreId(storeId);
        return roomTypeMapper.selectListByStoreId(storeId);
    }

    @Override
    public List<RoomTypeWithRoomsRespVO> getRoomTypePageWithRooms(RoomTypePageReqVO pageReqVO) {
        validateStoreId(pageReqVO.getStoreId());
        
        List<RoomTypeDO> roomTypes = roomTypeMapper.selectListByStoreId(pageReqVO.getStoreId());
        
        // 查询当前门店下所有房间的主门锁绑定关系
        Map<Long, RoomDeviceBindDO> masterLockMap = roomDeviceBindMapper.selectActiveListByStoreId(pageReqVO.getStoreId()).stream()
                .filter(item -> "MASTER_LOCK".equals(item.getBindRole()))
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, item -> item, (a, b) -> a));
        
        List<RoomTypeWithRoomsRespVO> result = new ArrayList<>();
        for (RoomTypeDO roomType : roomTypes) {
            LambdaQueryWrapper<RoomDO> queryWrapper = new LambdaQueryWrapper<RoomDO>()
                    .eq(RoomDO::getTypeId, roomType.getId())
                    .eq(RoomDO::getStoreId, pageReqVO.getStoreId())
                    .eq(RoomDO::getDeleted, false);
            
            if (pageReqVO.getBuildId() != null) {
                queryWrapper.eq(RoomDO::getBuildId, pageReqVO.getBuildId());
            }
            
            // 如果有搜索关键词，只查询匹配的房间
            if (StrUtil.isNotBlank(pageReqVO.getName())) {
                queryWrapper.like(RoomDO::getNickNum, pageReqVO.getName());
            }
            
            queryWrapper.orderByAsc(RoomDO::getNum);
            
            List<RoomDO> rooms = roomMapper.selectList(queryWrapper);
            
            // 如果有搜索关键词且没有匹配的房间，则跳过该房型
            if (StrUtil.isNotBlank(pageReqVO.getName()) && rooms.isEmpty()) {
                continue;
            }
            
            RoomTypeWithRoomsRespVO roomTypeRespVO = BeanUtils.toBean(roomType, RoomTypeWithRoomsRespVO.class);
            
            List<RoomStatusRespVO> roomCOList = rooms.stream()
                    .map(room -> {
                        RoomStatusRespVO respVO = BeanUtils.toBean(room, RoomStatusRespVO.class);
                        // 设置门锁绑定信息
                        RoomDeviceBindDO masterLock = masterLockMap.get(room.getId());
                        if (masterLock != null) {
                            respVO.setDeviceId(masterLock.getDeviceMac());
                            respVO.setHasMasterLock(true);
                        } else {
                            respVO.setHasMasterLock(false);
                        }
                        // 设置电量（默认0）
                        respVO.setPower(StrUtil.blankToDefault(room.getPower(), "0"));
                        // 设置清洁状态
                        respVO.setCleanState(room.getCleanState());
                        return respVO;
                    })
                    .collect(Collectors.toList());
            
            roomTypeRespVO.setRoomCOList(roomCOList);
            result.add(roomTypeRespVO);
        }
        
        return result;
    }

    /**
     * 校验门店 ID
     */
    private void validateStoreId(Long storeId) {
        if (Objects.isNull(storeId)) {
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }
    }

    /**
     * 校验房型是否存在
     *
     * 重点：
     * 不能只根据 id 查询。
     * 必须根据 id + storeId 查询，避免跨门店操作。
     */
    private RoomTypeDO validateRoomTypeExists(Long id, Long storeId) {
        if (Objects.isNull(id) || Objects.isNull(storeId)) {
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }

        RoomTypeDO roomTypeDO = roomTypeMapper.selectByIdAndStoreId(id, storeId);
        if (roomTypeDO == null) {
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }

        return roomTypeDO;
    }

    private void validateRoomTypeNameUnique(Long id, Long storeId, String name) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (StrUtil.isBlank(name)) {
            throw exception(ROOM_TYPE_NAME_REQUIRED);
        }

        LambdaQueryWrapperX<RoomTypeDO> queryWrapper = new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getName, name);

        // 关键：修改时排除当前 id
        if (id != null) {
            queryWrapper.ne(RoomTypeDO::getId, id);
        }

        RoomTypeDO roomType = roomTypeMapper.selectOne(queryWrapper.last("LIMIT 1"));

        if (roomType != null) {
            throw exception(ROOM_TYPE_NAME_DUPLICATE);
        }
    }

    /**
     * 校验房型编码是否重复
     *
     * 规则：
     * 1. storeId 必须不能为空；
     * 2. code 必须不能为空；
     * 3. 新增时 id 为空：校验当前门店下 code 是否存在；
     * 4. 修改时 id 不为空：校验当前门店下 code 是否存在，但排除当前 id；
     * 5. code 只在当前门店内唯一，不做全局唯一。
     *
     * @param id 当前房型 ID；新增时为空，修改时不为空
     * @param storeId 当前门店 ID
     * @param code 房型编码
     */
    private void validateRoomTypeCodeUnique(Long id, Long storeId, String code) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (StrUtil.isBlank(code)) {
            throw exception(ROOM_TYPE_CODE_REQUIRED);
        }

        LambdaQueryWrapperX<RoomTypeDO> queryWrapper = new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getCode, code);

        // 关键：修改时排除当前 id
        if (id != null) {
            queryWrapper.ne(RoomTypeDO::getId, id);
        }

        RoomTypeDO roomType = roomTypeMapper.selectOne(queryWrapper.last("LIMIT 1"));

        if (roomType != null) {
            throw exception(ROOM_TYPE_CODE_DUPLICATE);
        }
    }

    /**
     * 规范化保存参数
     */
    private void normalizeSaveReqVO(RoomTypeSaveReqVO reqVO) {
        if (reqVO.getName() != null) {
            reqVO.setName(reqVO.getName().trim());
        }

        if (reqVO.getCode() != null) {
            reqVO.setCode(reqVO.getCode().trim());
        }

        if (reqVO.getMaxPeople() != null) {
            reqVO.setMaxPeople(reqVO.getMaxPeople().trim());
        }

        if (reqVO.getDescription() != null) {
            reqVO.setDescription(reqVO.getDescription().trim());
        }

        if (reqVO.getRemark() != null) {
            reqVO.setRemark(reqVO.getRemark().trim());
        }
    }

    /**
     * 校验房型是否允许删除
     *
     * 删除房型前必须校验：
     * 1. 当前门店下是否有房间绑定了这个房型；
     * 2. 必须使用 storeId + typeId 一起查；
     * 3. 不能只根据 typeId 查，否则多门店数据会互相影响；
     * 4. 如果有关联房间，不允许删除房型。
     *
     * @param roomTypeId 房型 ID
     * @param storeId 当前门店 ID
     */
    private void validateRoomTypeCanDelete(Long roomTypeId, Long storeId) {
        if (roomTypeId == null) {
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long roomCount = roomMapper.selectCountByStoreIdAndTypeId(storeId, roomTypeId);

        if (roomCount != null && roomCount > 0) {
            throw exception(ROOM_TYPE_HAS_RELATED_ROOM);
        }
    }

    /**
     * 校验房型是否允许删除
     *
     * 删除房型前必须校验：
     * 1. 当前门店下是否有房间绑定了这个房型；
     * 2. 必须使用 storeId + typeId 一起查；
     * 3. 不能只根据 typeId 查，否则多门店数据会互相影响；
     * 4. 如果有关联房间，不允许删除房型。
     *
     * @param roomTypeIds 房型 ID
     * @param storeId 当前门店 ID
     */
    private void validateRoomTypesCanDelete(List<Long> roomTypeIds, Long storeId) {
        if (roomTypeIds == null) {
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long roomCount = roomMapper.selectCountByStoreIdAndTypeIds(storeId, roomTypeIds);

        if (roomCount != null && roomCount > 0) {
            throw exception(ROOM_TYPE_HAS_RELATED_ROOM);
        }
    }

}