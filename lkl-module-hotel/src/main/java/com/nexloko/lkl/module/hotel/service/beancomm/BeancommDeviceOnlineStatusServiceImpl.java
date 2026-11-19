package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import cn.hutool.core.thread.ThreadUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.quartz.core.scheduler.SchedulerManager;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.RoomDeviceBindRoleEnum;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommOpenResponse;
import com.nexloko.lkl.module.infra.dal.dataobject.job.JobDO;
import com.nexloko.lkl.module.infra.dal.mysql.job.JobMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 翼数设备在线状态同步服务实现。
 *
 * <p>为什么单独拆出来：</p>
 * <ul>
 *     <li>BeancommNotifyServiceImpl 主要负责验签、透传 B4/B5、插卡取电日志。</li>
 *     <li>BeancommSyncServiceImpl 主要负责房间/设备全量同步。</li>
 *     <li>在线状态属于实时状态，需要 callback + /room/status 定时补偿共同维护。</li>
 * </ul>
 */
@Slf4j
@Service
public class BeancommDeviceOnlineStatusServiceImpl implements BeancommDeviceOnlineStatusService {

    /**
     * 0 表示不限制。设备在线/离线状态不能默认只同步 300 个，否则大面积恢复时会多轮慢慢同步。
     */
    private static final int DEFAULT_REFRESH_LIMIT = 0;
    private static final int MAX_REFRESH_LIMIT = 50_000;

    private static final int STORE_REFRESH_CORE_THREADS = 8;
    private static final int STORE_REFRESH_MAX_THREADS = 24;
    private static final int STORE_REFRESH_QUEUE_CAPACITY = 10_000;

    private static final String STATUS_REFRESH_JOB_HANDLER_NAME = "beancommDeviceStatusRefreshJob";
    private static final String REDIS_PENDING_STORE_SET_KEY = "hotel:beancomm:device-status:pending-stores";
    private static final String REDIS_PENDING_STORE_REASON_PREFIX = "hotel:beancomm:device-status:pending-reason:";
    private static final String REDIS_TRIGGER_DEDUP_KEY = "hotel:beancomm:device-status:trigger-dedup";
    private static final String REDIS_REFRESH_LOCK_KEY = "hotel:beancomm:device-status:refresh-lock";
    private static final long TRIGGER_DEDUP_SECONDS = 5L;
    private static final long REFRESH_LOCK_SECONDS = 10 * 60L;

    private static final ExecutorService STORE_REFRESH_EXECUTOR = new ThreadPoolExecutor(
            STORE_REFRESH_CORE_THREADS,
            STORE_REFRESH_MAX_THREADS,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<Runnable>(STORE_REFRESH_QUEUE_CAPACITY),
            new NamedThreadFactory("beancomm-store-status-refresh-"),
            new ThreadPoolExecutor.CallerRunsPolicy());

    private static final ExecutorService TRIGGER_EXECUTOR = new ThreadPoolExecutor(
            1,
            1,
            0L,
            TimeUnit.MILLISECONDS,
            new LinkedBlockingQueue<Runnable>(1000),
            new NamedThreadFactory("beancomm-status-trigger-"),
            new ThreadPoolExecutor.DiscardPolicy());

    private static final String CHANGE_ONLINE = "online";
    private static final String CHANGE_ONLINE_STATUS = "online_status";
    private static final String CHANGE_ONLINE_STATUS_CAMEL = "onlineStatus";
    private static final String CHANGE_CONNECTED = "connected";
    private static final String CHANGE_DEVICE_ONLINE = "device_online";
    private static final String CHANGE_GATEWAY_ONLINE = "gateway_online";
    private static final String CHANGE_PASSTHROUGH = "passthrough";

    private static final String BEANCOMM_TYPE_GATEWAY = "gateway";
    private static final String BIND_ROLE_GATEWAY = "GATEWAY";
    private static final int DEVICE_TYPE_GATEWAY = 7;
    /**
     * 翼数整房间同时上电时，网关通常先上线，子设备在线状态会延后数秒到数十秒进入 /room/status。
     * 所以网关上线不能只刷新一次，需要短延迟补偿刷新，避免必须等下一轮 Cron 才全部变在线。
     */
    private static final int[] GATEWAY_ONLINE_DELAY_REFRESH_SECONDS = new int[]{3, 10, 25};
    /** 同一房间网关上线延迟刷新去重窗口，避免大量 callback 重复创建刷新任务。 */
    private static final long DELAY_REFRESH_DEDUP_MILLIS = 20_000L;

    private final Map<String, Long> delayedRefreshRoomKeys = new ConcurrentHashMap<>();
    private final AtomicBoolean fallbackDrainScheduled = new AtomicBoolean(false);

    @Resource
    private BeancommOpenClient beancommOpenClient;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private SchedulerManager schedulerManager;
    @Resource
    private JobMapper jobMapper;

