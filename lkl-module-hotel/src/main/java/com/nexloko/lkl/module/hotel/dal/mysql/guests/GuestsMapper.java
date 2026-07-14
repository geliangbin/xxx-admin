package com.nexloko.lkl.module.hotel.dal.mysql.guests;

import java.time.LocalDateTime;
import java.util.*;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.dto.GuestCheckoutContextRespDTO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderGuestRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.GuestCountByOrderRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.guests.vo.*;

/**
 * 入住人（客人） Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface GuestsMapper extends BaseMapperX<GuestsDO> {


    default GuestCheckoutContextRespDTO selectCheckoutContextByGuestIdAndStoreIdForUpdate(Long guestId,
                                                                                          Long storeId) {
        return selectJoinOne(GuestCheckoutContextRespDTO.class,
                new MPJLambdaWrapper<GuestsDO>()
                        .selectAs(GuestsDO::getId, GuestCheckoutContextRespDTO::getGuestId)
                        .selectAs(GuestsDO::getStoreId, GuestCheckoutContextRespDTO::getStoreId)
                        .selectAs(GuestsDO::getName, GuestCheckoutContextRespDTO::getGuestName)
                        .selectAs(GuestsDO::getOrderId, GuestCheckoutContextRespDTO::getOrderId)
                        .selectAs(GuestsDO::getStatus, GuestCheckoutContextRespDTO::getGuestStatus)
                        .selectAs(LiveOrderDO::getRoomId, GuestCheckoutContextRespDTO::getRoomId)
                        .selectAs(LiveOrderDO::getStatus, GuestCheckoutContextRespDTO::getOrderStatus)
                        .selectAs(LiveOrderDO::getLiveOutAt, GuestCheckoutContextRespDTO::getOrderLiveOutAt)

                        /*
                         * 关键点：
                         * 1. 入住单 id = 客人 orderId
                         * 2. 入住单 store_id = 客人 store_id
                         * 3. 入住单未删除
                         */
                        .innerJoin(LiveOrderDO.class, on -> on
                                .eq(LiveOrderDO::getId, GuestsDO::getOrderId)
                                .eq(LiveOrderDO::getStoreId, GuestsDO::getStoreId)
                                .eq(LiveOrderDO::getDeleted, false)
                        )

                        /*
                         * 关键点：
                         * 客人表和入住单表都要限制当前 storeId
                         */
                        .eq(GuestsDO::getId, guestId)
                        .eq(GuestsDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(GuestsDO::getDeleted, false)

                        /*
                         * 并发保护：
                         * 锁住当前客人行和对应入住单行。
                         */
                        .last("FOR UPDATE")
        );
    }

    default int markGuestCheckedOut(Long guestId,
                                    Long storeId,
                                    LocalDateTime now,
                                    String operator) {
        return update(null, new LambdaUpdateWrapper<GuestsDO>()
                .set(GuestsDO::getLiveOutAt, now)
                .set(GuestsDO::getStatus, 2)
                .set(GuestsDO::getUpdateBy, operator)
                .set(GuestsDO::getUpdateTime, now)
                .set(GuestsDO::getUpdater, operator)

                /*
                 * 不要 set creator。
                 * creator 是创建人，不应该被离店操作覆盖。
                 */
                .eq(GuestsDO::getId, guestId)
                .eq(GuestsDO::getStoreId, storeId)
                .ne(GuestsDO::getStatus, 2)
                .eq(GuestsDO::getDeleted, false)
        );
    }

    default long countNotCheckedOutByOrderIdAndStoreId(Long orderId, Long storeId) {
        Long count = selectCount(new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getDeleted, false)
                .and(wrapper -> wrapper
                        .ne(GuestsDO::getStatus, 2)
                        .or()
                        .isNull(GuestsDO::getStatus)
                )
        );

        return count == null ? 0L : count;
    }




    default int batchCheckOutByOrderIdAndStoreId(Long orderId,
                                                 Long storeId,
                                                 LocalDateTime checkoutTime,
                                                 String updater) {
        GuestsDO updateObj = new GuestsDO();
        updateObj.setLiveOutAt(checkoutTime);
        updateObj.setStatus(2);
        updateObj.setRemark("前台办理退房");
        updateObj.setUpdater(updater);
        updateObj.setUpdateTime(checkoutTime);

        return update(updateObj, new LambdaUpdateWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getStatus, 1));
    }



    default List<GuestsDO> selectListByOrderIdAndStoreId(Long orderId, Long storeId) {
        return selectList(new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getDeleted, false)
                .orderByAsc(GuestsDO::getId));
    }

    default int updateGuestLeaveByIdAndStoreId(Long guestId,
                                               Long orderId,
                                               Long storeId,
                                               LocalDateTime leaveTime,
                                               String operator) {
        return update(null, new LambdaUpdateWrapper<GuestsDO>()
                .set(GuestsDO::getStatus, 2)
                .set(GuestsDO::getLiveOutAt, leaveTime)
                .set(GuestsDO::getUpdateBy, operator)
                .set(GuestsDO::getUpdater, operator)
                .set(GuestsDO::getUpdateTime, leaveTime)
                .eq(GuestsDO::getId, guestId)
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getDeleted, false));
    }




    default PageResult<GuestsDO> selectPage(GuestsPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<GuestsDO>()
                .eqIfPresent(GuestsDO::getOrderId, reqVO.getOrderId())
                .likeIfPresent(GuestsDO::getName, reqVO.getName())
                .eqIfPresent(GuestsDO::getPhone, reqVO.getPhone())
                .eqIfPresent(GuestsDO::getIdNumber, reqVO.getIdNumber())
                .eqIfPresent(GuestsDO::getLiveInAt, reqVO.getLiveInAt())
                .eqIfPresent(GuestsDO::getLiveOutAt, reqVO.getLiveOutAt())
                .eqIfPresent(GuestsDO::getStatus, reqVO.getStatus())
                .eqIfPresent(GuestsDO::getIsMain, reqVO.getIsMain())
                .eqIfPresent(GuestsDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(GuestsDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(GuestsDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(GuestsDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(GuestsDO::getRemark, reqVO.getRemark())
                .orderByDesc(GuestsDO::getId));
    }

    /**
     * 根据入住单ID + 门店ID 查询入住人
     *
     * 说明：
     * 如果 h_guests 表没有 store_id，就通过 h_live_order 做门店隔离。
     */
    default List<GuestsDO> selectByOrderIdAndStoreId(Long orderId, Long storeId) {
        return selectJoinList(GuestsDO.class, new MPJLambdaWrapper<GuestsDO>()
                .selectAll(GuestsDO.class)
                .innerJoin(LiveOrderDO.class, LiveOrderDO::getId, GuestsDO::getOrderId)
                .eq(GuestsDO::getOrderId, orderId)
                // 建议补上这个，直接限制入住人自己的 store_id
                .eq(GuestsDO::getStoreId, storeId)
                // 同时保留入住单门店校验
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(GuestsDO::getDeleted, false)
                .eq(LiveOrderDO::getDeleted, false)
                .orderByAsc(GuestsDO::getId)
        );
    }


    /**
     * 根据订单ID + 门店ID + 手机号 查询入住人
     *
     * 使用场景：
     * 1. 新增入住人时校验手机号是否重复
     * 2. 同一个入住单下，同一个手机号不能重复添加
     *
     * 注意：
     * 这里必须携带 storeId，避免只根据 orderId 查询造成门店隔离不严谨。
     *
     * @param orderId 入住单ID
     * @param storeId 门店ID
     * @param phone 手机号
     * @return 入住人信息
     */
    default GuestsDO selectByOrderIdAndStoreIdAndPhone(Long orderId, Long storeId, String phone) {
        if (orderId == null || storeId == null || StrUtil.isBlank(phone)) {
            return null;
        }

        return this.selectOne(new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getPhone, StrUtil.trim(phone))
                .eq(GuestsDO::getDeleted, false)
                // 只把当前仍在住的记录视为重复；已离店记录允许重新入住。
                .and(wrapper -> wrapper
                        .eq(GuestsDO::getStatus, 1)
                        .or()
                        .isNull(GuestsDO::getStatus))
                .orderByDesc(GuestsDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * 查询同一入住单下最近一条已离店的手机号记录，并锁定该记录。
     *
     * 用于“离店后重新入住”：优先复用原入住人记录，避免同一个订单下不断产生
     * 相同手机号的重复客人行；历史离店动作仍保留在操作日志中。
     */
    default GuestsDO selectLatestCheckedOutByOrderIdAndStoreIdAndPhoneForUpdate(Long orderId,
                                                                                 Long storeId,
                                                                                 String phone) {
        if (orderId == null || storeId == null || StrUtil.isBlank(phone)) {
            return null;
        }

        /*
         * 注意：这里不能把 ORDER BY / LIMIT 和 FOR UPDATE 拼在同一条
         * MyBatis-Plus Wrapper SQL 中。当前项目的 SQL 解析拦截器会把：
         *
         *   ORDER BY ... LIMIT 1 FOR UPDATE
         *
         * 错误重排成：
         *
         *   FOR UPDATE ORDER BY ... LIMIT 1
         *
         * 从而触发 MySQL 语法错误。
         *
         * 因此先锁住该订单、门店、手机号下全部已离店记录，再在 Java
         * 内存中选择最近一条。相同手机号的历史记录通常很少，这种写法
         * 能兼顾 SQL 兼容性与并发安全。
         */
        List<GuestsDO> checkedOutGuests = this.selectList(new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getPhone, StrUtil.trim(phone))
                .eq(GuestsDO::getStatus, 2)
                .eq(GuestsDO::getDeleted, false)
                .last("FOR UPDATE"));

        if (checkedOutGuests == null || checkedOutGuests.isEmpty()) {
            return null;
        }

        return checkedOutGuests.stream()
                .max(Comparator
                        .comparing(GuestsDO::getLiveOutAt,
                                Comparator.nullsFirst(Comparator.naturalOrder()))
                        .thenComparing(GuestsDO::getId,
                                Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
    }

    /**
     * 将已离店入住人恢复为当前在住状态。
     *
     * @return 影响行数；为 0 表示记录已被其他并发请求处理
     */
    default int reactivateCheckedOutGuest(Long guestId,
                                          Long orderId,
                                          Long storeId,
                                          String name,
                                          String phone,
                                          String idNumber,
                                          Integer isMain,
                                          String remark,
                                          LocalDateTime liveInAt,
                                          LocalDateTime liveOutAt,
                                          String operator) {
        return this.update(null, new LambdaUpdateWrapper<GuestsDO>()
                .set(GuestsDO::getName, name)
                .set(GuestsDO::getPhone, phone)
                .set(GuestsDO::getIdNumber, idNumber)
                .set(GuestsDO::getIsMain, isMain)
                .set(GuestsDO::getRemark, remark)
                .set(GuestsDO::getLiveInAt, liveInAt)
                .set(GuestsDO::getLiveOutAt, liveOutAt)
                .set(GuestsDO::getStatus, 1)
                .set(GuestsDO::getUpdateBy, operator)
                .set(GuestsDO::getUpdater, operator)
                .set(GuestsDO::getUpdateTime, liveInAt)
                .eq(GuestsDO::getId, guestId)
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getStatus, 2)
                .eq(GuestsDO::getDeleted, false));
    }

    /**
     * 续住后同步当前订单下所有仍在住客人的预计离店时间。
     *
     * h_live_order.live_out_at 是订单有效期的权威值；这里同步 h_guests.live_out_at，
     * 供后台展示、历史兼容代码及报表使用，避免两张表时间不一致。
     */
    default int extendActiveGuestsStay(Long orderId,
                                       Long storeId,
                                       LocalDateTime newLiveOutAt,
                                       String operator,
                                       LocalDateTime updateTime) {
        return this.update(null, new LambdaUpdateWrapper<GuestsDO>()
                .set(GuestsDO::getLiveOutAt, newLiveOutAt)
                .set(GuestsDO::getUpdateBy, operator)
                .set(GuestsDO::getUpdater, operator)
                .set(GuestsDO::getUpdateTime, updateTime)
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getDeleted, false)
                .and(wrapper -> wrapper
                        .eq(GuestsDO::getStatus, 1)
                        .or()
                        .isNull(GuestsDO::getStatus)));
    }

    /**
     * 根据入住单ID查询入住客人列表
     */
    default List<GuestsDO> selectListByOrderId(Long orderId) {
        return selectList(new LambdaQueryWrapperX<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .orderByAsc(GuestsDO::getId));
    }

    /**
     * 根据入住单ID查询主入住人
     *
     * @param orderId 入住单ID
     * @return 主入住人
     */
    default GuestsDO selectMainGuestByOrderId(Long orderId) {
        LambdaQueryWrapper<GuestsDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getIsMain, 1)
                .eq(GuestsDO::getStatus, 1)
                .orderByDesc(GuestsDO::getId)
                .last("limit 1");

        return this.selectOne(wrapper);
    }

    /**
     * 根据入住单ID列表查询主入住人列表
     *
     * @param orderIds 入住单ID列表
     * @return 主入住人列表
     */
    default List<GuestsDO> selectMainGuestListByOrderIds(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<GuestsDO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(GuestsDO::getOrderId, orderIds)
                .eq(GuestsDO::getIsMain, 1)
                .eq(GuestsDO::getStatus, 1);

        return this.selectList(wrapper);
    }


    /**
     * 按订单ID批量统计入住人数
     *
     * 返回：key = orderId, value = count
     *
     * 为什么这里要传 storeId？
     * 因为 h_guests 表通常通过 orderId 关联入住单，
     * 如果 h_guests 本身没有 store_id 字段，
     * 就必须通过 h_live_order.store_id 做门店隔离。
     */
    default Map<Long, Integer> selectCountMapByOrderIds(Long storeId, Collection<Long> orderIds) {
        if (storeId == null) {
            return Collections.emptyMap();
        }
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }

        MPJLambdaWrapper<GuestsDO> queryWrapper = new MPJLambdaWrapper<GuestsDO>()
                .selectAs(GuestsDO::getOrderId, GuestCountByOrderRespVO::getOrderId)
                .selectCount(GuestsDO::getId, GuestCountByOrderRespVO::getCnt)

                // ---------------------------
                // 通过入住单限制当前门店
                //
                // h_guests.order_id = h_live_order.id
                // h_live_order.store_id = 当前 storeId
                // ---------------------------
                .innerJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, GuestsDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getDeleted, false)
                )

                // ---------------------------
                // 入住人自身条件
                // ---------------------------
                .in(GuestsDO::getOrderId, orderIds)
                .eq(GuestsDO::getDeleted, false)

                // 已离店的同住人不再计入首页小人图标数量。
                // status = 2 表示已离店；
                // status 为 NULL 的历史数据，按仍在住兜底处理。
                .and(condition -> condition
                        .ne(GuestsDO::getStatus, 2)
                        .or()
                        .isNull(GuestsDO::getStatus)
                )

                // ---------------------------
                // 入住单兜底条件
                // ---------------------------
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)

                .groupBy(GuestsDO::getOrderId);

        List<GuestCountByOrderRespVO> list =
                this.selectJoinList(GuestCountByOrderRespVO.class, queryWrapper);

        if (list == null || list.isEmpty()) {
            return Collections.emptyMap();
        }

        Map<Long, Integer> result = new HashMap<>(list.size());
        for (GuestCountByOrderRespVO item : list) {
            if (item == null || item.getOrderId() == null) {
                continue;
            }
            result.put(item.getOrderId(), item.getCnt() == null ? 0 : item.getCnt().intValue());
        }

        return result;
    }


    /**
     * 根据订单ID查询入住人列表
     */
    default List<GuestsDO> selectByOrderId(Long orderId) {
        if (orderId == null) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<GuestsDO> wrapper = new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                // 如果你项目里 del_flag=0 表示正常数据，这里建议保留
                .eq(GuestsDO::getDeleted, false)
                // 主入住人优先
                .orderByDesc(GuestsDO::getIsMain)
                .orderByAsc(GuestsDO::getId);

        return this.selectList(wrapper);
    }


    /**
     * 退房时批量更新客人状态
     *
     * @param orderId   入住单ID
     * @param liveOutAt 离店时间
     * @param updater   更新人
     * @return 更新条数
     */
    default int batchCheckOutByOrderId(Long orderId, LocalDateTime liveOutAt, String updater) {
        GuestsDO updateDO = new GuestsDO();
        updateDO.setStatus(2);
        updateDO.setLiveOutAt(liveOutAt);
        updateDO.setRemark("前台办理退房");
        updateDO.setUpdater(updater);
        updateDO.setUpdateTime(LocalDateTime.now());

        return this.update(updateDO, new LambdaUpdateWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getDeleted, false)
                .ne(GuestsDO::getStatus, 2));
    }


    /**
     * 查询当前入住单下，手机号是否已存在
     */
    default GuestsDO selectByOrderIdAndPhone(Long orderId, String phone) {
        return selectOne(new LambdaQueryWrapperX<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getPhone, phone)
                .last("LIMIT 1"));
    }

    /**
     * 查询当前入住单下，证件号是否已存在
     */
    default GuestsDO selectByOrderIdAndIdNumber(Long orderId, String idNumber) {
        if (StrUtil.isBlank(idNumber)) {
            return null;
        }
        return selectOne(new LambdaQueryWrapperX<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getIdNumber, idNumber)
                .last("LIMIT 1"));
    }

    /**
     * 查询入住单下的入住人列表（联表入住单、房间）
     */
    default List<LiveOrderGuestRespVO> selectGuestListByOrderId(Long orderId) {
        MPJLambdaWrapper<GuestsDO> wrapper = new MPJLambdaWrapper<GuestsDO>()
                .selectAs(GuestsDO::getId, LiveOrderGuestRespVO::getId)
                .selectAs(GuestsDO::getOrderId, LiveOrderGuestRespVO::getOrderId)
                .selectAs(GuestsDO::getName, LiveOrderGuestRespVO::getName)
                .selectAs(GuestsDO::getPhone, LiveOrderGuestRespVO::getPhone)
                .selectAs(GuestsDO::getIdNumber, LiveOrderGuestRespVO::getIdNumber)
                .selectAs(GuestsDO::getLiveInAt, LiveOrderGuestRespVO::getLiveInAt)
                .selectAs(GuestsDO::getLiveOutAt, LiveOrderGuestRespVO::getLiveOutAt)
                .selectAs(GuestsDO::getStatus, LiveOrderGuestRespVO::getStatus)
                .selectAs(GuestsDO::getIsMain, LiveOrderGuestRespVO::getIsMain)
                .selectAs(GuestsDO::getRemark, LiveOrderGuestRespVO::getRemark)

                .selectAs(LiveOrderDO::getCode, LiveOrderGuestRespVO::getOrderCode)
                .selectAs(LiveOrderDO::getStatus, LiveOrderGuestRespVO::getOrderStatus)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderGuestRespVO::getRoomId)

                .selectAs(RoomDO::getNickNum, LiveOrderGuestRespVO::getRoomNickNum)

                .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, GuestsDO::getOrderId)
                .leftJoin(RoomDO.class, RoomDO::getId, LiveOrderDO::getRoomId)
                .eq(GuestsDO::getOrderId, orderId)
                .orderByDesc(GuestsDO::getIsMain)
                .orderByAsc(GuestsDO::getId);

        return selectJoinList(LiveOrderGuestRespVO.class, wrapper);
    }

    /**
     * 联查客人 + 入住单上下文
     * 使用 MPJLambdaWrapper，替代 XML 关联查询
     */
    default GuestCheckoutContextRespDTO selectCheckoutContextByGuestId(Long guestId) {
        MPJLambdaWrapper<GuestsDO> wrapper = new MPJLambdaWrapper<GuestsDO>()
                .selectAs(GuestsDO::getId, GuestCheckoutContextRespDTO::getGuestId)
                .selectAs(GuestsDO::getName, GuestCheckoutContextRespDTO::getGuestName)
                .selectAs(GuestsDO::getOrderId, GuestCheckoutContextRespDTO::getOrderId)
                .selectAs(GuestsDO::getStatus, GuestCheckoutContextRespDTO::getGuestStatus)

                .selectAs(LiveOrderDO::getRoomId, GuestCheckoutContextRespDTO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, GuestCheckoutContextRespDTO::getOrderStatus)
                .selectAs(LiveOrderDO::getLiveOutAt, GuestCheckoutContextRespDTO::getOrderLiveOutAt)

                .innerJoin(LiveOrderDO.class, LiveOrderDO::getId, GuestsDO::getOrderId)
                .eq(GuestsDO::getId, guestId);

        return this.selectJoinOne(GuestCheckoutContextRespDTO.class, wrapper);
    }

    /**
     * 将客人更新为已离店
     *
     * @return 影响行数
     */
    default int markGuestCheckedOut(Long guestId, LocalDateTime now, String operator) {
        GuestsDO update = new GuestsDO();
        update.setStatus(2); // 已离店
        update.setLiveOutAt(now);
        update.setUpdateBy(operator);
        update.setCreator(SecurityFrameworkUtils.getLoginUsername());
        update.setUpdateTime(now);

        return this.update(update, Wrappers.<GuestsDO>lambdaUpdate()
                .eq(GuestsDO::getId, guestId)
                .ne(GuestsDO::getStatus, 2));
    }

    /**
     * 统计订单下仍未离店的客人数
     * <p>
     * 当前逻辑：status != 2 都算未离店
     * 如果你的业务要求“只有 status = 1 才算在住”，这里改成 eq(Guests::getStatus, 1) 即可
     */
    default long countNotCheckedOutByOrderId(Long orderId) {
        Long count = this.selectCount(Wrappers.<GuestsDO>lambdaQuery()
                .eq(GuestsDO::getOrderId, orderId)
                .ne(GuestsDO::getStatus, 2));
        return count == null ? 0L : count;
    }



    /**
     * 根据入住单ID + 门店ID + 身份证号查询入住人
     */
    default GuestsDO selectByOrderIdAndStoreIdAndIdNumber(Long orderId, Long storeId, String idNumber) {
        if (orderId == null || storeId == null || StrUtil.isBlank(idNumber)) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<GuestsDO>()
                .eq(GuestsDO::getOrderId, orderId)
                .eq(GuestsDO::getStoreId, storeId)
                .eq(GuestsDO::getIdNumber, StrUtil.trim(idNumber))
                .eq(GuestsDO::getDeleted, false)
                // 与手机号规则一致：已离店记录不阻止重新入住。
                .and(wrapper -> wrapper
                        .eq(GuestsDO::getStatus, 1)
                        .or()
                        .isNull(GuestsDO::getStatus))
                .orderByDesc(GuestsDO::getId)
                .last("LIMIT 1"));
    }

}