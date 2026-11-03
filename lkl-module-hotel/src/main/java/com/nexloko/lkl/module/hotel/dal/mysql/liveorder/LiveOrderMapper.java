package com.nexloko.lkl.module.hotel.dal.mysql.liveorder;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.bo.LiveOrderCheckoutBO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderDetailBaseVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomDetailBaseVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomDetailRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Collection;

/**
 * 入住单 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface LiveOrderMapper extends BaseMapperX<LiveOrderDO> {


    default int markOrderCheckedOut(Long orderId,
                                    Long storeId,
                                    LocalDateTime now,
                                    String operator) {
        return update(null, new LambdaUpdateWrapper<LiveOrderDO>()
                .set(LiveOrderDO::getStatus, 2)
                .set(LiveOrderDO::getLiveOutAt, now)
                .set(LiveOrderDO::getUpdater, operator)
                .set(LiveOrderDO::getUpdateTime, now)

                /*
                 * 关键点：
                 * 必须 id + storeId 一起更新。
                 */
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)

                /*
                 * 避免重复退房。
                 */
                .ne(LiveOrderDO::getStatus, 2)
        );
    }



    default int updateForCheckOut(Long orderId,
                                  Long storeId,
                                  LocalDateTime checkoutTime,
                                  String updater) {
        LiveOrderDO updateObj = new LiveOrderDO();
        updateObj.setStatus(2);
        updateObj.setLiveOutAt(checkoutTime);
        updateObj.setUpdater(updater);
        updateObj.setUpdateTime(checkoutTime);

        return update(updateObj, new LambdaUpdateWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .eq(LiveOrderDO::getStatus, 1));
    }


    default LiveOrderCheckoutBO selectCheckoutContextByIdAndStoreId(Long orderId, Long storeId) {
        return selectJoinOne(LiveOrderCheckoutBO.class, new MPJLambdaWrapper<LiveOrderDO>()
                .selectAs(LiveOrderDO::getId, LiveOrderCheckoutBO::getOrderId)
                .selectAs(LiveOrderDO::getCode, LiveOrderCheckoutBO::getCode)
                .selectAs(LiveOrderDO::getStoreId, LiveOrderCheckoutBO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderCheckoutBO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, LiveOrderCheckoutBO::getStatus)
                .selectAs(LiveOrderDO::getLiveInAt, LiveOrderCheckoutBO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, LiveOrderCheckoutBO::getLiveOutAt)
                .selectAs(RoomDO::getLiveStatus, LiveOrderCheckoutBO::getLiveStatus)
                .selectAs(RoomDO::getCleanState, LiveOrderCheckoutBO::getCleanState)
                .leftJoin(RoomDO.class, on -> on
                        .eq(RoomDO::getId, LiveOrderDO::getRoomId)
                        .eq(RoomDO::getStoreId, LiveOrderDO::getStoreId))
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
    }



    /**
     * 查询已经到达预离时间、但仍处于入住中的订单。
     *
     * 用途：后台自动退房定时任务。
     * 只查必要字段，避免一次性加载大对象。
     *
     * @param now   当前时间
     * @param limit 单次最大处理数量
     * @return 已到期且仍未退房的订单列表
     */
    default List<LiveOrderDO> selectExpiredLivingOrders(LocalDateTime now, Integer limit) {
        if (now == null) {
            now = LocalDateTime.now();
        }

        int safeLimit = limit == null ? 200 : limit;
        if (safeLimit <= 0) {
            safeLimit = 200;
        }
        if (safeLimit > 1000) {
            safeLimit = 1000;
        }

        return selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .select(LiveOrderDO::getId,
                        LiveOrderDO::getStoreId,
                        LiveOrderDO::getRoomId,
                        LiveOrderDO::getStatus,
                        LiveOrderDO::getLiveOutAt)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .isNotNull(LiveOrderDO::getStoreId)
                .isNotNull(LiveOrderDO::getRoomId)
                .isNotNull(LiveOrderDO::getLiveOutAt)
                .le(LiveOrderDO::getLiveOutAt, now)
                .orderByAsc(LiveOrderDO::getLiveOutAt)
                .last("LIMIT " + safeLimit));
    }


    default LiveOrderDO selectByIdAndStoreIdForUpdate(Long orderId, Long storeId) {
        return selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .last("FOR UPDATE"));
    }

    default boolean existsConflictActiveOrderInRoom(Long storeId,
                                                    Long roomId,
                                                    LocalDateTime targetLiveInAt,
                                                    LocalDateTime targetLiveOutAt,
                                                    Long excludeOrderId) {
        LambdaQueryWrapper<LiveOrderDO> wrapper = new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .ne(excludeOrderId != null, LiveOrderDO::getId, excludeOrderId);

        if (targetLiveOutAt != null) {
            wrapper.lt(LiveOrderDO::getLiveInAt, targetLiveOutAt)
                    .and(w -> w.isNull(LiveOrderDO::getLiveOutAt)
                            .or()
                            .gt(LiveOrderDO::getLiveOutAt, targetLiveInAt));
        } else {
            wrapper.and(w -> w.isNull(LiveOrderDO::getLiveOutAt)
                    .or()
                    .gt(LiveOrderDO::getLiveOutAt, targetLiveInAt));
        }

        return selectCount(wrapper) > 0;
    }

    default int updateCodeByIdAndStoreId(Long orderId,
                                         Long storeId,
                                         String code,
                                         String operator,
                                         LocalDateTime now) {
        return update(null, new LambdaUpdateWrapper<LiveOrderDO>()
                .set(LiveOrderDO::getCode, code)
                .set(LiveOrderDO::getUpdateTime, now)
                .set(LiveOrderDO::getUpdater, operator)
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false));
    }

    default int closeOldOrderForChangeRoom(Long oldOrderId,
                                           Long storeId,
                                           LocalDateTime now,
                                           String operator) {
        return update(null, new LambdaUpdateWrapper<LiveOrderDO>()
                .set(LiveOrderDO::getStatus, 2)
                .set(LiveOrderDO::getLiveOutAt, now)
                .set(LiveOrderDO::getIsReplaced, 1)
                .set(LiveOrderDO::getUpdateTime, now)
                .set(LiveOrderDO::getUpdater, operator)
                .eq(LiveOrderDO::getId, oldOrderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getIsReplaced, 0)
                .eq(LiveOrderDO::getDeleted, false));
    }

    /**
     * 判断某个门店下的目标房间是否存在有效在住订单。
     */
    default boolean existsActiveOrderInRoom(Long storeId, Long roomId, LocalDateTime now) {
        Long count = selectCount(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .le(LiveOrderDO::getLiveInAt, now)
                .and(wrapper -> wrapper
                        .isNull(LiveOrderDO::getLiveOutAt)
                        .or()
                        .gt(LiveOrderDO::getLiveOutAt, now)
                ));

        return count != null && count > 0;
    }


    default RoomDetailBaseVO selectRoomDetailByOrderIdAndStoreId(Long liveOrderId, Long storeId) {
        MPJLambdaWrapper<LiveOrderDO> wrapper = new MPJLambdaWrapper<LiveOrderDO>()
                // =========================
                // 入住单字段
                // =========================
                .selectAs(LiveOrderDO::getId, RoomDetailBaseVO::getOrderId)
                .selectAs(LiveOrderDO::getCode, RoomDetailBaseVO::getOrderCode)
                .selectAs(LiveOrderDO::getStoreId, RoomDetailBaseVO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, RoomDetailBaseVO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, RoomDetailBaseVO::getOrderStatus)
                .selectAs(LiveOrderDO::getLiveInAt, RoomDetailBaseVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, RoomDetailBaseVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getCreator, RoomDetailBaseVO::getCreator)
                .selectAs(LiveOrderDO::getCreateTime, RoomDetailBaseVO::getCreateTime)
                .selectAs(LiveOrderDO::getUpdater, RoomDetailBaseVO::getUpdater)
                .selectAs(LiveOrderDO::getUpdateTime, RoomDetailBaseVO::getUpdateTime)

                // =========================
                // 房间字段
                // =========================
                .selectAs(RoomDO::getNum, RoomDetailBaseVO::getRoomNum)
                .selectAs(RoomDO::getNickNum, RoomDetailBaseVO::getRoomNickNum)
                .selectAs(RoomDO::getBuildId, RoomDetailBaseVO::getBuildId)
                .selectAs(RoomDO::getFloorId, RoomDetailBaseVO::getFloorId)
                .selectAs(RoomDO::getTypeId, RoomDetailBaseVO::getTypeId)

                // =========================
                // 房型、楼栋、楼层字段
                // =========================
                .selectAs(RoomTypeDO::getName, RoomDetailBaseVO::getRoomTypeName)
                .selectAs(BuildDO::getName, RoomDetailBaseVO::getBuildName)
                .selectAs(FloorDO::getFloorNumber, RoomDetailBaseVO::getFloorNumber)

                // =========================
                // 关联房间
                // lo.room_id = r.id
                // lo.store_id = r.store_id
                // r.deleted = false
                //
                // 说明：
                // 这里补 deleted = false，避免逻辑删除房间仍被详情接口关联出来。
                // =========================
                .leftJoin(RoomDO.class, on -> on
                        .eq(RoomDO::getId, LiveOrderDO::getRoomId)
                        .eq(RoomDO::getStoreId, LiveOrderDO::getStoreId)
                        .eq(RoomDO::getDeleted, false)
                )

                // =========================
                // 关联房型
                // r.type_id = rt.id
                // r.store_id = rt.store_id
                //
                // 说明：
                // 如果 MPJ / MyBatis-Plus 已经自动给逻辑删除表追加 deleted = 0，
                // 这里不需要手动加 deleted，避免 SQL 条件重复。
                // =========================
                .leftJoin(RoomTypeDO.class, on -> on
                        .eq(RoomTypeDO::getId, RoomDO::getTypeId)
                        .eq(RoomTypeDO::getStoreId, RoomDO::getStoreId)
                )

                // =========================
                // 关联楼栋
                // r.build_id = b.id
                // r.store_id = b.store_id
                // =========================
                .leftJoin(BuildDO.class, on -> on
                        .eq(BuildDO::getId, RoomDO::getBuildId)
                        .eq(BuildDO::getStoreId, RoomDO::getStoreId)
                )

                // =========================
                // 关联楼层
                // r.floor_id = f.id
                // r.store_id = f.store_id
                // =========================
                .leftJoin(FloorDO.class, on -> on
                        .eq(FloorDO::getId, RoomDO::getFloorId)
                        .eq(FloorDO::getStoreId, RoomDO::getStoreId)
                )

                // =========================
                // 核心查询条件
                // =========================
                .eq(LiveOrderDO::getId, liveOrderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .last("LIMIT 1");

        return selectJoinOne(RoomDetailBaseVO.class, wrapper);
    }
    /**
     * 续住更新入住单
     *
     * 说明：
     * 1. 必须带 storeId，避免跨门店更新
     * 2. 必须带 roomId，避免订单房间不匹配
     * 3. 必须带 oldLiveOutAt，作为乐观并发保护
     * 4. 必须带 deleted=false，避免更新逻辑删除数据
     */
    default int continueStay(Long storeId,
                             Long orderId,
                             Long roomId,
                             LocalDateTime oldLiveOutAt,
                             LocalDateTime newLiveOutAt,
                             String operator,
                             LocalDateTime now) {

        LiveOrderDO updateObj = new LiveOrderDO();
        updateObj.setLiveOutAt(newLiveOutAt);
        updateObj.setUpdater(operator);
        updateObj.setUpdateTime(now);

        return update(updateObj, new LambdaUpdateWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getLiveOutAt, oldLiveOutAt)
                .eq(LiveOrderDO::getStatus, 1));
    }


    /**
     * 根据入住单ID + 门店ID 查询详情基础信息
     *
     * 查询内容：
     * 1. 入住单 h_live_order 主表字段
     * 2. 房间 h_room 关联字段
     *
     * 注意：
     * 这里不要直接使用 selectAll(LiveOrderDO.class)，
     * 因为返回对象是 LiveOrderDetailBaseVO，不是 LiveOrderDO。
     *
     * 为了保证 creator、updater、createTime、updateTime 一定能映射，
     * 建议全部使用 selectAs 显式映射。
     *
     * 核心安全点：
     * 1. 主表 h_live_order 必须使用 id + storeId 查询
     * 2. 关联房间 h_room 时，不能只用 room_id 关联
     * 3. 房间也必须限制同一个 storeId
     * 4. 房间也必须过滤 deleted = false
     */
    default LiveOrderDetailBaseVO selectDetailBaseByIdAndStoreId(Long id, Long storeId) {
        MPJLambdaWrapper<LiveOrderDO> wrapper = new MPJLambdaWrapper<LiveOrderDO>()
                // ================================
                // 一、入住单主表字段 h_live_order
                // ================================
                .selectAs(LiveOrderDO::getId, LiveOrderDetailBaseVO::getId)
                .selectAs(LiveOrderDO::getCode, LiveOrderDetailBaseVO::getCode)
                .selectAs(LiveOrderDO::getStoreId, LiveOrderDetailBaseVO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderDetailBaseVO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, LiveOrderDetailBaseVO::getStatus)
                .selectAs(LiveOrderDO::getLiveInAt, LiveOrderDetailBaseVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, LiveOrderDetailBaseVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, LiveOrderDetailBaseVO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, LiveOrderDetailBaseVO::getIsReplaced)
                .selectAs(LiveOrderDO::getRemark, LiveOrderDetailBaseVO::getRemark)

                // ================================
                // 二、创建人 / 更新人 / 创建时间 / 更新时间
                // ================================
                .selectAs(LiveOrderDO::getCreator, LiveOrderDetailBaseVO::getCreator)
                .selectAs(LiveOrderDO::getCreateTime, LiveOrderDetailBaseVO::getCreateTime)
                .selectAs(LiveOrderDO::getUpdater, LiveOrderDetailBaseVO::getUpdater)
                .selectAs(LiveOrderDO::getUpdateTime, LiveOrderDetailBaseVO::getUpdateTime)

                // ================================
                // 三、房间字段 h_room
                // ================================
                .selectAs(RoomDO::getName, LiveOrderDetailBaseVO::getRoomName)
                .selectAs(RoomDO::getBuildId, LiveOrderDetailBaseVO::getBuildId)
                .selectAs(RoomDO::getFloorId, LiveOrderDetailBaseVO::getFloorId)
                .selectAs(RoomDO::getTypeId, LiveOrderDetailBaseVO::getTypeId)
                .selectAs(RoomDO::getNum, LiveOrderDetailBaseVO::getNum)
                .selectAs(RoomDO::getNickNum, LiveOrderDetailBaseVO::getNickNum)
                .selectAs(RoomDO::getStatus, LiveOrderDetailBaseVO::getRoomStatus)
                .selectAs(RoomDO::getCleanState, LiveOrderDetailBaseVO::getCleanState)

                // ================================
                // 四、关联房间表：补强 storeId + deleted 条件
                // ================================
                .leftJoin(RoomDO.class, on -> on
                        // h_room.id = h_live_order.room_id
                        .eq(RoomDO::getId, LiveOrderDO::getRoomId)

                        // 重点：房间必须属于同一个门店
                        .eq(RoomDO::getStoreId, LiveOrderDO::getStoreId)

                        // 重点：房间不能是逻辑删除数据
                        .eq(RoomDO::getDeleted, false)
                )

                // ================================
                // 五、核心条件：入住单 id + 当前门店 storeId
                // ================================
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, storeId)

                // 主表 deleted 一般会被 MyBatis-Plus 自动追加：
                // WHERE t.deleted = 0
                // 日志里已经有 t.deleted = 0，所以这里通常不要重复加
                //
                // 如果你后面发现日志没有自动追加，再打开：
                // .eq(LiveOrderDO::getDeleted, false)

                .last("LIMIT 1");

        return this.selectJoinOne(LiveOrderDetailBaseVO.class, wrapper);


    }



    default int updateByIdAndStoreId(LiveOrderDO updateObj, Long id, Long storeId) {
        return update(updateObj, new LambdaUpdateWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false));
    }



    default PageResult<LiveOrderDO> selectPage(LiveOrderPageReqVO reqVO) {
        return selectPageInStores(reqVO, null);
    }

    /** null is reserved for an explicitly authorized global caller; empty must fail closed. */
    default PageResult<LiveOrderDO> selectPageInStores(LiveOrderPageReqVO reqVO, Collection<Long> storeIds) {
        if (storeIds != null && storeIds.isEmpty()) {
            return PageResult.empty();
        }
        LambdaQueryWrapperX<LiveOrderDO> wrapper = new LambdaQueryWrapperX<LiveOrderDO>()
                .eqIfPresent(LiveOrderDO::getCode, reqVO.getCode())
                .eqIfPresent(LiveOrderDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(LiveOrderDO::getRoomId, reqVO.getRoomId())
                .eqIfPresent(LiveOrderDO::getStatus, reqVO.getStatus())
                .eqIfPresent(LiveOrderDO::getLiveInAt, reqVO.getLiveInAt())
                .eqIfPresent(LiveOrderDO::getLiveOutAt, reqVO.getLiveOutAt())
                .eqIfPresent(LiveOrderDO::getOriginalOrderId, reqVO.getOriginalOrderId())
                .eqIfPresent(LiveOrderDO::getIsReplaced, reqVO.getIsReplaced())
                .betweenIfPresent(LiveOrderDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(LiveOrderDO::getRemark, reqVO.getRemark())
                .orderByDesc(LiveOrderDO::getId);
        if (storeIds != null) {
            wrapper.in(LiveOrderDO::getStoreId, storeIds);
        }
        return selectPage(reqVO, wrapper);
    }


    /**
     * 判断当前门店当前房间，在指定时间段内是否存在冲突入住单
     *
     * 时间重叠规则：
     * 已有入住开始时间 < 新退房时间
     * 并且
     * 已有退房时间 > 新入住时间
     */
    default boolean existsConflictLiveOrder(Long storeId,
                                            Long roomId,
                                            LocalDateTime liveInAt,
                                            LocalDateTime liveOutAt) {
        Long count = selectCount(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .lt(LiveOrderDO::getLiveInAt, liveOutAt)
                .gt(LiveOrderDO::getLiveOutAt, liveInAt));

        return count != null && count > 0;
    }

    /**
     * 根据入住单 ID + 门店 ID 更新订单编号
     *
     * 注意：
     * 1. 不能只根据 id 更新
     * 2. 必须带 storeId
     * 3. 建议带 deleted=false
     */
    default int updateCodeByIdAndStoreId(Long id, Long storeId, String code) {
        return update(null, new LambdaUpdateWrapper<LiveOrderDO>()
                .set(LiveOrderDO::getCode, code)
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false));
    }



    /**
     * 校验当前时刻房间是否存在有效入住单
     * <p>
     * 逻辑说明：
     * 1. 房间ID相同
     * 2. 订单状态=入住中
     * 3. 入住时间 <= 当前时刻
     * 4. 退房时间为空，或者退房时间 > 当前时刻
     */
    default boolean existsActiveOrderInRoom(Long roomId, LocalDateTime now) {
        LambdaQueryWrapper<LiveOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .le(LiveOrderDO::getLiveInAt, now)
                .and(w -> w.isNull(LiveOrderDO::getLiveOutAt)
                        .or()
                        .gt(LiveOrderDO::getLiveOutAt, now));

        Long count = this.selectCount(wrapper);
        return count != null && count > 0;
    }


    /**
     * 根据入住单ID更新订单号
     *
     * @param id   入住单ID
     * @param code 订单号
     * @return 更新行数
     */
    default int updateCodeById(Long id, String code) {
        LambdaUpdateWrapper<LiveOrderDO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(LiveOrderDO::getId, id)
                .set(LiveOrderDO::getCode, code);

        return this.update(null, wrapper);
    }

    /**
     * 根据房间ID查询当前有效入住单
     * <p>
     * 这个方法不是你当前 checkInRoom 必须的，
     * 但是后面房态列表展示“入住时间 / 退房时间 / 当前订单”时非常有用。
     *
     * @param roomId 房间ID
     * @param now    当前时刻
     * @return 当前有效入住单
     */
    default LiveOrderDO selectActiveOrderByRoomId(Long roomId, LocalDateTime now) {
        LambdaQueryWrapper<LiveOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .le(LiveOrderDO::getLiveInAt, now)
                .and(w -> w.isNull(LiveOrderDO::getLiveOutAt)
                        .or()
                        .gt(LiveOrderDO::getLiveOutAt, now))
                .orderByDesc(LiveOrderDO::getId)
                .last("limit 1");

        return this.selectOne(wrapper);
    }

    /**
     * 根据原入住单ID查询是否存在换房后的新订单
     *
     * @param originalOrderId 原入住单ID
     * @return 新入住单
     */
    default LiveOrderDO selectByOriginalOrderId(Long originalOrderId) {
        LambdaQueryWrapper<LiveOrderDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(LiveOrderDO::getOriginalOrderId, originalOrderId)
                .orderByDesc(LiveOrderDO::getId)
                .last("limit 1");
        return this.selectOne(wrapper);
    }

    /**
     * 根据入住单ID查询详情基础信息（入住单 + 房间）
     */
    default LiveOrderDetailBaseVO selectDetailBaseById(Long id) {
        MPJLambdaWrapper<LiveOrderDO> wrapper = new MPJLambdaWrapper<LiveOrderDO>()
                // 查询 h_live_order 全字段
                .selectAll(LiveOrderDO.class)

                // 查询 h_room 需要的字段，并映射到 VO 对应属性
                .selectAs(RoomDO::getName, LiveOrderDetailBaseVO::getRoomName)
                .selectAs(RoomDO::getBuildId, LiveOrderDetailBaseVO::getBuildId)
                .selectAs(RoomDO::getFloorId, LiveOrderDetailBaseVO::getFloorId)
                .selectAs(RoomDO::getTypeId, LiveOrderDetailBaseVO::getTypeId)
                .selectAs(RoomDO::getNum, LiveOrderDetailBaseVO::getNum)
                .selectAs(RoomDO::getNickNum, LiveOrderDetailBaseVO::getNickNum)
                .selectAs(RoomDO::getStatus, LiveOrderDetailBaseVO::getRoomStatus)
                .selectAs(RoomDO::getCleanState, LiveOrderDetailBaseVO::getCleanState)

                // left join 房间表
                .leftJoin(RoomDO.class, RoomDO::getId, LiveOrderDO::getRoomId)

                // 条件
                .eq(LiveOrderDO::getId, id)

                // 保底
                .last("limit 1");

        return this.selectJoinOne(LiveOrderDetailBaseVO.class, wrapper);
    }


    /**
     * 根据入住单ID查询房间详情（关联房间表）
     */
    default RoomDetailRespVO selectRoomDetailByOrderId(Long orderId, Integer tenantId) {
        MPJLambdaWrapper<LiveOrderDO> wrapper = new MPJLambdaWrapper<LiveOrderDO>()
                .selectAs(LiveOrderDO::getId, RoomDetailRespVO::getOrderId)
                .selectAs(LiveOrderDO::getCode, RoomDetailRespVO::getCode)
                .selectAs(LiveOrderDO::getStoreId, RoomDetailRespVO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, RoomDetailRespVO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, RoomDetailRespVO::getStatus)
                .selectAs(LiveOrderDO::getLiveInAt, RoomDetailRespVO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, RoomDetailRespVO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, RoomDetailRespVO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, RoomDetailRespVO::getIsReplaced)

                .selectAs(RoomDO::getName, RoomDetailRespVO::getRoomName)
                .selectAs(RoomDO::getBuildId, RoomDetailRespVO::getBuildId)
                .selectAs(RoomDO::getFloorId, RoomDetailRespVO::getFloorId)
                .selectAs(RoomDO::getTypeId, RoomDetailRespVO::getTypeId)
                .selectAs(RoomDO::getNum, RoomDetailRespVO::getNum)
                .selectAs(RoomDO::getNickNum, RoomDetailRespVO::getNickNum)
                .selectAs(RoomDO::getStatus, RoomDetailRespVO::getRoomStatus)
                .selectAs(RoomDO::getCleanState, RoomDetailRespVO::getCleanState)

                .leftJoin(RoomDO.class, RoomDO::getId, LiveOrderDO::getRoomId)
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getDeleted, false)
                .eq(RoomDO::getDeleted, false);

        return this.selectJoinOne(RoomDetailRespVO.class, wrapper);
    }

    /**
     * 根据订单ID查询退房上下文
     * 关联房间表查询房间状态信息
     *
     * @param orderId 入住单ID
     * @return LiveOrderCheckoutBO
     */
    default LiveOrderCheckoutBO selectCheckoutContextById(Long orderId) {
        MPJLambdaWrapper<LiveOrderDO> wrapper = new MPJLambdaWrapper<LiveOrderDO>()
                .selectAs(LiveOrderDO::getId, LiveOrderCheckoutBO::getOrderId)
                .selectAs(LiveOrderDO::getCode, LiveOrderCheckoutBO::getCode)
                .selectAs(LiveOrderDO::getStoreId, LiveOrderCheckoutBO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderCheckoutBO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, LiveOrderCheckoutBO::getStatus)
                .selectAs(LiveOrderDO::getLiveInAt, LiveOrderCheckoutBO::getLiveInAt)
                .selectAs(LiveOrderDO::getLiveOutAt, LiveOrderCheckoutBO::getLiveOutAt)
                .selectAs(LiveOrderDO::getOriginalOrderId, LiveOrderCheckoutBO::getOriginalOrderId)
                .selectAs(LiveOrderDO::getIsReplaced, LiveOrderCheckoutBO::getIsReplaced)

                .selectAs(RoomDO::getName, LiveOrderCheckoutBO::getRoomName)
                .selectAs(RoomDO::getNickNum, LiveOrderCheckoutBO::getNickNum)
                .selectAs(RoomDO::getStatus, LiveOrderCheckoutBO::getRoomStatus)
                .selectAs(RoomDO::getCleanState, LiveOrderCheckoutBO::getCleanState)
                .selectAs(RoomDO::getLiveStatus, LiveOrderCheckoutBO::getLiveStatus)

                .leftJoin(RoomDO.class, RoomDO::getId, LiveOrderDO::getRoomId)

                .eq(LiveOrderDO::getId, orderId)
                .eq(RoomDO::getDeleted, false)
                .last("limit 1");

        return this.selectJoinOne(LiveOrderCheckoutBO.class, wrapper);
    }

    /**
     * 退房时更新入住单状态
     *
     * @param orderId   入住单ID
     * @param liveOutAt 退房时间
     * @param updater   更新人
     * @return 更新条数
     */
    default int updateForCheckOut(Long orderId, LocalDateTime liveOutAt, String updater) {
        LiveOrderDO updateDO = new LiveOrderDO();
        updateDO.setStatus(2);
        updateDO.setLiveOutAt(liveOutAt);
        updateDO.setUpdater(updater);
        updateDO.setUpdateTime(LocalDateTime.now());

        return this.update(updateDO, new LambdaUpdateWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getDeleted, false)
                .ne(LiveOrderDO::getStatus, 2));
    }

    /**
     * 续住更新主订单
     *
     * 带并发保护：
     * 1. 订单ID匹配
     * 2. 房间ID匹配
     * 3. 订单状态仍然是入住中
     * 4. oldLiveOutAt 一致（防止并发覆盖）
     */
    default int continueStay(Long orderId,
                             Long roomId,
                             LocalDateTime oldLiveOutAt,
                             LocalDateTime newLiveOutAt,
                             String updateBy,
                             LocalDateTime updateTime) {

        LambdaUpdateWrapper<LiveOrderDO> updateWrapper = Wrappers.lambdaUpdate(LiveOrderDO.class)
                .set(LiveOrderDO::getLiveOutAt, newLiveOutAt)
                .set(LiveOrderDO::getUpdateTime, updateTime)
                .eq(LiveOrderDO::getId, orderId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1);

        // 只有旧退房时间不为空时才参与并发条件
        if (oldLiveOutAt != null) {
            updateWrapper.eq(LiveOrderDO::getLiveOutAt, oldLiveOutAt);
        }

        return this.update(null, updateWrapper);
    }

    /**
     * 将入住单更新为已退房
     * 使用条件更新避免并发下重复退房
     *
     * @return 影响行数
     */
    default int markOrderCheckedOut(Long orderId, LocalDateTime now, String operator) {
        LiveOrderDO update = new LiveOrderDO();
        update.setStatus(2); // 已退房
        update.setLiveOutAt(now); // 实际退房时间
        update.setUpdateTime(now);

        return this.update(update, Wrappers.<LiveOrderDO>lambdaUpdate()
                .eq(LiveOrderDO::getId, orderId)
                .ne(LiveOrderDO::getStatus, 2L));
    }

    /**
     * 判断当前门店当前房间是否存在有效入住单
     *
     * 重点：
     * 1. 必须带 storeId
     * 2. 必须带 roomId
     * 3. status = 1 表示入住中
     * 4. 当前时间在 liveInAt 和 liveOutAt 之间，表示当前仍然占用
     */
    default boolean existsActiveOrderInRoomExt(Long storeId, Long roomId, LocalDateTime now) {
        Long count = selectCount(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .eq(LiveOrderDO::getStatus, 1)
                .le(LiveOrderDO::getLiveInAt, now)
                .gt(LiveOrderDO::getLiveOutAt, now));

        return count != null && count > 0;
    }


    /**
     * 根据入住单ID + 门店ID 查询入住单
     */
    default LiveOrderDO selectByIdAndStoreId(Long id, Long storeId) {
        return selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getId, id)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    /**
     * 告警识别：查询事件时间点覆盖该房间的入住单。
     *
     * <p>入住区间统一采用 [liveInAt, liveOutAt) 半开区间：</p>
     * <ul>
     *     <li>事件时间等于入住时间：属于入住时段；</li>
     *     <li>事件时间等于离店时间：已经属于非入住时段；</li>
     *     <li>历史/延迟上传日志不能只看订单当前 status=1，否则已退房订单的历史日志会被误判为“非入住”。</li>
     * </ul>
     *
     * <p>最多返回 2 条，用于上层识别重叠入住单。重叠时不能随便挑一条，应判为数据异常/未知。</p>
     */
    default List<LiveOrderDO> selectCoveringOrdersForAlert(Long storeId,
                                                           Long roomId,
                                                           LocalDateTime eventTime) {
        if (storeId == null || roomId == null || eventTime == null) {
            return java.util.Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .in(LiveOrderDO::getStatus, 1, 2)
                .eq(LiveOrderDO::getDeleted, false)
                .isNotNull(LiveOrderDO::getLiveInAt)
                .le(LiveOrderDO::getLiveInAt, eventTime)
                .and(w -> w.isNull(LiveOrderDO::getLiveOutAt).or().gt(LiveOrderDO::getLiveOutAt, eventTime))
                .orderByDesc(LiveOrderDO::getLiveInAt)
                .orderByDesc(LiveOrderDO::getId)
                .last("LIMIT 2"));
    }

    /**
     * 飞房状态机使用：判断一段时间内是否与真实入住区间发生交叉。
     */
    default boolean existsOrderOverlapForAlert(Long storeId,
                                               Long roomId,
                                               LocalDateTime beginTime,
                                               LocalDateTime endTime) {
        if (storeId == null || roomId == null || beginTime == null || endTime == null || !beginTime.isBefore(endTime)) {
            return true;
        }
        return selectCount(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getRoomId, roomId)
                .in(LiveOrderDO::getStatus, 1, 2)
                .eq(LiveOrderDO::getDeleted, false)
                .isNotNull(LiveOrderDO::getLiveInAt)
                .lt(LiveOrderDO::getLiveInAt, endTime)
                .and(w -> w.isNull(LiveOrderDO::getLiveOutAt).or().gt(LiveOrderDO::getLiveOutAt, beginTime))) > 0;
    }

    /**
     * 兼容旧调用：只有且仅有一条覆盖订单时返回；重叠订单返回 null，避免误选。
     */
    default LiveOrderDO selectActiveByStoreIdAndRoomIdForAlert(Long storeId,
                                                               Long roomId,
                                                               LocalDateTime eventTime) {
        List<LiveOrderDO> orders = selectCoveringOrdersForAlert(storeId, roomId, eventTime);
        return orders.size() == 1 ? orders.get(0) : null;
    }

}