    @Override
    public void handleNotify(BeancommDeviceNotifyDTO notifyDTO, String rawBody) {
        if (notifyDTO == null) {
            return;
        }
        Map<String, Object> change = notifyDTO.getChange();
        boolean changeEmpty = change == null || change.isEmpty();
        if (changeEmpty && notifyDTO.getOnline() == null) {
            log.info("[BeancommOnlineStatus][callback][跳过：change为空且无online字段][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac());
            return;
        }

        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            // 翼数 callback 是免登录入口，通常没有租户上下文；在线状态反查和落库必须忽略租户过滤。
            TenantContextHolder.setIgnore(true);

            RoomDeviceBindDO bind = findBestBindByNotify(notifyDTO);
            if (bind == null) {
                log.warn("[BeancommOnlineStatus][callback][未匹配到本地绑定][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, change={}]",
                        notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), JsonUtils.toJsonString(change));
                return;
            }

            OnlineStatusValue onlineValue = notifyDTO.getOnline() == null
                    ? OnlineStatusValue.unknown()
                    : parseOnlineValue(notifyDTO.getOnline());
            if (notifyDTO.getOnline() != null) {
                onlineValue.source = "callback_root_online";
            }
            if (onlineValue.status == null && !changeEmpty) {
                onlineValue = resolveNotifyOnlineStatus(change);
            }
            if (onlineValue.status == null && notifyDTO.getOnline() != null) {
                onlineValue = parseOnlineValue(notifyDTO.getOnline());
                onlineValue.source = "callback_root_online";
            }
            // 翼数文档的状态通知示例主要是开关/插卡/透传变化，未必每次都有 online 字段。
            // 但只要云端实时推了设备状态，说明该设备/网关在该事件发生时可达；先记为在线，再由 /room/status 定时兜底修正。
            if (onlineValue.status == null && !changeEmpty && shouldInferOnlineByActivity(change)) {
                onlineValue = OnlineStatusValue.online("callback_activity");
            }

            String statusJson = buildNotifyStatusJson(notifyDTO, rawBody);
            updateBindAndDeviceStatus(bind, onlineValue.status, onlineValue.text, statusJson, "callback");

            boolean gatewayBind = isGatewayBind(bind, notifyDTO);
            boolean explicitOnlineEvent = isExplicitOnlineEvent(notifyDTO, change);
            if (onlineValue.status != null && (gatewayBind || explicitOnlineEvent)) {
                requestStoreStatusRefresh(bind.getStoreId(),
                        "callback_" + (Objects.equals(onlineValue.status, 1) ? "online" : "offline")
                                + "_gateway=" + gatewayBind + "_bindId=" + bind.getId());
            }

            if (gatewayBind) {
                if (Objects.equals(onlineValue.status, 0)) {
                    cascadeRoomBeancommDevicesOffline(bind, statusJson, "gateway_callback_offline");
                } else if (Objects.equals(onlineValue.status, 1)) {
                    refreshRoomStatusByBind(bind, "gateway_callback_online_immediate");
                    scheduleDelayedGatewayOnlineRefresh(bind);
                }
            }

            log.info("[BeancommOnlineStatus][callback][同步完成][bindId={}, deviceId={}, storeId={}, roomId={}, type={}, mac={}, onlineStatus={}, onlineText={}, source={}]",
                    bind.getId(), bind.getDeviceId(), bind.getStoreId(), bind.getRoomId(), notifyDTO.getType(), notifyDTO.getMac(),
                    onlineValue.status, onlineValue.text, onlineValue.source);
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][callback][同步异常][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, error={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), e.getMessage(), e);
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    @Override
    public int refreshBoundRoomStatus(Integer limit) {
        int max = normalizeLimit(limit);
        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            List<StoreDO> stores = storeMapper.selectList(new LambdaQueryWrapper<StoreDO>()
                    .eq(StoreDO::getDeleted, false)
                    .isNotNull(StoreDO::getBeancommHotelId)
                    .orderByAsc(StoreDO::getId));
            if (stores == null || stores.isEmpty()) {
                return 0;
            }

            int refreshed = 0;
            for (StoreDO store : stores) {
                if (max > 0 && refreshed >= max) {
                    break;
                }
                Integer storeLimit = max > 0 ? max - refreshed : DEFAULT_REFRESH_LIMIT;
                refreshed += refreshStoreBoundRoomStatusInternal(store, storeLimit);
            }
            log.info("[BeancommOnlineStatus][job][全局刷新完成][limit={}, refreshedRoomCount={}]", showLimit(max), refreshed);
            return refreshed;
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    @Override
    public int refreshStoreBoundRoomStatus(Long storeId, Integer limit) {
        int max = normalizeLimit(limit);
        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            StoreDO store = storeId == null ? null : storeMapper.selectByIdAndDeletedFalse(storeId);
            if (store == null || store.getBeancommHotelId() == null) {
                log.warn("[BeancommOnlineStatus][job][门店不存在或未绑定翼数酒店][storeId={}]", storeId);
                return 0;
            }
            int refreshed = refreshStoreBoundRoomStatusInternal(store, max);
            log.info("[BeancommOnlineStatus][job][门店刷新完成][storeId={}, beancommHotelId={}, limit={}, refreshedRoomCount={}]",
                    store.getId(), store.getBeancommHotelId(), showLimit(max), refreshed);
            return refreshed;
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    @Override
    public void requestStoreStatusRefresh(Long storeId, String reason) {
        if (storeId == null) {
            return;
        }
        try {
            stringRedisTemplate.opsForSet().add(REDIS_PENDING_STORE_SET_KEY, String.valueOf(storeId));
            stringRedisTemplate.opsForValue().set(REDIS_PENDING_STORE_REASON_PREFIX + storeId,
                    StrUtil.blankToDefault(reason, "callback"), REFRESH_LOCK_SECONDS, TimeUnit.SECONDS);
            log.info("[BeancommOnlineStatus][requestStoreRefresh][已标记门店全量刷新][storeId={}, reason={}]", storeId, reason);
            triggerStatusRefreshJobOnce();
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][requestStoreRefresh][标记/触发失败，改用本机兜底异步刷新][storeId={}, reason={}, error={}]",
                    storeId, reason, e.getMessage(), e);
            scheduleFallbackPendingDrain();
        }
    }

