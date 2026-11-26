package com.nexloko.lkl.module.hotel.dal.mysql.room;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusJoinRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.service.writecard.dto.RoomAnalysisContextDTO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * 房间 Mapper
 *
 * @author
 */
@Mapper
public interface RoomMapper extends BaseMapperX<RoomDO> {


    /** 以当前房间归属兼容历史绑定记录中缺失的 store_id；仅回读本次展示的房间。 */
    default List<RoomRespVO> selectBoundLockTargets(Long storeId, Collection<Long> roomIds) {
        if (storeId == null || CollUtil.isEmpty(roomIds)) {
            return Collections.emptyList();
        }
        MPJLambdaWrapper<RoomDO> query = new MPJLambdaWrapper<RoomDO>()
                .selectAs(RoomDO::getId, RoomRespVO::getId)
                .selectAs(RoomDO::getNum, RoomRespVO::getNum)
                .selectAs(RoomDO::getNickNum, RoomRespVO::getNickNum)
                .selectAs(RoomDeviceBindDO::getDeviceId, RoomRespVO::getMasterLockDeviceId)
                .selectAs(RoomDeviceBindDO::getDeviceMac, RoomRespVO::getMasterLockDeviceMac)
                .innerJoin(RoomDeviceBindDO.class, on -> on.eq(RoomDeviceBindDO::getRoomId, RoomDO::getId))
                .eq(RoomDO::getStoreId, storeId)
                .in(RoomDO::getId, roomIds)
                .eq(RoomDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getDeviceType, 1)
                .and(w -> w.eq(RoomDeviceBindDO::getStoreId, storeId).or().isNull(RoomDeviceBindDO::getStoreId));
        return selectJoinList(RoomRespVO.class, query);
    }

