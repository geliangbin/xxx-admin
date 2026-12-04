package com.nexloko.lkl.module.hotel.service.dashboard;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import com.nexloko.lkl.module.hotel.dal.mysql.evaluate.EvaluateMapper;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;


import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.NotifyRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.dashboard.DashboardMessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.dashboard.DashboardWorkOrderStatsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertStatusEnum;
import com.nexloko.lkl.module.hotel.enums.alert.NotifyStatusEnum;
import com.nexloko.lkl.module.system.dal.dataobject.permission.MenuDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.MenuMapper;
import com.nexloko.lkl.module.system.enums.permission.MenuTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 酒店首页驾驶舱 Service 实现。
 *
 * <p>实现原则：</p>
 * <ul>
 *     <li>首页所有数据必须带 storeId，不能做全库聚合。</li>
 *     <li>首页只统计关键指标，不做重型报表，避免拖慢登录首屏。</li>
 *     <li>列表只返回少量待办/异常项，复杂详情让用户跳转到业务页面处理。</li>
 * </ul>
 */
@Service
@Validated
public class DashboardServiceImpl implements DashboardService {

    /** 房间入住状态：入住中 */
    private static final Integer ROOM_LIVE_OCCUPIED = 1;
    /** 房间入住状态：空房 */
    private static final Integer ROOM_LIVE_VACANT = 2;
    /** 房间启用状态：启用 */
    private static final String ROOM_ENABLED = "1";
    /** 房间启用状态：停用 */
    private static final String ROOM_DISABLED = "0";
    /** 干净房 */
    private static final String CLEAN_STATE_CLEAN = "干净房";
    /** 脏房 */
    private static final String CLEAN_STATE_DIRTY = "脏房";
    /** 电量低阈值 */
    private static final int LOW_POWER_THRESHOLD = 20;

    @Resource
    private StoreMapper storeMapper;
    @Resource
    private EvaluateMapper evaluateMapper;
    @Resource
    private UserStoreService userStoreService;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;
    @Resource
    private CardRecordMapper cardRecordMapper;
    @Resource
    private ChatRecordMapper chatRecordMapper;
    @Resource
    private MessageMapper messageMapper;
    @Resource
    private RoomExtensionMapper roomExtensionMapper;
    @Resource
    private AlertEventMapper alertEventMapper;
    @Resource
    private NotifyRecordMapper notifyRecordMapper;
    @Resource
    private SelfIotDeviceStatusMapper selfIotDeviceStatusMapper;
    @Resource
    private MenuMapper menuMapper;
    @Resource
    private DashboardMessageMapper dashboardMessageMapper;
    @Resource
    private DashboardWorkOrderStatsMapper dashboardWorkOrderStatsMapper;

    @Override
    public DashboardOverviewRespVO getOverview(Long storeId) {
        DashboardOverviewRespVO resp = new DashboardOverviewRespVO();
        if (storeId == null) {
            return resp;
        }

        verifyStoreAccess(storeId);
        StoreDO store = storeMapper.selectByIdAndStoreId(storeId);
        fillStore(resp, storeId, store);

        List<RoomDO> rooms = selectRooms(storeId);
        List<RoomDeviceBindDO> binds = selectBinds(storeId);
        Map<Long, DeviceDO> deviceMap = selectDeviceMap(binds);
        Map<Long, SelfIotDeviceStatusDO> statusMap = selectStatusMap(binds);
        Set<Long> activeLiveRoomIds = selectActiveLiveRoomIds(storeId);
        Map<String, String> routeMap = buildRouteMap();
        resp.getRoutes().putAll(routeMap);

        fillRoomSummary(resp, rooms, binds, deviceMap, statusMap, activeLiveRoomIds);
        fillDeviceSummary(resp, binds, deviceMap, statusMap);
        fillTodaySummary(resp, storeId);
        fillReviewSummary(resp, storeId);
        fillRoomStatusChart(resp);
        fillQuickEntries(resp, routeMap);
        fillPendingTasks(resp, routeMap);
        fillWarningRooms(resp, rooms, binds, deviceMap, statusMap, routeMap);
        fillDeviceIssues(resp, binds, deviceMap, statusMap, rooms, routeMap);
        return resp;
    }

    private void fillStore(DashboardOverviewRespVO resp, Long storeId, StoreDO store) {
        DashboardOverviewRespVO.StoreCardVO vo = resp.getStore();
        vo.setStoreId(storeId);
        vo.setServerTime(LocalDateTime.now());
        if (store == null) {
            vo.setStoreName("当前门店");
            return;
        }
        vo.setStoreName(store.getName());
        vo.setAddress(store.getFullAddress() != null ? store.getFullAddress() : store.getAddress());
        vo.setContactPhone(store.getContactPhone() != null ? store.getContactPhone() : store.getCustomerPhone());
        vo.setLogoUrl(store.getLogoUrl());
    }

