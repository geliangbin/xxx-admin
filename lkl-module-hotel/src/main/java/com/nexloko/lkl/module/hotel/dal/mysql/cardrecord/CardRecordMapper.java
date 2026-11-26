package com.nexloko.lkl.module.hotel.dal.mysql.cardrecord;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.CardRecordCountByOrderRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.util.CardExpiryTime;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;


/**
 * 酒店制卡记录 Mapper
 *
 * @author jack
 */
@Mapper
public interface CardRecordMapper extends BaseMapperX<CardRecordDO> {

    /** B 端 NFC 制卡：B 端小程序/后台入口，不写备注。 */
    String CARD_SOURCE_B_NFC = "B端NFC制卡";

    /** C 端小程序客人自助续卡。 */
    String CARD_SOURCE_C_CLIENT_MINI_PROGRAM = "C端小程序制卡";

    /** 老版本统一手机 NFC 来源值，需要按备注拆分为 B 端或 C 端。 */
    String CARD_SOURCE_MOBILE_NFC_OLD = "手机NFC制卡";

    /** 更早历史来源值。 */
    String CARD_SOURCE_MOBILE_NFC_LEGACY = "nfc";

    /** C 端客人自助续卡备注。 */
    String C_CLIENT_SELF_RENEW_REMARK = "客人自助续卡";


    /**
     * 入住期非客人开锁核验：查询事件时间仍有效、且确实属于当前门店/订单/房间的房卡。
     */
    default List<CardRecordDO> selectEffectiveForAlert(Long storeId,
                                                       Long orderId,
                                                       Long roomId,
                                                       LocalDateTime eventTime) {
        if (storeId == null || orderId == null || roomId == null || eventTime == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .in(CardRecordDO::getStatus, 0, CardRecordStatusConstants.EFFECTIVE, 2, 3)
                .eq(CardRecordDO::getDeleted, false)
                .isNotNull(CardRecordDO::getCreateTime)
                .le(CardRecordDO::getCreateTime, eventTime)
                .isNotNull(CardRecordDO::getValidTime)
                .gt(CardRecordDO::getValidTime, eventTime)
                // 延迟上传历史日志时，卡片现在可能已过期/重制/失效；只要失效时间晚于事件时间，事件发生时仍有效。
                .and(w -> w.eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                        .or()
                        .gt(CardRecordDO::getUpdateTime, eventTime))
                .orderByDesc(CardRecordDO::getId));
    }


    default CardRecordDO selectLatestEffectiveByStoreIdAndCardNumber(Long storeId, String cardNumber) {
        if (storeId == null || StrUtil.isBlank(cardNumber)) {
            return null;
        }

        LocalDateTime now = LocalDateTime.now();
        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false)
                .isNotNull(CardRecordDO::getValidTime)
                .gt(CardRecordDO::getValidTime, now)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

    default CardRecordDO selectLastByStoreIdAndCardNumber(Long storeId, String cardNumber) {
        if (storeId == null || StrUtil.isBlank(cardNumber)) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getDeleted, false)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

    default Integer countByOrderRoomAndCardNumbers(Long orderId, Long roomId, List<String> cardNumbers) {
        if (orderId == null || roomId == null || cardNumbers == null || cardNumbers.isEmpty()) {
            return 0;
        }
        return selectCount(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .in(CardRecordDO::getCardNumber, cardNumbers)
                .eq(CardRecordDO::getDeleted, false)).intValue();
    }

    default Integer countByOrderRoomCardNumbersAndValidTime(Long orderId, Long roomId,
                                                            List<String> cardNumbers, String validTime) {
        if (orderId == null || roomId == null || cardNumbers == null || cardNumbers.isEmpty()
                || validTime == null) {
            return 0;
        }
        return selectCount(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .in(CardRecordDO::getCardNumber, cardNumbers)
                .eq(CardRecordDO::getValidTime, LocalDateTime.parse(validTime,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .eq(CardRecordDO::getDeleted, false)).intValue();
    }

    /**
     * 通卡/楼栋卡/楼层卡 幂等查询：按门店+卡号+有效期查询
     */
    default Integer countByStoreCardNumbersAndValidTime(Long storeId,
                                                        List<String> cardNumbers, String validTime) {
        if (storeId == null || cardNumbers == null || cardNumbers.isEmpty()
                || validTime == null) {
            return 0;
        }
        return selectCount(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .in(CardRecordDO::getCardNumber, cardNumbers)
                .eq(CardRecordDO::getValidTime, LocalDateTime.parse(validTime,
                        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")))
                .eq(CardRecordDO::getDeleted, false)).intValue();
    }

    default int updateStatusByIdAndStoreIdAndOldStatus(Long id,
                                                       Long storeId,
                                                       Integer oldStatus,
                                                       Integer newStatus) {
        if (id == null || storeId == null || oldStatus == null || newStatus == null) {
            return 0;
        }

        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setStatus(newStatus);
        updateObj.setUpdateTime(LocalDateTime.now());

        return update(updateObj, new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, id)
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getStatus, oldStatus)
                .eq(CardRecordDO::getDeleted, false));
    }

    /**
     * 将同一门店、同一张卡号下所有仍然“生效中”的旧记录批量改为“已重制”。
     *
     * 适用场景：
     * 1. 同一张实体卡重新制到其它房间；
     * 2. 同卡号不允许同时绑定多个房间；
     * 3. 只处理 status = 1 的当前有效绑定记录；
     * 4. 可排除刚刚插入的新记录，避免把新卡也改掉。
     */
    default int rewriteEffectiveByStoreIdAndCardNumber(Long storeId,
                                                       String cardNumber,
                                                       Integer newStatus,
                                                       Long excludeId) {
        if (storeId == null || StrUtil.isBlank(cardNumber) || newStatus == null) {
            return 0;
        }

        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setStatus(newStatus);
        updateObj.setUpdateTime(LocalDateTime.now());

        String loginUsername = SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isNotBlank(loginUsername)) {
            updateObj.setUpdater(loginUsername);
        }

        LambdaUpdateWrapper<CardRecordDO> wrapper = new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false);

        if (excludeId != null) {
            wrapper.ne(CardRecordDO::getId, excludeId);
        }

        return update(updateObj, wrapper);
    }