    default Integer updateRoomDeviceNumber(String deviceNumber, Long id) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getDeviceNumber, deviceNumber)
                .eq(RoomDO::getId, id));
    }

    default RoomDO selectByIdAndStoreIdCardForUpdate(Long roomId, Long storeId) {
        if (roomId == null || storeId == null) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("FOR UPDATE"));
    }


    /**
     * 根据房间 ID + 门店 ID 查询房间
     *
     * 重要：
     * 制卡时必须校验房间属于当前门店。
     */
    default RoomDO selectByIdAndStoreIdCard(Long roomId, Long storeId) {
        if (roomId == null || storeId == null) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    default int markRoomDirty(Long roomId,
                              Long storeId,
                              LocalDateTime now,
                              String operator) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getLiveStatus, 2)
                .set(RoomDO::getCleanState, "脏房")
                .set(RoomDO::getUpdater, operator)
                .set(RoomDO::getUpdateTime, now)

                /*
                 * 关键点：
                 * 房间更新必须 id + storeId。
                 */
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
        );
    }


    default int updateAfterCheckOut(Long roomId,
                                    Long storeId,
                                    String updater,
                                    LocalDateTime updateTime) {
        RoomDO updateObj = new RoomDO();
        updateObj.setCleanState("脏房");
        updateObj.setLiveStatus(2);
        updateObj.setUpdater(updater);
        updateObj.setUpdateTime(updateTime);

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }


    default boolean updateCleanState(Long roomId, Long storeId, String cleanState) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getCleanState, cleanState)
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)) > 0;
    }


    default RoomDO selectByIdAndStoreIdForUpdate(Long roomId, Long storeId) {
        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("FOR UPDATE"));
    }

    default int updateOldRoomAfterChangeRoom(Long roomId,
                                             Long storeId,
                                             String operator,
                                             LocalDateTime now) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getCleanState, "脏房")
                .set(RoomDO::getLiveStatus, 2)
                .set(RoomDO::getUpdateTime, now)
                .set(RoomDO::getUpdater, operator)
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }

    default int updateNewRoomAfterChangeRoom(Long roomId,
                                             Long storeId,
                                             String operator,
                                             LocalDateTime now) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getLiveStatus, 1)
                .set(RoomDO::getUpdateTime, now)
                .set(RoomDO::getUpdater, operator)
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }

    default String selectRoomNoByIdAndStoreId(Long roomId, Long storeId) {
        RoomDO room = selectOne(new LambdaQueryWrapper<RoomDO>()
                .select(RoomDO::getNum)
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));
        return room == null ? null : room.getNum();
    }


    /**
     * 原房间改为脏房。
     */
    default int updateCleanStateToDirtyByIdAndStoreId(Long roomId,
                                                      Long storeId,
                                                      String operator,
                                                      LocalDateTime now) {
        RoomDO updateObj = new RoomDO();
        updateObj.setCleanState("脏房");
        updateObj.setUpdater(operator);
        updateObj.setUpdateTime(now);

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }

    /**
     * 更新房间入住状态。
     */
    default int updateLiveStatusByIdAndStoreId(Long roomId,
                                               Long storeId,
                                               Integer liveStatus,
                                               String operator,
                                               LocalDateTime now) {
        RoomDO updateObj = new RoomDO();
        updateObj.setLiveStatus(liveStatus);
        updateObj.setUpdater(operator);
        updateObj.setUpdateTime(now);

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }


    /**
     * 根据房间 ID + 门店 ID 查询启用房间，并加数据库行锁。
     */
    default RoomDO selectEnabledByIdAndStoreIdForUpdate(Long roomId, Long storeId) {
        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("FOR UPDATE"));
    }


    /**
     * 根据房间 ID + 门店 ID 查询房间
     */
    default RoomDO selectByIdAndStoreId(Long roomId, Long storeId) {
        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 将房间入住状态更新为已入住。
     *
     * 状态约定：
     * 1. live_status = 1：入住中
     * 2. live_status = 2：空房
     * 3. live_status = 0：未知状态，兼容历史数据
     * 4. live_status IS NULL：历史脏数据，兼容处理
     *
     * 只允许当前空房/历史空状态更新为入住中。
     *
     * 允许更新：
     * 1. live_status = 2，正常空房
     * 2. live_status = 0，历史未知状态
     * 3. live_status IS NULL，历史脏数据
     *
     * 不允许更新：
     * 1. live_status = 1，已入住
     *
     * @param roomId 房间ID
     * @param storeId 门店ID
     * @param updater 更新人
     * @param now 更新时间
     * @return 更新行数
     */
    default int updateLiveStatusToOccupied(Long roomId, Long storeId, String updater, LocalDateTime now) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getLiveStatus, 1)
                .set(RoomDO::getUpdater, updater)
                .set(RoomDO::getUpdateTime, now)

                // 基础条件：必须是当前门店下的有效房间
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .eq(RoomDO::getStatus, "1")

                // 关键修复：
                // 允许 live_status = 2 / 0 / NULL 的房间办理入住
                .and(wrapper -> wrapper
                        .eq(RoomDO::getLiveStatus, 2)
                        .or()
                        .eq(RoomDO::getLiveStatus, 0)
                        .or()
                        .isNull(RoomDO::getLiveStatus)
                ));
    }

    /**
     * 根据设备 MAC 全局查询已绑定房间。
     *
     * 注意：
     * 1. 不再使用 注解查询；
     * 2. 不再查询 h_room.device_id；
     * 3. 真实关系来自 h_room_device_bind；
     * 4. 关联查询统一使用 MPJLambdaWrapper。
     */
    default RoomDO selectDeviceBindInfoByDeviceId(String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return null;
        }

        String deviceMac = normalizeDeviceMac(deviceId);

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAll(RoomDO.class)
                .innerJoin(RoomDeviceBindDO.class, on -> on
                        .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                        .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomDeviceBindDO::getDeleted, false)
                )
                .and(w -> w.eq(RoomDeviceBindDO::getDeviceMac, deviceMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, deviceMac)
                        .or().eq(RoomDeviceBindDO::getActiveDeviceMac, deviceMac))
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1");

        return selectJoinOne(RoomDO.class, wrapper);
    }


    /**
     * 根据设备 MAC 查询房间。
     */
    default RoomDO selectByDeviceId(String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return null;
        }
        return selectDeviceBindInfoByDeviceId(normalizeDeviceMac(deviceId));
    }


    /**
     * 根据房间 ID + 门店 ID 逻辑删除房间
     *
     * 只允许删除当前门店下未删除的房间。
     */
    default int logicDeleteByIdAndStoreId(Long roomId, Long storeId, String updater) {
        if (roomId == null || storeId == null) {
            return 0;
        }

        RoomDO updateObj = new RoomDO();
        updateObj.setDeleted(true);
        updateObj.setUpdateTime(LocalDateTime.now());
        updateObj.setUpdater(updater);

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }


    /**
     * 根据房间ID获取房号（优先 nickNum，其次 num）
     */
    default String selectRoomNoById(Long roomId) {
        RoomDO room = selectById(roomId);
        if (room == null) {
            return "";
        }
        if (room.getNickNum() != null && !room.getNickNum().trim().isEmpty()) {
            return room.getNickNum();
        }
        return room.getNum() == null ? "" : room.getNum();
    }

    /**
     * 将房间清洁状态更新为脏房
     * <p>
     * 这里假设：
     * cleanState = "0" 表示脏房
     * cleanState = "1" 表示净房
     * <p>
     * 你如果项目里定义相反，请把这里改掉
     */
    default int updateCleanStateToDirty(Long roomId) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .set(RoomDO::getCleanState, "0"));
    }

    /**
     * 更新房间入住状态
     *
     * @param roomId     房间ID
     * @param liveStatus 入住状态：1=在住，2=空房
     * @return 更新行数
     */
    default int updateLiveStatusById(Long roomId, Integer liveStatus) {
        LambdaUpdateWrapper<RoomDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(RoomDO::getId, roomId)
                .set(RoomDO::getLiveStatus, liveStatus);

        return this.update(null, wrapper);
    }


    /**
     * 根据门店ID查询房态列表
     *
     * 核心要求：
     * 1. 房间主表 h_room 必须携带 storeId
     * 2. 房间主表 h_room 必须过滤 deleted = false
     * 3. 楼栋、楼层、房型、入住单关联时，都要限制为当前门店数据
     * 4. LiveOrder 只关联当前有效入住单：status = 1、deleted = false、storeId = 当前门店
     */
    default List<RoomStatusJoinRespVO> selectRoomStatusListByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                // ---------------------------
                // 房间字段
                // ---------------------------
                .selectAs(RoomDO::getId, RoomStatusJoinRespVO::getRoomId)
                .selectAs(RoomDO::getStoreId, RoomStatusJoinRespVO::getStoreId)
                .selectAs(RoomDO::getBuildId, RoomStatusJoinRespVO::getBuildId)
                .selectAs(RoomDO::getFloorId, RoomStatusJoinRespVO::getFloorId)
                .selectAs(RoomDO::getTypeId, RoomStatusJoinRespVO::getTypeId)
                .selectAs(RoomDO::getNum, RoomStatusJoinRespVO::getNum)
                .selectAs(RoomDO::getNickNum, RoomStatusJoinRespVO::getNickNum)
                .selectAs(RoomDO::getStatus, RoomStatusJoinRespVO::getStatus)
                .selectAs(RoomDO::getType, RoomStatusJoinRespVO::getType)
                .selectAs(RoomDO::getCleanState, RoomStatusJoinRespVO::getCleanState)
                .selectAs(RoomDO::getLiveStatus, RoomStatusJoinRespVO::getLiveStatus)
                .selectAs(RoomDO::getPower, RoomStatusJoinRespVO::getPower)

                // ---------------------------
                // 门店
                // ---------------------------
                .selectAs(StoreDO::getName, RoomStatusJoinRespVO::getStoreName)

                // ---------------------------
                // 楼栋
                // ---------------------------
                .selectAs(BuildDO::getName, RoomStatusJoinRespVO::getBuildName)

                // ---------------------------
                // 楼层
                // ---------------------------
                .selectAs(FloorDO::getName, RoomStatusJoinRespVO::getFloorName)

                // ---------------------------
                // 房型
                // ---------------------------
                .selectAs(RoomTypeDO::getName, RoomStatusJoinRespVO::getTypeName)
                .selectAs(RoomTypeDO::getRoomType, RoomStatusJoinRespVO::getTypeCode)

                // ---------------------------
                // 入住单
                // ---------------------------
                .selectAs(LiveOrderDO::getId, RoomStatusJoinRespVO::getLiveOrderId)
                .selectAs(LiveOrderDO::getCode, RoomStatusJoinRespVO::getLiveOrderCode)
                .selectAs(LiveOrderDO::getStatus, RoomStatusJoinRespVO::getLiveOrderStatus)
                .selectAs(LiveOrderDO::getLiveInAt, RoomStatusJoinRespVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, RoomStatusJoinRespVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, RoomStatusJoinRespVO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, RoomStatusJoinRespVO::getIsReplaced)

                // ---------------------------
                // 关联门店
                //
                // h_store 本身就是门店表，它没有 store_id 字段，
                // 所以这里用 StoreDO.id = 当前 storeId 进行约束。
                // ---------------------------
                .leftJoin(StoreDO.class, on -> on
                        .eq(StoreDO::getId, RoomDO::getStoreId)
                        .eq(StoreDO::getId, storeId)
                )

                // ---------------------------
                // 关联楼栋
                //
                // 不能只按 build_id 关联，最好再限制楼栋属于当前房间门店。
                // ---------------------------
                .leftJoin(BuildDO.class, on -> on
                        .eq(BuildDO::getId, RoomDO::getBuildId)
                        .eq(BuildDO::getStoreId, RoomDO::getStoreId)
                        .eq(BuildDO::getStoreId, storeId)
                )

                // ---------------------------
                // 关联楼层
                //
                // 不能只按 floor_id 关联，最好再限制楼层属于当前房间门店。
                // ---------------------------
                .leftJoin(FloorDO.class, on -> on
                        .eq(FloorDO::getId, RoomDO::getFloorId)
                        .eq(FloorDO::getStoreId, RoomDO::getStoreId)
                        .eq(FloorDO::getStoreId, storeId)
                )

                // ---------------------------
                // 关联房型
                //
                // 不能只按 type_id 关联，最好再限制房型属于当前房间门店。
                // ---------------------------
                .leftJoin(RoomTypeDO.class, on -> on
                        .eq(RoomTypeDO::getId, RoomDO::getTypeId)
                        .eq(RoomTypeDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomTypeDO::getStoreId, storeId)
                )

                // ---------------------------
                // 当前有效入住单
                //
                // 关键点：
                // 1. 必须限制 live_order.room_id = room.id
                // 2. 必须限制 live_order.store_id = room.store_id
                // 3. 必须限制 live_order.store_id = 当前 storeId
                // 4. 只关联入住中的订单 status = 1
                // 5. 必须过滤 deleted = false
                // ---------------------------
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getRoomId, RoomDO::getId)
                        .eq(LiveOrderDO::getStoreId, RoomDO::getStoreId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getStatus, 1)
                        .eq(LiveOrderDO::getDeleted, false)
                )

                // ---------------------------
                // 房间主表条件
                //
                // 这里是最核心的：
                // h_room 必须携带当前 storeId，并且必须过滤逻辑删除。
                // ---------------------------
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)

                // 排序：旧 SQL 是 ORDER BY r.nickNum
                .orderByAsc(RoomDO::getNickNum);

        return this.selectJoinList(RoomStatusJoinRespVO.class, wrapper);
    }

    /**
     * 查询换房目标候选房间列表。
     *
     * <p>该方法只做数据库层能稳定表达的过滤：</p>
     * <ol>
     *     <li>限定当前门店、未删除房间；</li>
     *     <li>排除当前原房间；</li>
     *     <li>排除已停用房间；</li>
     *     <li>排除 h_room.type = 1 的公共区域房间；</li>
     *     <li>排除当前已有入住中订单的房间。</li>
     * </ol>
     *
     * <p>clean_state 历史中文兼容、公共区域关键词兜底等复杂规则放在 Service 层统一处理，
     * 保持和 PC 端 changeRoomForm.vue 的 isChangeRoomCandidate 逻辑一致。</p>
     */
    default List<RoomStatusJoinRespVO> selectChangeRoomTargetStatusList(Long storeId, Long excludeRoomId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                // ---------------------------
                // 房间字段
                // ---------------------------
                .selectAs(RoomDO::getId, RoomStatusJoinRespVO::getRoomId)
                .selectAs(RoomDO::getStoreId, RoomStatusJoinRespVO::getStoreId)
                .selectAs(RoomDO::getBuildId, RoomStatusJoinRespVO::getBuildId)
                .selectAs(RoomDO::getFloorId, RoomStatusJoinRespVO::getFloorId)
                .selectAs(RoomDO::getTypeId, RoomStatusJoinRespVO::getTypeId)
                .selectAs(RoomDO::getNum, RoomStatusJoinRespVO::getNum)
                .selectAs(RoomDO::getNickNum, RoomStatusJoinRespVO::getNickNum)
                .selectAs(RoomDO::getStatus, RoomStatusJoinRespVO::getStatus)
                .selectAs(RoomDO::getType, RoomStatusJoinRespVO::getType)
                .selectAs(RoomDO::getCleanState, RoomStatusJoinRespVO::getCleanState)
                .selectAs(RoomDO::getLiveStatus, RoomStatusJoinRespVO::getLiveStatus)
                .selectAs(RoomDO::getPower, RoomStatusJoinRespVO::getPower)

                // ---------------------------
                // 门店 / 楼栋 / 楼层 / 房型
                // ---------------------------
                .selectAs(StoreDO::getName, RoomStatusJoinRespVO::getStoreName)
                .selectAs(StoreDO::getCode, RoomStatusJoinRespVO::getStoreCode)
                .selectAs(BuildDO::getName, RoomStatusJoinRespVO::getBuildName)
                .selectAs(BuildDO::getCode, RoomStatusJoinRespVO::getBuildCode)
                .selectAs(FloorDO::getName, RoomStatusJoinRespVO::getFloorName)
                .selectAs(FloorDO::getCode, RoomStatusJoinRespVO::getFloorCode)
                .selectAs(RoomTypeDO::getName, RoomStatusJoinRespVO::getTypeName)
                .selectAs(RoomTypeDO::getRoomType, RoomStatusJoinRespVO::getTypeCode)

                // ---------------------------
                // 当前有效入住单
                // ---------------------------
                .selectAs(LiveOrderDO::getId, RoomStatusJoinRespVO::getLiveOrderId)
                .selectAs(LiveOrderDO::getCode, RoomStatusJoinRespVO::getLiveOrderCode)
                .selectAs(LiveOrderDO::getStatus, RoomStatusJoinRespVO::getLiveOrderStatus)
                .selectAs(LiveOrderDO::getLiveInAt, RoomStatusJoinRespVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, RoomStatusJoinRespVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, RoomStatusJoinRespVO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, RoomStatusJoinRespVO::getIsReplaced)

                .leftJoin(StoreDO.class, on -> on
                        .eq(StoreDO::getId, RoomDO::getStoreId)
                        .eq(StoreDO::getId, storeId)
                )
                .leftJoin(BuildDO.class, on -> on
                        .eq(BuildDO::getId, RoomDO::getBuildId)
                        .eq(BuildDO::getStoreId, RoomDO::getStoreId)
                        .eq(BuildDO::getStoreId, storeId)
                )
                .leftJoin(FloorDO.class, on -> on
                        .eq(FloorDO::getId, RoomDO::getFloorId)
                        .eq(FloorDO::getStoreId, RoomDO::getStoreId)
                        .eq(FloorDO::getStoreId, storeId)
                )
                .leftJoin(RoomTypeDO.class, on -> on
                        .eq(RoomTypeDO::getId, RoomDO::getTypeId)
                        .eq(RoomTypeDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomTypeDO::getStoreId, storeId)
                )
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getRoomId, RoomDO::getId)
                        .eq(LiveOrderDO::getStoreId, RoomDO::getStoreId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getStatus, 1)
                        .eq(LiveOrderDO::getDeleted, false)
                )

                // 基础范围：当前门店 + 未删除房间
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)

                // 换房不能换回当前原房间
                .ne(excludeRoomId != null, RoomDO::getId, excludeRoomId)

                // 房间必须启用：status 为空兼容历史数据；明确非 1 的停用房间排除
                .and(statusWrapper -> statusWrapper
                        .isNull(RoomDO::getStatus)
                        .or()
                        .eq(RoomDO::getStatus, "")
                        .or()
                        .eq(RoomDO::getStatus, "1")
                )

                // 公共区域强规则：h_room.type = 1 直接排除；名称关键词兜底在 Service 层处理
                .and(typeWrapper -> typeWrapper
                        .isNull(RoomDO::getType)
                        .or()
                        .ne(RoomDO::getType, 1)
                )

                // 必须没有当前有效入住单；live_status / clean_state 历史兼容继续由 Service 层兜底
                .isNull(LiveOrderDO::getId)

                .orderByAsc(RoomDO::getNickNum);

        return this.selectJoinList(RoomStatusJoinRespVO.class, wrapper);
    }


    /**
     * 分页查询房态列表。
     *
     * 说明：
     * 1. 用后端分页，避免房态页一次性拉取当前门店全部房间；
     * 2. 查询条件和原房态列表保持一致，都强制限制当前 storeId；
     * 3. 入住状态按当前有效入住单判断，避免 h_room.live_status 没及时同步导致筛选不准。
     */
    default PageResult<RoomStatusJoinRespVO> selectRoomStatusPage(RoomStatusPageReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            return PageResult.empty();
        }

        Long storeId = reqVO.getStoreId();
        String keyword = StrUtil.trim(reqVO.getKeyword());
        Integer liveStatus = reqVO.getLiveStatus();
        Integer bindStatus = reqVO.getBindStatus();
        List<Long> buildIds = CollUtil.isNotEmpty(reqVO.getBuildIds())
                ? reqVO.getBuildIds()
                : (reqVO.getBuildId() == null ? Collections.emptyList() : Collections.singletonList(reqVO.getBuildId()));

        List<Long> floorIds = CollUtil.isNotEmpty(reqVO.getFloorIds())
                ? reqVO.getFloorIds()
                : (reqVO.getFloorId() == null ? Collections.emptyList() : Collections.singletonList(reqVO.getFloorId()));


        List<Long> typeIds = CollUtil.isNotEmpty(reqVO.getTypeIds())
                ? reqVO.getTypeIds()
                : (reqVO.getTypeId() == null ? Collections.emptyList() : Collections.singletonList(reqVO.getTypeId()));

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                // ---------------------------
                // 房间字段
                // ---------------------------
                .selectAs(RoomDO::getId, RoomStatusJoinRespVO::getRoomId)
                .selectAs(RoomDO::getStoreId, RoomStatusJoinRespVO::getStoreId)
                .selectAs(RoomDO::getBuildId, RoomStatusJoinRespVO::getBuildId)
                .selectAs(RoomDO::getFloorId, RoomStatusJoinRespVO::getFloorId)
                .selectAs(RoomDO::getTypeId, RoomStatusJoinRespVO::getTypeId)
                .selectAs(RoomDO::getNum, RoomStatusJoinRespVO::getNum)
                .selectAs(RoomDO::getNickNum, RoomStatusJoinRespVO::getNickNum)
                .selectAs(RoomDO::getStatus, RoomStatusJoinRespVO::getStatus)
                .selectAs(RoomDO::getType, RoomStatusJoinRespVO::getType)
                .selectAs(RoomDO::getCleanState, RoomStatusJoinRespVO::getCleanState)
                .selectAs(RoomDO::getLiveStatus, RoomStatusJoinRespVO::getLiveStatus)
                .selectAs(RoomDO::getPower, RoomStatusJoinRespVO::getPower)

                // ---------------------------
                // 门店 / 楼栋 / 楼层 / 房型
                // ---------------------------
                .selectAs(StoreDO::getName, RoomStatusJoinRespVO::getStoreName)
                .selectAs(BuildDO::getName, RoomStatusJoinRespVO::getBuildName)
                .selectAs(BuildDO::getCode, RoomStatusJoinRespVO::getBuildCode)
                .selectAs(FloorDO::getName, RoomStatusJoinRespVO::getFloorName)
                .selectAs(FloorDO::getCode, RoomStatusJoinRespVO::getFloorCode)
                .selectAs(RoomTypeDO::getName, RoomStatusJoinRespVO::getTypeName)
                .selectAs(RoomTypeDO::getRoomType, RoomStatusJoinRespVO::getTypeCode)

                // ---------------------------
                // 入住单
                // ---------------------------
                .selectAs(LiveOrderDO::getId, RoomStatusJoinRespVO::getLiveOrderId)
                .selectAs(LiveOrderDO::getCode, RoomStatusJoinRespVO::getLiveOrderCode)
                .selectAs(LiveOrderDO::getStatus, RoomStatusJoinRespVO::getLiveOrderStatus)
                .selectAs(LiveOrderDO::getLiveInAt, RoomStatusJoinRespVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, RoomStatusJoinRespVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, RoomStatusJoinRespVO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, RoomStatusJoinRespVO::getIsReplaced)

                // 设备版本字段由 Service 按当前页主门锁 MAC 批量补齐，
                // 避免房态分页及 COUNT 额外关联设备绑定与设备表。

                .leftJoin(StoreDO.class, on -> on
                        .eq(StoreDO::getId, RoomDO::getStoreId)
                        .eq(StoreDO::getId, storeId)
                )
                .leftJoin(BuildDO.class, on -> on
                        .eq(BuildDO::getId, RoomDO::getBuildId)
                        .eq(BuildDO::getStoreId, RoomDO::getStoreId)
                        .eq(BuildDO::getStoreId, storeId)
                )
                .leftJoin(FloorDO.class, on -> on
                        .eq(FloorDO::getId, RoomDO::getFloorId)
                        .eq(FloorDO::getStoreId, RoomDO::getStoreId)
                        .eq(FloorDO::getStoreId, storeId)
                )
                .leftJoin(RoomTypeDO.class, on -> on
                        .eq(RoomTypeDO::getId, RoomDO::getTypeId)
                        .eq(RoomTypeDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomTypeDO::getStoreId, storeId)
                )
                .leftJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getRoomId, RoomDO::getId)
                        .eq(LiveOrderDO::getStoreId, RoomDO::getStoreId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getStatus, 1)
                        .eq(LiveOrderDO::getDeleted, false)
                )
                // 此处不关联绑定/设备表：它们可能有一对多记录，导致分页行膨胀。

                // ---------------------------
                // 基础范围：当前门店 + 未删除房间
                // ---------------------------
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)

                // ---------------------------
                // 搜索条件
                // ---------------------------
                .in(CollUtil.isNotEmpty(buildIds), RoomDO::getBuildId, buildIds)
                .in(CollUtil.isNotEmpty(floorIds), RoomDO::getFloorId, floorIds)
                .in(CollUtil.isNotEmpty(typeIds), RoomDO::getTypeId, typeIds)
                .eq(StrUtil.isNotBlank(reqVO.getStatus()), RoomDO::getStatus, reqVO.getStatus())
                .eq(StrUtil.isNotBlank(reqVO.getCleanState()), RoomDO::getCleanState, reqVO.getCleanState())
                .and(StrUtil.isNotBlank(keyword), query -> query
                        .like(RoomDO::getNickNum, keyword)
                        .or()
                        .like(RoomDO::getNum, keyword)
                );

        if (liveStatus != null) {
            if (Integer.valueOf(1).equals(liveStatus)) {
                wrapper.isNotNull(LiveOrderDO::getId);
            } else {
                wrapper.isNull(LiveOrderDO::getId);
            }
        }

        // 主门锁绑定筛选：与 deviceId/hasMasterLock 的补全口径一致（bindRole=MASTER_LOCK 且 deleted=0）。
        // 用 IN/NOT IN 子查询在 DB 端过滤，避免 JOIN 一对多导致分页 total 膨胀；
        // 列用 lambda 引用交给 MPJ 拼正确别名，子查询显式排除 NULL 防止 NOT IN 语义失效。
        if (bindStatus != null) {
            String masterLockRoomSql = "SELECT room_id FROM h_room_device_bind " +
                    "WHERE deleted = 0 AND bind_role = 'MASTER_LOCK' AND room_id IS NOT NULL";
            if (Integer.valueOf(1).equals(bindStatus)) {
                wrapper.inSql(true, RoomDO::getId, masterLockRoomSql);
            } else if (Integer.valueOf(2).equals(bindStatus)) {
                wrapper.notInSql(true, RoomDO::getId, masterLockRoomSql);
            }
        }

        // 与首页统计共用 h_live_order.status=1 的有效入住单，并在 SQL 中分页。
        // 必须在数据库查询阶段加条件，不能加载一页后在前端过滤，否则 total 会不一致。
        if (Boolean.TRUE.equals(reqVO.getDueToday())) {
            LocalDateTime start = java.time.LocalDate.now().atStartOfDay();
            wrapper.isNotNull(LiveOrderDO::getId)
                    .ge(LiveOrderDO::getLiveOutAt, start)
                    .lt(LiveOrderDO::getLiveOutAt, start.plusDays(1));
        } else if (Boolean.TRUE.equals(reqVO.getOverdue())) {
            wrapper.isNotNull(LiveOrderDO::getId)
                    .lt(LiveOrderDO::getLiveOutAt, LocalDateTime.now());
        }
        // 稳定排序：房间号升序 + id 兜底，避免同号房（跨楼栋/楼层）因无 tiebreaker 跨页顺序漂移。
        // CAST 让纯数字房号按数值排（2 在 10 前）；nickNum 仅 room 表有，join 无歧义。
        wrapper.orderByAsc("CAST(nickNum AS UNSIGNED)").orderByAsc(RoomDO::getId);

        return selectJoinPage(reqVO, RoomStatusJoinRespVO.class, wrapper);
    }


    /**
     * 退房后更新房间状态
     * <p>
     * 处理内容：
     * 1. clean_state 改为“脏房”
     * 2. live_status 改为“空房”（如果有该字段）
     *
     * @param roomId  房间ID
     * @param updater 更新人
     * @return 更新条数
     */
    default int updateAfterCheckOut(Long roomId, String updater) {
        RoomDO updateDO = new RoomDO();
        updateDO.setCleanState("脏房");
        updateDO.setLiveStatus(2); // 如果你的表没有 live_status 字段，这行删掉
        updateDO.setUpdater(updater);
        updateDO.setUpdateTime(LocalDateTime.now());

        return this.update(updateDO, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getDeleted, false));
    }

    /**
     * 兼容旧调用的退房房态更新方法。
     * 新业务优先使用带 storeId 的四参数重载；此方法同样必须清除在住标记。
     */
    default int markRoomDirty(Long roomId, LocalDateTime now, String operator) {
        RoomDO update = new RoomDO();
        update.setCleanState("脏房");
        update.setLiveStatus(2);
        update.setUpdater(operator);
        update.setUpdateTime(now);

        return this.update(update, Wrappers.<RoomDO>lambdaUpdate()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getDeleted, false));
    }

    /**
     * 根据设备 MAC 查询房间别名。
     *
     * 注意：
     * 这里不再使用 注解查询，直接复用 MPJ 查询房间对象。
     */
    default String selectRoomNickNumByDeviceId(String deviceId) {
        RoomDO room = selectDeviceBindInfoByDeviceId(deviceId);
        return room == null ? null : room.getNickNum();
    }

    /**
     * 根据设备 MAC 查询房间 ID。
     */
    default Long selectRoomIdByDeviceId(String deviceId) {
        RoomDO room = selectDeviceBindInfoByDeviceId(deviceId);
        return room == null ? null : room.getId();
    }

    /**
     * 根据设备 MAC 更新房间电量。
     *
     * MPJ 不建议做 join update。
     * 这里采用更安全的两步方式：
     * 1. 先通过 h_room_device_bind + h_room 查出房间；
     * 2. 再用 MyBatis-Plus LambdaUpdateWrapper 更新 h_room。
     */
    default int updateRoomPowerByDeviceId(String power, String deviceId) {
        RoomDO room = selectDeviceBindInfoByDeviceId(deviceId);
        if (room == null || room.getId() == null || room.getStoreId() == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getPower, power)
                .eq(RoomDO::getId, room.getId())
                .eq(RoomDO::getStoreId, room.getStoreId())
                .eq(RoomDO::getDeleted, false));
    }


    /**
     * 更新门锁指令自增编号
     */
    default int updateRoomDeviceNumber(Long roomId, String deviceNumber) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getDeviceNumber, deviceNumber)
                .eq(RoomDO::getId, roomId));
    }


    default int updateRoomDeviceNumber(Long roomId, Long storeId, String deviceNumber) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .set(RoomDO::getDeviceNumber, deviceNumber));
    }


    //===========================================================

    /**
     * 房间分页查询
     *
     * 注意：
     * 1. storeId 必须由 Service 层提前校验非空
     * 2. 这里必须使用 eq，不要使用 eqIfPresent，避免漏传 storeId 时查全量
     * 3. 手动过滤 deleted = false，只保留一次，避免 SQL 出现 deleted = ? AND deleted = ?
     */
    default PageResult<RoomDO> selectPage(RoomPageReqVO reqVO) {
        String nameKeyword = StrUtil.trim(reqVO.getName());
        String roomNumKeyword = StrUtil.trim(reqVO.getNum());
        String nickNumKeyword = StrUtil.trim(reqVO.getNickNum());
        String deviceMacKeyword = normalizeDeviceMac(reqVO.getDeviceId());

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAll(RoomDO.class)
                .eq(RoomDO::getStoreId, reqVO.getStoreId())
                .eq(RoomDO::getDeleted, false)
                .like(StrUtil.isNotBlank(nameKeyword), RoomDO::getName, nameKeyword)
                .eq(reqVO.getBuildId() != null, RoomDO::getBuildId, reqVO.getBuildId())
                .eq(reqVO.getFloorId() != null, RoomDO::getFloorId, reqVO.getFloorId())
                .eq(reqVO.getTypeId() != null, RoomDO::getTypeId, reqVO.getTypeId())
                .like(StrUtil.isNotBlank(roomNumKeyword), RoomDO::getNum, roomNumKeyword)
                // 房间别名搜索只匹配 nickNum，不能混入房间号 num。
                // 否则输入“8”时，801/802/800 等房间号都会被查出来，看起来就像“不相关数据”。
                .like(StrUtil.isNotBlank(nickNumKeyword), RoomDO::getNickNum, nickNumKeyword)
                .eq(StrUtil.isNotBlank(reqVO.getStatus()), RoomDO::getStatus, reqVO.getStatus())
                .eq(reqVO.getCleanState() != null, RoomDO::getCleanState, reqVO.getCleanState())
                .eq(reqVO.getLiveStatus() != null, RoomDO::getLiveStatus, reqVO.getLiveStatus())
                .between(reqVO.getCreateTime() != null && reqVO.getCreateTime().length == 2,
                        RoomDO::getCreateTime,
                        reqVO.getCreateTime() == null ? null : reqVO.getCreateTime()[0],
                        reqVO.getCreateTime() == null ? null : reqVO.getCreateTime()[1])
                .eq(StrUtil.isNotBlank(reqVO.getRemark()), RoomDO::getRemark, reqVO.getRemark())
                .eq(StrUtil.isNotBlank(reqVO.getDeviceNumber()), RoomDO::getDeviceNumber, reqVO.getDeviceNumber())
                .like(StrUtil.isNotBlank(reqVO.getWifiName()), RoomDO::getWifiName, reqVO.getWifiName())
                .eq(StrUtil.isNotBlank(reqVO.getWifiPwd()), RoomDO::getWifiPwd, reqVO.getWifiPwd())
                .eq(reqVO.getType() != null, RoomDO::getType, reqVO.getType())
                .eq(reqVO.getBaseId() != null, RoomDO::getBaseId, reqVO.getBaseId())
                .orderByAsc(RoomDO::getBuildId)
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNum)
                .orderByDesc(RoomDO::getId);

        if (StrUtil.isNotBlank(deviceMacKeyword)) {
            wrapper.innerJoin(RoomDeviceBindDO.class, on -> on
                            .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                            .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                            .eq(RoomDeviceBindDO::getDeleted, false)
                    )
                    .eq(RoomDeviceBindDO::getStoreId, reqVO.getStoreId())
                    .like(RoomDeviceBindDO::getDeviceMac, deviceMacKeyword);
        }

        return selectJoinPage(reqVO, RoomDO.class, wrapper);
    }

    /**
     * 根据门店 ID + 设备 MAC 查询房间。
     *
     * 不再使用 注解查询，统一走 MPJ 关联 h_room_device_bind。
     */
    default RoomDO selectByStoreIdAndDeviceId(Long storeId, String deviceId) {
        if (storeId == null || StrUtil.isBlank(deviceId)) {
            return null;
        }

        String deviceMac = normalizeDeviceMac(deviceId);

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAll(RoomDO.class)
                .innerJoin(RoomDeviceBindDO.class, on -> on
                        .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                        .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomDeviceBindDO::getDeleted, false)
                )
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .and(w -> w.eq(RoomDeviceBindDO::getDeviceMac, deviceMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, deviceMac)
                        .or().eq(RoomDeviceBindDO::getActiveDeviceMac, deviceMac))
                .last("LIMIT 1");

        return selectJoinOne(RoomDO.class, wrapper);
    }


    /**
     * 根据门店 ID 查询房间列表
     *
     * 必须过滤 deleted = false。
     */
    default List<RoomDO> selectListByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .orderByAsc(RoomDO::getBuildId)
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNum)
                .orderByAsc(RoomDO::getId));
    }


