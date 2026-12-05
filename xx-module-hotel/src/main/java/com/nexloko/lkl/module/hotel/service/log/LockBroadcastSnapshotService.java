package com.nexloko.lkl.module.hotel.service.log;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

@Service
@Slf4j
public class LockBroadcastSnapshotService {

    private static final String NORMALIZED_MAC = "REPLACE(REPLACE(REPLACE(UPPER(device_mac), ':', ''), '-', ''), ' ', '')";
    private static final String CURRENT_BIND = "SELECT 1 FROM h_room_device_bind b "
            + "WHERE b.id = {0} AND (b.store_id = {1} OR b.store_id IS NULL) AND b.room_id = {2} AND b.deleted = 0 "
            + "AND b.device_type = {3} AND COALESCE(b.device_id, 0) = {4} "
            + "AND REPLACE(REPLACE(REPLACE(UPPER(b.device_mac), ':', ''), '-', ''), ' ', '') = {5} "
            + "AND (COALESCE(b.bind_time, b.create_time) IS NULL OR COALESCE(b.bind_time, b.create_time) <= {6})";
    // Only the sole lock in a legacy room, or the unique main lock in a multi-lock room, supplies h_room.power.
    private static final String COMPETING_LOCK = "SELECT 1 FROM h_room_device_bind c "
            + "WHERE c.room_id = b.room_id AND (c.store_id = {1} OR c.store_id IS NULL) AND c.deleted = 0 "
            + "AND c.device_type = {3} AND c.id <> b.id AND ("
            + "(c.bind_role = 'MASTER_LOCK' AND c.position_no = 1) OR "
            + "NOT (COALESCE(b.bind_role, '') = 'MASTER_LOCK' AND COALESCE(b.position_no, 0) = 1))";

    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomDeviceBindMapper bindMapper;

    public static boolean isFactoryBroadcast(String rawHex) {
        String hex = UnifiedLockLogProtocol.packet(rawHex);
        return hex != null && UnifiedLockLogProtocol.isFactoryBroadcast(hex);
    }

    public static boolean isVerifiedBroadcast(String rawHex, String deviceMac) {
        String hex = UnifiedLockLogProtocol.packet(rawHex);
        String mac = UnifiedLockLogProtocol.mac(deviceMac);
        return UnifiedLockLogProtocol.broadcast(hex, mac) != null;
    }

    public static UnifiedLockLogProtocol.Broadcast broadcastFields(DeviceDO device) {
        return device == null ? null : UnifiedLockLogProtocol.broadcast(
                UnifiedLockLogProtocol.packet(device.getLastBroadcast()), UnifiedLockLogProtocol.mac(device.getDeviceMac()));
    }

    public static LocalDateTime observedTime(DeviceDO device) {
        return device == null || !isVerifiedBroadcast(device.getLastBroadcast(), device.getDeviceMac())
                ? null : device.getLastBroadcastTime();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long storeId, Long roomId, String rawMac, String rawHex, LocalDateTime observedAt) {
        String mac = UnifiedLockLogProtocol.mac(rawMac);
        String hex = UnifiedLockLogProtocol.packet(rawHex);
        UnifiedLockLogProtocol.Broadcast fields = UnifiedLockLogProtocol.broadcast(hex, mac);
        if (storeId == null || roomId == null || observedAt == null || fields == null) {
            return;
        }
        Integer lockType = DeviceTypeEnum.DOOR_LOCK.getType();
        RoomDeviceBindDO bind = bindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .and(scope -> scope.eq(RoomDeviceBindDO::getStoreId, storeId).or().isNull(RoomDeviceBindDO::getStoreId))
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeviceType, lockType)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .apply(NORMALIZED_MAC + " = {0}", mac)
                .orderByDesc(RoomDeviceBindDO::getId)
                .last("LIMIT 1"));
        if (bind == null) {
            log.debug("门锁广播快照没有匹配的有效绑定 storeId={}, roomId={}, mac={}", storeId, roomId, mac);
            return;
        }
        LocalDateTime boundAt = bind.getBindTime() == null ? bind.getCreateTime() : bind.getBindTime();
        if (boundAt != null && observedAt.isBefore(boundAt)) {
            return;
        }
        DeviceDO device = resolveBoundDevice(bind.getDeviceId(), mac);
        if (device == null) {
            log.warn("门锁广播快照未找到唯一设备记录 storeId={}, roomId={}, boundDeviceId={}, mac={}",
                    storeId, roomId, bind.getDeviceId(), mac);
            return;
        }
        Integer power = fields.power();
        Object[] binding = {bind.getId(), storeId, roomId, lockType,
                Objects.requireNonNullElse(bind.getDeviceId(), 0L), mac, observedAt};
        LambdaUpdateWrapper<DeviceDO> snapshot = new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getLastBroadcast, hex)
                .set(DeviceDO::getLastBroadcastTime, observedAt)
                .set(DeviceDO::getProtocolVersion, fields.protocol())
                .set(DeviceDO::getHardwareVersion, fields.hardware())
                .set(DeviceDO::getFirmwareVersion, fields.firmware())
                .set(power != null, DeviceDO::getPower, power)
                .eq(DeviceDO::getId, device.getId())
                .apply(NORMALIZED_MAC + " = {0}", mac)
                .apply("EXISTS (" + CURRENT_BIND + ")", binding)
                .apply("EXISTS (SELECT 1 FROM h_room r WHERE r.id = {0} AND r.store_id = {1} AND r.deleted = 0)",
                        roomId, storeId)
                .eq(DeviceDO::getDeviceType, lockType)
                .eq(DeviceDO::getDeleted, false)
                .and(time -> {
                    time.isNull(DeviceDO::getLastBroadcastTime).or().lt(DeviceDO::getLastBroadcastTime, observedAt);
                    if (device.getLastBroadcastTime() != null && broadcastFields(device) == null) {
                        // 用有效广播替换旧的无效快照，避免覆盖并发写入的新广播。
                        time.or(previous -> {
                            previous.eq(DeviceDO::getLastBroadcastTime, device.getLastBroadcastTime());
                            if (device.getLastBroadcast() == null) {
                                previous.isNull(DeviceDO::getLastBroadcast);
                            } else {
                                previous.eq(DeviceDO::getLastBroadcast, device.getLastBroadcast());
                            }
                        });
                    }
                });
        if (deviceMapper.update(null, snapshot) == 1 && power != null) {
            roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                    .set(RoomDO::getPower, String.valueOf(power))
                    .eq(RoomDO::getId, roomId)
                    .eq(RoomDO::getStoreId, storeId)
                    .eq(RoomDO::getDeleted, false)
                    .apply("EXISTS (" + CURRENT_BIND + " AND NOT EXISTS (" + COMPETING_LOCK + "))", binding));
        }
    }

    private DeviceDO resolveBoundDevice(Long deviceId, String mac) {
        DeviceDO device = deviceId == null ? null : deviceMapper.selectById(deviceId);
        if (device != null && !Boolean.TRUE.equals(device.getDeleted())
                && DeviceTypeEnum.isDoorLock(device.getDeviceType())
                && mac.equals(UnifiedLockLogProtocol.mac(device.getDeviceMac()))) {
            return device;
        }
        List<DeviceDO> matches = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                .apply(NORMALIZED_MAC + " = {0}", mac)
                .eq(DeviceDO::getDeviceType, DeviceTypeEnum.DOOR_LOCK.getType())
                .eq(DeviceDO::getDeleted, false)
                .last("LIMIT 2"));
        return matches.size() == 1 ? matches.get(0) : null;
    }
}
