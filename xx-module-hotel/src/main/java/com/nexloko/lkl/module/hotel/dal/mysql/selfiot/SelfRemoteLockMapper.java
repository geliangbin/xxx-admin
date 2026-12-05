package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockView;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

/** 本查询不能从调试F004关系、网关广播或翼数同步表推断自有正式拓扑。 */
@Mapper
public interface SelfRemoteLockMapper {
    @Select("SELECT t.store_id AS storeId, lb.room_id AS roomId, " +
            "t.gateway_device_id AS gatewayDeviceId, t.child_device_id AS lockDeviceId, " +
            "lb.id AS lockBindId, t.gateway_mac AS gatewayMac, t.child_mac AS lockMac, " +
            "gw.device_name AS gatewayName, lk.device_name AS lockName, " +
            "COALESCE(t.direct_connect_status,t.online_status,0) AS lockOnline, " +
            "t.last_seen_time AS lockLastSeenTime, t.configured_flag AS configuredFlag, " +
            "t.link_mode AS linkMode " +
            "FROM h_self_iot_gateway_topology t " +
            "JOIN h_room_device_bind lb ON lb.device_id=t.child_device_id " +
            "  AND lb.store_id=#{storeId} AND lb.room_id=#{roomId} AND lb.deleted=0 " +
            "  AND lb.device_type=1 AND lb.bind_source=1 AND lb.control_channel IN ('SELF_GATEWAY','MANUAL') " +
            "JOIN h_room_device_bind gb ON gb.device_id=t.gateway_device_id " +
            "  AND gb.store_id=#{storeId} AND gb.room_id=#{roomId} AND gb.deleted=0 " +
            "  AND gb.device_type=7 AND gb.bind_source=1 AND gb.control_channel IN ('SELF_GATEWAY','MANUAL') " +
            "JOIN h_device gw ON gw.id=t.gateway_device_id AND gw.deleted=0 AND gw.device_type=7 " +
            "JOIN h_device lk ON lk.id=t.child_device_id AND lk.deleted=0 AND lk.device_type=1 " +
            "WHERE t.deleted=0 AND t.store_id=#{storeId} " +
            " AND t.configured_flag=1 AND t.link_mode='BLE_DIRECT' " +
            " AND UPPER(REPLACE(t.gateway_mac, ':',''))=UPPER(REPLACE(gw.device_mac,':','')) " +
            " AND UPPER(REPLACE(t.child_mac, ':',''))=UPPER(REPLACE(lk.device_mac,':',''))")
    List<SelfRemoteLockView> selectRoomCandidates(@Param("storeId") Long storeId,
                                                    @Param("roomId") Long roomId);

    /** 目标门锁专用 SQL：在数据库中先收敛到目标设备，保留全结果用于检测重复拓扑。 */
    @Select("SELECT t.store_id AS storeId, lb.room_id AS roomId, " +
            "t.gateway_device_id AS gatewayDeviceId, t.child_device_id AS lockDeviceId, " +
            "lb.id AS lockBindId, t.gateway_mac AS gatewayMac, t.child_mac AS lockMac, " +
            "gw.device_name AS gatewayName, lk.device_name AS lockName, " +
            "COALESCE(t.direct_connect_status,t.online_status,0) AS lockOnline, " +
            "t.last_seen_time AS lockLastSeenTime, t.configured_flag AS configuredFlag, " +
            "t.link_mode AS linkMode " +
            "FROM h_self_iot_gateway_topology t " +
            "JOIN h_room_device_bind lb ON lb.device_id=t.child_device_id " +
            "  AND lb.store_id=#{storeId} AND lb.room_id=#{roomId} AND lb.deleted=0 " +
            "  AND lb.device_type=1 AND lb.bind_source=1 AND lb.control_channel IN ('SELF_GATEWAY','MANUAL') " +
            "JOIN h_room_device_bind gb ON gb.device_id=t.gateway_device_id " +
            "  AND gb.store_id=#{storeId} AND gb.room_id=#{roomId} AND gb.deleted=0 " +
            "  AND gb.device_type=7 AND gb.bind_source=1 AND gb.control_channel IN ('SELF_GATEWAY','MANUAL') " +
            "JOIN h_device gw ON gw.id=t.gateway_device_id AND gw.deleted=0 AND gw.device_type=7 " +
            "JOIN h_device lk ON lk.id=t.child_device_id AND lk.deleted=0 AND lk.device_type=1 " +
            "WHERE t.deleted=0 AND t.store_id=#{storeId} AND t.child_device_id=#{lockDeviceId} " +
            " AND t.configured_flag=1 AND t.link_mode='BLE_DIRECT' " +
            " AND UPPER(REPLACE(t.gateway_mac, ':',''))=UPPER(REPLACE(gw.device_mac,':','')) " +
            " AND UPPER(REPLACE(t.child_mac, ':',''))=UPPER(REPLACE(lk.device_mac,':',''))")
    List<SelfRemoteLockView> selectUnlockTargetCandidates(@Param("storeId") Long storeId,
                                                    @Param("roomId") Long roomId, @Param("lockDeviceId") Long lockDeviceId);