//    /**
//     * 根据门店 ID + 房间 ID 获取房号
//     */
//    default String selectRoomNoByIdAndStoreId(Long roomId, Long storeId) {
//        RoomDO room = selectByIdAndStoreId(roomId, storeId);
//        if (room == null) {
//            return "";
//        }
//
//        if (room.getNickNum() != null && !room.getNickNum().trim().isEmpty()) {
//            return room.getNickNum();
//        }
//
//        return room.getNum() == null ? "" : room.getNum();
//    }

    /**
     * 将房间清洁状态更新为脏房
     *
     * 必须加 storeId，不能只按 roomId 更新。
     */
    default int updateCleanStateToDirty(Long roomId, Long storeId) {
        if (roomId == null || storeId == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .set(RoomDO::getCleanState, "0"));
    }

    /**
     * 更新房间入住状态
     *
     * 必须加 storeId，不能只按 roomId 更新。
     */
    default int updateLiveStatusById(Long roomId, Long storeId, Integer liveStatus) {
        if (roomId == null || storeId == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .set(RoomDO::getLiveStatus, liveStatus));
    }

    /**
     * 更新房间启停状态
     */
    default int updateStatusByIdAndStoreId(Long roomId, Long storeId, String status) {
        if (roomId == null || storeId == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .set(RoomDO::getStatus, status));
    }

    /**
     * 校验设备 MAC 是否已被其它房间绑定。
     */
    default boolean existsDeviceId(String deviceId, Long excludeRoomId) {
        if (StrUtil.isBlank(deviceId)) {
            return false;
        }

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .select(RoomDO::getId)
                .innerJoin(RoomDeviceBindDO.class, on -> on
                        .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                        .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomDeviceBindDO::getDeleted, false)
                )
                .eq(RoomDeviceBindDO::getDeviceMac, normalizeDeviceMac(deviceId))
                .eq(RoomDO::getDeleted, false);

        if (excludeRoomId != null) {
            wrapper.ne(RoomDO::getId, excludeRoomId);
        }

        Long count = selectJoinCount(wrapper);
        return count != null && count > 0;
    }


    /**
     * 查询同一门店内占用指定房间标识的房间。
     *
     * <p>房间号 num 与房间别名 nickNum 共用一个业务标识命名空间：
     * 任意一个字段命中都视为冲突。这样可以避免同一门店不同楼栋/楼层出现
     * “房间号=500”或“别名=500”的歧义。</p>
     */
    default RoomDO selectIdentifierConflictInStore(Long storeId, String identifier, Long excludeRoomId) {
        if (storeId == null || StrUtil.isBlank(identifier)) {
            return null;
        }

        String normalized = identifier.trim();
        LambdaQueryWrapperX<RoomDO> wrapper = (LambdaQueryWrapperX<RoomDO>) new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .and(item -> item.eq(RoomDO::getNum, normalized)
                        .or()
                        .eq(RoomDO::getNickNum, normalized));

        if (excludeRoomId != null) {
            wrapper.ne(RoomDO::getId, excludeRoomId);
        }

        return selectOne(wrapper.last("LIMIT 1"));
    }


    /**
     * 房间导出查询
     *
     * 和分页查询使用同一套条件，但是不分页。
     */
    default List<RoomDO> selectExportList(RoomPageReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            return Collections.emptyList();
        }

        String nameKeyword = StrUtil.trim(reqVO.getName());
        String roomNumKeyword = StrUtil.trim(reqVO.getNum());
        String nickNumKeyword = StrUtil.trim(reqVO.getNickNum());
        String deviceMacKeyword = normalizeDeviceMac(reqVO.getDeviceId());

        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAll(RoomDO.class)
                .eq(RoomDO::getStoreId, reqVO.getStoreId())
                .eq(RoomDO::getDeleted, false)
                .like(StrUtil.isNotBlank(nameKeyword), RoomDO::getName, nameKeyword)
                .eq(reqVO.getBuildId() != null, RoomDO::getBuildId, reqVO.getBuildId())
                .eq(reqVO.getFloorId() != null, RoomDO::getFloorId, reqVO.getFloorId())
                .eq(reqVO.getTypeId() != null, RoomDO::getTypeId, reqVO.getTypeId())
                .like(StrUtil.isNotBlank(roomNumKeyword), RoomDO::getNum, roomNumKeyword)
                // 房间别名搜索只匹配 nickNum，不能混入房间号 num。
                // 否则输入“8”时，801/802/800 等房间号都会被查出来，看起来就像“不相关数据”。
                .like(StrUtil.isNotBlank(nickNumKeyword), RoomDO::getNickNum, nickNumKeyword)
                .eq(StrUtil.isNotBlank(reqVO.getStatus()), RoomDO::getStatus, reqVO.getStatus())
                .eq(reqVO.getCleanState() != null, RoomDO::getCleanState, reqVO.getCleanState())
                .eq(reqVO.getLiveStatus() != null, RoomDO::getLiveStatus, reqVO.getLiveStatus())
                .between(reqVO.getCreateTime() != null && reqVO.getCreateTime().length == 2,
                        RoomDO::getCreateTime,
                        reqVO.getCreateTime() == null ? null : reqVO.getCreateTime()[0],
                        reqVO.getCreateTime() == null ? null : reqVO.getCreateTime()[1])
                .eq(StrUtil.isNotBlank(reqVO.getRemark()), RoomDO::getRemark, reqVO.getRemark())
                .eq(StrUtil.isNotBlank(reqVO.getDeviceNumber()), RoomDO::getDeviceNumber, reqVO.getDeviceNumber())
                .like(StrUtil.isNotBlank(reqVO.getWifiName()), RoomDO::getWifiName, reqVO.getWifiName())
                .eq(StrUtil.isNotBlank(reqVO.getWifiPwd()), RoomDO::getWifiPwd, reqVO.getWifiPwd())
                .eq(reqVO.getType() != null, RoomDO::getType, reqVO.getType())
                .eq(reqVO.getBaseId() != null, RoomDO::getBaseId, reqVO.getBaseId())
                .orderByAsc(RoomDO::getBuildId)
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNum)
                .orderByDesc(RoomDO::getId);

        if (StrUtil.isNotBlank(deviceMacKeyword)) {
            wrapper.innerJoin(RoomDeviceBindDO.class, on -> on
                            .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                            .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                            .eq(RoomDeviceBindDO::getDeleted, false)
                    )
                    .eq(RoomDeviceBindDO::getStoreId, reqVO.getStoreId())
                    .like(RoomDeviceBindDO::getDeviceMac, deviceMacKeyword);
        }

        return selectJoinList(RoomDO.class, wrapper);
    }


    /**
     /**
     * 根据房间 ID + 门店 ID 逻辑删除房间
     *
     * 注意：
     * 这里不能使用 delete(...)。
     * delete(...) 会生成 DELETE FROM h_room，属于物理删除。
     * 正确做法是 UPDATE h_room SET deleted = true。
     */
    default int deleteByIdAndStoreId(Long roomId, Long storeId) {
        if (roomId == null || storeId == null) {
            return 0;
        }

        RoomDO updateObj = new RoomDO();
        updateObj.setDeleted(true);
        updateObj.setUpdateTime(LocalDateTime.now());

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        if (loginUserId != null) {
            updateObj.setUpdater(String.valueOf(loginUserId));
        }

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }

    /**
     * 根据房间 ID 集合 + 门店 ID 批量逻辑删除房间
     */
    default int deleteByIdsAndStoreId(Collection<Long> roomIds, Long storeId) {
        if (storeId == null || CollUtil.isEmpty(roomIds)) {
            return 0;
        }

        RoomDO updateObj = new RoomDO();
        updateObj.setDeleted(true);
        updateObj.setUpdateTime(LocalDateTime.now());

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        if (loginUserId != null) {
            updateObj.setUpdater(String.valueOf(loginUserId));
        }

        return update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .in(RoomDO::getId, roomIds)
                .eq(RoomDO::getDeleted, false));
    }

    /**
     * 统计当前门店下未删除房间数量
     */
    default Long selectActiveCountByIdsAndStoreId(Collection<Long> roomIds, Long storeId) {
        if (storeId == null || CollUtil.isEmpty(roomIds)) {
            return 0L;
        }

        return selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .in(RoomDO::getId, roomIds)
                .eq(RoomDO::getDeleted, false));
    }


    /**
     * 根据门店 ID + 房型 ID 统计房间数量
     *
     * 注意：
     * 1. 必须带 storeId；
     * 2. 必须带 typeId；
     * 3. deleted = 0 和 tenant_id 通常会由 MyBatis Plus / 租户插件自动追加；
     * 4. 如果你的项目没有自动追加 deleted，需要手动加 deleted 条件。
     *
     * @param storeId 门店 ID
     * @param typeId 房型 ID
     * @return 房间数量
     */
    default Long selectCountByStoreIdAndTypeId(Long storeId, Long typeId) {
        return selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getTypeId, typeId).eq(RoomDO::getDeleted, false));
    }

    /**
     * 根据门店 ID + 房型 ID 统计房间数量
     *
     * 注意：
     * 1. 必须带 storeId；
     * 2. 必须带 typeId；
     * 3. deleted = 0 和 tenant_id 通常会由 MyBatis Plus / 租户插件自动追加；
     * 4. 如果你的项目没有自动追加 deleted，需要手动加 deleted 条件。
     *
     * @param storeId 门店 ID
     * @param typeIds 房型 ID
     * @return 房间数量
     */
    default Long selectCountByStoreIdAndTypeIds(Long storeId, List<Long> typeIds) {
        return selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .in(RoomDO::getTypeId, typeIds));
    }


    /**
     * 根据房间 ID + 门店 ID 更新入住状态
     *
     * @param id 房间 ID
     * @param storeId 门店 ID
     * @param liveStatus 入住状态：0=空闲，1=入住中
     * @return 更新行数
     */
    default int updateLiveStatusByIdAndStoreId(Long id, Long storeId, Integer liveStatus) {
        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getLiveStatus, liveStatus)
                .eq(RoomDO::getId, id)
                .eq(RoomDO::getStoreId, storeId));
    }


    /**
     * 查询同一门店内已经占用候选房间标识的房间。
     *
     * <p>不再按楼栋/楼层缩小范围；num 或 nickNum 任意命中都视为重复。
     * 这是批量新增房间的门店级全局唯一校验。</p>
     */
    default List<RoomDO> selectExistingBatchRooms(Long storeId, Collection<String> roomIdentifiers) {
        if (storeId == null || CollUtil.isEmpty(roomIdentifiers)) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<RoomDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(RoomDO::getStoreId, storeId);
        wrapper.eq(RoomDO::getDeleted, false);
        wrapper.and(item -> item
                .in(RoomDO::getNum, roomIdentifiers)
                .or()
                .in(RoomDO::getNickNum, roomIdentifiers)
        );

        return selectList(wrapper);
    }


    /**
     * 根据设备 MAC 全局查询已绑定房间。
     */
    default RoomDO selectByDeviceIdGlobal(String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return null;
        }
        return selectDeviceBindInfoByDeviceId(normalizeDeviceMac(deviceId));
    }

    /**
     * 查询全局已经绑定设备的房间列表。
     *
     * 不再使用 注解查询，统一使用 MPJLambdaWrapper。
     */
    default List<RoomDO> selectGlobalBoundDeviceRoomList() {
        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAll(RoomDO.class)
                .innerJoin(RoomDeviceBindDO.class, on -> on
                        .eq(RoomDeviceBindDO::getRoomId, RoomDO::getId)
                        .eq(RoomDeviceBindDO::getStoreId, RoomDO::getStoreId)
                        .eq(RoomDeviceBindDO::getDeleted, false)
                )
                .eq(RoomDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getId);

        return selectJoinList(RoomDO.class, wrapper);
    }


    /**
     * 根据门店 ID + 门锁 MAC 更新房间电量。
     *
     * 不再使用 注解更新 join。
     * 先 MPJ 查绑定房间，再 MP 更新 h_room。
     */
    default int updateRoomPowerByStoreIdAndDeviceId(Long storeId,
                                                    String power,
                                                    String deviceId) {
        RoomDO room = selectByStoreIdAndDeviceId(storeId, deviceId);
        if (room == null || room.getId() == null) {
            return 0;
        }

        return update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getPower, power)
                .eq(RoomDO::getId, room.getId())
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));
    }


    /**
     * 根据门店 ID + 门锁 MAC 查询房间展示名称。
     *
     * 原 SQL 使用 COALESCE(NULLIF(r.name,''), NULLIF(r.num,''), '/')。
     * 现在改成 Java 侧兜底，避免写原生 SQL。
     */
    default String selectRoomNickNumByStoreIdAndDeviceId(Long storeId, String deviceId) {
        RoomDO room = selectByStoreIdAndDeviceId(storeId, deviceId);
        if (room == null) {
            return "/";
        }

        if (StrUtil.isNotBlank(room.getName())) {
            return room.getName();
        }
        if (StrUtil.isNotBlank(room.getNum())) {
            return room.getNum();
        }
        return "/";
    }


    /**
     * 查询房间分析上下文：房间 + 楼栋 + 楼层
     *
     * 对应原来的 SQL：
     *
     * SELECT
     *   r.id AS roomId,
     *   r.store_id AS storeId,
     *   r.name AS roomName,
     *   r.num AS roomNum,
     *   r.build_id AS buildId,
     *   b.name AS buildName,
     *   b.code AS buildCode,
     *   r.floor_id AS floorId,
     *   f.floor_number AS floorNumber,
     *   f.bit_number AS floorCode
     * FROM h_room r
     * LEFT JOIN h_build b ON b.id = r.build_id AND b.store_id = r.store_id
     * LEFT JOIN h_floor f ON f.id = r.floor_id AND f.store_id = r.store_id
     * WHERE r.id = ?
     *   AND r.store_id = ?
     *
     * @param roomId 房间ID
     * @param storeId 门店ID
     * @return 房间分析上下文
     */
    default RoomAnalysisContextDTO selectRoomAnalysisContext(Long roomId, Long storeId) {
        MPJLambdaWrapper<RoomDO> wrapper = new MPJLambdaWrapper<RoomDO>()
                .selectAs(RoomDO::getId, RoomAnalysisContextDTO::getRoomId)
                .selectAs(RoomDO::getStoreId, RoomAnalysisContextDTO::getStoreId)
                .selectAs(RoomDO::getName, RoomAnalysisContextDTO::getRoomName)
                .selectAs(RoomDO::getNum, RoomAnalysisContextDTO::getRoomNum)
                .selectAs(RoomDO::getBuildId, RoomAnalysisContextDTO::getBuildId)
                .selectAs(BuildDO::getName, RoomAnalysisContextDTO::getBuildName)
                .selectAs(BuildDO::getCode, RoomAnalysisContextDTO::getBuildCode)
                .selectAs(RoomDO::getFloorId, RoomAnalysisContextDTO::getFloorId)
                .selectAs(FloorDO::getFloorNumber, RoomAnalysisContextDTO::getFloorNumber)
                .selectAs(FloorDO::getBitNumber, RoomAnalysisContextDTO::getFloorCode)
                .leftJoin(BuildDO.class, on -> on
                        .eq(BuildDO::getId, RoomDO::getBuildId)
                        .eq(BuildDO::getStoreId, RoomDO::getStoreId)
                )
                .leftJoin(FloorDO.class, on -> on
                        .eq(FloorDO::getId, RoomDO::getFloorId)
                        .eq(FloorDO::getStoreId, RoomDO::getStoreId)
                )
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .last("LIMIT 1");

        return selectJoinOne(RoomAnalysisContextDTO.class, wrapper);
    }


    /**
     * 规范化设备 MAC。
     *
     * 说明：
     * 1. 前端或设备上报可能带空格；
     * 2. 数据库存储建议统一大写；
     * 3. 这里做统一入口，避免每个查询方法各写一遍 trim/toUpperCase。
     */
    static String normalizeDeviceMac(String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return null;
        }
        return deviceId.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }


    /**
     * 告警识别：根据门店 + 房号查询房间。
     * 兼容 num 与 nickNum，避免前端别名导致飞房判断错房。
     */
    default RoomDO selectByStoreIdAndRoomNoForAlert(Long storeId, String roomNo) {
        if (storeId == null || roomNo == null || roomNo.trim().isEmpty()) {
            return null;
        }
        String finalRoomNo = roomNo.trim();
        return selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .and(w -> w.eq(RoomDO::getNum, finalRoomNo).or().eq(RoomDO::getNickNum, finalRoomNo))
                .last("LIMIT 1"));
    }

}