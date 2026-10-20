package com.nexloko.lkl.module.hotel.dal.mysql.dashboard;

import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Result;
import org.apache.ibatis.annotations.Results;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** Store-scoped SQL pagination over chat and guest request messages. */
@Mapper
public interface DashboardMessageMapper {
    @Select("<script>" +
            "SELECT (SELECT COUNT(*) FROM h_chat_record WHERE store_id = #{storeId} AND deleted = 0 " +
            "<if test='unreadOnly'> AND status = 0 </if> " +
            "<if test='keyword != null'> AND text LIKE CONCAT('%', #{keyword}, '%') </if>) + " +
            "(SELECT COUNT(*) FROM h_message WHERE store_id = #{storeId} AND deleted = 0 " +
            "<if test='unreadOnly'> AND status = 0 </if> " +
            "<if test='keyword != null'> AND (title LIKE CONCAT('%', #{keyword}, '%') OR content LIKE CONCAT('%', #{keyword}, '%')) </if>)" +
            "</script>")
    long countMessages(@Param("storeId") Long storeId, @Param("unreadOnly") boolean unreadOnly,
                       @Param("keyword") String keyword);

    @Select("<script>" +
            "SELECT c.id, c.roomId, c.orderId, c.title, c.description, c.status, c.occurredAt, c.source " +
            "FROM (" +
            " SELECT cr.id AS id, lo.room_id AS roomId, cr.order_id AS orderId, " +
            " '聊天记录' AS title, COALESCE(NULLIF(cr.text, ''), '无文字消息') AS description, " +
            " CASE cr.status WHEN 0 THEN '未读' WHEN 1 THEN '已读' ELSE '已拒绝' END AS status, " +
            " cr.create_time AS occurredAt, 'CHAT_RECORD' AS source " +
            " FROM h_chat_record cr LEFT JOIN h_live_order lo ON lo.id = cr.order_id AND lo.store_id = #{storeId} AND lo.deleted = 0 " +
            " WHERE cr.store_id = #{storeId} AND cr.deleted = 0 " +
            " <if test='unreadOnly'> AND cr.status = 0 </if> " +
            " <if test='keyword != null'> AND cr.text LIKE CONCAT('%', #{keyword}, '%') </if> " +
            " UNION ALL " +
            " SELECT m.id AS id, lo.room_id AS roomId, m.order_id AS orderId, " +
            " COALESCE(NULLIF(m.title, ''), '客需消息') AS title, COALESCE(NULLIF(m.content, ''), '无文字消息') AS description, " +
            " CASE m.status WHEN 0 THEN '未读' WHEN 1 THEN '已读' ELSE '其他' END AS status, " +
            " m.create_time AS occurredAt, 'MESSAGE' AS source " +
            " FROM h_message m LEFT JOIN h_live_order lo ON lo.id = m.order_id AND lo.store_id = #{storeId} AND lo.deleted = 0 " +
            " WHERE m.store_id = #{storeId} AND m.deleted = 0 " +
            " <if test='unreadOnly'> AND m.status = 0 </if> " +
            " <if test='keyword != null'> AND (m.title LIKE CONCAT('%', #{keyword}, '%') OR m.content LIKE CONCAT('%', #{keyword}, '%')) </if> " +
            ") c ORDER BY c.occurredAt DESC, c.id DESC, c.source DESC LIMIT #{limit} OFFSET #{offset}" +
            "</script>")
    @Results({
            @Result(property = "id", column = "id"),
            @Result(property = "roomId", column = "roomId"),
            @Result(property = "orderId", column = "orderId"),
            @Result(property = "title", column = "title"),
            @Result(property = "description", column = "description"),
            @Result(property = "status", column = "status"),
            @Result(property = "occurredAt", column = "occurredAt"),
            @Result(property = "source", column = "source")
    })
    List<DashboardDetailsRespVO.ItemVO> selectMessages(
            @Param("storeId") Long storeId, @Param("unreadOnly") boolean unreadOnly,
            @Param("keyword") String keyword, @Param("offset") long offset, @Param("limit") int limit);
}
