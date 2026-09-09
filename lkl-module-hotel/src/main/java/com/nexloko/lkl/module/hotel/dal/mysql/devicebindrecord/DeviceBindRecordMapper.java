package com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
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
     * 统一设备绑定记录分页。
     *
     * <p>注意：这里故意不读取 X-Store-Id。storeIds 由业务层根据当前登录用户授权门店计算，
     * 因此“绑定记录”页面不会因为顶部门店切换而丢失其它有权限门店的数据。</p>
     *
     * <p>关键字通过 JOIN 同时搜索设备、网关、门店、房间和操作人；SELECT 仍只返回 r.*，
     * 展示字段由 Service 单页批量补齐，避免分页 count/结果集因为一对多 JOIN 被放大。</p>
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
}