    /**
     * 将同一门店、多种卡号格式下所有仍然“生效中”的旧记录批量改为指定状态。
     *
     * <p>手机 NFC 可能上报 8 位卡 UUID，而后台保存时会补齐成 12 位 0000xxxx；
     * 这里同时兼容历史 8 位/12 位记录，避免旧记录漏改导致列表出现多条“生效中”。</p>
     */
    default int rewriteEffectiveByStoreIdAndCardNumbers(Long storeId,
                                                        Collection<String> cardNumbers,
                                                        Integer newStatus,
                                                        Long excludeId) {
        if (storeId == null || CollUtil.isEmpty(cardNumbers) || newStatus == null) {
            return 0;
        }

        List<String> normalizedNumbers = cardNumbers.stream()
                .map(StrUtil::trimToNull)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(normalizedNumbers)) {
            return 0;
        }

        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setStatus(newStatus);
        updateObj.setUpdateTime(LocalDateTime.now());

        String loginUsername = SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isNotBlank(loginUsername)) {
            updateObj.setUpdater(loginUsername);
        }

        LambdaUpdateWrapper<CardRecordDO> wrapper = new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .in(CardRecordDO::getCardNumber, normalizedNumbers)
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false);

        if (excludeId != null) {
            wrapper.ne(CardRecordDO::getId, excludeId);
        }

        return update(updateObj, wrapper);
    }


//    /**
//     * 根据门店 ID + 卡号查询最新一条制卡记录
//     *
//     * 说明：
//     * 1. 同一个卡号可能在不同门店出现；
//     * 2. 所以不能只根据 cardNumber 查询；
//     * 3. 必须加 storeId，防止误更新其它门店卡记录。
//     */
//    default CardRecordDO selectLatestByStoreIdAndCardNumber(Long storeId, String cardNumber) {
//        if (storeId == null || StrUtil.isBlank(cardNumber)) {
//            return null;
//        }
//
//        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
//                .eq(CardRecordDO::getStoreId, storeId)
//                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
//                .eq(CardRecordDO::getDeleted, false)
//                .orderByDesc(CardRecordDO::getId)
//                .last("LIMIT 1"));
//    }
//
//    /**
//     * 根据制卡记录 ID + 门店 ID 更新状态
//     *
//     * 说明：
//     * 1. 更新旧卡记录不能只根据 id；
//     * 2. 必须带 storeId；
//     * 3. 防止跨门店误更新。
//     */
//    default int updateStatusByIdAndStoreId(Long id, Long storeId, Integer status) {
//        if (id == null || storeId == null || status == null) {
//            return 0;
//        }
//
//        return update(null, new LambdaUpdateWrapper<CardRecordDO>()
//                .eq(CardRecordDO::getId, id)
//                .eq(CardRecordDO::getStoreId, storeId)
//                .eq(CardRecordDO::getDeleted, false)
//                .set(CardRecordDO::getStatus, status)
//                .set(CardRecordDO::getUpdateTime, LocalDateTime.now()));
//    }
//


    /**
     * 根据门店 ID + 卡号查询最新一条制卡记录
     *
     * 重要：
     * 不能只根据 cardNumber 查询。
     */
    default CardRecordDO selectLatestByStoreIdAndCardNumberCard(Long storeId, String cardNumber) {
        if (storeId == null || StrUtil.isBlank(cardNumber)) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getDeleted, false)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

