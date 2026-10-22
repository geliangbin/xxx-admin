package com.nexloko.lkl.module.hotel.dal.mysql.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天记录和独立消息的统一台账。
 * 两类消息独立存储，通过 UNION ALL 组合，先过滤后分页，不在 Java 内存合并。
 * COUNT 和列表复用相同的过滤 SQL，保证列表与总数口径一致。
 */
@Mapper
public interface DashboardMessageMapper {
    String CHAT_FILTER =
            " FROM h_chat_record cr " +
            " LEFT JOIN h_live_order lo ON lo.id = cr.order_id AND lo.store_id = #{storeId} AND lo.deleted = 0 " +
            " LEFT JOIN h_room r ON r.id = lo.room_id AND r.store_id = #{storeId} AND r.deleted = 0 " +
            " WHERE cr.store_id = #{storeId} AND cr.deleted = 0 " +
            " AND (cr.message_type IS NULL OR cr.message_type IN (0,2,3)) " +
            " <if test='senderType != null'> AND cr.type = #{senderType} </if> " +
            " <if test='source != null'> AND #{source} = 'CHAT_RECORD' </if> " +
            " <if test='status != null'> AND cr.status = #{status} </if> " +
            " <if test='keyword != null'> AND cr.text LIKE CONCAT('%', #{keyword}, '%') </if> " +
            " <if test='orderCode != null'> AND lo.code LIKE CONCAT('%', #{orderCode}, '%') </if> " +
            " <if test='roomNo != null'> AND (r.nickNum LIKE CONCAT('%', #{roomNo}, '%') OR r.num LIKE CONCAT('%', #{roomNo}, '%')) </if> " +
            " <if test='recordId != null'> AND cr.id = #{recordId} </if> " +
            " <if test='beginTime != null'> AND cr.create_time &gt;= #{beginTime} </if> " +
            " <if test='endTime != null'> AND cr.create_time &lt; #{endTime} </if> ";

    String MESSAGE_FILTER =
            " FROM h_message m " +
            " LEFT JOIN h_live_order lo ON lo.id = m.order_id AND lo.store_id = #{storeId} AND lo.deleted = 0 " +
            " LEFT JOIN h_room r ON r.id = lo.room_id AND r.store_id = #{storeId} AND r.deleted = 0 " +
            " WHERE m.store_id = #{storeId} AND m.deleted = 0 " +
            " <if test='senderType != null'> AND 1 = 0 </if> " +
            " <if test='source != null'> AND #{source} = 'MESSAGE' </if> " +
            " <if test='status != null'> AND m.status = #{status} </if> " +
            " <if test='keyword != null'> AND (m.title LIKE CONCAT('%', #{keyword}, '%') OR m.content LIKE CONCAT('%', #{keyword}, '%')) </if> " +
            " <if test='orderCode != null'> AND lo.code LIKE CONCAT('%', #{orderCode}, '%') </if> " +
            " <if test='roomNo != null'> AND (r.nickNum LIKE CONCAT('%', #{roomNo}, '%') OR r.num LIKE CONCAT('%', #{roomNo}, '%')) </if> " +
            " <if test='recordId != null'> AND m.id = #{recordId} </if> " +
            " <if test='beginTime != null'> AND m.create_time &gt;= #{beginTime} </if> " +
            " <if test='endTime != null'> AND m.create_time &lt; #{endTime} </if> ";

    /** 兼容原有首页“未读/全部”详情，不改变调用方签名。 */
    default long countMessages(Long storeId, boolean unreadOnly, String keyword) {
        return countMessagesFiltered(storeId, unreadOnly ? 0 : null, "CHAT_RECORD", keyword,
                null, null, null, null, null, 1);
    }

    /** 兼容原有首页聊天详情查询。 */
    default List<DashboardDetailsRespVO.ItemVO> selectMessages(Long storeId, boolean unreadOnly,
                                                                 String keyword, long offset, int limit) {
        return selectMessagesFiltered(storeId, unreadOnly ? 0 : null, "CHAT_RECORD", keyword,
                null, null, null, null, null, 1, offset, limit);
    }

    @Select("<script> SELECT (SELECT COUNT(*) " + CHAT_FILTER + ") + (SELECT COUNT(*) " + MESSAGE_FILTER + ") </script>")
    long countMessagesFiltered(
            @Param("storeId") Long storeId, @Param("status") Integer status,
            @Param("source") String source, @Param("keyword") String keyword,
            @Param("orderCode") String orderCode, @Param("roomNo") String roomNo,
            @Param("recordId") Long recordId, @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("senderType") Integer senderType);

    @Select("<script> " +
            " SELECT result.id, result.roomId, result.roomNo, result.orderId, result.orderCode, " +
            " result.title, result.description, result.status, result.occurredAt, result.source FROM ( " +
            " SELECT cr.id AS id, lo.room_id AS roomId, COALESCE(NULLIF(r.nickNum, ''), r.num) AS roomNo, " +
            " cr.order_id AS orderId, lo.code AS orderCode, '聊天记录' AS title, " +
            " COALESCE(NULLIF(cr.text, ''), '无文字消息') AS description, " +
            " CASE cr.status WHEN 0 THEN '未读' WHEN 1 THEN '已读' ELSE '已拒绝' END AS status, " +
            " cr.create_time AS occurredAt, 'CHAT_RECORD' AS source " + CHAT_FILTER +
            " UNION ALL " +
            " SELECT m.id AS id, lo.room_id AS roomId, COALESCE(NULLIF(r.nickNum, ''), r.num) AS roomNo, " +
            " m.order_id AS orderId, lo.code AS orderCode, " +
            " COALESCE(NULLIF(m.title, ''), '客需消息') AS title, COALESCE(NULLIF(m.content, ''), '无文字消息') AS description, " +
            " CASE m.status WHEN 0 THEN '未读' WHEN 1 THEN '已读' ELSE '其他' END AS status, " +
            " m.create_time AS occurredAt, 'MESSAGE' AS source " + MESSAGE_FILTER +
            " ) result ORDER BY result.occurredAt DESC, result.id DESC, result.source DESC " +
            " LIMIT #{limit} OFFSET #{offset} </script>")
    @Results({
            @Result(property = "id", column = "id"),
            @Result(property = "roomId", column = "roomId"),
            @Result(property = "roomNo", column = "roomNo"),
            @Result(property = "orderId", column = "orderId"),
            @Result(property = "orderCode", column = "orderCode"),
            @Result(property = "title", column = "title"),
            @Result(property = "description", column = "description"),
            @Result(property = "status", column = "status"),
            @Result(property = "occurredAt", column = "occurredAt"),
            @Result(property = "source", column = "source")
    })
    List<DashboardDetailsRespVO.ItemVO> selectMessagesFiltered(
            @Param("storeId") Long storeId, @Param("status") Integer status,
            @Param("source") String source, @Param("keyword") String keyword,
            @Param("orderCode") String orderCode, @Param("roomNo") String roomNo,
            @Param("recordId") Long recordId, @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("senderType") Integer senderType,
            @Param("offset") long offset, @Param("limit") int limit);
}