    @Override
    public int refreshPendingStoreStatusRequests() {
        if (!tryAcquireRefreshLock()) {
            log.info("[BeancommOnlineStatus][pendingRefresh][已有节点正在刷新，跳过本次]");
            return 0;
        }

        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            Set<String> storeIdTexts = stringRedisTemplate.opsForSet().members(REDIS_PENDING_STORE_SET_KEY);
            if (storeIdTexts == null || storeIdTexts.isEmpty()) {
                return 0;
            }

            Object[] removeValues = storeIdTexts.toArray(new Object[0]);
            stringRedisTemplate.opsForSet().remove(REDIS_PENDING_STORE_SET_KEY, removeValues);

            int refreshed = 0;
            for (String storeIdText : storeIdTexts) {
                Long storeId = parseLongQuietly(storeIdText);
                if (storeId == null) {
                    continue;
                }
                String reason = stringRedisTemplate.opsForValue().get(REDIS_PENDING_STORE_REASON_PREFIX + storeId);
                try {
                    int count = refreshStoreBoundRoomStatus(storeId, DEFAULT_REFRESH_LIMIT);
                    refreshed += count;
                    stringRedisTemplate.delete(REDIS_PENDING_STORE_REASON_PREFIX + storeId);
                    log.info("[BeancommOnlineStatus][pendingRefresh][门店刷新成功][storeId={}, reason={}, refreshedRoomCount={}]",
                            storeId, reason, count);
                } catch (Exception e) {
                    stringRedisTemplate.opsForSet().add(REDIS_PENDING_STORE_SET_KEY, String.valueOf(storeId));
                    log.warn("[BeancommOnlineStatus][pendingRefresh][门店刷新失败，已放回队列][storeId={}, reason={}, error={}]",
                            storeId, reason, e.getMessage(), e);
                }
            }
            return refreshed;
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
            releaseRefreshLock();
            scheduleAgainIfPending();
        }
    }

    private int refreshStoreBoundRoomStatusInternal(StoreDO store, int limit) {
        if (store == null || store.getBeancommHotelId() == null) {
            return 0;
        }

        LambdaQueryWrapper<RoomDO> wrapper = new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, store.getId())
                .eq(RoomDO::getDeleted, false)
                .isNotNull(RoomDO::getBeancommRoomUuid)
                .ne(RoomDO::getBeancommRoomUuid, "")
                .orderByAsc(RoomDO::getId);
        if (limit > 0) {
            wrapper.last("LIMIT " + limit);
        }

        List<RoomDO> rooms = roomMapper.selectList(wrapper);
        if (rooms == null || rooms.isEmpty()) {
            return 0;
        }

        AtomicInteger refreshed = new AtomicInteger(0);
        List<CompletableFuture<Void>> futures = new ArrayList<CompletableFuture<Void>>(rooms.size());
        for (RoomDO room : rooms) {
            futures.add(CompletableFuture.runAsync(new Runnable() {
                @Override
                public void run() {
                    Long oldTenantId = TenantContextHolder.getTenantId();
                    boolean oldIgnore = TenantContextHolder.isIgnore();
                    try {
                        TenantContextHolder.setIgnore(true);
                        if (refreshRoomStatus(store, room)) {
                            refreshed.incrementAndGet();
                        }
                    } finally {
                        TenantContextHolder.setTenantId(oldTenantId);
                        TenantContextHolder.setIgnore(oldIgnore);
                    }
                }
            }, STORE_REFRESH_EXECUTOR));
        }

        for (CompletableFuture<Void> future : futures) {
            try {
                future.get(3, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.warn("[BeancommOnlineStatus][job][等待房间刷新任务异常][storeId={}, error={}]", store.getId(), e.getMessage(), e);
            }
        }
        log.info("[BeancommOnlineStatus][job][门店房间并发刷新完成][storeId={}, roomCount={}, refreshedRoomCount={}, limit={}]",
                store.getId(), rooms.size(), refreshed.get(), showLimit(limit));
        return refreshed.get();
    }

    private boolean refreshRoomStatus(StoreDO store, RoomDO room) {
        try {
            List<JsonNode> statusList = getRemoteRoomStatus(store.getBeancommHotelId(), room);
            List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getStoreId, store.getId())
                    .eq(RoomDeviceBindDO::getRoomId, room.getId())
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                            .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                            .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                            .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType)));
            if (binds == null || binds.isEmpty()) {
                return true;
            }

            if (statusList == null || statusList.isEmpty()) {
                String emptyStatusJson = buildRoomStatusEmptyJson(store, room);
                markRoomBindsOffline(binds, emptyStatusJson, "room_status_empty_offline");
                log.warn("[BeancommOnlineStatus][roomStatus][翼数成功返回空设备状态，已将本地房间翼数设备置离线][storeId={}, roomId={}, roomUuid={}, bindCount={}]",
                        store.getId(), room.getId(), room.getBeancommRoomUuid(), binds.size());
                return true;
            }

            Map<String, RoomDeviceBindDO> byBeancommMac = new HashMap<>();
            Map<String, RoomDeviceBindDO> byTypeDloc = new HashMap<>();
            for (RoomDeviceBindDO bind : binds) {
                String mac = normalizeBeancommMac(firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
                if (StrUtil.isNotBlank(mac)) {
                    byBeancommMac.put(mac, bind);
                }
                if (StrUtil.isNotBlank(bind.getBeancommDeviceType()) && bind.getBeancommDlocId() != null) {
                    byTypeDloc.put(typeDlocKey(bind.getBeancommDeviceType(), bind.getBeancommDlocId()), bind);
                }
            }

            Set<Long> updatedBindIds = new HashSet<>();
            for (JsonNode statusNode : statusList) {
                RoomDeviceBindDO bind = findBindByRoomStatus(statusNode, byBeancommMac, byTypeDloc);
                if (bind == null || bind.getId() == null || updatedBindIds.contains(bind.getId())) {
                    if (bind == null) {
                        log.warn("[BeancommOnlineStatus][roomStatus][未匹配到本地绑定][storeId={}, roomId={}, roomUuid={}, type={}, mac={}, dlocId={}, rawStatus={}]",
                                store.getId(), room.getId(), room.getBeancommRoomUuid(),
                                textValue(statusNode, "type", "device_type", "deviceType"),
                                textValue(statusNode, "mac", "device_mac", "deviceMac", "addr"),
                                intValue(statusNode, "dloc_id", "dlocId", "location_id", "locationId"), statusNode.toString());
                    }
                    continue;
                }
                OnlineStatusValue onlineValue = resolveJsonOnlineStatus(statusNode);
                updateBindAndDeviceStatus(bind, onlineValue.status, onlineValue.text, statusNode.toString(), "room_status");
                updatedBindIds.add(bind.getId());

                String type = textValue(statusNode, "type", "device_type", "deviceType");
                if (isGatewayBind(bind, type) && Objects.equals(onlineValue.status, 0)) {
                    cascadeRoomBeancommDevicesOffline(bind, statusNode.toString(), "gateway_room_status_offline");
                }
            }

            int missingOfflineCount = markMissingRoomBindsOffline(store, room, binds, updatedBindIds, statusList);

            log.info("[BeancommOnlineStatus][roomStatus][刷新完成][storeId={}, roomId={}, roomUuid={}, remoteStatusCount={}, updatedBindCount={}, missingOfflineCount={}]",
                    store.getId(), room.getId(), room.getBeancommRoomUuid(), statusList.size(), updatedBindIds.size(), missingOfflineCount);
            return true;
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][roomStatus][刷新失败][storeId={}, roomId={}, roomUuid={}, error={}]",
                    store == null ? null : store.getId(), room == null ? null : room.getId(),
                    room == null ? null : room.getBeancommRoomUuid(), e.getMessage(), e);
            return false;
        }
    }

    private List<JsonNode> getRemoteRoomStatus(Long hotelId, RoomDO room) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("hotel_id", hotelId);
        req.put("room_uuid", room.getBeancommRoomUuid());
        req.put("room_no", firstNotBlank(room.getBeancommRoomNo(), room.getNickNum(), room.getNum(), room.getName()));
        BeancommOpenResponse<JsonNode> resp = beancommOpenClient.post("/room/status", req, JsonNode.class);
        return extractArray(resp.getData());
    }

    private RoomDeviceBindDO findBestBindByNotify(BeancommDeviceNotifyDTO notifyDTO) {
        String beancommMac = normalizeBeancommMac(notifyDTO.getMac());
        String localMac = normalizeLocalMac(notifyDTO.getMac());
        List<RoomDeviceBindDO> candidates = new ArrayList<>();

        if (StrUtil.isNotBlank(beancommMac) || StrUtil.isNotBlank(localMac)) {
            LambdaQueryWrapper<RoomDeviceBindDO> macQuery = new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .and(w -> {
                        boolean hasCondition = false;
                        if (StrUtil.isNotBlank(beancommMac)) {
                            w.eq(RoomDeviceBindDO::getBeancommMac, beancommMac);
                            hasCondition = true;
                        }
                        if (StrUtil.isNotBlank(localMac)) {
                            if (hasCondition) {
                                w.or();
                            }
                            w.eq(RoomDeviceBindDO::getDeviceMac, localMac).or().eq(RoomDeviceBindDO::getActiveDeviceMac, localMac);
                        }
                    })
                    .orderByDesc(RoomDeviceBindDO::getId)
                    .last("LIMIT 30");
            List<RoomDeviceBindDO> macCandidates = roomDeviceBindMapper.selectList(macQuery);
            if (macCandidates != null) {
                candidates.addAll(macCandidates);
            }
        }

        RoomDO room = findBestRoomByNotify(notifyDTO);
        if (room != null) {
            LambdaQueryWrapper<RoomDeviceBindDO> roomQuery = new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .eq(RoomDeviceBindDO::getStoreId, room.getStoreId())
                    .eq(RoomDeviceBindDO::getRoomId, room.getId())
                    .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                            .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                            .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                            .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType))
                    .orderByDesc(RoomDeviceBindDO::getId)
                    .last("LIMIT 50");
            List<RoomDeviceBindDO> roomCandidates = roomDeviceBindMapper.selectList(roomQuery);
            if (roomCandidates != null) {
                candidates.addAll(roomCandidates);
            }
        }

        return chooseBestBind(candidates, notifyDTO, room);
    }

    private RoomDeviceBindDO chooseBestBind(List<RoomDeviceBindDO> candidates, BeancommDeviceNotifyDTO notifyDTO, RoomDO matchedRoom) {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        String beancommMac = normalizeBeancommMac(notifyDTO.getMac());
        String localMac = normalizeLocalMac(notifyDTO.getMac());
        String notifyType = lowerTrim(notifyDTO.getType());
        Integer notifyDlocId = notifyDTO.getDlocId();

        RoomDeviceBindDO best = null;
        int bestScore = Integer.MIN_VALUE;
        Set<Long> visited = new HashSet<>();
        for (RoomDeviceBindDO bind : candidates) {
            if (bind == null || bind.getId() == null || visited.contains(bind.getId())) {
                continue;
            }
            visited.add(bind.getId());

            int score = 0;
            if (StrUtil.isNotBlank(beancommMac) && StrUtil.equalsIgnoreCase(normalizeBeancommMac(bind.getBeancommMac()), beancommMac)) {
                score += 120;
            }
            if (StrUtil.isNotBlank(localMac) && StrUtil.equalsIgnoreCase(normalizeLocalMac(bind.getDeviceMac()), localMac)) {
                score += 80;
            }
            if (StrUtil.isNotBlank(localMac) && StrUtil.equalsIgnoreCase(normalizeLocalMac(bind.getActiveDeviceMac()), localMac)) {
                score += 70;
            }
            if (StrUtil.isNotBlank(notifyType) && StrUtil.equalsIgnoreCase(lowerTrim(bind.getBeancommDeviceType()), notifyType)) {
                score += 40;
            }
            if (notifyDlocId != null && Objects.equals(bind.getBeancommDlocId(), notifyDlocId)) {
                score += 35;
            }
            if (matchedRoom != null && Objects.equals(bind.getRoomId(), matchedRoom.getId())) {
                score += 60;
            }

            StoreDO store = bind.getStoreId() == null ? null : storeMapper.selectById(bind.getStoreId());
            if (store != null && notifyDTO.getHotelId() != null) {
                if (Objects.equals(store.getBeancommHotelId(), notifyDTO.getHotelId())) {
                    score += 80;
                } else if (store.getBeancommHotelId() != null) {
                    score -= 80;
                }
            }

            if (score > bestScore) {
                bestScore = score;
                best = bind;
            }
        }
        return best;
    }

    private RoomDO findBestRoomByNotify(BeancommDeviceNotifyDTO notifyDTO) {
        boolean hasRoomUuid = StrUtil.isNotBlank(notifyDTO.getRoomUuid());
        boolean hasRoomNo = StrUtil.isNotBlank(notifyDTO.getRoomNo());
        if (!hasRoomUuid && !hasRoomNo) {
            return null;
        }

        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getDeleted, false)
                .and(w -> {
                    boolean hasAny = false;
                    if (hasRoomUuid) {
                        w.eq(RoomDO::getBeancommRoomUuid, notifyDTO.getRoomUuid());
                        hasAny = true;
                    }
                    if (hasRoomNo) {
                        if (hasAny) {
                            w.or();
                        }
                        w.eq(RoomDO::getBeancommRoomNo, notifyDTO.getRoomNo())
                                .or().eq(RoomDO::getNum, notifyDTO.getRoomNo())
                                .or().eq(RoomDO::getNickNum, notifyDTO.getRoomNo());
                    }
                })
                .orderByDesc(RoomDO::getId)
                .last("LIMIT 50"));
        if (rooms == null || rooms.isEmpty()) {
            return null;
        }

        RoomDO best = null;
        int bestScore = Integer.MIN_VALUE;
        for (RoomDO room : rooms) {
            int score = 0;
            if (hasRoomUuid && StrUtil.equalsIgnoreCase(room.getBeancommRoomUuid(), notifyDTO.getRoomUuid())) {
                score += 100;
            }
            if (hasRoomNo && (StrUtil.equalsIgnoreCase(room.getBeancommRoomNo(), notifyDTO.getRoomNo())
                    || StrUtil.equalsIgnoreCase(room.getNum(), notifyDTO.getRoomNo())
                    || StrUtil.equalsIgnoreCase(room.getNickNum(), notifyDTO.getRoomNo()))) {
                score += 40;
            }
            StoreDO store = room.getStoreId() == null ? null : storeMapper.selectById(room.getStoreId());
            if (store != null && notifyDTO.getHotelId() != null) {
                if (Objects.equals(store.getBeancommHotelId(), notifyDTO.getHotelId())) {
                    score += 80;
                } else if (store.getBeancommHotelId() != null) {
                    score -= 80;
                }
            }
            if (score > bestScore) {
                bestScore = score;
                best = room;
            }
        }
        return best;
    }

    private RoomDeviceBindDO findBindByRoomStatus(JsonNode statusNode,
                                                  Map<String, RoomDeviceBindDO> byBeancommMac,
                                                  Map<String, RoomDeviceBindDO> byTypeDloc) {
        String type = textValue(statusNode, "type", "device_type", "deviceType");
        Integer dlocId = intValue(statusNode, "dloc_id", "dlocId", "location_id", "locationId");
        // 翼数同一个物理 MAC 可能拆成多个逻辑设备；必须优先按 type + dloc_id 匹配。
        if (StrUtil.isNotBlank(type) && dlocId != null) {
            RoomDeviceBindDO bind = byTypeDloc.get(typeDlocKey(type, dlocId));
            if (bind != null) {
                return bind;
            }
        }
        String mac = normalizeBeancommMac(textValue(statusNode, "mac", "device_mac", "deviceMac", "addr"));
        if (StrUtil.isNotBlank(mac)) {
            RoomDeviceBindDO bind = byBeancommMac.get(mac);
            if (bind != null) {
                return bind;
            }
        }
        return null;
    }

    private boolean refreshRoomStatusByBind(RoomDeviceBindDO bind, String reason) {
        if (bind == null || bind.getStoreId() == null || bind.getRoomId() == null) {
            return false;
        }
        Long oldTenantId = TenantContextHolder.getTenantId();
        boolean oldIgnore = TenantContextHolder.isIgnore();
        try {
            TenantContextHolder.setIgnore(true);
            StoreDO store = storeMapper.selectById(bind.getStoreId());
            RoomDO room = roomMapper.selectById(bind.getRoomId());
            if (store == null || store.getBeancommHotelId() == null || room == null) {
                log.warn("[BeancommOnlineStatus][roomStatus][按绑定刷新失败：门店或房间不存在][reason={}, bindId={}, storeId={}, roomId={}]",
                        reason, bind.getId(), bind.getStoreId(), bind.getRoomId());
                return false;
            }
            boolean success = refreshRoomStatus(store, room);
            log.info("[BeancommOnlineStatus][roomStatus][按绑定刷新完成][reason={}, success={}, bindId={}, storeId={}, roomId={}]",
                    reason, success, bind.getId(), bind.getStoreId(), bind.getRoomId());
            return success;
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][roomStatus][按绑定刷新异常][reason={}, bindId={}, storeId={}, roomId={}, error={}]",
                    reason, bind.getId(), bind.getStoreId(), bind.getRoomId(), e.getMessage(), e);
            return false;
        } finally {
            TenantContextHolder.setTenantId(oldTenantId);
            TenantContextHolder.setIgnore(oldIgnore);
        }
    }

    private void scheduleDelayedGatewayOnlineRefresh(RoomDeviceBindDO bind) {
        if (bind == null || bind.getStoreId() == null || bind.getRoomId() == null) {
            return;
        }
        String roomKey = bind.getStoreId() + "#" + bind.getRoomId();
        long now = System.currentTimeMillis();
        Long last = delayedRefreshRoomKeys.get(roomKey);
        if (last != null && now - last < DELAY_REFRESH_DEDUP_MILLIS) {
            log.info("[BeancommOnlineStatus][gatewayOnlineDelayRefresh][跳过去重][roomKey={}, lastAgoMs={}]", roomKey, now - last);
            return;
        }
        delayedRefreshRoomKeys.put(roomKey, now);

        Long bindId = bind.getId();
        Long storeId = bind.getStoreId();
        Long roomId = bind.getRoomId();
        CompletableFuture.runAsync(() -> {
            try {
                for (int delaySeconds : GATEWAY_ONLINE_DELAY_REFRESH_SECONDS) {
                    ThreadUtil.sleep(delaySeconds * 1000L);
                    RoomDeviceBindDO latestBind = roomDeviceBindMapper.selectById(bindId);
                    if (latestBind == null || Boolean.TRUE.equals(latestBind.getDeleted())) {
                        log.warn("[BeancommOnlineStatus][gatewayOnlineDelayRefresh][绑定不存在，停止刷新][bindId={}, storeId={}, roomId={}]", bindId, storeId, roomId);
                        break;
                    }
                    refreshRoomStatusByBind(latestBind, "gateway_callback_online_delay_" + delaySeconds + "s");
                }
            } finally {
                delayedRefreshRoomKeys.remove(roomKey);
            }
        });
    }

    private void updateBindAndDeviceStatus(RoomDeviceBindDO bind,
                                           Integer onlineStatus,
                                           String onlineText,
                                           String statusJson,
                                           String source) {
        if (bind == null || bind.getId() == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();

        UpdateWrapper<RoomDeviceBindDO> bindUpdate = new UpdateWrapper<RoomDeviceBindDO>()
                .set(StrUtil.isNotBlank(onlineText), "beancomm_online_status", onlineText)
                .set(StrUtil.isNotBlank(statusJson), "beancomm_last_status", statusJson)
                .set("beancomm_sync_time", now)
                .set("beancomm_sync_status", 1)
                .set("beancomm_sync_msg", "翼数状态" + source + "同步")
                .set("update_time", now)
                .eq("id", bind.getId())
                .eq("deleted", false);
        roomDeviceBindMapper.update(null, bindUpdate);

        DeviceDO device = resolveDevice(bind);
        if (device == null || device.getId() == null) {
            log.info("[BeancommOnlineStatus][update][未找到h_device，仅更新绑定表][bindId={}, deviceId={}, deviceMac={}]",
                    bind.getId(), bind.getDeviceId(), bind.getDeviceMac());
            return;
        }

        boolean isDoorLock = DeviceTypeEnum.isDoorLock(device.getDeviceType())
                || RoomDeviceBindRoleEnum.isMasterLock(bind.getBindRole());
        UpdateWrapper<DeviceDO> deviceUpdate = new UpdateWrapper<DeviceDO>()
                .set(onlineStatus != null, "online_status", onlineStatus)
                .set(!isDoorLock && StrUtil.isNotBlank(statusJson), "last_broadcast", statusJson)
                .set(!isDoorLock, "last_broadcast_time", now)
                .set("update_time", now)
                .eq("id", device.getId())
                .eq("deleted", false);
        deviceMapper.update(null, deviceUpdate);
    }

    private DeviceDO resolveDevice(RoomDeviceBindDO bind) {
        if (bind.getDeviceId() != null) {
            DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
            if (device != null && !Boolean.TRUE.equals(device.getDeleted())) {
                return device;
            }
        }
        String mac = normalizeLocalMac(firstNotBlank(bind.getDeviceMac(), bind.getActiveDeviceMac(), bind.getBeancommMac()));
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        return deviceMapper.selectByDeviceMac(mac);
    }

    private void cascadeRoomBeancommDevicesOffline(RoomDeviceBindDO gatewayBind,
                                                   String statusJson,
                                                   String source) {
        if (gatewayBind == null || gatewayBind.getStoreId() == null || gatewayBind.getRoomId() == null) {
            return;
        }
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, gatewayBind.getStoreId())
                .eq(RoomDeviceBindDO::getRoomId, gatewayBind.getRoomId())
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                        .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType)));
        if (binds == null || binds.isEmpty()) {
            return;
        }
        for (RoomDeviceBindDO bind : binds) {
            updateBindAndDeviceStatus(bind, 0, "offline", statusJson, source);
        }
        log.warn("[BeancommOnlineStatus][cascadeOffline][网关离线，已级联房间翼数设备离线][gatewayBindId={}, storeId={}, roomId={}, count={}]",
                gatewayBind.getId(), gatewayBind.getStoreId(), gatewayBind.getRoomId(), binds.size());
    }

    private OnlineStatusValue resolveNotifyOnlineStatus(Map<String, Object> change) {
        Object value = firstChangeValue(change,
                CHANGE_ONLINE,
                CHANGE_ONLINE_STATUS,
                CHANGE_ONLINE_STATUS_CAMEL,
                CHANGE_CONNECTED,
                CHANGE_DEVICE_ONLINE,
                CHANGE_GATEWAY_ONLINE);
        OnlineStatusValue result = parseOnlineValue(value);
        result.source = "callback_explicit";
        return result;
    }

    private OnlineStatusValue resolveJsonOnlineStatus(JsonNode statusNode) {
        String value = textValue(statusNode, "online", "online_status", "onlineStatus", "connected");
        OnlineStatusValue result = parseOnlineValue(value);
        result.source = "room_status";
        // 有些状态快照只返回 status 对象，不返回 online 字段。出现在 /room/status 且有有效状态时，按在线兜底。
        if (result.status == null && hasNonNullField(statusNode, "status")) {
            return OnlineStatusValue.online("room_status_presence");
        }
        return result;
    }

    private boolean hasNonNullField(JsonNode node, String fieldName) {
        if (node == null || fieldName == null) {
            return false;
        }
        JsonNode value = node.get(fieldName);
        return value != null && !value.isNull();
    }

    private OnlineStatusValue parseOnlineValue(Object rawValue) {
        Object current = unwrapCurrentValue(rawValue);
        if (current == null) {
            return OnlineStatusValue.unknown();
        }
        if (current instanceof Boolean) {
            return Boolean.TRUE.equals(current) ? OnlineStatusValue.online("boolean") : OnlineStatusValue.offline("boolean");
        }
        if (current instanceof Number) {
            int value = ((Number) current).intValue();
            if (value == 1) {
                return OnlineStatusValue.online("number");
            }
            if (value == 0) {
                return OnlineStatusValue.offline("number");
            }
        }
        String text = String.valueOf(current).trim();
        String lower = text.toLowerCase(Locale.ROOT);
        if ("1".equals(lower) || "true".equals(lower) || "online".equals(lower) || "on".equals(lower)
                || "connected".equals(lower) || "connect".equals(lower) || "yes".equals(lower)
                || "在线".equals(text) || "上线".equals(text) || text.contains("在线") || text.contains("上线")) {
            return OnlineStatusValue.online("text");
        }
        if ("0".equals(lower) || "false".equals(lower) || "offline".equals(lower) || "off".equals(lower)
                || "disconnected".equals(lower) || "disconnect".equals(lower) || "no".equals(lower)
                || "离线".equals(text) || "下线".equals(text) || text.contains("离线") || text.contains("下线")) {
            return OnlineStatusValue.offline("text");
        }
        return OnlineStatusValue.unknown();
    }

    @SuppressWarnings("unchecked")
    private Object unwrapCurrentValue(Object rawValue) {
        if (rawValue == null) {
            return null;
        }
        if (rawValue instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) rawValue;
            Object current = getIgnoreCase(map, "current");
            if (current != null) {
                return current;
            }
            Object value = getIgnoreCase(map, "value");
            if (value != null) {
                return value;
            }
            Object status = getIgnoreCase(map, "status");
            if (status != null) {
                return status;
            }
        }
        return rawValue;
    }

    private Object firstChangeValue(Map<String, Object> change, String... keys) {
        if (change == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            Object value = getIgnoreCase(change, key);
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private Object getIgnoreCase(Map<String, Object> map, String key) {
        if (map == null || key == null) {
            return null;
        }
        Object value = map.get(key);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, Object> entry : map.entrySet()) {
            if (key.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean shouldInferOnlineByActivity(Map<String, Object> change) {
        if (change == null || change.isEmpty()) {
            return false;
        }
        // 透传 B4/B5、插卡取电、开关/灯光等状态变化都说明设备链路刚刚可达。
        return true;
    }

    private boolean isGatewayBind(RoomDeviceBindDO bind, BeancommDeviceNotifyDTO notifyDTO) {
        return isGatewayBind(bind, notifyDTO == null ? null : notifyDTO.getType());
    }

    private boolean isGatewayBind(RoomDeviceBindDO bind, String notifyType) {
        if (bind == null) {
            return false;
        }
        return Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)
                || BIND_ROLE_GATEWAY.equalsIgnoreCase(bind.getBindRole())
                || BEANCOMM_TYPE_GATEWAY.equalsIgnoreCase(bind.getBeancommDeviceType())
                || BEANCOMM_TYPE_GATEWAY.equalsIgnoreCase(notifyType);
    }

    private String buildNotifyStatusJson(BeancommDeviceNotifyDTO notifyDTO, String rawBody) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("source", "beancomm_callback");
        map.put("hotel_id", notifyDTO.getHotelId());
        map.put("room_uuid", notifyDTO.getRoomUuid());
        map.put("room_no", notifyDTO.getRoomNo());
        map.put("device_name", notifyDTO.getDeviceName());
        map.put("nick_name", notifyDTO.getNickName());
        map.put("type", notifyDTO.getType());
        map.put("mac", normalizeBeancommMac(notifyDTO.getMac()));
        map.put("sub_index", notifyDTO.getSubIndex());
        map.put("dloc_id", notifyDTO.getDlocId());
        map.put("online", notifyDTO.getOnline());
        map.put("change", notifyDTO.getChange());
        map.put("rawBody", rawBody);
        return JsonUtils.toJsonString(map);
    }

    private List<JsonNode> extractArray(JsonNode data) {
        if (data == null || data.isNull()) {
            return Collections.emptyList();
        }
        JsonNode arrayNode = data;
        if (!arrayNode.isArray()) {
            JsonNode nested = firstArrayNode(data, "data", "list", "rows", "devices", "device_list", "status_list");
            if (nested != null) {
                arrayNode = nested;
            }
        }
        if (!arrayNode.isArray()) {
            return Collections.emptyList();
        }
        List<JsonNode> list = new ArrayList<>();
        arrayNode.forEach(list::add);
        return list;
    }

    private JsonNode firstArrayNode(JsonNode root, String... names) {
        if (root == null || names == null) {
            return null;
        }
        for (String name : names) {
            JsonNode node = root.get(name);
            if (node != null && node.isArray()) {
                return node;
            }
        }
        return null;
    }

    private String textValue(JsonNode node, String... names) {
        if (node == null || names == null) {
            return null;
        }
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value == null || value.isNull()) {
                continue;
            }
            if (value.isBoolean()) {
                return value.asBoolean() ? "true" : "false";
            }
            if (value.isNumber()) {
                return value.asText();
            }
            String text = value.asText(null);
            if (StrUtil.isNotBlank(text)) {
                return text;
            }
        }
        return null;
    }

    private Integer intValue(JsonNode node, String... names) {
        if (node == null || names == null) {
            return null;
        }
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value == null || value.isNull()) {
                continue;
            }
            if (value.isInt() || value.isLong()) {
                return value.asInt();
            }
            try {
                return Integer.valueOf(value.asText());
            } catch (Exception ignored) {
                // ignore
            }
        }
        return null;
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String typeDlocKey(String type, Integer dlocId) {
        return lowerTrim(type) + "#" + dlocId;
    }

    private String lowerTrim(String value) {
        return value == null ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeBeancommMac(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.isEmpty()) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toLowerCase(Locale.ROOT);
    }

    private String normalizeLocalMac(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.isEmpty()) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
    }

    private int normalizeLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return DEFAULT_REFRESH_LIMIT;
        }
        return Math.min(limit, MAX_REFRESH_LIMIT);
    }

    private String showLimit(Integer limit) {
        return limit == null || limit <= 0 ? "ALL" : String.valueOf(limit);
    }

    private Long parseLongQuietly(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Long.valueOf(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isExplicitOnlineEvent(BeancommDeviceNotifyDTO notifyDTO, Map<String, Object> change) {
        if (notifyDTO != null && notifyDTO.getOnline() != null) {
            return true;
        }
        return firstChangeValue(change,
                CHANGE_ONLINE,
                CHANGE_ONLINE_STATUS,
                CHANGE_ONLINE_STATUS_CAMEL,
                CHANGE_CONNECTED,
                CHANGE_DEVICE_ONLINE,
                CHANGE_GATEWAY_ONLINE) != null;
    }

    private boolean tryAcquireRefreshLock() {
        try {
            Boolean locked = stringRedisTemplate.opsForValue().setIfAbsent(REDIS_REFRESH_LOCK_KEY,
                    String.valueOf(System.currentTimeMillis()), REFRESH_LOCK_SECONDS, TimeUnit.SECONDS);
            return Boolean.TRUE.equals(locked);
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][pendingRefresh][获取Redis锁失败，允许本机执行][error={}]", e.getMessage(), e);
            return true;
        }
    }

    private void releaseRefreshLock() {
        try {
            stringRedisTemplate.delete(REDIS_REFRESH_LOCK_KEY);
        } catch (Exception e) {
            log.warn("[BeancommOnlineStatus][pendingRefresh][释放Redis锁失败][error={}]", e.getMessage(), e);
        }
    }

    private void triggerStatusRefreshJobOnce() {
        Boolean firstTrigger = stringRedisTemplate.opsForValue().setIfAbsent(REDIS_TRIGGER_DEDUP_KEY,
                String.valueOf(System.currentTimeMillis()), TRIGGER_DEDUP_SECONDS, TimeUnit.SECONDS);
        if (!Boolean.TRUE.equals(firstTrigger)) {
            log.info("[BeancommOnlineStatus][triggerJob][触发去重窗口内，跳过重复触发]");
            return;
        }

        TRIGGER_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JobDO job = jobMapper.selectByHandlerName(STATUS_REFRESH_JOB_HANDLER_NAME);
                    if (job == null || job.getId() == null) {
                        log.warn("[BeancommOnlineStatus][triggerJob][未找到Quartz任务记录，改用本机兜底消费][handlerName={}]", STATUS_REFRESH_JOB_HANDLER_NAME);
                        refreshPendingStoreStatusRequests();
                        return;
                    }
                    schedulerManager.triggerJob(job.getId(), job.getHandlerName(), "pending");
                    log.info("[BeancommOnlineStatus][triggerJob][已自动触发一次Quartz刷新][jobId={}, handlerName={}]", job.getId(), job.getHandlerName());
                } catch (Exception e) {
                    log.warn("[BeancommOnlineStatus][triggerJob][触发Quartz失败，改用本机兜底消费][error={}]", e.getMessage(), e);
                    refreshPendingStoreStatusRequests();
                }
            }
        });
    }

    private void scheduleFallbackPendingDrain() {
        if (!fallbackDrainScheduled.compareAndSet(false, true)) {
            return;
        }
        TRIGGER_EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    ThreadUtil.sleep(1500L);
                    refreshPendingStoreStatusRequests();
                } finally {
                    fallbackDrainScheduled.set(false);
                    scheduleAgainIfPending();
                }
            }
        });
    }

    private void scheduleAgainIfPending() {
        try {
            Long size = stringRedisTemplate.opsForSet().size(REDIS_PENDING_STORE_SET_KEY);
            if (size != null && size > 0) {
                scheduleFallbackPendingDrain();
            }
        } catch (Exception ignored) {
            // ignore
        }
    }

    private String buildRoomStatusEmptyJson(StoreDO store, RoomDO room) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("source", "beancomm_room_status_empty");
        map.put("hotel_id", store == null ? null : store.getBeancommHotelId());
        map.put("store_id", store == null ? null : store.getId());
        map.put("room_id", room == null ? null : room.getId());
        map.put("room_uuid", room == null ? null : room.getBeancommRoomUuid());
        map.put("message", "翼数/room/status成功返回空数组，本地按房间翼数设备离线处理");
        return JsonUtils.toJsonString(map);
    }

    private int markMissingRoomBindsOffline(StoreDO store, RoomDO room, List<RoomDeviceBindDO> binds,
                                            Set<Long> updatedBindIds, List<JsonNode> statusList) {
        if (binds == null || binds.isEmpty()) {
            return 0;
        }
        String statusJson = buildRoomStatusMissingJson(store, room, statusList);
        int count = 0;
        for (RoomDeviceBindDO bind : binds) {
            if (bind == null || bind.getId() == null || updatedBindIds.contains(bind.getId())) {
                continue;
            }
            updateBindAndDeviceStatus(bind, 0, "offline", statusJson, "room_status_missing_offline");
            count++;
        }
        return count;
    }

    private void markRoomBindsOffline(List<RoomDeviceBindDO> binds, String statusJson, String source) {
        if (binds == null || binds.isEmpty()) {
            return;
        }
        for (RoomDeviceBindDO bind : binds) {
            updateBindAndDeviceStatus(bind, 0, "offline", statusJson, source);
        }
    }

    private String buildRoomStatusMissingJson(StoreDO store, RoomDO room, List<JsonNode> statusList) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("source", "beancomm_room_status_missing");
        map.put("hotel_id", store == null ? null : store.getBeancommHotelId());
        map.put("store_id", store == null ? null : store.getId());
        map.put("room_id", room == null ? null : room.getId());
        map.put("room_uuid", room == null ? null : room.getBeancommRoomUuid());
        map.put("remote_status_count", statusList == null ? 0 : statusList.size());
        map.put("message", "翼数/room/status未返回该本地绑定设备，本地按离线处理，避免残留在线");
        return JsonUtils.toJsonString(map);
    }

    private static class NamedThreadFactory implements ThreadFactory {
        private final String prefix;
        private final AtomicInteger index = new AtomicInteger(1);

        private NamedThreadFactory(String prefix) {
            this.prefix = prefix;
        }

        @Override
        public Thread newThread(Runnable runnable) {
            Thread thread = new Thread(runnable, prefix + index.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        }
    }

    private static class OnlineStatusValue {
        private Integer status;
        private String text;
        private String source;

        static OnlineStatusValue online(String source) {
            OnlineStatusValue value = new OnlineStatusValue();
            value.status = 1;
            value.text = "online";
            value.source = source;
            return value;
        }

        static OnlineStatusValue offline(String source) {
            OnlineStatusValue value = new OnlineStatusValue();
            value.status = 0;
            value.text = "offline";
            value.source = source;
            return value;
        }

        static OnlineStatusValue unknown() {
            OnlineStatusValue value = new OnlineStatusValue();
            value.status = null;
            value.text = null;
            value.source = "unknown";
            return value;
        }
    }
}
