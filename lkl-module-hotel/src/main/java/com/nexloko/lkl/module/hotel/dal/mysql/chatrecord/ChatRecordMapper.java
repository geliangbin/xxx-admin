package com.nexloko.lkl.module.hotel.dal.mysql.chatrecord;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.LiveOrderContinueStayContextRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.*;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.util.StringUtils;

/**
 * 送物聊天记录 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface ChatRecordMapper extends BaseMapperX<ChatRecordDO> {

    default PageResult<ChatRecordDO> selectPage(ChatRecordPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<ChatRecordDO>()
                .eqIfPresent(ChatRecordDO::getRequestId, reqVO.getRequestId())
                .eqIfPresent(ChatRecordDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(ChatRecordDO::getOrderId, reqVO.getOrderId())
                .eqIfPresent(ChatRecordDO::getType, reqVO.getType())
                .eqIfPresent(ChatRecordDO::getText, reqVO.getText())
                .eqIfPresent(ChatRecordDO::getCreator, reqVO.getCreator())
                .betweenIfPresent(ChatRecordDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(ChatRecordDO::getPhone, reqVO.getPhone())
                .eqIfPresent(ChatRecordDO::getUpdater, reqVO.getUpdater())
                .eqIfPresent(ChatRecordDO::getContentArr1, reqVO.getContentArr1())
                .eqIfPresent(ChatRecordDO::getStatus, reqVO.getStatus())
                .eqIfPresent(ChatRecordDO::getMessageType, reqVO.getMessageType())
                .eqIfPresent(ChatRecordDO::getArguments, reqVO.getArguments())
                .orderByDesc(ChatRecordDO::getId));
    }

    /**
     * 查询续住聊天上下文
     */
    default LiveOrderContinueStayContextRespVO selectContinueStayChatContext(Long storeId,
                                                                             Long chatId,
                                                                             Long orderId,
                                                                             Long roomId) {
        return selectJoinOne(LiveOrderContinueStayContextRespVO.class,
                new MPJLambdaWrapper<ChatRecordDO>()
                        .selectAs(ChatRecordDO::getId, LiveOrderContinueStayContextRespVO::getChatId)
                        .selectAs(ChatRecordDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)
                        .selectAs(ChatRecordDO::getOrderId, LiveOrderContinueStayContextRespVO::getOrderId)
                        .selectAs(ChatRecordDO::getRequestId, LiveOrderContinueStayContextRespVO::getChatRequestId)
                        .selectAs(ChatRecordDO::getPhone, LiveOrderContinueStayContextRespVO::getPhone)

                        .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, ChatRecordDO::getOrderId)

                        .eq(ChatRecordDO::getId, chatId)
                        .eq(ChatRecordDO::getStoreId, storeId)
                        .eq(ChatRecordDO::getOrderId, orderId)
                        .eq(ChatRecordDO::getDeleted, false)

                        .eq(LiveOrderDO::getStoreId, storeId)
                        .eq(LiveOrderDO::getRoomId, roomId)
                        .eq(LiveOrderDO::getDeleted, false)

                        .last("LIMIT 1"));
    }



    /**
     * 按手机号统计会话信息，包含消息总数和未读数量
     *
     * 推荐逻辑：
     * 1. totalMessageCount 统计当前手机号下所有消息
     * 2. unreadCount 只统计客户发送且未读的消息
     * 3. lastMessageTime 取当前手机号最后一条消息时间
     * 4. 所有统计都必须限制 store_id
     *
     * @param reqVO 查询条件
     * @return 手机号会话统计列表
     */
    default List<ChatPhoneStatRespVO> selectPhoneStatWithUnread(ChatSessionReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            return Collections.emptyList();
        }

        QueryWrapper<ChatRecordDO> wrapper = new QueryWrapper<>();

        wrapper.select(
                "phone AS phone",
                "COUNT(*) AS totalMessageCount",
                "COALESCE(SUM(CASE WHEN type = 1 AND status = 0 THEN 1 ELSE 0 END), 0) AS unreadCount",
                "MAX(create_time) AS lastMessageTime"
        );

        // 核心：必须限制当前门店
        wrapper.eq("store_id", reqVO.getStoreId());

        // 只统计有手机号的会话
        wrapper.isNotNull("phone");
        wrapper.ne("phone", "");

        // 可选：按订单过滤
        if (reqVO.getOrderId() != null) {
            wrapper.eq("order_id", reqVO.getOrderId());
        }

        // 可选：按手机号过滤
        if (StringUtils.hasText(reqVO.getPhone())) {
            wrapper.like("phone", reqVO.getPhone());
        }

        // 可选：关键词搜索
        if (StringUtils.hasText(reqVO.getKeyword())) {
            wrapper.and(w -> w
                    .like("phone", reqVO.getKeyword())
                    .or()
                    .like("text", reqVO.getKeyword())
            );
        }

        wrapper.groupBy("phone");
        wrapper.orderByDesc("lastMessageTime");

        List<Map<String, Object>> maps = this.selectMaps(wrapper);
        if (maps == null || maps.isEmpty()) {
            return Collections.emptyList();
        }

        return maps.stream()
                .map(ChatRecordMapper::toChatPhoneStatRespVO)
                .collect(Collectors.toList());
    }






    /**
     * Map 转 ChatPhoneStatRespVO
     *
     * 因为 selectMaps 返回的是 Map，
     * 聚合字段 COUNT、SUM、MAX 的类型在不同数据库驱动下可能不同，
     * 所以这里统一做安全转换。
     */
    static ChatPhoneStatRespVO toChatPhoneStatRespVO(Map<String, Object> map) {
        ChatPhoneStatRespVO vo = new ChatPhoneStatRespVO();
        vo.setPhone(toStringValue(map.get("phone")));
        vo.setTotalMessageCount(toInteger(map.get("totalMessageCount")));
        vo.setUnreadCount(toInteger(map.get("unreadCount")));
        vo.setLastMessageTime(toLocalDateTime(map.get("lastMessageTime")));
        return vo;
    }

    static String toStringValue(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    static Integer toInteger(Object value) {
        if (value == null) {
            return 0;
        }
        if (value instanceof Integer) {
            return (Integer) value;
        }
        if (value instanceof Long) {
            return ((Long) value).intValue();
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        String str = String.valueOf(value);
        if (!StringUtils.hasText(str)) {
            return 0;
        }
        return Integer.parseInt(str);
    }

    static LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof Timestamp) {
            return ((Timestamp) value).toLocalDateTime();
        }
        if (value instanceof Date) {
            return new Timestamp(((Date) value).getTime()).toLocalDateTime();
        }
        return null;
    }



    /**
     * 查询续住聊天上下文（MPJ 联表）
     */
    default LiveOrderContinueStayContextRespVO selectContinueStayChatContext(Long chatId) {
        MPJLambdaWrapper<ChatRecordDO> wrapper = new MPJLambdaWrapper<ChatRecordDO>()
                .selectAs(ChatRecordDO::getId, LiveOrderContinueStayContextRespVO::getChatId)
                .selectAs(ChatRecordDO::getOrderId, LiveOrderContinueStayContextRespVO::getChatOrderId)
                .selectAs(ChatRecordDO::getRequestId, LiveOrderContinueStayContextRespVO::getChatRequestId)
                .selectAs(ChatRecordDO::getStatus, LiveOrderContinueStayContextRespVO::getChatStatus)

                .selectAs(RoomExtensionDO::getId, LiveOrderContinueStayContextRespVO::getWorkOrderId)
                .selectAs(RoomExtensionDO::getOrderId, LiveOrderContinueStayContextRespVO::getWorkOrderOrderId)
                .selectAs(RoomExtensionDO::getRoomId, LiveOrderContinueStayContextRespVO::getWorkOrderRoomId)
                .selectAs(RoomExtensionDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)

                .selectAs(LiveOrderDO::getId, LiveOrderContinueStayContextRespVO::getOrderId)
                .selectAs(LiveOrderDO::getStoreId, LiveOrderContinueStayContextRespVO::getStoreId)
                .selectAs(LiveOrderDO::getRoomId, LiveOrderContinueStayContextRespVO::getRoomId)
                .selectAs(LiveOrderDO::getStatus, LiveOrderContinueStayContextRespVO::getOrderStatus)
                .selectAs(LiveOrderDO::getLiveOutAt, LiveOrderContinueStayContextRespVO::getLiveOutAt)

                .leftJoin(RoomExtensionDO.class, RoomExtensionDO::getId, ChatRecordDO::getRequestId)
                .leftJoin(LiveOrderDO.class, LiveOrderDO::getId, ChatRecordDO::getOrderId)
                .eq(ChatRecordDO::getId, chatId);

        return this.selectJoinOne(LiveOrderContinueStayContextRespVO.class, wrapper);
    }

    /**
     * 将续住相关聊天置为已读/已处理
     */
    default int markContinueStayChatProcessed(Long chatId,
                                              Long orderId,
                                              Long requestId,
                                              String updateBy,
                                              LocalDateTime updateTime) {

        LambdaUpdateWrapper<ChatRecordDO> updateWrapper = Wrappers.lambdaUpdate(ChatRecordDO.class)
                .set(ChatRecordDO::getStatus, 1)
                .set(ChatRecordDO::getUpdater, updateBy)
                .set(ChatRecordDO::getUpdateTime, updateTime)
                .eq(ChatRecordDO::getId, chatId)
                .eq(ChatRecordDO::getOrderId, orderId);

        if (requestId != null) {
            updateWrapper.eq(ChatRecordDO::getRequestId, requestId);
        }

        return this.update(null, updateWrapper);
    }


    default int markContinueStayChatProcessed(Long storeId,
                                              Long chatId,
                                              Long orderId,
                                              Long workOrderId,
                                              String operator,
                                              LocalDateTime now) {

        LambdaUpdateWrapper<ChatRecordDO> wrapper = new LambdaUpdateWrapper<ChatRecordDO>()
                // 下面 set 字段按你表实际字段调整
                .set(ChatRecordDO::getStatus, 1)
                .set(ChatRecordDO::getUpdater, operator)
                .set(ChatRecordDO::getUpdateTime, now)

                // 核心条件：必须带 storeId
                .eq(ChatRecordDO::getId, chatId)
                .eq(ChatRecordDO::getStoreId, storeId)
                .eq(ChatRecordDO::getOrderId, orderId)
                .eq(ChatRecordDO::getDeleted, false);

        if (workOrderId != null) {
            wrapper.eq(ChatRecordDO::getRequestId, workOrderId);
        }

        return update(null, wrapper);
    }

}