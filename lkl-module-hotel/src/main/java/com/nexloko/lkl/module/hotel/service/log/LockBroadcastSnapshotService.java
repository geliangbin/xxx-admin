package com.nexloko.lkl.module.hotel.service.log;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

@Service
public class LockBroadcastSnapshotService {

    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private RoomMapper roomMapper;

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
    public void update(Long storeId, Long roomId, Long deviceId, String mac, String rawHex, LocalDateTime observedAt,
                       String protocol, String hardware, String firmware, Integer power) {
        if (deviceId == null) {
            DeviceDO device = deviceMapper.selectByDeviceMac(mac);
            if (device == null || !DeviceTypeEnum.isDoorLock(device.getDeviceType())) {
                return;
            }
            deviceId = device.getId();
        }
        int changed = deviceMapper.update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(DeviceDO::getLastBroadcast, rawHex)
                .set(DeviceDO::getLastBroadcastTime, observedAt)
                .set(DeviceDO::getProtocolVersion, protocol)
                .set(DeviceDO::getHardwareVersion, hardware)
                .set(DeviceDO::getFirmwareVersion, firmware)
                .set(power != null, DeviceDO::getPower, power)
                .eq(DeviceDO::getId, deviceId)
                .apply("REPLACE(REPLACE(REPLACE(UPPER(device_mac), ':', ''), '-', ''), ' ', '') = {0}", mac)
                .eq(DeviceDO::getDeviceType, DeviceTypeEnum.DOOR_LOCK.getType())
                .eq(DeviceDO::getDeleted, false)
                .and(time -> time.isNull(DeviceDO::getLastBroadcastTime)
                        .or().lt(DeviceDO::getLastBroadcastTime, observedAt)
                        .or().isNull(DeviceDO::getLastBroadcast)
                        .or().likeRight(DeviceDO::getLastBroadcast, "{")));
        if (changed == 1 && roomId != null && power != null) {
            roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                    .set(RoomDO::getPower, String.valueOf(power))
                    .eq(RoomDO::getId, roomId)
                    .eq(RoomDO::getStoreId, storeId)
                    .eq(RoomDO::getDeleted, false)
                    .apply("EXISTS (SELECT 1 FROM h_room_device_bind b WHERE b.store_id = {0} " +
                                    "AND b.room_id = {1} AND b.deleted = 0 AND b.device_type = 1 " +
                                    "AND (b.device_id = {2} OR REPLACE(REPLACE(REPLACE(UPPER(b.device_mac), ':', ''), '-', ''), ' ', '') = {3}))",
                            storeId, roomId, deviceId, mac));
        }
    }
}