    private List<RoomDO> selectRooms(Long storeId) {
        return roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .orderByAsc(RoomDO::getBuildId)
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNickNum)
                .orderByAsc(RoomDO::getNum));
    }

    private List<RoomDeviceBindDO> selectBinds(Long storeId) {
        return roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByAsc(RoomDeviceBindDO::getRoomId)
                .orderByAsc(RoomDeviceBindDO::getDeviceType)
                .orderByAsc(RoomDeviceBindDO::getPositionNo));
    }

    private boolean isGatewayBind(RoomDeviceBindDO bind, DeviceDO device) {
        if (!Objects.equals(bind.getDeviceType(), DeviceTypeEnum.GATEWAY.getType())) {
            return false;
        }
        String beancommType = bind.getBeancommDeviceType();
        // 兼容历史上误标为网关的翼数取电设备；有原始类型时以翼数原始类型为准。
        if (beancommType != null && !beancommType.isBlank() && !"gateway".equalsIgnoreCase(beancommType.trim())) {
            return false;
        }
        if (bind.getDeviceId() == null) {
            // 早期翼数同步只写门店绑定和翼数 MAC，没有创建设备档案。
            return firstNotBlank(bind.getBeancommMac()) != null;
        }
        return device != null && !Boolean.TRUE.equals(device.getDeleted())
                && Objects.equals(device.getDeviceType(), DeviceTypeEnum.GATEWAY.getType());
    }

    private Map<Long, DeviceDO> selectDeviceMap(List<RoomDeviceBindDO> binds) {
        Set<Long> deviceIds = binds.stream()
                .map(RoomDeviceBindDO::getDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deviceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<DeviceDO> devices = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                .in(DeviceDO::getId, deviceIds));
        return devices.stream().collect(Collectors.toMap(DeviceDO::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 查询设备最近状态表。
     *
     * <p>门锁/网关每次属性上报后会刷新 h_self_iot_device_status，首页电量必须优先取这里的最新上报值，
     * 不能只读 h_room.power 或 h_device.power，否则容易出现旧值、空值或 255% 这种协议占位值。</p>
     */
    private Map<Long, SelfIotDeviceStatusDO> selectStatusMap(List<RoomDeviceBindDO> binds) {
        Set<Long> deviceIds = binds.stream()
                .map(RoomDeviceBindDO::getDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deviceIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<SelfIotDeviceStatusDO> statuses = selfIotDeviceStatusMapper.selectList(new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                .in(SelfIotDeviceStatusDO::getDeviceId, deviceIds)
                .eq(SelfIotDeviceStatusDO::getDeleted, false));
        return statuses.stream()
                .filter(item -> item.getDeviceId() != null)
                .collect(Collectors.toMap(SelfIotDeviceStatusDO::getDeviceId, Function.identity(), this::newerStatus));
    }

    private SelfIotDeviceStatusDO newerStatus(SelfIotDeviceStatusDO a, SelfIotDeviceStatusDO b) {
        LocalDateTime aTime = a.getLastReportTime() == null ? a.getUpdateTime() : a.getLastReportTime();
        LocalDateTime bTime = b.getLastReportTime() == null ? b.getUpdateTime() : b.getLastReportTime();
        if (aTime == null) {
            return b;
        }
        if (bTime == null) {
            return a;
        }
        return bTime.isAfter(aTime) ? b : a;
    }


    /**
     * 当前门店正在入住的房间 ID。
     *
     * <p>首页“入住中”和房态页点击后的筛选，都以有效入住单 h_live_order.status = 1 为准，
     * 避免 h_room.live_status 未及时同步时出现首页数量和房态列表数量不一致。</p>
     */
    private Set<Long> selectActiveLiveRoomIds(Long storeId) {
        if (storeId == null) {
            return Collections.emptySet();
        }
        List<LiveOrderDO> orders = liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .eq(LiveOrderDO::getDeleted, false)
                .isNotNull(LiveOrderDO::getRoomId));
        if (orders == null || orders.isEmpty()) {
            return Collections.emptySet();
        }
        return orders.stream()
                .map(LiveOrderDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private void fillRoomSummary(DashboardOverviewRespVO resp,
                                 List<RoomDO> rooms,
                                 List<RoomDeviceBindDO> binds,
                                 Map<Long, DeviceDO> deviceMap,
                                 Map<Long, SelfIotDeviceStatusDO> statusMap,
                                 Set<Long> activeLiveRoomIds) {
        DashboardOverviewRespVO.RoomSummaryVO vo = resp.getRoomSummary();
        Map<Long, RoomDO> roomMap = rooms.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (a, b) -> a));

        long total = rooms.size();
        long enabled = rooms.stream().filter(item -> ROOM_ENABLED.equals(String.valueOf(item.getStatus()))).count();
        long disabled = rooms.stream().filter(item -> ROOM_DISABLED.equals(String.valueOf(item.getStatus()))).count();
        Set<Long> activeRoomIds = activeLiveRoomIds == null ? Collections.emptySet() : activeLiveRoomIds;

        // 首页“入住中”必须和房态页 liveStatus=1 的筛选规则一致：以当前有效入住单为准。
        long occupied = rooms.stream()
                .filter(item -> item.getId() != null && activeRoomIds.contains(item.getId()))
                .count();

        // 首页“可用空房”不是所有非入住房，而是可直接安排入住的房：未入住 + 启用 + 干净房。
        // 点击后会带 liveStatus=0、useStatus=1、cleanState=干净房，房态页展示数量与这里保持一致。
        long vacant = rooms.stream()
                .filter(item -> item.getId() != null && !activeRoomIds.contains(item.getId()))
                .filter(item -> ROOM_ENABLED.equals(String.valueOf(item.getStatus())))
                .filter(item -> CLEAN_STATE_CLEAN.equals(item.getCleanState()))
                .count();

        long unknown = Math.max(0L, total - occupied - vacant);
        long clean = rooms.stream().filter(item -> CLEAN_STATE_CLEAN.equals(item.getCleanState())).count();
        long dirty = rooms.stream().filter(item -> CLEAN_STATE_DIRTY.equals(item.getCleanState())).count();

        Map<Long, RoomDeviceBindDO> lockBindMap = binds.stream()
                .filter(this::isMasterLockBind)
                .filter(item -> item.getRoomId() != null)
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, Function.identity(), (a, b) -> a));

        long lowPower = binds.stream().filter(this::isMasterLockBind)
                .filter(bind -> bind.getRoomId() != null)
                .filter(bind -> {
                    Integer power = resolvePower(bind, deviceMap, statusMap, roomMap.get(bind.getRoomId()));
                    return power != null && power < LOW_POWER_THRESHOLD;
                }).map(RoomDeviceBindDO::getRoomId).distinct().count();

        vo.setTotalRooms(total);
        vo.setEnabledRooms(enabled);
        vo.setDisabledRooms(disabled);
        vo.setOccupiedRooms(occupied);
        vo.setVacantRooms(vacant);
        vo.setUnknownRooms(unknown);
        vo.setCleanRooms(clean);
        vo.setDirtyRooms(dirty);
        vo.setRoomsWithoutLock(Math.max(0L, total - lockBindMap.size()));
        vo.setLowPowerRooms(lowPower);
        vo.setOccupancyRate(rate(occupied, total));
        vo.setDirtyRate(rate(dirty, total));
    }


    /**
     * 主门锁绑定判断。
     *
     * <p>新数据以 bind_role = MASTER_LOCK 为准；兼容旧数据中只写了 device_type=门锁的绑定。</p>
     */
    private boolean isMasterLockBind(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        return "MASTER_LOCK".equals(bind.getBindRole())
                || Objects.equals(bind.getDeviceType(), DeviceTypeEnum.DOOR_LOCK.getType());
    }

    private void fillDeviceSummary(DashboardOverviewRespVO resp,
                                   List<RoomDeviceBindDO> binds,
                                   Map<Long, DeviceDO> deviceMap,
                                   Map<Long, SelfIotDeviceStatusDO> statusMap) {
        DashboardOverviewRespVO.DeviceSummaryVO vo = resp.getDeviceSummary();
        long total = binds.size();
        long online = 0;
        long offline = 0;
        long unknown = 0;
        long gateway = 0;
        long lock = 0;
        long powerSwitch = 0;
        long beancomm = 0;
        long selfGateway = 0;

        for (RoomDeviceBindDO bind : binds) {
            Integer deviceType = bind.getDeviceType();
            DeviceDO device = deviceMap.get(bind.getDeviceId());
            if (isGatewayBind(bind, device)) {
                gateway++;
                if (bind.getDeviceId() != null && !Objects.equals(bind.getBindSource(), 2)) {
                    selfGateway++;
                }
            }
            if (Objects.equals(deviceType, DeviceTypeEnum.DOOR_LOCK.getType())) {
                lock++;
            }
            if (Objects.equals(deviceType, DeviceTypeEnum.POWER_SWITCH.getType())) {
                powerSwitch++;
            }
            if (Objects.equals(bind.getBindSource(), 2) || "BEANCOMM".equalsIgnoreCase(bind.getControlChannel())) {
                beancomm++;
            }
            Integer status = resolveOnlineStatus(statusMap.get(bind.getDeviceId()), bind, device);
            if (Objects.equals(status, 1)) {
                online++;
            } else if (Objects.equals(status, 0)) {
                offline++;
            } else {
                unknown++;
            }
        }

        // 无绑定网关时，设备档案中的离线状态不作为首页离线告警。
        if (gateway == 0) {
            unknown += offline;
            offline = 0;
        }
        vo.setBoundDevices(total);
        vo.setOnlineDevices(online);
        vo.setOfflineDevices(offline);
        vo.setUnknownDevices(unknown);
        vo.setGatewayCount(gateway);
        vo.setLockCount(lock);
        vo.setPowerSwitchCount(powerSwitch);
        vo.setBeancommDevices(beancomm);
        vo.setSelfGatewayDevices(selfGateway);
        vo.setOnlineRate(rate(online, total));
    }

    private void fillTodaySummary(DashboardOverviewRespVO resp, Long storeId) {
        DashboardOverviewRespVO.TodaySummaryVO vo = resp.getTodaySummary();
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(1);
        LocalDateTime now = LocalDateTime.now();

        vo.setTodayCheckInCount(countLiveOrder(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .ge(LiveOrderDO::getLiveInAt, start)
                .lt(LiveOrderDO::getLiveInAt, end)));

        vo.setTodayCheckoutDueCount(countLiveOrder(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .ge(LiveOrderDO::getLiveOutAt, start)
                .lt(LiveOrderDO::getLiveOutAt, end)));

        vo.setOverdueCheckoutCount(countLiveOrder(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getStatus, 1)
                .lt(LiveOrderDO::getLiveOutAt, now)));

        vo.setTodayCardCount(countCardRecord(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .ge(CardRecordDO::getCreateTime, start)
                .lt(CardRecordDO::getCreateTime, end)));

        vo.setEffectiveCardCount(countCardRecord(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.EFFECTIVE)
                .isNotNull(CardRecordDO::getValidTime)
                .gt(CardRecordDO::getValidTime, now)));

        vo.setPendingWriteCardCount(countCardRecord(new LambdaQueryWrapper<CardRecordDO>()
                .eq(CardRecordDO::getStoreId, storeId)
                .eq(CardRecordDO::getStatus, CardRecordStatusConstants.PENDING_WRITE)));

        // 只计客人发来的未读聊天：0/2/3 分别是文字、文件、图片；1 是工单消息。
        // h_message 属于独立业务通知，不叠加到聊天未读中。
        vo.setUnreadChatCount(countChatRecord(new LambdaQueryWrapper<ChatRecordDO>()
                .eq(ChatRecordDO::getStoreId, storeId)
                .eq(ChatRecordDO::getDeleted, false)
                .eq(ChatRecordDO::getType, 1)
                .eq(ChatRecordDO::getStatus, 0)
                .and(w -> w.isNull(ChatRecordDO::getMessageType)
                        .or().in(ChatRecordDO::getMessageType, 0, 2, 3))));

        List<DashboardOverviewRespVO.WorkOrderTypeCountVO> stats = loadWorkOrderStats(storeId);
        resp.setPendingWorkOrderTypes(stats);
        vo.setPendingWorkOrderCount(stats.stream().mapToLong(x -> x.getCount() == null ? 0 : x.getCount()).sum());

        // 首页右侧单独统计疑似飞房；左侧普通异常告警必须排除该事件类型，避免重复计数。
        vo.setFlyRoomAlertCount(countAlert(new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, storeId)
                .eq(AlertEventDO::getDeleted, false)
                .eq(AlertEventDO::getEventType, AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode())
                .eq(AlertEventDO::getStatus, AlertStatusEnum.UNHANDLED)));

        vo.setPendingAlertCount(countAlert(new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, storeId)
                .eq(AlertEventDO::getDeleted, false)
                .eq(AlertEventDO::getStatus, AlertStatusEnum.UNHANDLED)
                .ne(AlertEventDO::getEventType, AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode())));

        vo.setFailedNotifyCount(countNotify(new LambdaQueryWrapper<NotifyRecordDO>()
                .eq(NotifyRecordDO::getStoreId, storeId)
                .eq(NotifyRecordDO::getSendStatus, NotifyStatusEnum.FAILED)));
    }

    /** 当前门店的工单待处理分布；固定展示6类（含0数量），异常类型并入“其他”。 */
    @Override
    public List<DashboardOverviewRespVO.WorkOrderTypeCountVO> getWorkOrderStats(Long storeId) {
        verifyStoreAccess(storeId);
        return loadWorkOrderStats(storeId);
    }

    private List<DashboardOverviewRespVO.WorkOrderTypeCountVO> loadWorkOrderStats(Long storeId) {
        Map<Integer, Long> counts = new HashMap<>();
        long other = 0L;
        for (DashboardWorkOrderStatsMapper.PendingTypeCount row : dashboardWorkOrderStatsMapper.selectPendingTypeCounts(storeId)) {
            long count = row.getCnt() == null ? 0 : row.getCnt();
            Integer type = row.getType();
            if (type != null && type >= 1 && type <= 6) {
                counts.merge(type, count, Long::sum);
            } else {
                other += count;
            }
        }
        String[] names = { "续住", "预约清洁", "换房", "送物", "开发票", "退房" };
        List<DashboardOverviewRespVO.WorkOrderTypeCountVO> stats = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            stats.add(new DashboardOverviewRespVO.WorkOrderTypeCountVO(i, names[i - 1], counts.getOrDefault(i, 0L)));
        }
        if (other > 0) {
            stats.add(new DashboardOverviewRespVO.WorkOrderTypeCountVO(0, "其他/未分类", other));
        }
        return stats;
    }

    /** 近7个自然日有效评价；无评价不伪造0分，前端显示「暂无」。 */
    private void fillReviewSummary(DashboardOverviewRespVO resp, Long storeId) {
        LocalDateTime from = LocalDate.now().minusDays(6).atStartOfDay();
        LocalDateTime to = LocalDate.now().plusDays(1).atStartOfDay();
        List<EvaluateDO> reviews = evaluateMapper.selectList(new LambdaQueryWrapper<EvaluateDO>()
                .select(EvaluateDO::getScore)
                .eq(EvaluateDO::getStoreId, storeId)
                .eq(EvaluateDO::getDeleted, false)
                .eq(EvaluateDO::getStatus, 1)
                .ge(EvaluateDO::getCreateTime, from)
                .lt(EvaluateDO::getCreateTime, to)
                .between(EvaluateDO::getScore, 1, 5));
        DashboardOverviewRespVO.ReviewSummaryVO target = resp.getReviewSummary();
        target.setReviewCount((long) reviews.size());
        target.setNegativeCount(reviews.stream().filter(r -> r.getScore() <= 2).count());
        if (!reviews.isEmpty()) {
            target.setAverageScore(BigDecimal.valueOf(reviews.stream().mapToInt(EvaluateDO::getScore).average().orElse(0.0))
                    .setScale(1, RoundingMode.HALF_UP));
        }
    }

    /** 店铺权限使用当前后台的门店授权规则，不允许仅凭 storeId 横向读取其他门店。 */
    private void verifyStoreAccess(Long storeId) {
        if (storeId == null || !userStoreService.getLoginAuthorizedStoreIds().contains(storeId)) {
            throw exception(HOTEL_DASHBOARD_118);
        }
    }

    /** 首页各数字均可点击。详情与汇总使用同一套状态口径；分页限制防止一次拉取海量数据。 */
    @Override
    public DashboardDetailsRespVO getDetails(Long storeId, String type, Integer pageNo, Integer pageSize, String keyword) {
        verifyStoreAccess(storeId);
        // 仅允许轻量关键词查询；分页在过滤后执行，确保 total 与列表一致。
        String normalizedKeyword = keyword == null ? null : keyword.trim();
        if (normalizedKeyword != null && normalizedKeyword.length() > 64) {
            throw exception(HOTEL_DASHBOARD_119);
        }
        final String search = normalizedKeyword != null && !normalizedKeyword.isEmpty() ? normalizedKeyword : null;
        int pn = pageNo == null ? 1 : Math.max(1, pageNo);
        int ps = pageSize == null ? 20 : Math.max(1, Math.min(pageSize, 50));
        DashboardDetailsRespVO result = new DashboardDetailsRespVO();
        result.setType(type);
        result.setPageNo(pn);
        result.setPageSize(ps);
        LocalDateTime dayStart = LocalDate.now().atStartOfDay();
        LocalDateTime dayEnd = dayStart.plusDays(1);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime reviewFrom = LocalDate.now().minusDays(6).atStartOfDay();

        if (Arrays.asList("OCCUPIED", "VACANT", "DIRTY", "LOW_POWER", "OFFLINE").contains(type)) {
            List<RoomDO> rooms = selectRooms(storeId);
            List<RoomDeviceBindDO> binds = selectBinds(storeId);
            Map<Long, RoomDO> roomMap = rooms.stream().filter(x -> x.getId() != null)
                    .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (a, b) -> a));
            Set<Long> active = selectActiveLiveRoomIds(storeId);
            List<DashboardDetailsRespVO.ItemVO> items = new ArrayList<>();
            if ("OCCUPIED".equals(type) || "VACANT".equals(type) || "DIRTY".equals(type)) {
                for (RoomDO room : rooms) {
                    boolean occupied = active.contains(room.getId());
                    boolean included = "OCCUPIED".equals(type) ? occupied : "VACANT".equals(type)
                            ? !occupied && ROOM_ENABLED.equals(room.getStatus()) && CLEAN_STATE_CLEAN.equals(room.getCleanState())
                            : CLEAN_STATE_DIRTY.equals(room.getCleanState());
                    if (!included) continue;
                    DashboardDetailsRespVO.ItemVO item = baseRoomDetail(room);
                    item.setTitle("OCCUPIED".equals(type) ? "正在入住" : "VACANT".equals(type) ? "可用空房" : "待清洁房间");
                    item.setStatus(occupied ? "入住中" : "未入住");
                    item.setDescription("清洁状态：" + firstNotBlank(room.getCleanState(), "未设置"));
                    items.add(item);
                }
            } else {
                Map<Long, DeviceDO> devices = selectDeviceMap(binds);
                if ("OFFLINE".equals(type)
                        && binds.stream().noneMatch(bind -> isGatewayBind(bind, devices.get(bind.getDeviceId())))) {
                    return result;
                }
                Map<Long, SelfIotDeviceStatusDO> statuses = selectStatusMap(binds);
                Set<Long> usedRoomIds = new HashSet<>();
                for (RoomDeviceBindDO bind : binds) {
                    if ("LOW_POWER".equals(type) && (!isMasterLockBind(bind) || bind.getRoomId() == null)) continue;
                    DeviceDO device = devices.get(bind.getDeviceId());
                    SelfIotDeviceStatusDO status = statuses.get(bind.getDeviceId());
                    RoomDO room = roomMap.get(bind.getRoomId());
                    Integer power = resolvePower(status, device, room);
                    if ("LOW_POWER".equals(type) && (power == null || power >= LOW_POWER_THRESHOLD
                            || !usedRoomIds.add(bind.getRoomId()))) continue;
                    if ("OFFLINE".equals(type) && !Objects.equals(resolveOnlineStatus(status, bind, device), 0)) continue;
                    DashboardDetailsRespVO.ItemVO item = room == null ? new DashboardDetailsRespVO.ItemVO() : baseRoomDetail(room);
                    item.setId(bind.getId());
                    item.setRoomId(bind.getRoomId());
                    item.setDeviceMac(firstNotBlank(bind.getDeviceMac(), device == null ? null : device.getDeviceMac()));
                    item.setPower(power);
                    item.setTitle(firstNotBlank(bind.getBeancommDeviceName(), device == null ? null : device.getDeviceName(), "LOW_POWER".equals(type) ? "门锁" : "绑定设备"));
                    item.setDescription("LOW_POWER".equals(type) ? "门锁电量低于" + LOW_POWER_THRESHOLD + "%" : "设备当前离线");
                    item.setStatus("LOW_POWER".equals(type) ? "低电量" : "离线");
                    items.add(item);
                }
            }
            if (search != null) {
                String q = search.toLowerCase(Locale.ROOT);
                items.removeIf(item -> !matchesKeyword(q, item));
            }
            return sliceDetails(result, items, pn, ps);
        }
        if ("DUE".equals(type) || "OVERDUE".equals(type)) {
            LambdaQueryWrapper<LiveOrderDO> w = new LambdaQueryWrapper<LiveOrderDO>()
                    .eq(LiveOrderDO::getStoreId, storeId).eq(LiveOrderDO::getStatus, 1)
                    .eq(LiveOrderDO::getDeleted, false);
            if ("DUE".equals(type)) w.ge(LiveOrderDO::getLiveOutAt, dayStart).lt(LiveOrderDO::getLiveOutAt, dayEnd);
            else w.lt(LiveOrderDO::getLiveOutAt, now);
            if (search != null) w.like(LiveOrderDO::getCode, search);
            w.orderByAsc(LiveOrderDO::getLiveOutAt).orderByAsc(LiveOrderDO::getId);
            IPage<LiveOrderDO> page = liveOrderMapper.selectPage(new Page<>(pn, ps), w);
            List<DashboardDetailsRespVO.ItemVO> items = page.getRecords().stream().map(x -> {
                DashboardDetailsRespVO.ItemVO item = detailItem(x.getId(), x.getRoomId(), "入住单 " + firstNotBlank(x.getCode(), String.valueOf(x.getId())),
                        "DUE".equals(type) ? "今日应退房" : "超时未退房", "待退房", x.getLiveOutAt());
                return item;
            }).collect(Collectors.toList());
            return pageDetails(storeId, result, page.getTotal(), items);
        }
        if ("ALERT".equals(type) || "FLY".equals(type)) {
            LambdaQueryWrapper<AlertEventDO> w = new LambdaQueryWrapper<AlertEventDO>()
                    .eq(AlertEventDO::getStoreId, storeId).eq(AlertEventDO::getDeleted, false)
                    .eq(AlertEventDO::getStatus, AlertStatusEnum.UNHANDLED)
                    .eq("FLY".equals(type), AlertEventDO::getEventType, AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode())
                    .ne("ALERT".equals(type), AlertEventDO::getEventType, AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode())
                    .orderByDesc(AlertEventDO::getEventTime).orderByDesc(AlertEventDO::getId);
            if (search != null) {
                w.and(n -> n.like(AlertEventDO::getRoomNo, search)
                        .or().like(AlertEventDO::getEventTitle, search)
                        .or().like(AlertEventDO::getEventBrief, search));
            }
            IPage<AlertEventDO> page = alertEventMapper.selectPage(new Page<>(pn, ps), w);
            return pageDetails(storeId, result, page.getTotal(), page.getRecords().stream().map(x -> {
                DashboardDetailsRespVO.ItemVO item = detailItem(x.getId(), x.getRoomId(),
                        firstNotBlank(x.getEventTitle(), "风险告警"), firstNotBlank(x.getEventBrief(), "等待核查"), "待处理", x.getEventTime());
                item.setRoomNo(x.getRoomNo());
                item.setDeviceMac(x.getDeviceMac());
                return item;
            }).collect(Collectors.toList()));
        }
        if ("REVIEW".equals(type) || "POOR_REVIEW".equals(type)) {
            LambdaQueryWrapper<EvaluateDO> w = new LambdaQueryWrapper<EvaluateDO>()
                    .eq(EvaluateDO::getStoreId, storeId).eq(EvaluateDO::getDeleted, false)
                    .eq(EvaluateDO::getStatus, 1).between(EvaluateDO::getScore, 1, 5)
                    .ge(EvaluateDO::getCreateTime, reviewFrom).lt(EvaluateDO::getCreateTime, dayEnd)
                    .le("POOR_REVIEW".equals(type), EvaluateDO::getScore, 2)
                    .orderByDesc(EvaluateDO::getCreateTime).orderByDesc(EvaluateDO::getId);
            if (search != null) w.like(EvaluateDO::getContent, search);
            IPage<EvaluateDO> page = evaluateMapper.selectPage(new Page<>(pn, ps), w);
            return pageDetails(storeId, result, page.getTotal(), page.getRecords().stream().map(x -> {
                DashboardDetailsRespVO.ItemVO item = detailItem(x.getId(), x.getRoomId(), "住客评价", firstNotBlank(x.getContent(), "无文字评价"),
                        x.getScore() <= 2 ? "差评待关注" : "已评价", x.getCreateTime());
                item.setScore(x.getScore());
                return item;
            }).collect(Collectors.toList()));
        }
        if ("WORK_ORDER".equals(type)) {
            LambdaQueryWrapper<RoomExtensionDO> w = new LambdaQueryWrapper<RoomExtensionDO>()
                    .eq(RoomExtensionDO::getStoreId, storeId).eq(RoomExtensionDO::getStatus, 0)
                    .eq(RoomExtensionDO::getDeleted, false);
            if (search != null) w.and(q -> q.like(RoomExtensionDO::getRemark, search).or().like(RoomExtensionDO::getReason, search));
            IPage<RoomExtensionDO> page = roomExtensionMapper.selectPage(new Page<>(pn, ps),
                    w.orderByDesc(RoomExtensionDO::getCreateTime).orderByDesc(RoomExtensionDO::getId));
            return pageDetails(storeId, result, page.getTotal(), page.getRecords().stream().map(x ->
                    detailItem(x.getId(), x.getRoomId(), "客需待办", firstNotBlank(x.getRemark(), x.getReason(), "等待处理"), "待处理", x.getCreateTime()))
                    .collect(Collectors.toList()));
        }
        if ("CARD".equals(type) || "CARD_ALL".equals(type)) {
            LambdaQueryWrapper<CardRecordDO> w = new LambdaQueryWrapper<CardRecordDO>()
                    .eq(CardRecordDO::getStoreId, storeId)
                    .eq("CARD".equals(type), CardRecordDO::getStatus, CardRecordStatusConstants.PENDING_WRITE)
                    .eq(CardRecordDO::getDeleted, false);
            if (search != null) w.like(CardRecordDO::getCardType, search);
            IPage<CardRecordDO> page = cardRecordMapper.selectPage(new Page<>(pn, ps),
                    w.orderByDesc(CardRecordDO::getCreateTime).orderByDesc(CardRecordDO::getId));
            return pageDetails(storeId, result, page.getTotal(), page.getRecords().stream().map(x ->
                    detailItem(x.getId(), x.getRoomId(), "CARD".equals(type) ? "待写卡确认" : "制卡记录",
                            firstNotBlank(x.getCardType(), "房卡"), "CARD".equals(type) ? "待确认" : "状态" + x.getStatus(), x.getCreateTime()))
                    .collect(Collectors.toList()));
        }
        if ("CHAT".equals(type) || "CHAT_ALL".equals(type)) {
            // 在 MySQL 层 UNION ALL + LIMIT，避免全表加载到 JVM 再分页。
            boolean unreadOnly = "CHAT".equals(type);
            long total = dashboardMessageMapper.countMessages(storeId, unreadOnly, search);
            long offset = ((long) pn - 1) * ps;
            List<DashboardDetailsRespVO.ItemVO> items = offset >= total
                    ? Collections.emptyList()
                    : dashboardMessageMapper.selectMessages(storeId, unreadOnly, search, offset, ps);
            return pageDetails(storeId, result, total, items);
        }
        throw exception(HOTEL_DASHBOARD_120);
    }

    @Override
    public DashboardDetailsRespVO getChatMessagePage(Long storeId, Integer pageNo, Integer pageSize,
            String keyword, Integer status, String source, String orderCode, String roomNo,
            Long recordId, LocalDateTime beginTime, LocalDateTime endTime, Integer senderType) {
        verifyStoreAccess(storeId);
        if (status != null && status != 0 && status != 1 && status != 2) {
            throw exception(HOTEL_DASHBOARD_121);
        }
        if (source != null && !source.isEmpty() && !"CHAT_RECORD".equals(source) && !"MESSAGE".equals(source)) {
            throw exception(HOTEL_DASHBOARD_122);
        }
        if (senderType != null && senderType != 0 && senderType != 1) {
            throw exception(HOTEL_DASHBOARD_123);
        }
        if (recordId != null && recordId <= 0) {
            throw exception(HOTEL_DASHBOARD_124);
        }
        if (beginTime != null && endTime != null && beginTime.isAfter(endTime)) {
            throw exception(HOTEL_DASHBOARD_125);
        }
        if (source != null && source.isEmpty()) source = null;
        String search = normalizeChatFilter(keyword, 64, "关键词");
        String order = normalizeChatFilter(orderCode, 64, "订单编号");
        String room = normalizeChatFilter(roomNo, 50, "房号");
        int pn = pageNo == null ? 1 : Math.max(1, pageNo);
        int ps = pageSize == null ? 20 : Math.max(1, Math.min(50, pageSize));
        long total = dashboardMessageMapper.countMessagesFiltered(storeId, status, source, search,
                order, room, recordId, beginTime, endTime, senderType);
        long offset = ((long) pn - 1) * ps;
        List<DashboardDetailsRespVO.ItemVO> items = offset >= total
                ? Collections.emptyList()
                : dashboardMessageMapper.selectMessagesFiltered(storeId, status, source, search,
                order, room, recordId, beginTime, endTime, senderType, offset, ps);
        DashboardDetailsRespVO result = new DashboardDetailsRespVO();
        result.setType("CHAT_ALL");
        result.setPageNo(pn);
        result.setPageSize(ps);
        return pageDetails(storeId, result, total, items);
    }

    private String normalizeChatFilter(String raw, int limit, String name) {
        if (raw == null || raw.trim().isEmpty()) return null;
        String value = raw.trim();
        if (value.length() > limit) {
            throw exception(HOTEL_DASHBOARD_126, name, limit);
        }
        return value;
    }

    private boolean matchesKeyword(String q, DashboardDetailsRespVO.ItemVO item) {
        return containsLower(item.getRoomNo(), q) || containsLower(item.getTitle(), q)
                || containsLower(item.getDescription(), q) || containsLower(item.getDeviceMac(), q);
    }

    private boolean containsLower(String value, String keyword) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(keyword);
    }

    private DashboardDetailsRespVO.ItemVO baseRoomDetail(RoomDO x) {
        DashboardDetailsRespVO.ItemVO item = new DashboardDetailsRespVO.ItemVO();
        item.setId(x.getId());
        item.setRoomId(x.getId());
        item.setRoomNo(firstNotBlank(x.getNickNum(), x.getNum(), String.valueOf(x.getId())));
        return item;
    }

    private DashboardDetailsRespVO.ItemVO detailItem(Long id, Long roomId, String title, String description,
                                                       String status, LocalDateTime occurredAt) {
        DashboardDetailsRespVO.ItemVO item = new DashboardDetailsRespVO.ItemVO();
        item.setId(id);
        item.setRoomId(roomId);
        item.setTitle(title);
        item.setDescription(description);
        item.setStatus(status);
        item.setOccurredAt(occurredAt);
        return item;
    }

    private DashboardDetailsRespVO pageDetails(Long storeId, DashboardDetailsRespVO result, long total,
                                                List<DashboardDetailsRespVO.ItemVO> items) {
        // 订单、评价、工单等实体仅存 roomId。按当前页房间 ID 批量补齐房号，杜绝显示房间#12345。
        Set<Long> roomIds = items.stream()
                .filter(item -> item.getRoomId() != null && isBlank(item.getRoomNo()))
                .map(DashboardDetailsRespVO.ItemVO::getRoomId)
                .collect(Collectors.toSet());
        if (!roomIds.isEmpty()) {
            Map<Long, RoomDO> map = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                    .eq(RoomDO::getStoreId, storeId).eq(RoomDO::getDeleted, false)
                    .in(RoomDO::getId, roomIds)).stream()
                    .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (a, b) -> a));
            for (DashboardDetailsRespVO.ItemVO item : items) {
                RoomDO room = map.get(item.getRoomId());
                if (room != null && isBlank(item.getRoomNo())) {
                    item.setRoomNo(firstNotBlank(room.getNickNum(), room.getNum(), String.valueOf(room.getId())));
                }
            }
        }
        result.setTotal(total);
        result.setList(items);
        return result;
    }

    private DashboardDetailsRespVO sliceDetails(DashboardDetailsRespVO result,
                                                List<DashboardDetailsRespVO.ItemVO> items, int pn, int ps) {
        result.setTotal((long) items.size());
        long start = ((long) pn - 1) * ps;
        if (start >= items.size()) return result;
        result.setList(items.subList((int) start, (int) Math.min(items.size(), start + ps)));
        return result;
    }

    private void fillRoomStatusChart(DashboardOverviewRespVO resp) {
        DashboardOverviewRespVO.RoomSummaryVO room = resp.getRoomSummary();
        resp.getRoomStatusChart().add(new DashboardOverviewRespVO.NameValueVO("入住中", room.getOccupiedRooms()));
        resp.getRoomStatusChart().add(new DashboardOverviewRespVO.NameValueVO("空房", room.getVacantRooms()));
        resp.getRoomStatusChart().add(new DashboardOverviewRespVO.NameValueVO("脏房", room.getDirtyRooms()));
        resp.getRoomStatusChart().add(new DashboardOverviewRespVO.NameValueVO("停用", room.getDisabledRooms()));
        resp.getRoomStatusChart().add(new DashboardOverviewRespVO.NameValueVO("未绑锁", room.getRoomsWithoutLock()));
    }

    private void fillQuickEntries(DashboardOverviewRespVO resp, Map<String, String> routeMap) {
        addQuickEntry(resp, "房态管理", "看入住、空房、脏房，直接办理入住/退房", "ep:house", getRoute(routeMap, "roomInfo"), "核心", "blue");
        addQuickEntry(resp, "入住订单", "查询入住、续住、换房、退房", "ep:calendar", getRoute(routeMap, "liveOrder"), null, "green");
        addQuickEntry(resp, "制卡中心", "制房卡、通卡、删卡、分析卡片", "ep:credit-card", getRoute(routeMap, "writeCard"), null, "gold");
        addQuickEntry(resp, "设备管理", "绑定网关/门锁，查看在线和电量", "ep:cpu", getRoute(routeMap, "selfIotDevice"), null, "purple");
        // 快捷入口仍代表“所有未处理告警”，故合并两类互斥计数；首页待办则仅显示其他异常告警。
        addQuickEntry(resp, "飞房告警", "处理非入住期开锁、通电、制卡等风险", "ep:warning", getRoute(routeMap, "flyRoom"),
                String.valueOf(resp.getTodaySummary().getPendingAlertCount() + resp.getTodaySummary().getFlyRoomAlertCount()), "red");
        addQuickEntry(resp, "聊天与通知", "查看普通聊天及独立通知；工单请到客需工单", "ep:chat-dot-round", firstNotBlank(getRoute(routeMap, "chatMessage"), getRoute(routeMap, "roomExtension")), null, "purple");
    }

    private void addQuickEntry(DashboardOverviewRespVO resp, String title, String description, String icon,
                               String routePath, String badgeText, String theme) {
        if (isBlank(routePath)) {
            return;
        }
        DashboardOverviewRespVO.QuickEntryVO vo = new DashboardOverviewRespVO.QuickEntryVO();
        vo.setTitle(title);
        vo.setDescription(description);
        vo.setIcon(icon);
        vo.setRoutePath(routePath);
        vo.setBadgeText(badgeText);
        vo.setTheme(theme);
        resp.getQuickEntries().add(vo);
    }

    private void fillPendingTasks(DashboardOverviewRespVO resp, Map<String, String> routeMap) {
        DashboardOverviewRespVO.TodaySummaryVO today = resp.getTodaySummary();
        addTaskIfNeeded(resp, "ALERT", "待处理异常告警", "其他未处理风险事件", getRoute(routeMap, "flyRoom"), 3, today.getPendingAlertCount());
        addTaskIfNeeded(resp, "WORK_ORDER", "待处理工单", "独立工单按续住、清洁、换房、送物、发票和退房分类", firstNotBlank(getRoute(routeMap, "roomExtension"), getRoute(routeMap, "chatRecord")), 2, today.getPendingWorkOrderCount());
        addTaskIfNeeded(resp, "CHAT", "未读客人聊天", "仅统计客人发送且未读的普通聊天，不含工单与通知", getRoute(routeMap, "chatMessage"), 2, today.getUnreadChatCount());
        addTaskIfNeeded(resp, "CHECKOUT", "今日应退房", "建议前台提前确认续住或退房", getRoute(routeMap, "liveOrder"), 1, today.getTodayCheckoutDueCount());
        addTaskIfNeeded(resp, "OVERDUE", "已过退房时间", "入住单已过离店时间但仍未退房", getRoute(routeMap, "liveOrder"), 3, today.getOverdueCheckoutCount());
        if (resp.getPendingTasks().isEmpty()) {
            DashboardOverviewRespVO.PendingTaskVO vo = new DashboardOverviewRespVO.PendingTaskVO();
            vo.setType("OK");
            vo.setTitle("今日暂无紧急待办");
            vo.setContent("房态、客需、告警目前处于稳定状态");
            vo.setRoutePath(getRoute(routeMap, "roomInfo"));
            vo.setLevel(0);
            vo.setCount(0L);
            resp.getPendingTasks().add(vo);
        }
    }

    private void addTaskIfNeeded(DashboardOverviewRespVO resp, String type, String title, String content,
                                 String routePath, Integer level, Long count) {
        if (count == null || count <= 0) {
            return;
        }
        DashboardOverviewRespVO.PendingTaskVO vo = new DashboardOverviewRespVO.PendingTaskVO();
        vo.setType(type);
        vo.setTitle(title);
        vo.setContent(content);
        vo.setRoutePath(routePath);
        vo.setLevel(level);
        vo.setCount(count);
        resp.getPendingTasks().add(vo);
    }

    private void fillWarningRooms(DashboardOverviewRespVO resp,
                                  List<RoomDO> rooms,
                                  List<RoomDeviceBindDO> binds,
                                  Map<Long, DeviceDO> deviceMap,
                                  Map<Long, SelfIotDeviceStatusDO> statusMap,
                                  Map<String, String> routeMap) {
        Set<Long> lockRoomIds = binds.stream()
                .filter(this::isMasterLockBind)
                .map(RoomDeviceBindDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, RoomDeviceBindDO> roomLockBindMap = binds.stream()
                .filter(this::isMasterLockBind)
                .filter(item -> item.getRoomId() != null)
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, Function.identity(), (a, b) -> a));

        for (RoomDO room : rooms) {
            if (resp.getWarningRooms().size() >= 12) {
                break;
            }
            RoomDeviceBindDO lockBind = roomLockBindMap.get(room.getId());
            Integer power = lockBind == null ? normalizePower(parseInt(room.getPower())) : resolvePower(lockBind, deviceMap, statusMap, room);
            String reason = null;
            if (!lockRoomIds.contains(room.getId())) {
                reason = "未绑定门锁";
            } else if (CLEAN_STATE_DIRTY.equals(room.getCleanState())) {
                reason = "脏房待清洁";
            } else if (power != null && power < LOW_POWER_THRESHOLD) {
                reason = "门锁低电量";
            }
            if (reason == null) {
                continue;
            }
            DashboardOverviewRespVO.WarningRoomVO vo = new DashboardOverviewRespVO.WarningRoomVO();
            vo.setRoomId(room.getId());
            vo.setRoomNo(firstNotBlank(room.getNickNum(), room.getNum(), String.valueOf(room.getId())));
            vo.setBuildName(room.getBuildId() == null ? null : "楼栋" + room.getBuildId());
            vo.setFloorName(room.getFloorId() == null ? null : "楼层" + room.getFloorId());
            vo.setCleanState(room.getCleanState());
            vo.setLiveStatus(room.getLiveStatus());
            vo.setPower(power == null ? null : String.valueOf(power));
            vo.setHasMasterLock(lockRoomIds.contains(room.getId()));
            vo.setReason(reason);
            vo.setRoutePath(appendQuery(getRoute(routeMap, "roomInfo"), "roomId", room.getId()));
            resp.getWarningRooms().add(vo);
        }
    }

    private void fillDeviceIssues(DashboardOverviewRespVO resp,
                                  List<RoomDeviceBindDO> binds,
                                  Map<Long, DeviceDO> deviceMap,
                                  Map<Long, SelfIotDeviceStatusDO> statusMap,
                                  List<RoomDO> rooms,
                                  Map<String, String> routeMap) {
        boolean gatewayBound = resp.getDeviceSummary().getGatewayCount() > 0;
        Map<Long, RoomDO> roomMap = rooms.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (a, b) -> a));

        for (RoomDeviceBindDO bind : binds) {
            if (resp.getDeviceIssues().size() >= 10) {
                break;
            }
            DeviceDO device = deviceMap.get(bind.getDeviceId());
            SelfIotDeviceStatusDO status = statusMap.get(bind.getDeviceId());
            RoomDO room = roomMap.get(bind.getRoomId());
            Integer onlineStatus = resolveOnlineStatus(status, bind, device);
            if (!gatewayBound && Objects.equals(onlineStatus, 0)) {
                onlineStatus = null;
            }
            Integer power = resolvePower(status, device, room);
            String reason = null;
            if (Objects.equals(onlineStatus, 0)) {
                reason = "设备离线";
            } else if (power != null && power < LOW_POWER_THRESHOLD) {
                reason = "设备低电量";
            }
            if (reason == null) {
                continue;
            }
            DashboardOverviewRespVO.DeviceIssueVO vo = new DashboardOverviewRespVO.DeviceIssueVO();
            vo.setBindId(bind.getId());
            vo.setRoomId(bind.getRoomId());
            vo.setRoomNo(room == null ? null : firstNotBlank(room.getNickNum(), room.getNum(), String.valueOf(room.getId())));
            vo.setDeviceMac(firstNotBlank(bind.getDeviceMac(), device == null ? null : device.getDeviceMac()));
            vo.setDeviceName(firstNotBlank(bind.getBeancommDeviceName(), bind.getProductName(), device == null ? null : device.getDeviceName()));
            vo.setDeviceType(bind.getDeviceType());
            vo.setDeviceTypeName(DeviceTypeEnum.ofType(bind.getDeviceType()).getName());
            vo.setOnlineStatus(onlineStatus);
            vo.setPower(power);
            vo.setReason(reason);
            vo.setRoutePath(appendQuery(getRoute(routeMap, "selfIotDevice"), "roomId", bind.getRoomId()));
            resp.getDeviceIssues().add(vo);
        }
    }


    private Map<String, String> buildRouteMap() {
        Map<String, String> routes = new LinkedHashMap<>();
        List<MenuDO> menus = selectMenuListSafely();
        putRoute(routes, menus, "roomInfo", "hotel/roominfo/index");
        putRoute(routes, menus, "liveOrder", "hotel/liveorder/index");
        putRoute(routes, menus, "writeCard", "hotel/writecard/index");
        putRoute(routes, menus, "cardRecord", "hotel/cardrecord/index");
        // 实际启用的硬件设备菜单是 iot/device/device/index (system_menu.id=4008)，
        // 旧 hotel/selfIot/device/index 对应的菜单 5152 已禁用。
        putRoute(routes, menus, "iotDevice", "iot/device/device/index");
        putRoute(routes, menus, "selfIotDevice", "iot/device/device/index");
        putRoute(routes, menus, "flyRoom", "hotel/flyroom/index");
        putRoute(routes, menus, "chatRecord", "hotel/chatrecord/index");
        putRoute(routes, menus, "evaluate", "hotel/evaluate/index");
        putRoute(routes, menus, "chatMessage", "hotel/chatMessage/index");
        putRoute(routes, menus, "roomExtension", "hotel/roomextension/index");
        return routes;
    }

    private List<MenuDO> selectMenuListSafely() {
        try {
            return menuMapper.selectList();
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }

    private void putRoute(Map<String, String> routes, List<MenuDO> menus, String key, String... componentCandidates) {
        String routePath = resolveMenuRoutePath(menus, componentCandidates);
        if (!isBlank(routePath)) {
            routes.put(key, routePath);
        }
    }

    private String resolveMenuRoutePath(List<MenuDO> menus, String... componentCandidates) {
        if (menus == null || menus.isEmpty()) {
            return null;
        }
        Map<Long, MenuDO> menuMap = menus.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(MenuDO::getId, Function.identity(), (a, b) -> a));

        return menus.stream()
                .filter(menu -> Objects.equals(menu.getType(), MenuTypeEnum.MENU.getType()))
                .filter(menu -> !Objects.equals(menu.getStatus(), CommonStatusEnum.DISABLE.getStatus()))
                .filter(menu -> componentMatches(menu.getComponent(), componentCandidates))
                .sorted(Comparator
                        .comparing((MenuDO menu) -> menu.getSort() == null ? Integer.MAX_VALUE : menu.getSort())
                        .thenComparing(menu -> menu.getId() == null ? Long.MAX_VALUE : menu.getId()))
                .map(menu -> buildMenuFullPath(menu, menuMap))
                .filter(path -> !isBlank(path))
                .findFirst()
                .orElse(null);
    }

    private boolean componentMatches(String component, String... candidates) {
        String value = normalizeComponent(component);
        if (isBlank(value) || candidates == null) {
            return false;
        }
        for (String candidate : candidates) {
            String normalizedCandidate = normalizeComponent(candidate);
            if (value.equals(normalizedCandidate) || value.endsWith("/" + normalizedCandidate)) {
                return true;
            }
        }
        return false;
    }

    private String normalizeComponent(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim().replace('\\', '/');
        int queryIndex = text.indexOf('?');
        if (queryIndex >= 0) {
            text = text.substring(0, queryIndex);
        }
        while (text.startsWith("/")) {
            text = text.substring(1);
        }
        if (text.startsWith("../views/")) {
            text = text.substring("../views/".length());
        }
        if (text.startsWith("src/views/")) {
            text = text.substring("src/views/".length());
        }
        if (text.startsWith("views/")) {
            text = text.substring("views/".length());
        }
        if (text.endsWith(".vue")) {
            text = text.substring(0, text.length() - 4);
        }
        return text;
    }

    private String buildMenuFullPath(MenuDO menu, Map<Long, MenuDO> menuMap) {
        if (menu == null || isBlank(menu.getPath())) {
            return null;
        }
        String path = menu.getPath().trim();
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        if (path.startsWith("/")) {
            return normalizeRoutePath(path);
        }
        Long parentId = menu.getParentId();
        if (parentId == null || Objects.equals(parentId, MenuDO.ID_ROOT)) {
            return normalizeRoutePath("/" + path);
        }
        String parentPath = buildMenuFullPath(menuMap.get(parentId), menuMap);
        if (isBlank(parentPath) || parentPath.startsWith("http://") || parentPath.startsWith("https://")) {
            return normalizeRoutePath("/" + path);
        }
        return normalizeRoutePath(parentPath + "/" + path);
    }

    private String normalizeRoutePath(String path) {
        if (isBlank(path)) {
            return null;
        }
        String text = path.trim();
        int queryIndex = text.indexOf('?');
        String query = queryIndex >= 0 ? text.substring(queryIndex) : "";
        if (queryIndex >= 0) {
            text = text.substring(0, queryIndex);
        }
        text = text.replaceAll("/++", "/");
        if (!text.startsWith("/")) {
            text = "/" + text;
        }
        if (text.length() > 1 && text.endsWith("/")) {
            text = text.substring(0, text.length() - 1);
        }
        return text + query;
    }

    private String appendQuery(String routePath, String key, Object value) {
        if (isBlank(routePath) || value == null) {
            return routePath;
        }
        String separator = routePath.contains("?") ? "&" : "?";
        return routePath + separator + key + "=" + value;
    }

    private String getRoute(Map<String, String> routeMap, String key) {
        return routeMap == null ? null : routeMap.get(key);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private Long countLiveOrder(LambdaQueryWrapper<LiveOrderDO> wrapper) {
        return liveOrderMapper.selectCount(wrapper);
    }

    private Long countCardRecord(LambdaQueryWrapper<CardRecordDO> wrapper) {
        return cardRecordMapper.selectCount(wrapper);
    }

    private Long countChatRecord(LambdaQueryWrapper<ChatRecordDO> wrapper) {
        return chatRecordMapper.selectCount(wrapper);
    }

    private Long countMessage(LambdaQueryWrapper<MessageDO> wrapper) {
        return messageMapper.selectCount(wrapper);
    }

    private Long countRoomExtension(LambdaQueryWrapper<RoomExtensionDO> wrapper) {
        return roomExtensionMapper.selectCount(wrapper);
    }

    private Long countAlert(LambdaQueryWrapper<AlertEventDO> wrapper) {
        return alertEventMapper.selectCount(wrapper);
    }

    private Long countNotify(LambdaQueryWrapper<NotifyRecordDO> wrapper) {
        return notifyRecordMapper.selectCount(wrapper);
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }

    private Integer resolveOnlineStatus(SelfIotDeviceStatusDO status, RoomDeviceBindDO bind, DeviceDO device) {
        if (status != null && status.getOnlineStatus() != null) {
            return status.getOnlineStatus();
        }
        if (device != null && device.getOnlineStatus() != null) {
            return device.getOnlineStatus();
        }
        String beancommStatus = bind == null ? null : bind.getBeancommOnlineStatus();
        if (beancommStatus == null) {
            return null;
        }
        String text = beancommStatus.trim().toLowerCase(Locale.ROOT);
        if ("online".equals(text) || "1".equals(text) || "在线".equals(text)) {
            return 1;
        }
        if ("offline".equals(text) || "0".equals(text) || "离线".equals(text)) {
            return 0;
        }
        return null;
    }

    /**
     * 设备电量统一解析。
     *
     * <p>优先级：最近一次属性上报表 h_self_iot_device_status.power > 设备表 h_device.power > 房间冗余字段 h_room.power。
     * 协议层 0xFF/255 表示未知电量，不能展示为 255%。首页只展示 0-100 的有效百分比。</p>
     */
    private Integer resolvePower(RoomDeviceBindDO bind,
                                 Map<Long, DeviceDO> deviceMap,
                                 Map<Long, SelfIotDeviceStatusDO> statusMap,
                                 RoomDO room) {
        if (bind == null) {
            return normalizePower(parseInt(room == null ? null : room.getPower()));
        }
        return resolvePower(statusMap.get(bind.getDeviceId()), deviceMap.get(bind.getDeviceId()), room);
    }

    private Integer resolvePower(SelfIotDeviceStatusDO status, DeviceDO device, RoomDO room) {
        Integer latestPower = status == null ? null : normalizePower(status.getPower());
        if (latestPower != null) {
            return latestPower;
        }
        Integer devicePower = device == null ? null : normalizePower(device.getPower());
        if (devicePower != null) {
            return devicePower;
        }
        return normalizePower(parseInt(room == null ? null : room.getPower()));
    }

    private Integer normalizePower(Integer power) {
        if (power == null) {
            return null;
        }
        // 设备协议约定 FF 为未知值
        if (power == 255) {
            return null;
        }
        if (power < 0 || power > 100) {
            return null;
        }
        return power;
    }

    private Integer parseInt(String value) {
        if (value == null) {
            return null;
        }
        try {
            String text = value.replace("%", "").trim();
            if (text.isEmpty()) {
                return null;
            }
            return Integer.parseInt(text);
        } catch (Exception ignored) {
            return null;
        }
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty() && !"null".equalsIgnoreCase(value.trim())) {
                return value;
            }
        }
        return null;
    }
}
