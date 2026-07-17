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
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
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

    @Select("<script>" +
            "SELECT " +
            "  cr.phone AS phone, " +
            "  COUNT(*) AS totalMessageCount, " +
            "  COALESCE(SUM(CASE WHEN cr.type = 1 AND cr.status = 0 THEN 1 ELSE 0 END), 0) AS unreadCount, " +
            "  MAX(cr.create_time) AS lastMessageTime, " +
            "  (SELECT text FROM h_chat_record cr2 WHERE cr2.phone = cr.phone AND cr2.store_id = #{storeId} AND cr2.deleted = 0 ORDER BY cr2.create_time DESC LIMIT 1) AS lastMessageText, " +
            "  (SELECT status FROM h_chat_record cr3 WHERE cr3.phone = cr.phone AND cr3.store_id = #{storeId} AND cr3.deleted = 0 ORDER BY cr3.create_time DESC LIMIT 1) AS lastMessageStatus, " +
            "  MAX(lo.id) AS orderId, " +
            "  MAX(lo.code) AS orderCode, " +
            "  MAX(r.id) AS roomId, " +
            "  MAX(r.nickNum) AS roomNo " +
            "FROM h_chat_record cr " +
            "LEFT JOIN h_live_order lo ON cr.order_id = lo.id AND lo.deleted = 0 " +
            "LEFT JOIN h_room r ON lo.room_id = r.id AND r.deleted = 0 " +
            "WHERE cr.deleted = 0 AND cr.store_id = #{storeId} " +
            "  AND cr.phone IS NOT NULL AND cr.phone != '' " +
            "<if test='orderId != null'> AND cr.order_id = #{orderId} </if>" +
            "<if test='phone != null and phone != \"\"'> AND cr.phone LIKE CONCAT('%', #{phone}, '%') </if>" +
            "<if test='keyword != null and keyword != \"\"'> AND (cr.phone LIKE CONCAT('%', #{keyword}, '%') OR cr.text LIKE CONCAT('%', #{keyword}, '%')) </if>" +
            "GROUP BY cr.phone " +
            "ORDER BY lastMessageTime DESC " +
            "LIMIT 100" +
            "</script>")
    List<ChatPhoneStatRespVO> selectPhoneStatWithUnreadNew(@Param("storeId") Long storeId,
                                                           @Param("orderId") Long orderId,
                                                           @Param("phone") String phone,
                                                           @Param("keyword") String keyword);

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



    default List<ChatPhoneStatRespVO> selectPhoneStatWithUnread(ChatSessionReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            return Collections.emptyList();
        }

        List<Map<String, Object>> allMaps = new ArrayList<>();

        // ========== 查询1: 工单类型 (message_type = 1) ==========
        if (reqVO.getMessageType() == null || reqVO.getMessageType() == 1) {
            QueryWrapper<ChatRecordDO> workOrderWrapper = new QueryWrapper<>();
            workOrderWrapper.select(
                    "store_id AS storeId",
                    "order_id AS orderId",
                    "phone AS phone",
                    "request_id AS requestId",
                    "COUNT(*) AS totalMessageCount",
                    "COALESCE(SUM(CASE WHEN type = 1 AND status = 0 THEN 1 ELSE 0 END), 0) AS unreadCount",
                    "COALESCE(SUM(CASE WHEN type = 1 AND status = 0 THEN 1 ELSE 0 END), 0) AS pendingCount",
                    "MAX(create_time) AS lastMessageTime",
                    "(SELECT lo.room_id FROM h_live_order lo WHERE lo.id = h_chat_record.order_id AND lo.store_id = h_chat_record.store_id AND lo.deleted = 0 LIMIT 1) AS roomId",
                    "(SELECT lo.code FROM h_live_order lo WHERE lo.id = h_chat_record.order_id AND lo.store_id = h_chat_record.store_id AND lo.deleted = 0 LIMIT 1) AS orderCode",
                    "(SELECT r.nickNum FROM h_room r WHERE r.id = (SELECT lo2.room_id FROM h_live_order lo2 WHERE lo2.id = h_chat_record.order_id AND lo2.store_id = h_chat_record.store_id AND lo2.deleted = 0 LIMIT 1) AND r.store_id = h_chat_record.store_id AND r.deleted = 0 LIMIT 1) AS nickNum",
                    "(SELECT cr2.text FROM h_chat_record cr2 WHERE cr2.store_id = h_chat_record.store_id AND cr2.order_id = h_chat_record.order_id AND cr2.phone = h_chat_record.phone AND cr2.request_id = h_chat_record.request_id AND cr2.deleted = 0 ORDER BY cr2.create_time DESC, cr2.id DESC LIMIT 1) AS lastText",
                    "(SELECT CASE WHEN cr7.request_id IS NOT NULL THEN (SELECT re.status FROM h_room_extension re WHERE re.id = cr7.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) ELSE cr7.status END FROM h_chat_record cr7 WHERE cr7.store_id = h_chat_record.store_id AND cr7.order_id = h_chat_record.order_id AND cr7.phone = h_chat_record.phone AND cr7.request_id = h_chat_record.request_id AND cr7.deleted = 0 ORDER BY cr7.create_time DESC, cr7.id DESC LIMIT 1) AS lastMessageStatus",
                    "(SELECT cr4.id FROM h_chat_record cr4 WHERE cr4.store_id = h_chat_record.store_id AND cr4.order_id = h_chat_record.order_id AND cr4.phone = h_chat_record.phone AND cr4.request_id = h_chat_record.request_id AND cr4.deleted = 0 ORDER BY cr4.create_time DESC, cr4.id DESC LIMIT 1) AS chatId",
                    "(SELECT cr5.request_id FROM h_chat_record cr5 WHERE cr5.store_id = h_chat_record.store_id AND cr5.order_id = h_chat_record.order_id AND cr5.phone = h_chat_record.phone AND cr5.request_id = h_chat_record.request_id AND cr5.deleted = 0 ORDER BY cr5.create_time DESC, cr5.id DESC LIMIT 1) AS requestId",
                    "(SELECT re.type FROM h_room_extension re WHERE re.id = (SELECT cr6.request_id FROM h_chat_record cr6 WHERE cr6.store_id = h_chat_record.store_id AND cr6.order_id = h_chat_record.order_id AND cr6.phone = h_chat_record.phone AND cr6.request_id = h_chat_record.request_id AND cr6.deleted = 0 ORDER BY cr6.create_time DESC, cr6.id DESC LIMIT 1) AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) AS applyType",
                    "1 AS messageType",
                    "(SELECT re.extendStayTime FROM h_room_extension re WHERE re.id = h_chat_record.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) AS extendStayTime",
                    "(SELECT re.endTime FROM h_room_extension re WHERE re.id = h_chat_record.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) AS endTime",
                    "(SELECT re.remark FROM h_room_extension re WHERE re.id = h_chat_record.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) AS remark",
                    "(SELECT re.status FROM h_room_extension re WHERE re.id = h_chat_record.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) AS workOrderStatus"
            );
            workOrderWrapper.eq("store_id", reqVO.getStoreId());
            workOrderWrapper.eq("message_type", 1);
            workOrderWrapper.isNotNull("order_id");
            workOrderWrapper.isNotNull("phone");
            workOrderWrapper.ne("phone", "");
            workOrderWrapper.isNotNull("request_id");

            if (reqVO.getOrderId() != null) {
                workOrderWrapper.eq("order_id", reqVO.getOrderId());
            }
            if (reqVO.getRoomId() != null) {
                workOrderWrapper.apply("EXISTS (SELECT 1 FROM h_live_order lo_filter WHERE lo_filter.id = h_chat_record.order_id AND lo_filter.store_id = h_chat_record.store_id AND lo_filter.room_id = {0} AND lo_filter.deleted = 0)", reqVO.getRoomId());
            }
            if (StringUtils.hasText(reqVO.getPhone())) {
                workOrderWrapper.like("phone", reqVO.getPhone());
            }
            if (StringUtils.hasText(reqVO.getKeyword())) {
                workOrderWrapper.and(w -> w
                        .like("phone", reqVO.getKeyword())
                        .or()
                        .like("text", reqVO.getKeyword())
                        .or()
                        .like("order_id", reqVO.getKeyword())
                );
            }

            workOrderWrapper.groupBy("store_id", "order_id", "phone", "request_id");

            List<Map<String, Object>> workOrderMaps = this.selectMaps(workOrderWrapper);
            if (workOrderMaps != null && !workOrderMaps.isEmpty()) {
                allMaps.addAll(workOrderMaps);
            }
        }

        // ========== 查询2: 留言类型 (message_type = 0) ==========
        // 留言查询不包含 request_id 相关的字段！
        if (reqVO.getMessageType() == null || reqVO.getMessageType() == 0) {
            QueryWrapper<ChatRecordDO> messageWrapper = new QueryWrapper<>();
            messageWrapper.select(
                    "store_id AS storeId",
                    "order_id AS orderId",
                    "phone AS phone",
                    "NULL AS requestId",
                    "COUNT(*) AS totalMessageCount",
                    "COALESCE(SUM(CASE WHEN type = 1 AND status = 0 THEN 1 ELSE 0 END), 0) AS unreadCount",
                    "COALESCE(SUM(CASE WHEN type = 1 AND status = 0 THEN 1 ELSE 0 END), 0) AS pendingCount",
                    "MAX(create_time) AS lastMessageTime",
                    "(SELECT lo.room_id FROM h_live_order lo WHERE lo.id = h_chat_record.order_id AND lo.store_id = h_chat_record.store_id AND lo.deleted = 0 LIMIT 1) AS roomId",
                    "(SELECT lo.code FROM h_live_order lo WHERE lo.id = h_chat_record.order_id AND lo.store_id = h_chat_record.store_id AND lo.deleted = 0 LIMIT 1) AS orderCode",
                    "(SELECT r.nickNum FROM h_room r WHERE r.id = (SELECT lo2.room_id FROM h_live_order lo2 WHERE lo2.id = h_chat_record.order_id AND lo2.store_id = h_chat_record.store_id AND lo2.deleted = 0 LIMIT 1) AND r.store_id = h_chat_record.store_id AND r.deleted = 0 LIMIT 1) AS nickNum",
                    "(SELECT cr2.text FROM h_chat_record cr2 WHERE cr2.store_id = h_chat_record.store_id AND cr2.order_id = h_chat_record.order_id AND cr2.phone = h_chat_record.phone AND cr2.deleted = 0 ORDER BY cr2.create_time DESC, cr2.id DESC LIMIT 1) AS lastText",
                    "(SELECT CASE WHEN cr7.request_id IS NOT NULL THEN (SELECT re.status FROM h_room_extension re WHERE re.id = cr7.request_id AND re.store_id = h_chat_record.store_id AND re.deleted = 0 LIMIT 1) ELSE cr7.status END FROM h_chat_record cr7 WHERE cr7.store_id = h_chat_record.store_id AND cr7.order_id = h_chat_record.order_id AND cr7.phone = h_chat_record.phone AND cr7.deleted = 0 ORDER BY cr7.create_time DESC, cr7.id DESC LIMIT 1) AS lastMessageStatus",
                    "(SELECT cr4.id FROM h_chat_record cr4 WHERE cr4.store_id = h_chat_record.store_id AND cr4.order_id = h_chat_record.order_id AND cr4.phone = h_chat_record.phone AND cr4.deleted = 0 ORDER BY cr4.create_time DESC, cr4.id DESC LIMIT 1) AS chatId",
                    "NULL AS requestId",
                    "NULL AS applyType",
                    "0 AS messageType",
                    "NULL AS extendStayTime",
                    "NULL AS endTime",
                    "NULL AS remark",
                    "NULL AS workOrderStatus"
            );
            messageWrapper.eq("store_id", reqVO.getStoreId());
            messageWrapper.eq("message_type", 0);
            messageWrapper.isNotNull("order_id");
            messageWrapper.isNotNull("phone");
            messageWrapper.ne("phone", "");

            if (reqVO.getOrderId() != null) {
                messageWrapper.eq("order_id", reqVO.getOrderId());
            }
            if (reqVO.getRoomId() != null) {
                messageWrapper.apply("EXISTS (SELECT 1 FROM h_live_order lo_filter WHERE lo_filter.id = h_chat_record.order_id AND lo_filter.store_id = h_chat_record.store_id AND lo_filter.room_id = {0} AND lo_filter.deleted = 0)", reqVO.getRoomId());
            }
            if (StringUtils.hasText(reqVO.getPhone())) {
                messageWrapper.like("phone", reqVO.getPhone());
            }
            if (StringUtils.hasText(reqVO.getKeyword())) {
                messageWrapper.and(w -> w
                        .like("phone", reqVO.getKeyword())
                        .or()
                        .like("text", reqVO.getKeyword())
                        .or()
                        .like("order_id", reqVO.getKeyword())
                );
            }

            messageWrapper.groupBy("store_id", "order_id", "phone");

            List<Map<String, Object>> messageMaps = this.selectMaps(messageWrapper);
            if (messageMaps != null && !messageMaps.isEmpty()) {
                allMaps.addAll(messageMaps);
            }
        }

        if (allMaps.isEmpty()) {
            return Collections.emptyList();
        }

        allMaps.sort((a, b) -> {
            Object timeA = a.get("lastMessageTime");
            Object timeB = b.get("lastMessageTime");
            if (timeA == null && timeB == null) return 0;
            if (timeA == null) return 1;
            if (timeB == null) return -1;
            return ((Comparable) timeB).compareTo(timeA);
        });

        return allMaps.stream()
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
        vo.setStoreId(toLong(map.get("storeId")));
        vo.setOrderId(toLong(map.get("orderId")));
        vo.setRoomId(toLong(map.get("roomId")));
        vo.setOrderCode(toStringValue(map.get("orderCode")));
        vo.setNickNum(toStringValue(map.get("nickNum")));
        vo.setPhone(toStringValue(map.get("phone")));
        vo.setTotalMessageCount(toInteger(map.get("totalMessageCount")));
        Integer unreadCount = toInteger(firstPresent(map, "unreadCount", "unread_count", "UNREADCOUNT"));
        vo.setUnreadCount(unreadCount);
        vo.setPendingCount(toInteger(firstPresent(map, "pendingCount", "pending_count", "PENDINGCOUNT", "unreadCount", "unread_count", "UNREADCOUNT")));
        vo.setLastMessageTime(toLocalDateTime(map.get("lastMessageTime")));
        vo.setRoomNo(toStringValue(map.get("roomNo")));
        vo.setOrderCode(toStringValue(map.get("orderCode")));
        vo.setLastMessageText(toStringValue(map.get("lastMessageText")));
        vo.setLastMessageStatus(toInteger(map.get("lastMessageStatus")));
        vo.setOrderId(toLong(map.get("orderId")));
        vo.setRoomId(toLong(map.get("roomId")));
        vo.setLastText(toStringValue(map.get("lastText")));
        vo.setChatId(toLong(map.get("chatId")));
        vo.setRequestId(toLong(map.get("requestId")));
        vo.setApplyType(toInteger(map.get("applyType")));
        vo.setMessageType(toInteger(map.get("messageType")));
        // ========== 新增的续住信息映射 ==========
        vo.setExtendStayTime(toLocalDateTime(map.get("extendStayTime")));
        vo.setEndTime(toLocalDateTime(map.get("endTime")));
        vo.setRemark(toStringValue(map.get("remark")));
        vo.setWorkOrderStatus(toInteger(map.get("workOrderStatus")));


        return vo;
    }

    static Object firstPresent(Map<String, Object> map, String... keys) {
        if (map == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            if (map.containsKey(key)) {
                return map.get(key);
            }
        }
        return null;
    }

    static Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String str = String.valueOf(value);
        if (!StringUtils.hasText(str)) {
            return null;
        }
        return Long.parseLong(str);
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