    /** 房间“有无设备”只依据房间绑定，不因断线删除；需核对真实网关设备类型及来源。 */
    @Select("SELECT gb.store_id AS storeId, gb.room_id AS roomId, " +
            "gb.device_id AS gatewayDeviceId, gw.device_mac AS gatewayMac, " +
            "gw.device_name AS gatewayName " +
            "FROM h_room_device_bind gb " +
            "JOIN h_device gw ON gw.id=gb.device_id AND gw.deleted=0 AND gw.device_type=7 " +
            "WHERE gb.store_id=#{storeId} AND gb.room_id=#{roomId} " +
            "AND gb.deleted=0 AND gb.device_type=7 AND gb.bind_source=1 " +
            "AND gb.control_channel IN ('SELF_GATEWAY','MANUAL')")
    List<SelfRemoteLockView> selectBoundGateways(@Param("storeId") Long storeId,
                                                @Param("roomId") Long roomId);

    /** 按房间绑定显示所有门锁。物理关系未确认、BLE离线均保留显示，绝不赋予开锁权限。 */
    @Select("SELECT lb.store_id AS storeId, lb.room_id AS roomId, " +
            "gb.device_id AS gatewayDeviceId, lb.device_id AS lockDeviceId, " +
            "lb.id AS lockBindId, gw.device_mac AS gatewayMac, lk.device_mac AS lockMac, " +
            "gw.device_name AS gatewayName, lk.device_name AS lockName, " +
            "CASE WHEN t.id IS NOT NULL AND t.gateway_device_id=gb.device_id " +
            " AND UPPER(REPLACE(t.gateway_mac,':',''))=UPPER(REPLACE(gw.device_mac,':','')) " +
            " AND UPPER(REPLACE(t.child_mac,':',''))=UPPER(REPLACE(lk.device_mac,':','')) " +
            " THEN 1 ELSE 0 END AS physicalConfirmed, " +
            "COALESCE(t.direct_connect_status,t.online_status,0) AS lockOnline, " +
            "t.last_seen_time AS lockLastSeenTime " +
            "FROM h_room_device_bind lb " +
            "LEFT JOIN h_self_iot_gateway_topology t ON t.child_device_id=lb.device_id " +
            " AND t.store_id=lb.store_id AND t.deleted=0 " +
            " AND t.configured_flag=1 AND t.link_mode='BLE_DIRECT' " +
            " AND (lb.gateway_device_id IS NULL OR t.gateway_device_id=lb.gateway_device_id) " +
            "JOIN h_room_device_bind gb ON gb.device_id=COALESCE(lb.gateway_device_id,t.gateway_device_id) " +
            " AND gb.store_id=lb.store_id AND gb.room_id=lb.room_id " +
            " AND gb.deleted=0 AND gb.device_type=7 AND gb.bind_source=1 " +
            " AND gb.control_channel IN ('SELF_GATEWAY','MANUAL') " +
            "JOIN h_device gw ON gw.id=gb.device_id AND gw.deleted=0 AND gw.device_type=7 " +
            "JOIN h_device lk ON lk.id=lb.device_id AND lk.deleted=0 AND lk.device_type=1 " +
            "WHERE lb.store_id=#{storeId} AND lb.room_id=#{roomId} " +
            "AND lb.deleted=0 AND lb.device_type=1 AND lb.bind_source=1 " +
            "AND lb.control_channel IN ('SELF_GATEWAY','MANUAL')")
    List<SelfRemoteLockView> selectBoundRoomLocks(@Param("storeId") Long storeId,
                                                   @Param("roomId") Long roomId);

    @Select("SELECT COUNT(1) FROM h_room_device_bind " +
            "WHERE store_id=#{storeId} AND room_id=#{roomId} AND deleted=0 " +
            "AND (bind_source=2 OR control_channel='BEANCOMM') AND beancomm_mac IS NOT NULL")
    int countBoundBeancomm(@Param("storeId") Long storeId, @Param("roomId") Long roomId);

    @Select("SELECT COUNT(1) FROM h_room_device_bind " +
            "WHERE store_id=#{storeId} AND room_id=#{roomId} AND deleted=0 " +
            " AND (bind_source=2 OR control_channel='BEANCOMM') AND beancomm_mac IS NOT NULL " +
            " AND LOWER(beancomm_online_status) IN ('1','online','在线')")
    int countOnlineBeancomm(@Param("storeId") Long storeId, @Param("roomId") Long roomId);
}
