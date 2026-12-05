package com.nexloko.lkl.module.hotel.service.log;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LatestLockBroadcastRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class LockBroadcastReadService {

    @Resource
    private LatestLockBroadcastRepository repository;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomDeviceBindMapper bindMapper;
    @Resource
    private UserStoreService userStoreService;
    @Resource
    private LockLogTenantPolicy tenantPolicy;

    public record Target(Long storeId, Long roomId, String roomNum, String roomNickNum,
                         RoomDeviceBindDO binding, DeviceDO device) {
    }

    public record Observation(String deviceMac, String rawHex, String protocol, String hardware, String firmware,
                              Integer power, LocalDateTime observedAt) {
        public static Observation parse(String raw, String mac, LocalDateTime at) {
            String hex = UnifiedLockLogProtocol.packet(raw);
            var fields = UnifiedLockLogProtocol.broadcast(hex, mac);
            return fields == null || at == null ? null : new Observation(mac, hex, fields.protocol(),
                    fields.hardware(), fields.firmware(), fields.power(), at);
        }
    }

    /**
     * Reconcile current SQL snapshots with compatible records already present in the broadcast log.
     * The selected records are kept in memory for this response only.
     */
    public Map<Target, Observation> latest(Collection<Target> targets) {
        Map<Target, Observation> result = new HashMap<>();
        if (targets.isEmpty()) {
            return result;
        }
        Set<Long> storeIds = new HashSet<>();
        for (Target target : targets) {
            if (target.storeId() != null && target.roomId() != null && target.binding() != null) {
                storeIds.add(target.storeId());
            }
        }
        Map<Long, Long> tenants = new HashMap<>();
        if (!storeIds.isEmpty()) {
            for (StoreDO store : storeMapper.selectBatchIds(storeIds)) {
                if (store.getTenantId() != null || !tenantPolicy.isEnabled()) {
                    tenants.put(store.getId(), tenantPolicy.storageTenantId(store.getTenantId()));
                }
            }
        }
        Map<LatestLockBroadcastRepository.Key, Target> keys = new HashMap<>();
        for (Target target : targets) {
            DeviceDO device = target.device();
            if (device == null || !DeviceTypeEnum.isDoorLock(device.getDeviceType())
                    || (target.roomId() != null && target.binding() == null)) {
                continue;
            }
            String mac = UnifiedLockLogProtocol.mac(device.getDeviceMac());
            if (mac == null) {
                continue;
            }
            RoomDeviceBindDO bind = target.binding();
            LocalDateTime boundAt = bind == null ? null : bind.getBindTime() != null
                    ? bind.getBindTime() : bind.getCreateTime();
            Observation snapshot = Observation.parse(device.getLastBroadcast(), mac, device.getLastBroadcastTime());
            if (snapshot != null && (boundAt == null || !snapshot.observedAt().isBefore(boundAt))) {
                result.put(target, snapshot);
            }
            Long tenant = tenants.get(target.storeId());
            if (tenant != null && target.roomId() != null && bind != null) {
                keys.put(new LatestLockBroadcastRepository.Key(tenant, target.storeId(), target.roomId(),
                        target.roomNum(), target.roomNickNum(), mac, boundAt,
                        result.containsKey(target) ? snapshot.observedAt() : null), target);
            }
        }
        if (keys.isEmpty()) {
            return result;
        }
        repository.findLatest(keys.keySet()).forEach((key, observation) -> result.put(keys.get(key), observation));
        return result;
    }

    /** Resolve inventory rows to authorized current room bindings in bulk before consulting history. */
    public Map<Long, Observation> latestForDevices(Collection<DeviceDO> devices, Long selectedStoreId) {
        List<DeviceDO> locks = devices.stream().filter(device -> DeviceTypeEnum.isDoorLock(device.getDeviceType())).toList();
        if (locks.isEmpty()) {
            return Map.of();
        }
        List<Long> authorized = selectedStoreId == null ? userStoreService.getLoginAuthorizedStoreIds()
                : userStoreService.hasStorePermission(selectedStoreId) ? List.of(selectedStoreId) : List.of();
        List<Target> targets = new ArrayList<>();
        Map<String, RoomDeviceBindDO> binds = new HashMap<>();
        Map<Long, RoomDO> rooms = new HashMap<>();
        if (authorized != null && !authorized.isEmpty()) {
            Set<Long> ids = new HashSet<>();
            Set<String> macs = new HashSet<>();
            for (DeviceDO lock : locks) {
                ids.add(lock.getId());
                String mac = UnifiedLockLogProtocol.mac(lock.getDeviceMac());
                if (mac != null) {
                    macs.add(mac);
                }
            }
            List<RoomDeviceBindDO> active = bindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .eq(RoomDeviceBindDO::getDeviceType, DeviceTypeEnum.DOOR_LOCK.getType())
                    .in(RoomDeviceBindDO::getStoreId, authorized)
                    .isNotNull(RoomDeviceBindDO::getRoomId)
                    .and(identity -> identity.in(RoomDeviceBindDO::getDeviceId, ids)
                            .or(!macs.isEmpty()).in(!macs.isEmpty(), RoomDeviceBindDO::getDeviceMac, macs))
                    .orderByDesc(RoomDeviceBindDO::getId));
            Set<Long> roomIds = new HashSet<>();
            for (RoomDeviceBindDO bind : active) {
                roomIds.add(bind.getRoomId());
                String mac = UnifiedLockLogProtocol.mac(bind.getDeviceMac());
                if (mac != null) {
                    binds.putIfAbsent(mac, bind);
                }
            }
            if (!roomIds.isEmpty()) {
                for (RoomDO room : roomMapper.selectBatchIds(roomIds)) {
                    rooms.put(room.getId(), room);
                }
            }
        }
        for (DeviceDO lock : locks) {
            RoomDeviceBindDO bind = binds.get(UnifiedLockLogProtocol.mac(lock.getDeviceMac()));
            RoomDO room = bind == null ? null : rooms.get(bind.getRoomId());
            boolean valid = room != null && Objects.equals(bind.getStoreId(), room.getStoreId());
            targets.add(valid ? new Target(room.getStoreId(), room.getId(), room.getNum(), room.getNickNum(), bind, lock)
                    : new Target(null, null, null, null, null, lock));
        }
        Map<Long, Observation> result = new HashMap<>();
        latest(targets).forEach((target, observation) -> result.put(target.device().getId(), observation));
        return result;
    }
}