//    /**
//     * 根据制卡记录 ID + 门店 ID 更新卡状态
//     *
//     * 重要：
//     * 不能只根据 id 更新。
//     */
//    default int updateStatusByIdAndStoreId(Long id, Long storeId, Integer status) {
//        if (id == null || storeId == null || status == null) {
//            return 0;
//        }
//
//        return update(null, new LambdaUpdateWrapper<CardRecordDO>()
//                .eq(CardRecordDO::getId, id)
//                .eq(CardRecordDO::getStoreId, storeId)
//                .eq(CardRecordDO::getDeleted, false)
//                .set(CardRecordDO::getStatus, status));
//    }

    /**
     * 根据 id + storeId 更新卡记录状态
     *
     * 说明：
     * 1. 必须带 storeId；
     * 2. 不能只按 id 更新；
     * 3. tenant_id 由多租户插件自动追加；
     * 4. deleted = false 防止更新逻辑删除数据。
     */
    default int updateStatusByIdAndStoreId(Long id, Long storeId, Integer status) {
        if (id == null || storeId == null || status == null) {
            return 0;
        }

        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setStatus(status);
        updateObj.setUpdateTime(LocalDateTime.now());

        String loginUsername = SecurityFrameworkUtils.getLoginUsername();
        if (StrUtil.isNotBlank(loginUsername)) {
            updateObj.setUpdater(loginUsername);
        }

        return update(updateObj, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, id)
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getDeleted, false));
    }


    /**
     * 根据门店ID + 卡号 查询最新一条制卡记录
     *
     * 注意：
     * 不能只根据 cardNumber 查询，否则不同门店存在相同卡号时，可能会误操作其它门店数据。
     *
     * @param storeId 门店ID
     * @param cardNumber 卡号
     * @return 最新一条制卡记录
     */
    default CardRecordDO selectLatestByStoreIdAndCardNumber(Long storeId, String cardNumber) {
        return selectOne(new LambdaQueryWrapperX<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getDeleted, false)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

    /** 精确定位本次入住、房间生成的最新制卡记录，避免同一卡号并发制卡时误更新其它记录。 */
    default CardRecordDO selectLatestProductionRecord(Long storeId, Long orderId, Long roomId, String cardNumber) {
        if (storeId == null || orderId == null || roomId == null || StrUtil.isBlank(cardNumber)) {
            return null;
        }
        return selectOne(new LambdaQueryWrapperX<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .eq(CardRecordDO::getCardNumber, StrUtil.trim(cardNumber))
                .eq(CardRecordDO::getDeleted, false)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

//    /**
//     * 根据记录ID + 门店ID 更新卡状态
//     *
//     * 注意：
//     * 更新不能只根据 id 更新。
//     * 虽然 id 理论上唯一，但是酒店系统当前规范是所有业务更新都要带 storeId 防串门店。
//     *
//     * @param id 记录ID
//     * @param storeId 门店ID
//     * @param status 状态
//     * @return 更新行数
//     */
//    default int updateStatusByIdAndStoreId(Long id, Long storeId, Integer status) {
//        return update(null, new LambdaUpdateWrapper<CardRecordDO>()
//                .eq(CardRecordDO::getId, id)
//                .eq(CardRecordDO::getStoreId, storeId)
//                .set(CardRecordDO::getStatus, status));
//    }


    /**
     * 根据卡号 + 门店ID 查询最新制卡记录
     *
     * 核心点：
     * 1. 必须带 storeId，防止不同门店相同卡号串数据；
     * 2. 按 createTime 倒序；
     * 3. 如果 createTime 一样，再按 id 倒序；
     * 4. LIMIT 1 只取最新一条。
     *
     * @param cardNumber 卡号
     * @param storeId 门店ID
     * @return 最新制卡记录
     */
    default CardRecordDO selectLatestByCardNumberAndStoreId(String cardNumber, Long storeId) {
        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getCardNumber, cardNumber)
                .eq(CardRecordDO::getStoreId, storeId)
                .orderByDesc(CardRecordDO::getCreateTime)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }


    /**
     * 发卡记录分页查询。
     *
     * 查询规则：
     * 1. 所有条件之间使用 AND，绝不因为某个条件为空而放宽其它条件；
     * 2. 订单号、订单ID、房间号、卡号、操作人全部按完整值精确匹配；
     * 3. 时间范围使用“开始时间 >=、结束时间 < 下一秒”的半开区间，
     *    既包含用户选择的结束秒，也不会漏掉数据库中带毫秒/微秒的数据；
     * 4. 新版 start/end 标量参数优先，旧版数组参数仅作为兼容兜底；
     * 5. 始终按 id 倒序，保证分页顺序稳定。
     */
    default PageResult<CardRecordDO> selectPage(CardRecordPageReqVO reqVO) {
        return selectPageInStores(reqVO, null);
    }

    /** Scope is supplied by the service, never by HTTP-bound request fields. */
    default PageResult<CardRecordDO> selectPageInStores(CardRecordPageReqVO reqVO, Collection<Long> storeIds) {
        return selectPageInStores(reqVO, storeIds, CardExpiryTime.now());
    }

    default PageResult<CardRecordDO> selectPageInStores(CardRecordPageReqVO reqVO,
                                                       Collection<Long> storeIds, LocalDateTime now) {
        if (storeIds != null && storeIds.isEmpty()) {
            return PageResult.empty();
        }
        MPJLambdaWrapper<CardRecordDO> wrapper = new MPJLambdaWrapper<CardRecordDO>()
                .selectAll(CardRecordDO.class)
                .selectAs(LiveOrderDO::getCode, CardRecordDO::getOrderCode)
                .selectAs(RoomDO::getNickNum, CardRecordDO::getRoomNickNum)
                .selectAs(RoomDO::getNum, CardRecordDO::getRoomNum)
                .selectAs(RoomDO::getName, CardRecordDO::getRoomName)
                .leftJoin(LiveOrderDO.class, on -> on.eq(LiveOrderDO::getId, CardRecordDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, CardRecordDO::getStoreId))
                .leftJoin(RoomDO.class, on -> on.eq(RoomDO::getId, CardRecordDO::getRoomId)
                        .eq(RoomDO::getStoreId, CardRecordDO::getStoreId))
                .eq(CardRecordDO::getDeleted, false)
                // 发卡记录列表及导出统一隐藏中间态；不修改实际写卡状态机及数据库记录。
                .ne(CardRecordDO::getStatus, CardRecordStatusConstants.PENDING_WRITE);

        if (storeIds != null) {
            wrapper.in(CardRecordDO::getStoreId, storeIds);
        }
        Long storeId = reqVO.getStoreId();
        if (storeId != null) {
            wrapper.eq(CardRecordDO::getStoreId, storeId);
        }

        if (reqVO.getOrderId() != null) {
            wrapper.eq(CardRecordDO::getOrderId, reqVO.getOrderId());
        }
        if (CollUtil.isNotEmpty(reqVO.getOrderIds())) {
            wrapper.in(CardRecordDO::getOrderId, reqVO.getOrderIds());
        }

        String orderKeyword = normalizeExactText(reqVO.getOrderKeyword());
        if (StrUtil.isNotBlank(orderKeyword) && CollUtil.isEmpty(reqVO.getOrderIds())) {
            Long numericOrderId = parsePositiveLong(orderKeyword);
            wrapper.and(q -> {
                q.eq(LiveOrderDO::getCode, orderKeyword);
                if (numericOrderId != null) {
                    q.or().eq(CardRecordDO::getOrderId, numericOrderId);
                }
            });
        }

        if (reqVO.getRoomId() != null) {
            wrapper.eq(CardRecordDO::getRoomId, reqVO.getRoomId());
        }
        if (CollUtil.isNotEmpty(reqVO.getRoomIds())) {
            wrapper.in(CardRecordDO::getRoomId, reqVO.getRoomIds());
        }

        String roomNo = normalizeExactText(reqVO.getRoomNo());
        if (StrUtil.isNotBlank(roomNo) && CollUtil.isEmpty(reqVO.getRoomIds())) {
            wrapper.and(q -> q.eq(RoomDO::getNickNum, roomNo)
                    .or()
                    .eq(RoomDO::getNum, roomNo)
                    .or()
                    .eq(RoomDO::getName, roomNo));
        }

        //排除房卡
        if (reqVO.isExcludeRoom()) {
            wrapper.isNull(CardRecordDO::getRoomId);
        }


        String cardNumber = normalizeCardNumber(reqVO.getCardNumber());
        if (StrUtil.isNotBlank(cardNumber)) {
            wrapper.eq(CardRecordDO::getCardNumber, cardNumber);
        }

        String type = normalizeExactText(reqVO.getType());
        if (StrUtil.isNotBlank(type)) {
            appendCardSourceFilter(wrapper, type);
        }

        LocalDateTime validTimeStart = resolveRangeStart(
                reqVO.getValidTimeStart(), reqVO.getValidTime());
        LocalDateTime validTimeEndExclusive = resolveRangeEndExclusive(
                reqVO.getValidTimeEnd(), reqVO.getValidTime());
        appendValidTimeRange(wrapper, validTimeStart, validTimeEndExclusive);

        LocalDateTime createTimeStart = resolveRangeStart(
                reqVO.getCreateTimeStart(), reqVO.getCreateTime());
        LocalDateTime createTimeEndExclusive = resolveRangeEndExclusive(
                reqVO.getCreateTimeEnd(), reqVO.getCreateTime());
        appendCreateTimeRange(wrapper, createTimeStart, createTimeEndExclusive);

        String baseId = normalizeExactText(reqVO.getBaseId());
        if (StrUtil.isNotBlank(baseId)) {
            wrapper.eq(CardRecordDO::getBaseId, baseId);
        }

        String cmd = normalizeExactText(reqVO.getCmd());
        if (StrUtil.isNotBlank(cmd)) {
            wrapper.eq(CardRecordDO::getCmd, cmd);
        }

        Integer status = reqVO.getStatus();
        if (CardRecordStatusConstants.EFFECTIVE.equals(status)) {
            wrapper.eq(CardRecordDO::getStatus, status)
                    .and(q -> q.isNull(CardRecordDO::getValidTime).or().gt(CardRecordDO::getValidTime, now));
        } else if (CardRecordStatusConstants.EXPIRED.equals(status)) {
            wrapper.and(q -> q.eq(CardRecordDO::getStatus, status)
                    .or(expired -> expired.eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                            .le(CardRecordDO::getValidTime, now)));
        } else if (status != null) {
            wrapper.eq(CardRecordDO::getStatus, status);
        }

        String updater = normalizeExactText(reqVO.getUpdater());
        if (StrUtil.isNotBlank(updater)) {
            wrapper.eq(CardRecordDO::getUpdater, updater);
        }

        String cardType = normalizeExactText(reqVO.getCardType());
        if (StrUtil.isNotBlank(cardType)) {
            appendCardTypeFilter(wrapper, cardType);
        }

        String cardContent = normalizeExactText(reqVO.getCardContent());
        if (StrUtil.isNotBlank(cardContent)) {
            wrapper.eq(CardRecordDO::getCardContent, cardContent);
        }

        String permission = normalizeExactText(reqVO.getPermission());
        if (StrUtil.isNotBlank(permission)) {
            wrapper.eq(CardRecordDO::getPermission, permission);
        }

        String remark = normalizeExactText(reqVO.getRemark());
        if (StrUtil.isNotBlank(remark)) {
            wrapper.eq(CardRecordDO::getRemark, remark);
        }

        String floorArr = normalizeExactText(reqVO.getFloorArr());
        if (StrUtil.isNotBlank(floorArr)) {
            wrapper.eq(CardRecordDO::getFloorArr, floorArr);
        }

        String buildArr = normalizeExactText(reqVO.getBuildArr());
        if (StrUtil.isNotBlank(buildArr)) {
            wrapper.eq(CardRecordDO::getBuildArr, buildArr);
        }

        String operator = normalizeExactText(reqVO.getOperator());
        if (StrUtil.isNotBlank(operator)) {
            wrapper.and(q -> q.eq(CardRecordDO::getCreator, operator)
                    .or()
                    .eq(CardRecordDO::getUpdater, operator));
        }

        wrapper.orderByDesc(CardRecordDO::getId);
        return selectJoinPage(reqVO, CardRecordDO.class, wrapper);
    }

    /**
     * 有效时间范围。结束值已经转换成排他上界。
     */
    default void appendValidTimeRange(MPJLambdaWrapper<CardRecordDO> wrapper,
                                      LocalDateTime start,
                                      LocalDateTime endExclusive) {
        if (start != null && endExclusive != null && !start.isBefore(endExclusive)) {
            wrapper.eq(CardRecordDO::getId, -1L);
            return;
        }
        if (start != null) {
            wrapper.ge(CardRecordDO::getValidTime, start);
        }
        if (endExclusive != null) {
            wrapper.lt(CardRecordDO::getValidTime, endExclusive);
        }
    }

    /**
     * 操作时间范围。结束值已经转换成排他上界。
     */
    default void appendCreateTimeRange(MPJLambdaWrapper<CardRecordDO> wrapper,
                                       LocalDateTime start,
                                       LocalDateTime endExclusive) {
        if (start != null && endExclusive != null && !start.isBefore(endExclusive)) {
            wrapper.eq(CardRecordDO::getId, -1L);
            return;
        }
        if (start != null) {
            wrapper.ge(CardRecordDO::getCreateTime, start);
        }
        if (endExclusive != null) {
            wrapper.lt(CardRecordDO::getCreateTime, endExclusive);
        }
    }

    /**
     * 新版开始参数优先；没有时兼容旧版数组第一个值。
     */
    default LocalDateTime resolveRangeStart(LocalDateTime explicitStart, LocalDateTime[] legacyRange) {
        if (explicitStart != null) {
            return explicitStart.withNano(0);
        }
        if (legacyRange == null || legacyRange.length < 1 || legacyRange[0] == null) {
            return null;
        }
        return legacyRange[0].withNano(0);
    }

    /**
     * 将用户选择的结束时间转换为排他上界：
     * - 结束值为 00:00:00 时，按“选择了该自然日”处理，排他上界为下一天 00:00:00；
     * - 其它时间加一秒，确保数据库中该结束秒内的毫秒/微秒记录也被包含。
     */
    default LocalDateTime resolveRangeEndExclusive(LocalDateTime explicitEnd, LocalDateTime[] legacyRange) {
        LocalDateTime end = explicitEnd;
        if (end == null && legacyRange != null && legacyRange.length >= 2) {
            end = legacyRange[1];
        }
        if (end == null) {
            return null;
        }

        LocalDateTime normalized = end.withNano(0);
        if (LocalTime.MIN.equals(normalized.toLocalTime())) {
            return normalized.plusDays(1);
        }
        return normalized.plusSeconds(1);
    }

    /**
     * 文本条件只做首尾空白清理，不做模糊扩展。
     */
    default String normalizeExactText(String value) {
        return StrUtil.trimToNull(value);
    }

    /**
     * 卡号在系统内统一按大写精确查询，避免用户输入小写字母导致查不到。
     */
    default String normalizeCardNumber(String value) {
        String normalized = StrUtil.trimToNull(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    default Long parsePositiveLong(String value) {
        if (StrUtil.isBlank(value) || !value.matches("\\d+")) {
            return null;
        }
        try {
            long result = Long.parseLong(value);
            return result > 0 ? result : null;
        } catch (NumberFormatException ex) {
            return null;
        }
    }


    /**
     * 发卡来源筛选统一口径。
     *
     * <p>新版来源严格拆成三类：</p>
     * <ul>
     *     <li>B端NFC制卡：B 端小程序/后台 NFC 写卡，remark 必须为空；</li>
     *     <li>C端小程序制卡：C 端客人自助续卡，remark 固定“客人自助续卡”；</li>
     *     <li>写卡器发卡：PC 发卡器入口，remark 必须为空。</li>
     * </ul>
     *
     * <p>历史值“手机NFC制卡”或“nfc”无法仅靠 type 判断来源，按 remark 拆分：</p>
     * <ul>
     *     <li>remark = 客人自助续卡 => C端小程序制卡；</li>
     *     <li>remark 为空或不是客人自助续卡 => B端NFC制卡。</li>
     * </ul>
     */
    default void appendCardSourceFilter(MPJLambdaWrapper<CardRecordDO> wrapper, String source) {
        if (StrUtil.isBlank(source)) {
            return;
        }

        String value = StrUtil.trim(source);

        /*
         * 这里必须使用 or(consumer) 这种写法，不能写成：
         *
         *     q.eq(...).or().and(...)
         *
         * 在 MPJLambdaWrapper 的嵌套 and 场景里，or().and(...) 容易被拼成：
         *
         *     t.type = 'B端NFC制卡'
         *     AND t.type IN ('手机NFC制卡', 'nfc')
         *
         * 这两个条件互相冲突，所以 PC 端筛选“B端NFC制卡”时会查不到新记录。
         */
        if (CARD_SOURCE_C_CLIENT_MINI_PROGRAM.equals(value)) {
            wrapper.and(q -> q
                    .eq(CardRecordDO::getType, CARD_SOURCE_C_CLIENT_MINI_PROGRAM)
                    .or(legacy -> legacy
                            .in(CardRecordDO::getType, getMobileNfcLegacySourceValues())
                            .eq(CardRecordDO::getRemark, C_CLIENT_SELF_RENEW_REMARK)));
            return;
        }

        if (CARD_SOURCE_B_NFC.equals(value)) {
            wrapper.and(q -> q
                    .eq(CardRecordDO::getType, CARD_SOURCE_B_NFC)
                    .or(legacy -> legacy
                            .in(CardRecordDO::getType, getMobileNfcLegacySourceValues())
                            .and(remark -> remark
                                    .isNull(CardRecordDO::getRemark)
                                    .or()
                                    .eq(CardRecordDO::getRemark, "")
                                    .or()
                                    .ne(CardRecordDO::getRemark, C_CLIENT_SELF_RENEW_REMARK))));
            return;
        }

        // 老筛选值兼容：如果外部还传“手机NFC制卡/nfc”，查出所有 NFC 来源。
        if (CARD_SOURCE_MOBILE_NFC_OLD.equals(value) || CARD_SOURCE_MOBILE_NFC_LEGACY.equalsIgnoreCase(value)) {
            wrapper.in(CardRecordDO::getType, getAllMobileNfcSourceValues());
            return;
        }

        wrapper.eq(CardRecordDO::getType, value);
    }

    default Collection<String> getMobileNfcLegacySourceValues() {
        return Arrays.asList(CARD_SOURCE_MOBILE_NFC_OLD, CARD_SOURCE_MOBILE_NFC_LEGACY);
    }

    default Collection<String> getAllMobileNfcSourceValues() {
        return Arrays.asList(CARD_SOURCE_B_NFC, CARD_SOURCE_C_CLIENT_MINI_PROGRAM,
                CARD_SOURCE_MOBILE_NFC_OLD, CARD_SOURCE_MOBILE_NFC_LEGACY);
    }

    /**
     * 发卡记录“卡类型/权限”筛选统一口径。
     *
     * 协议口径：
     * C1=制作房卡，C2=楼层卡，C3=楼栋卡，C4=通卡，CB=离线制客房卡，CC=多卡开门，CD=临时制卡。
     *
     * 业务口径：
     * 普通卡/应急卡是房卡开门权限，历史数据可能保存在 permission 字段；
     * 楼层卡、楼栋卡、通卡、离线制客房卡、多卡开门、临时制卡等是 cardType 字段。
     *
     * 核心修复：
     * 1. 普通卡/应急卡只允许匹配真正房卡记录，不能把通卡、楼层卡、楼栋卡带出来；
     * 2. 通卡兼容“通卡”和旧页面保存的“全通卡”；
     * 3. 离线制客房卡兼容代码里历史保存的“离线制作房卡”和协议文档里的“离线制客房卡”。
     */
    default void appendCardTypeFilter(MPJLambdaWrapper<CardRecordDO> wrapper, String cardType) {
        if (StrUtil.isBlank(cardType)) {
            return;
        }

        String type = StrUtil.trim(cardType);

        if (!isRoomPermissionCardType(type)) {
            Collection<String> aliases = getCardTypeAliases(type);
            if (CollUtil.isNotEmpty(aliases)) {
                wrapper.in(CardRecordDO::getCardType, aliases);
            } else {
                wrapper.eq(CardRecordDO::getCardType, type);
            }
            return;
        }

        wrapper.and(q -> q.eq(CardRecordDO::getCardType, type)
                .or(roomCard -> roomCard.eq(CardRecordDO::getPermission, type)
                        .and(roomCardType -> roomCardType
                                .isNull(CardRecordDO::getCardType)
                                .or()
                                .eq(CardRecordDO::getCardType, "")
                                .or()
                                .in(CardRecordDO::getCardType, getRoomCardTypeAliases())
                        )
                )
        );
    }

    /**
     * 房卡权限型卡种。
     * 普通卡/应急卡既可能保存在 cardType，也可能保存在历史数据 permission 字段。
     */
    default boolean isRoomPermissionCardType(String cardType) {
        return "普通卡".equals(cardType) || "应急卡".equals(cardType);
    }

    /**
     * 真正房卡 cardType 的历史别名。
     * 普通卡/应急卡用 permission 兜底时，只能在这些房卡别名里兜底，避免把通卡/楼层卡/楼栋卡误查出来。
     */
    default Collection<String> getRoomCardTypeAliases() {
        return Arrays.asList(
                "ROOM_CARD",
                "房卡",
                "普通房卡",
                "制作房卡",
                "制作房卡普通卡",
                "制作房卡应急卡",
                "离线制作房卡",
                "离线制客房卡",
                "临时制卡"
        );
    }

    /**
     * 协议卡类型和系统历史卡类型别名映射。
     */
    default Collection<String> getCardTypeAliases(String cardType) {
        if (StrUtil.isBlank(cardType)) {
            return Collections.emptyList();
        }

        switch (StrUtil.trim(cardType)) {
            case "制作房卡":
            case "房卡":
                return Arrays.asList("制作房卡", "房卡", "普通房卡", "ROOM_CARD", "制作房卡应急卡", "制作房卡普通卡");
            case "楼层卡":
                return Arrays.asList("楼层卡", "制作楼层卡", "FLOOR_CARD", "制作楼层卡应急卡", "楼层卡应急卡", "楼层卡普通卡");
            case "楼栋卡":
                return Arrays.asList("楼栋卡", "制作楼栋卡", "BUILDING_CARD", "制作楼栋卡应急卡", "楼栋卡应急卡", "楼栋卡普通卡");
            case "通卡":
            case "全通卡":
                return Arrays.asList("通卡", "全通卡", "制作通卡", "MASTER_CARD", "制作通卡应急卡", "通卡应急卡", "通卡普通卡");
            case "离线制客房卡":
            case "离线制作房卡":
                return Arrays.asList("离线制客房卡", "离线制作房卡");
            default:
                return Collections.singletonList(StrUtil.trim(cardType));
        }
    }


    default List<CardRecordDO> selectByOrderIdAndRoomIdAndStoreId(Long orderId,
                                                                  Long roomId,
                                                                  Long storeId) {
        MPJLambdaWrapper<CardRecordDO> wrapper = new MPJLambdaWrapper<CardRecordDO>()
                .selectAll(CardRecordDO.class)
                .innerJoin(LiveOrderDO.class, LiveOrderDO::getId, CardRecordDO::getOrderId)
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                // 新数据要求 h_card_record.store_id 必须正确；这里兼容历史 C 端遗留的 store_id 为空记录，
                // 通过 h_live_order.store_id 继续保证门店隔离，不会串门店。
                .and(q -> q.eq(CardRecordDO::getStoreId, storeId).or().isNull(CardRecordDO::getStoreId))
                .eq(LiveOrderDO::getStoreId, storeId)
                .orderByDesc(CardRecordDO::getId);

        return selectJoinList(CardRecordDO.class, wrapper);
    }


    default List<CardRecordDO> selectByOrderIdAndStoreId(Long orderId, Long storeId) {
        return selectList(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getStoreId, storeId)
                .orderByDesc(CardRecordDO::getId)
        );
    }


    /**
     * 将已经超过有效截止时间、但数据库仍标记为“生效中”的卡片统一刷新为“已过期”。
     *
     * <p>只允许 1(生效中) -> 0(已过期)，不会覆盖已重制、已失效、制卡失败、待写卡确认等业务终态。</p>
     * <p>该更新以 validTime 为事实来源，适合由 Quartz 每分钟调用一次。</p>
     */
    default int expireEffectiveCards(LocalDateTime now, String updater) {
        if (now == null) {
            return 0;
        }

        CardRecordDO updateDO = new CardRecordDO();
        updateDO.setStatus(CardRecordStatusConstants.EXPIRED);
        updateDO.setUpdateTime(now);
        updateDO.setUpdater(StrUtil.blankToDefault(updater, "system"));

        return update(updateDO, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false)
                .isNotNull(CardRecordDO::getValidTime)
                .le(CardRecordDO::getValidTime, now));
    }


    /**
     * 按订单ID批量统计发卡数量
     *
     * 返回：key = orderId, value = count
     *
     * 为什么这里要传 storeId？
     * 因为 h_card_record 表通常是通过 orderId 关联入住单的，
     * 如果 h_card_record 本身没有 store_id 字段，
     * 就必须通过 h_live_order.store_id 来做门店隔离。
     */
    default Map<Long, Integer> selectCountMapByOrderIds(Long storeId, Collection<Long> orderIds) {
        if (storeId == null) {
            return Collections.emptyMap();
        }
        if (orderIds == null || orderIds.isEmpty()) {
            return Collections.emptyMap();
        }

        MPJLambdaWrapper<CardRecordDO> wrapper = new MPJLambdaWrapper<CardRecordDO>()
                .selectAs(CardRecordDO::getOrderId, CardRecordCountByOrderRespVO::getOrderId)
                .selectCount(CardRecordDO::getId, CardRecordCountByOrderRespVO::getCnt)

                // ---------------------------
                // 通过入住单限制当前门店
                //
                // h_card_record.orderId = h_live_order.id
                // h_live_order.store_id = 当前 storeId
                // ---------------------------
                .innerJoin(LiveOrderDO.class, on -> on
                        .eq(LiveOrderDO::getId, CardRecordDO::getOrderId)
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getDeleted, false)
                )

                // ---------------------------
                // 发卡记录自身条件
                //
                // 首页房卡数量只统计仍然“生效中”的卡。
                // 同一张卡重新制到其它房间后，旧记录会变成“已重制”，
                // 不应该再作为当前房间的有效房卡绑定数量展示。
                // ---------------------------
                .in(CardRecordDO::getOrderId, orderIds)
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false)
                .isNotNull(CardRecordDO::getValidTime)
                .gt(CardRecordDO::getValidTime, LocalDateTime.now())

                // ---------------------------
                // 入住单兜底条件
                //
                // 虽然 join on 里面已经写了 storeId，
                // 这里再写一次可以让语义更清晰，
                // 也能避免某些 MPJ 版本对 on 条件处理差异。
                // ---------------------------
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)

                .groupBy(CardRecordDO::getOrderId);

        List<CardRecordCountByOrderRespVO> list =
                this.selectJoinList(CardRecordCountByOrderRespVO.class, wrapper);

        if (list == null || list.isEmpty()) {
            return Collections.emptyMap();
        }

        return list.stream()
                .filter(item -> item.getOrderId() != null)
                .collect(Collectors.toMap(
                        CardRecordCountByOrderRespVO::getOrderId,
                        item -> item.getCnt() == null ? 0 : item.getCnt().intValue(),
                        (oldValue, newValue) -> newValue,
                        HashMap::new
                ));
    }

    /**
     * 根据订单ID查询制卡记录列表
     */
    default List<CardRecordDO> selectByOrderId(Long orderId) {
        if (orderId == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<CardRecordDO> wrapper = new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .orderByDesc(CardRecordDO::getId);

        return this.selectList(wrapper);
    }


    default List<CardRecordDO> selectByOrderIdAndRoomId(Long orderId, Long roomId) {
        return this.selectList(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .eq(CardRecordDO::getDeleted, false)
                .orderByDesc(CardRecordDO::getCreateTime)
                .orderByDesc(CardRecordDO::getId));
    }

    default int updateStatusByIdAndTenant(Long id, Integer status) {
        CardRecordDO updateDO = new CardRecordDO();
        updateDO.setStatus(status);
        return this.update(updateDO, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, id)
                .eq(CardRecordDO::getDeleted, false));
    }

    /**
     * 逻辑删除示例：按ID删除并带物业条件
     */
    default int deleteByIdAndTenant(Long id) {
        return this.update(null, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, id)
                .eq(CardRecordDO::getDeleted, false)
                .set(CardRecordDO::getDeleted, true));
    }

    default Long selectCardRecordNumberCount(Long orderId,
                                             Long roomId,
                                             String cardNumber,
                                             String validTime,
                                             Integer status) {
        LambdaQueryWrapper<CardRecordDO> wrapper = new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getRoomId, roomId)
                .eq(CardRecordDO::getCardNumber, cardNumber)
                .eq(CardRecordDO::getStatus, status);

        if (StrUtil.isNotBlank(validTime)) {
            wrapper.apply("date_format(validTime, '%Y-%m-%d %H:%i:%s') = {0}", validTime);
        }

        return selectCount(wrapper);
    }

    default int updateCardStatus(Long id, Integer status) {
        CardRecordDO updateObj = new CardRecordDO();
        updateObj.setId(id);
        updateObj.setStatus(status);
        return updateById(updateObj);
    }

    /**
     * 根据卡号查询最新一条制卡记录
     */

    default CardRecordDO selectLatestByCardNumber(String storeId,String cardNumber) {
        return selectOne(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getCardNumber, cardNumber)
                .eq(CardRecordDO::getStoreId,storeId)
                .orderByDesc(CardRecordDO::getCreateTime)
                .orderByDesc(CardRecordDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * 更新制卡记录状态
     */
    default int updateStatusById(Long id, Integer status) {
        return update(null, new LambdaUpdateWrapper<CardRecordDO>()
                .set(CardRecordDO::getStatus, status)
                .eq(CardRecordDO::getId, id));
    }

    /**
     * 查询是否存在相同卡号、订单、房间、有效期、状态的记录
     *
     * 旧逻辑使用 date_format(validTime,'%Y-%m-%d %H:%i:%s') 比较。
     * 这里如果 validTime 是后台统一 parse 出来的 Date，一般直接 eq 即可。
     */
    default Long selectCountByUnique(Long orderId,
                                     Long roomId,
                                     String cardNumber,
                                     Date validTime,
                                     Integer status) {
        return selectCount(new LambdaQueryWrapper<CardRecordDO>()
                .eq(orderId != null, CardRecordDO::getOrderId, orderId)
                .eq(roomId != null, CardRecordDO::getRoomId, roomId)
                .eq(CardRecordDO::getCardNumber, cardNumber)
                .eq(CardRecordDO::getValidTime, validTime)
                .eq(CardRecordDO::getStatus, status));
    }


    default int invalidByOrderIdAndStoreId(Long orderId,
                                           Long storeId,
                                           String operator,
                                           LocalDateTime now) {
        return update(null, new LambdaUpdateWrapper<CardRecordDO>()
                .set(CardRecordDO::getStatus, CardRecordStatusConstants.EXPIRED)
                .set(CardRecordDO::getUpdateTime, now)
                .set(CardRecordDO::getUpdater, operator)
                .eq(CardRecordDO::getOrderId, orderId)
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .eq(CardRecordDO::getDeleted, false));
    }

}
