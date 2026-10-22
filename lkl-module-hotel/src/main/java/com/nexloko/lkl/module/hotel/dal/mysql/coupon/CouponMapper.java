package com.nexloko.lkl.module.hotel.dal.mysql.coupon;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.coupon.vo.CouponPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.coupon.CouponDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 权益券 Mapper
 *
 * @author jack
 */
@Mapper
public interface CouponMapper extends BaseMapperX<CouponDO> {

        default PageResult<CouponDO> selectPage(CouponPageReqVO reqVO) {
                LambdaQueryWrapperX<CouponDO> wrapper = buildQueryWrapper(reqVO);
                return selectPage(reqVO, wrapper.orderByDesc(CouponDO::getId));
        }

        default List<CouponDO> selectList(CouponPageReqVO reqVO) {
                return selectList(buildQueryWrapper(reqVO).orderByDesc(CouponDO::getId));
        }

        default LambdaQueryWrapperX<CouponDO> buildQueryWrapper(CouponPageReqVO reqVO) {
                if (reqVO == null) {
                        reqVO = new CouponPageReqVO();
                }
                String verifyUser = StrUtil.blankToDefault(reqVO.getVerifyUser(), reqVO.getUpdater());
                return new LambdaQueryWrapperX<CouponDO>()
                                .eqIfPresent(CouponDO::getTypeId, reqVO.getTypeId())
                                .eqIfPresent(CouponDO::getStatus, reqVO.getStatus())
                                .betweenIfPresent(CouponDO::getBeginTime, reqVO.getBeginTime())
                                .betweenIfPresent(CouponDO::getEndTime, reqVO.getEndTime())
                                .betweenIfPresent(CouponDO::getCreateTime, reqVO.getCreateTime())
                                .eqIfPresent(CouponDO::getOrderId, reqVO.getOrderId())
                                .eqIfPresent(CouponDO::getStoreId, reqVO.getStoreId())
                                .likeIfPresent(CouponDO::getPhone, reqVO.getPhone())
                                .eqIfPresent(CouponDO::getCouponCount, reqVO.getCouponCount())
                                .likeIfPresent(CouponDO::getType, reqVO.getType())
                                .likeIfPresent(CouponDO::getCode, reqVO.getCode())
                                .likeIfPresent(CouponDO::getVerifyUser, verifyUser);
        }

        /** 统计引用指定权益券类型的券数量 */
        default Long selectCountByCouponTypeId(Long id) {
                if (id == null) {
                        return 0L;
                }
                return selectCount(new LambdaQueryWrapper<CouponDO>()
                                .eq(CouponDO::getTypeId, id)
                                .eq(CouponDO::getDeleted, false));
        }

        /** 按门店 + 核销码查询，校验核销码是否重复 */
        default CouponDO selectByStoreIdAndCode(Long storeId, String code) {
                return selectOne(new LambdaQueryWrapper<CouponDO>()
                                .eq(CouponDO::getStoreId, storeId)
                                .eq(CouponDO::getCode, code)
                                .eq(CouponDO::getDeleted, false)
                                .last("LIMIT 1"));
        }

        /**
         * 核销前查询券信息。
         *
         * 这里故意不再拼接 FOR UPDATE。当前项目同时启用了 MyBatis-Plus / MPJ 等拦截器，
         * 拦截器会重新解析 SQL，并可能把 MySQL 的
         * ORDER BY id DESC LIMIT 1 FOR UPDATE
         * 重排成非法的
         * FOR UPDATE ORDER BY id DESC LIMIT 1
         * 导致核销接口直接 BadSqlGrammarException。
         *
         * 并发安全改由下面的 updateVerifySummaryByCount 做 CAS 条件更新保证：
         * 只有 couponCount 仍等于查询时的 beforeCount 才允许更新。
         */
        default CouponDO selectByStoreIdAndCodeForVerify(Long storeId, String code) {
                return selectOne(new LambdaQueryWrapper<CouponDO>()
                                .eq(CouponDO::getStoreId, storeId)
                                .eq(CouponDO::getCode, code)
                                .eq(CouponDO::getDeleted, false)
                                .orderByDesc(CouponDO::getId)
                                .last("LIMIT 1"));
        }

        /**
         * 核销汇总 CAS 更新。
         *
         * 说明：
         * 1. 不使用 FOR UPDATE，避免被 SQL 拦截器重排成非法 SQL；
         * 2. 使用 id + store_id + deleted + couponCount(beforeCount) 作为并发保护；
         * 3. 并发重复核销时，只有第一个请求能更新成功，后面的 updateRows=0。
         */
        default int updateVerifySummaryByCount(Long couponId,
                        Long storeId,
                        Integer beforeCount,
                        Integer status,
                        Integer afterCount,
                        String verifyUser,
                        LocalDateTime verifyTime,
                        Integer verifySource,
                        String updater) {
                return update(null, new LambdaUpdateWrapper<CouponDO>()
                                .set(CouponDO::getStatus, status)
                                .set(CouponDO::getCouponCount, afterCount)
                                .set(CouponDO::getVerifyUser, verifyUser)
                                .set(CouponDO::getVerifyTime, verifyTime)
                                .set(CouponDO::getVerifySource, verifySource)
                                .set(CouponDO::getUpdater, updater)
                                .set(CouponDO::getUpdateTime, verifyTime)
                                .eq(CouponDO::getId, couponId)
                                .eq(CouponDO::getStoreId, storeId)
                                .eq(CouponDO::getCouponCount, beforeCount)
                                .eq(CouponDO::getDeleted, false));
        }

