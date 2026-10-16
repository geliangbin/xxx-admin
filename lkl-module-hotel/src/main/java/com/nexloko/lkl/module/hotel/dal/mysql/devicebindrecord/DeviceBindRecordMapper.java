package com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordHistoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 设备绑定历史记录 Mapper。
 */
@Mapper
public interface DeviceBindRecordMapper extends BaseMapperX<DeviceBindRecordDO> {

    /**
     * 统一设备绑定动作分页（原始动作级接口，保留给兼容/导出使用）。
     */
    @Select({
            "<script>",
            "SELECT r.* ",
            "FROM h_device_bind_record r ",
            "LEFT JOIN h_device d ON d.id = r.device_id ",
            "LEFT JOIN h_device g ON g.id = r.gateway_device_id ",
            "LEFT JOIN h_store old_store ON old_store.id = r.old_store_id ",
            "LEFT JOIN h_store new_store ON new_store.id = r.new_store_id ",
            "LEFT JOIN h_room old_room ON old_room.id = r.old_room_id ",
            "LEFT JOIN h_room new_room ON new_room.id = r.new_room_id ",
            "WHERE r.deleted = 0 ",
            "AND (",
            "  <choose>",
            "    <when test='storeId != null'>",
            "      r.old_store_id = #{storeId} OR r.new_store_id = #{storeId}",
            "    </when>",
            "    <otherwise>",
            "      <choose>",
            "        <when test='storeIds != null and storeIds.size() > 0'>",
            "          r.old_store_id IN ",
            "          <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "          OR r.new_store_id IN ",
            "          <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "        </when>",
            "        <otherwise>1 = 0</otherwise>",
            "      </choose>",
            "    </otherwise>",
            "  </choose>",
            ") ",
            "<if test='req.deviceId != null'> AND r.device_id = #{req.deviceId} </if>",
            "<if test='req.deviceMac != null and req.deviceMac != &quot;&quot;'> AND r.device_mac = #{req.deviceMac} </if>",
            "<if test='req.deviceType != null'> AND r.device_type = #{req.deviceType} </if>",
            "<if test='req.productName != null and req.productName != &quot;&quot;'> AND r.product_name LIKE CONCAT('%', #{req.productName}, '%') </if>",
            "<if test='req.actionType != null'> AND r.action_type = #{req.actionType} </if>",
            "<if test='req.relationType != null and req.relationType != &quot;&quot;'> AND r.relation_type = #{req.relationType} </if>",
            "<if test='req.oldStoreId != null'> AND r.old_store_id = #{req.oldStoreId} </if>",
            "<if test='req.oldRoomId != null'> AND r.old_room_id = #{req.oldRoomId} </if>",
            "<if test='req.newStoreId != null'> AND r.new_store_id = #{req.newStoreId} </if>",
            "<if test='req.newRoomId != null'> AND r.new_room_id = #{req.newRoomId} </if>",
            "<if test='req.bindRole != null and req.bindRole != &quot;&quot;'> AND r.bind_role = #{req.bindRole} </if>",
            "<if test='req.gatewayDeviceId != null'> AND r.gateway_device_id = #{req.gatewayDeviceId} </if>",
            "<if test='req.gatewayMac != null and req.gatewayMac != &quot;&quot;'> AND r.gateway_mac = #{req.gatewayMac} </if>",
            "<if test='req.bindSource != null'> AND r.bind_source = #{req.bindSource} </if>",
            "<if test='req.controlChannel != null and req.controlChannel != &quot;&quot;'> AND r.control_channel = #{req.controlChannel} </if>",
            "<if test='req.operatorId != null'> AND r.operator_id = #{req.operatorId} </if>",
            "<if test='req.operatorName != null and req.operatorName != &quot;&quot;'> AND r.operator_name LIKE CONCAT('%', #{req.operatorName}, '%') </if>",
            "<if test='beginTime != null'> AND r.create_time &gt;= #{beginTime} </if>",
            "<if test='endTime != null'> AND r.create_time &lt;= #{endTime} </if>",
            "<if test='keyword != null and keyword != &quot;&quot;'>",
            " AND (",
            "      r.device_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR d.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.product_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.gateway_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR g.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR (r.old_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (old_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR (r.new_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (new_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR r.operator_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.operator_phone LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.remark LIKE CONCAT('%', #{keyword}, '%')",
            " )",
            "</if>",
            "ORDER BY r.create_time DESC, r.id DESC",
            "</script>"
    })
    IPage<DeviceBindRecordDO> selectAuditPage(
            IPage<DeviceBindRecordDO> page,
            @Param("req") DeviceBindRecordPageReqVO req,
            @Param("storeId") Long storeId,
            @Param("storeIds") List<Long> storeIds,
            @Param("keyword") String keyword,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 统计设备级汇总数量：同一个标准化 MAC 只算一台设备。
     * 无 MAC 的极端历史数据使用 device_id 兜底，避免被错误合并。
     */
    @Select({
            "<script>",
            "SELECT COUNT(DISTINCT ",
            "  CASE WHEN r.device_mac IS NOT NULL AND TRIM(r.device_mac) != '' ",
            "       THEN r.device_mac ",
            "       ELSE CONCAT('ID:', r.device_id) END", 
            ") ",
            "FROM h_device_bind_record r ",
            "LEFT JOIN h_device d ON d.id = r.device_id ",
            "LEFT JOIN h_store old_store ON old_store.id = r.old_store_id ",
            "LEFT JOIN h_store new_store ON new_store.id = r.new_store_id ",
            "LEFT JOIN h_room old_room ON old_room.id = r.old_room_id ",
            "LEFT JOIN h_room new_room ON new_room.id = r.new_room_id ",
            "WHERE r.deleted = 0 ",
            "AND UPPER(COALESCE(r.relation_type, 'ROOM')) = 'ROOM' ",
            "AND (",
            "  <choose>",
            "    <when test='storeId != null'> r.old_store_id = #{storeId} OR r.new_store_id = #{storeId} </when>",
            "    <otherwise>",
            "      r.old_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "      OR r.new_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "    </otherwise>",
            "  </choose>",
            ") ",
            "<if test='req.deviceType != null'> AND r.device_type = #{req.deviceType} </if>",
            "<if test='req.actionType != null'> AND r.action_type = #{req.actionType} </if>",
            "<if test='beginTime != null'> AND r.create_time &gt;= #{beginTime} </if>",
            "<if test='endTime != null'> AND r.create_time &lt;= #{endTime} </if>",
            "<if test='keyword != null and keyword != &quot;&quot;'>",
            " AND (",
            "      r.device_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR d.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.product_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR (r.old_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (old_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR (r.new_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (new_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR r.operator_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.operator_phone LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.remark LIKE CONCAT('%', #{keyword}, '%')",
            " )",
            "</if>",
            "</script>"
    })
    Long countDeviceSummary(
            @Param("req") DeviceBindRecordPageReqVO req,
            @Param("storeId") Long storeId,
            @Param("storeIds") List<Long> storeIds,
            @Param("keyword") String keyword,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime);

    /**
     * 设备流转汇总分页。只聚合 ROOM 归属变更，再按标准化 MAC 聚合；外层永远一台设备一行。
     */
    @Select({
            "<script>",
            "SELECT ",
            "  MAX(r.id) AS latestRecordId, ",
            "  CASE WHEN r.device_mac IS NOT NULL AND TRIM(r.device_mac) != '' ",
            "       THEN r.device_mac ",
            "       ELSE CONCAT('ID:', r.device_id) END AS deviceKey, ",
            "  COUNT(1) AS actionCount, ",
            "  COUNT(1) AS roomActionCount, ",
            "  0 AS gatewayActionCount, ",
            "  MIN(r.create_time) AS firstActionTime, ",
            "  MAX(r.create_time) AS lastActionTime ",
            "FROM h_device_bind_record r ",
            "LEFT JOIN h_device d ON d.id = r.device_id ",
            "LEFT JOIN h_store old_store ON old_store.id = r.old_store_id ",
            "LEFT JOIN h_store new_store ON new_store.id = r.new_store_id ",
            "LEFT JOIN h_room old_room ON old_room.id = r.old_room_id ",
            "LEFT JOIN h_room new_room ON new_room.id = r.new_room_id ",
            "WHERE r.deleted = 0 ",
            "AND UPPER(COALESCE(r.relation_type, 'ROOM')) = 'ROOM' ",
            "AND (",
            "  <choose>",
            "    <when test='storeId != null'> r.old_store_id = #{storeId} OR r.new_store_id = #{storeId} </when>",
            "    <otherwise>",
            "      r.old_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "      OR r.new_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "    </otherwise>",
            "  </choose>",
            ") ",
            "<if test='req.deviceType != null'> AND r.device_type = #{req.deviceType} </if>",
            "<if test='req.actionType != null'> AND r.action_type = #{req.actionType} </if>",
            "<if test='beginTime != null'> AND r.create_time &gt;= #{beginTime} </if>",
            "<if test='endTime != null'> AND r.create_time &lt;= #{endTime} </if>",
            "<if test='keyword != null and keyword != &quot;&quot;'>",
            " AND (",
            "      r.device_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR d.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.product_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR (r.old_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (old_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR old_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR (r.new_store_id IN ",
            "       <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "       AND (new_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "         OR new_room.nickNum LIKE CONCAT('%', #{keyword}, '%')))",
            "   OR r.operator_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.operator_phone LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.remark LIKE CONCAT('%', #{keyword}, '%')",
            " )",
            "</if>",
            "GROUP BY CASE WHEN r.device_mac IS NOT NULL AND TRIM(r.device_mac) != '' ",
            "         THEN r.device_mac ",
            "         ELSE CONCAT('ID:', r.device_id) END ",
            "ORDER BY MAX(r.create_time) DESC, MAX(r.id) DESC ",
            "LIMIT #{offset}, #{pageSize}",
            "</script>"
    })
    List<DeviceBindRecordSummaryRespVO> selectDeviceSummaryPage(
            @Param("req") DeviceBindRecordPageReqVO req,
            @Param("storeId") Long storeId,
            @Param("storeIds") List<Long> storeIds,
            @Param("keyword") String keyword,
            @Param("beginTime") LocalDateTime beginTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("offset") long offset,
            @Param("pageSize") int pageSize);

    /** 单个设备（按 MAC 硬身份）的门店/房间流转动作，仅查询 ROOM，仍按授权门店做数据隔离。 */
    @Select({
            "<script>",
            "SELECT r.* FROM h_device_bind_record r ",
            "WHERE r.deleted = 0 ",
            "AND UPPER(COALESCE(r.relation_type, 'ROOM')) = 'ROOM' ",
            "AND (",
            "  r.old_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "  OR r.new_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            ") ",
            "AND (",
            "  <choose>",
            "    <when test='deviceMac != null and deviceMac != &quot;&quot; and deviceId != null'>",
            "      r.device_mac = #{deviceMac} OR r.device_id = #{deviceId}",
            "    </when>",
            "    <when test='deviceMac != null and deviceMac != &quot;&quot;'> r.device_mac = #{deviceMac} </when>",
            "    <otherwise> r.device_id = #{deviceId} </otherwise>",
            "  </choose>",
            ") ",
            "ORDER BY r.create_time DESC, r.id DESC",
            "</script>"
    })
    IPage<DeviceBindRecordDO> selectDeviceHistoryPage(
            IPage<DeviceBindRecordDO> page,
            @Param("deviceId") Long deviceId,
            @Param("deviceMac") String deviceMac,
            @Param("storeIds") List<Long> storeIds);

    /**
     * 网关作为父节点时的拓扑动作：返回该网关下各子设备的绑定/解绑/换绑历史。
     *
     * <p>current_bind_status 由当前有效拓扑表实时计算，不依赖历史动作本身：
     * 同一子设备即使历史上发生过多次绑定/解绑，只要当前仍有有效拓扑，整组历史都归入“当前已绑定”；
     * 当前无有效拓扑则归入“历史已解绑”。默认按当前已绑定优先、再按最新操作时间倒序。</p>
     */
    @Select({
            "<script>",
            "SELECT r.*, ",
            "  CASE WHEN EXISTS (",
            "    SELECT 1 FROM h_self_iot_gateway_topology t ",
            "    WHERE t.deleted = 0 ",
            "      AND ((r.gateway_device_id IS NOT NULL AND t.gateway_device_id = r.gateway_device_id) ",
            "        OR (r.gateway_mac IS NOT NULL AND r.gateway_mac != '' AND t.gateway_mac = r.gateway_mac)) ",
            "      AND ((r.device_id IS NOT NULL AND t.child_device_id = r.device_id) ",
            "        OR (r.device_mac IS NOT NULL AND r.device_mac != '' AND t.child_mac = r.device_mac)) ",
            "  ) THEN 1 ELSE 0 END AS current_bind_status ",
            "FROM h_device_bind_record r ",
            "LEFT JOIN h_device d ON d.id = r.device_id ",
            "LEFT JOIN h_store old_store ON old_store.id = r.old_store_id ",
            "LEFT JOIN h_store new_store ON new_store.id = r.new_store_id ",
            "LEFT JOIN h_room old_room ON old_room.id = r.old_room_id ",
            "LEFT JOIN h_room new_room ON new_room.id = r.new_room_id ",
            "WHERE r.deleted = 0 AND UPPER(COALESCE(r.relation_type, 'ROOM')) = 'GATEWAY' ",
            "AND (",
            "  r.old_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            "  OR r.new_store_id IN <foreach collection='storeIds' item='sid' open='(' separator=',' close=')'>#{sid}</foreach>",
            ") ",
            "AND (",
            "  <choose>",
            "    <when test='gatewayMac != null and gatewayMac != &quot;&quot; and gatewayDeviceId != null'>",
            "      r.gateway_mac = #{gatewayMac} OR r.gateway_device_id = #{gatewayDeviceId}",
            "    </when>",
            "    <when test='gatewayMac != null and gatewayMac != &quot;&quot;'> r.gateway_mac = #{gatewayMac} </when>",
            "    <otherwise> r.gateway_device_id = #{gatewayDeviceId} </otherwise>",
            "  </choose>",
            ") ",
            "<if test='req.actionType != null'> AND r.action_type = #{req.actionType} </if>",
            "<if test='req.deviceType != null'> AND r.device_type = #{req.deviceType} </if>",
            "<if test='keyword != null and keyword != &quot;&quot;'>",
            " AND (",
            "      r.device_mac LIKE CONCAT('%', #{keyword}, '%')",
            "   OR d.device_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.product_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR old_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR new_store.name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR old_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR old_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "   OR old_room.nickNum LIKE CONCAT('%', #{keyword}, '%')",
            "   OR new_room.name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR new_room.num LIKE CONCAT('%', #{keyword}, '%')",
            "   OR new_room.nickNum LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.operator_name LIKE CONCAT('%', #{keyword}, '%')",
            "   OR r.remark LIKE CONCAT('%', #{keyword}, '%')",
            " )",
            "</if>",
            "<if test='req.currentBindStatus != null'>",
            " AND (CASE WHEN EXISTS (",
            "    SELECT 1 FROM h_self_iot_gateway_topology t2 ",
            "    WHERE t2.deleted = 0 ",
            "      AND ((r.gateway_device_id IS NOT NULL AND t2.gateway_device_id = r.gateway_device_id) ",
            "        OR (r.gateway_mac IS NOT NULL AND r.gateway_mac != '' AND t2.gateway_mac = r.gateway_mac)) ",
            "      AND ((r.device_id IS NOT NULL AND t2.child_device_id = r.device_id) ",
            "        OR (r.device_mac IS NOT NULL AND r.device_mac != '' AND t2.child_mac = r.device_mac)) ",
            "  ) THEN 1 ELSE 0 END) = #{req.currentBindStatus}",
            "</if>",
            "ORDER BY current_bind_status DESC, r.create_time DESC, r.id DESC",
            "</script>"
    })
    IPage<DeviceBindRecordDO> selectGatewayTopologyHistoryPage(
            IPage<DeviceBindRecordDO> page,
            @Param("req") DeviceBindRecordHistoryPageReqVO req,
            @Param("gatewayDeviceId") Long gatewayDeviceId,
            @Param("gatewayMac") String gatewayMac,
            @Param("storeIds") List<Long> storeIds,
            @Param("keyword") String keyword);

}