        /**
         * C 端/住客端查询自己的券：手机号 -> 入住人 -> 入住单 -> 券。
         * 这里放在 admin 工程里供后续 App Controller 复用；profile-api 也有同样规则。
         */
        default List<CouponDO> selectGuestCouponList(Long storeId, String phone, Integer status) {
                return selectJoinList(CouponDO.class,
                                new MPJLambdaWrapper<CouponDO>()
                                                .selectAll(CouponDO.class)
                                                .selectAs(StoreDO::getName, CouponDO::getStoreName)
                                                .selectAs(GuestsDO::getName, CouponDO::getGuestName)
                                                .selectAs(GuestsDO::getPhone, CouponDO::getGuestPhone)
                                                .selectAs(RoomDO::getNickNum, CouponDO::getRoomName)
                                                .innerJoin(LiveOrderDO.class, on -> on
                                                                .eq(LiveOrderDO::getId, CouponDO::getOrderId)
                                                                .eq(LiveOrderDO::getStoreId, CouponDO::getStoreId)
                                                                .eq(LiveOrderDO::getDeleted, false))
                                                .innerJoin(GuestsDO.class, on -> on
                                                                .eq(GuestsDO::getOrderId, LiveOrderDO::getId)
                                                                .eq(GuestsDO::getStoreId, LiveOrderDO::getStoreId)
                                                                .eq(GuestsDO::getDeleted, false))
                                                .leftJoin(RoomDO.class, on -> on
                                                                .eq(RoomDO::getId, LiveOrderDO::getRoomId)
                                                                .eq(RoomDO::getStoreId, LiveOrderDO::getStoreId)
                                                                .eq(RoomDO::getDeleted, false))
                                                .leftJoin(StoreDO.class, on -> on
                                                                .eq(StoreDO::getId, CouponDO::getStoreId)
                                                                .eq(StoreDO::getDeleted, false))
                                                .eq(CouponDO::getStoreId, storeId)
                                                .and(StrUtil.isNotBlank(phone), wrapper -> wrapper
                                                                .eq(CouponDO::getPhone, phone)
                                                                .or()
                                                                .eq(GuestsDO::getPhone, phone))
                                                .eq(CouponDO::getDeleted, false)
                                                // 已使用页不能只看 status=0：多数量券只核销了部分时 status 仍为1，但 couponCount 已经大于0。
                                                .and(status != null && status == 0, wrapper -> wrapper
                                                                .eq(CouponDO::getStatus, 0)
                                                                .or()
                                                                .gt(CouponDO::getCouponCount, 0))
                                                // 未使用页只展示仍有剩余数量的券。
                                                .eq(status != null && status == 1, CouponDO::getStatus, 1)
                                                .apply(status != null && status == 1,
                                                                "IFNULL(t.couponCount,0) < IFNULL(t.number,1)")
                                                .eq(status != null && status == 2, CouponDO::getStatus, 2)
                                                .orderByDesc(CouponDO::getId));
        }

        /**
         * 退房时将订单下未使用的权益券批量设置为已过期。
         *
         * @param orderId    入住订单ID
         * @param storeId    门店ID
         * @param expireTime 过期时间（通常为退房时间）
         * @param updater    更新人
         * @return 更新条数
         */
        default int expireByOrderId(Long orderId, Long storeId, LocalDateTime expireTime, String updater) {
                return update(null, new LambdaUpdateWrapper<CouponDO>()
                                .set(CouponDO::getStatus, 2)
                                .set(CouponDO::getUpdater, updater)
                                .set(CouponDO::getUpdateTime, expireTime)
                                .eq(CouponDO::getOrderId, orderId)
                                .eq(CouponDO::getStoreId, storeId)
                                .eq(CouponDO::getStatus, 1)
                                .eq(CouponDO::getDeleted, false));
        }

        /**
         * 换房时将订单下的权益券批量转移到新订单。
         *
         * @param oldOrderId 原订单ID
         * @param newOrderId 新订单ID
         * @param storeId    门店ID
         * @param updateTime 更新时间
         * @param updater    更新人
         * @return 更新条数
         */
        default int transferByOrderId(Long oldOrderId, Long newOrderId, Long storeId, LocalDateTime updateTime,
                        String updater) {
                return update(null, new LambdaUpdateWrapper<CouponDO>()
                                .set(CouponDO::getOrderId, newOrderId)
                                .set(CouponDO::getUpdater, updater)
                                .set(CouponDO::getUpdateTime, updateTime)
                                .eq(CouponDO::getOrderId, oldOrderId)
                                .eq(CouponDO::getStoreId, storeId)
                                .eq(CouponDO::getDeleted, false));
        }
}