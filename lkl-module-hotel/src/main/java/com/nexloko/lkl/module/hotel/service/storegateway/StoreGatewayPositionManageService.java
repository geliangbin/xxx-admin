package com.nexloko.lkl.module.hotel.service.storegateway;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionSummaryVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayCandidateRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.RoomGatewayBindReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreBindReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.GatewaySubTypeEnum;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.time.LocalDateTime;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 门店固定位置网关在 PC 的只读统计/分页和安全归属操作。 */
@Service
public class StoreGatewayPositionManageService {
    @Resource private RoomDeviceBindMapper bindMapper;
    @Resource private DeviceMapper deviceMapper;
    @Resource private StoreMapper storeMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private RoomDeviceBindService roomDeviceBindService;
    @Resource private UserStoreService userStoreService;

    private void requireStore(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_181);
        }
    }

    private LambdaQueryWrapper<RoomDeviceBindDO> base(Long storeId) {
        return new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .eq(RoomDeviceBindDO::getDeviceType, 7)
                .eq(RoomDeviceBindDO::getBindRole, "GATEWAY")
                .and(w -> w.eq(RoomDeviceBindDO::getRoomId, 0L).or().isNull(RoomDeviceBindDO::getRoomId));
    }

    public StoreGatewayPositionSummaryVO summary(Long storeId) {
        requireStore(storeId);
        List<RoomDeviceBindDO> binds = bindMapper.selectList(base(storeId));
        List<StoreGatewayPositionRespVO> rows = decorate(binds);
        StoreGatewayPositionSummaryVO v = new StoreGatewayPositionSummaryVO();
        v.setBoundGatewayCount(rows.size());
        v.setOnlineCount((int) rows.stream().filter(x -> Integer.valueOf(1).equals(x.getOnlineStatus())).count());
        v.setOfflineCount(rows.size() - v.getOnlineCount());
        v.setBleCount((int) rows.stream().filter(x -> "BLE".equals(x.getSubType())).count());
        v.setWifiCount((int) rows.stream().filter(x -> "WIFI".equals(x.getSubType())).count());
        v.setConfirmedLockCount(rows.stream().mapToInt(StoreGatewayPositionRespVO::getConfirmedLockCount).sum());
        v.setActiveChildCount(rows.stream().mapToInt(StoreGatewayPositionRespVO::getActiveChildCount).sum());
        // 相同位置可部署多台网关，位置分组与单台网关列表同时呈现；空位置单列展示。
        Map<String, List<StoreGatewayPositionRespVO>> byPosition = rows.stream()
                .collect(Collectors.groupingBy(x -> x.getPosition() == null || x.getPosition().trim().isEmpty()
                        ? "未填写位置" : x.getPosition().trim(), TreeMap::new, Collectors.toList()));
        List<StoreGatewayPositionSummaryVO.PositionStat> positionStats = new ArrayList<>();
        byPosition.forEach((position, group) -> {
            StoreGatewayPositionSummaryVO.PositionStat stat = new StoreGatewayPositionSummaryVO.PositionStat();
            stat.setPosition(position);
            stat.setGatewayCount(group.size());
            stat.setOnlineCount((int) group.stream().filter(x -> Integer.valueOf(1).equals(x.getOnlineStatus())).count());
            stat.setConfirmedLockCount(group.stream().mapToInt(StoreGatewayPositionRespVO::getConfirmedLockCount).sum());
            positionStats.add(stat);
        });
        v.setPositionStats(positionStats);
        return v;
    }

    public PageResult<StoreGatewayPositionRespVO> page(StoreGatewayPositionPageReqVO req) {
        requireStore(req.getStoreId());
        LambdaQueryWrapper<RoomDeviceBindDO> wrapper = base(req.getStoreId());
        String keyword = req.getKeyword() == null ? "" : req.getKeyword().trim();
        if (keyword.length() > 100) throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_182);
        Set<Long> eligibleIds = null;
        LambdaQueryWrapper<DeviceDO> dq = new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceType, 7).eq(DeviceDO::getDeleted, false);
        boolean filteredDevice = false;
        if (req.getOnlineStatus() != null) {
            if (req.getOnlineStatus() != 0 && req.getOnlineStatus() != 1) throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_183);
            dq.eq(DeviceDO::getOnlineStatus, req.getOnlineStatus()); filteredDevice = true;
        }
        if (req.getSubType() != null && !req.getSubType().trim().isEmpty()) {
            String subtype = req.getSubType().trim().toUpperCase(Locale.ROOT);
            if (!"BLE".equals(subtype) && !"WIFI".equals(subtype)) throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_184);
            dq.eq(DeviceDO::getHardwareVersion, "BLE".equals(subtype) ? "51" : "50"); filteredDevice = true;
        }
        if (filteredDevice) {
            eligibleIds = deviceMapper.selectList(dq).stream().map(DeviceDO::getId).collect(Collectors.toSet());
            if (eligibleIds.isEmpty()) return PageResult.empty();
            wrapper.in(RoomDeviceBindDO::getDeviceId, eligibleIds);
        }
        if (!keyword.isEmpty()) {
            // 关键词匹配位置/MAC；设备名称单独查ID，并受既有类型/在线条件限制。
            LambdaQueryWrapper<DeviceDO> nameQ = new LambdaQueryWrapper<DeviceDO>()
                    .eq(DeviceDO::getDeviceType, 7).like(DeviceDO::getDeviceName, keyword);
            if (eligibleIds != null) nameQ.in(DeviceDO::getId, eligibleIds);
            Set<Long> nameIds = deviceMapper.selectList(nameQ).stream().map(DeviceDO::getId).collect(Collectors.toSet());
            wrapper.and(w -> {
                w.like(RoomDeviceBindDO::getPosition, keyword).or().like(RoomDeviceBindDO::getDeviceMac, keyword);
                if (!nameIds.isEmpty()) w.or().in(RoomDeviceBindDO::getDeviceId, nameIds);
            });
        }
        wrapper.orderByDesc(RoomDeviceBindDO::getBindTime).orderByDesc(RoomDeviceBindDO::getId);
        PageResult<RoomDeviceBindDO> result = bindMapper.selectPage(req, wrapper);
        return new PageResult<>(decorate(result.getList()), result.getTotal());
    }

    private List<StoreGatewayPositionRespVO> decorate(List<RoomDeviceBindDO> binds) {
        if (binds == null || binds.isEmpty()) return Collections.emptyList();
        Set<Long> ids = binds.stream().map(RoomDeviceBindDO::getDeviceId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, DeviceDO> deviceMap = ids.isEmpty() ? Collections.emptyMap() : deviceMapper.selectBatchIds(ids)
                .stream().collect(Collectors.toMap(DeviceDO::getId, Function.identity(), (a, b) -> a));
        Map<Long, List<SelfIotGatewayTopologyDO>> topoMap = new HashMap<>();
        Set<Long> childIds = new HashSet<>();
        if (!ids.isEmpty()) {
            List<SelfIotGatewayTopologyDO> topologies = topologyMapper.selectList(new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                    .in(SelfIotGatewayTopologyDO::getGatewayDeviceId, ids)
                    .eq(SelfIotGatewayTopologyDO::getDeleted, false));
            for (SelfIotGatewayTopologyDO t : topologies) {
                topoMap.computeIfAbsent(t.getGatewayDeviceId(), k -> new ArrayList<>()).add(t);
                if (t.getChildDeviceId() != null && t.getChildDeviceType() == null) childIds.add(t.getChildDeviceId());
            }
        }
        Map<Long, Integer> fallbackTypes = childIds.isEmpty() ? Collections.emptyMap() : deviceMapper.selectBatchIds(childIds)
                .stream().filter(d -> d.getId()!=null && d.getDeviceType()!=null).collect(Collectors.toMap(DeviceDO::getId, DeviceDO::getDeviceType, (a, b) -> a));
        // 普通解绑的 UI 判定必须包含后端真正的三重保护：拓扑、房间子路由、在途业务命令。
        Set<Long> bindIds = binds.stream().map(RoomDeviceBindDO::getId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, Long> routeByGateway = new HashMap<>();
        Map<Long, Long> routeByBind = new HashMap<>();
        if (!ids.isEmpty() && !bindIds.isEmpty()) {
            List<RoomDeviceBindDO> routes = bindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .and(w -> w.in(RoomDeviceBindDO::getGatewayDeviceId, ids)
                            .or().in(RoomDeviceBindDO::getGatewayBindId, bindIds)));
            for (RoomDeviceBindDO route : routes) {
                if (route.getGatewayDeviceId() != null)
                    routeByGateway.merge(route.getGatewayDeviceId(), 1L, Long::sum);
                if (route.getGatewayBindId() != null)
                    routeByBind.merge(route.getGatewayBindId(), 1L, Long::sum);
            }
        }
        Map<Long, Long> pendingByGateway = new HashMap<>();
        if (!ids.isEmpty()) {
            List<SelfIotCommandDO> pending = commandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                    .in(SelfIotCommandDO::getGatewayDeviceId, ids)
                    .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                    .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                    .in(SelfIotCommandDO::getStatus, 0, 1)
                    .and(w -> w.isNull(SelfIotCommandDO::getExpireTime)
                            .or().ge(SelfIotCommandDO::getExpireTime, LocalDateTime.now()))
                    .eq(SelfIotCommandDO::getDeleted, false));
            for (SelfIotCommandDO cmd : pending) {
                pendingByGateway.merge(cmd.getGatewayDeviceId(), 1L, Long::sum);
            }
        }
        List<StoreGatewayPositionRespVO> rows = new ArrayList<>();
        for (RoomDeviceBindDO bind : binds) {
            DeviceDO device = deviceMap.get(bind.getDeviceId());
            StoreGatewayPositionRespVO vo = new StoreGatewayPositionRespVO();
            vo.setBindId(bind.getId()); vo.setStoreId(bind.getStoreId()); vo.setDeviceId(bind.getDeviceId());
            vo.setDeviceMac(bind.getDeviceMac()); vo.setPosition(bind.getPosition()); vo.setBindTime(bind.getBindTime());
            vo.setDeviceName(device == null ? null : device.getDeviceName());
            vo.setHardwareVersion(device == null ? null : device.getHardwareVersion());
            vo.setOnlineStatus(device == null ? null : device.getOnlineStatus());
            vo.setSubType(device == null ? "UNKNOWN" : "50".equals(device.getHardwareVersion()) ? "WIFI" :
                    "51".equals(device.getHardwareVersion()) ? "BLE" : "UNKNOWN");
            List<SelfIotGatewayTopologyDO> children = topoMap.getOrDefault(bind.getDeviceId(), Collections.emptyList());
            vo.setActiveChildCount(children.size());
            vo.setPendingTopologyCount((int) children.stream().filter(t -> !Integer.valueOf(1).equals(t.getConfiguredFlag())).count());
            vo.setConfirmedLockCount((int) children.stream().filter(t -> Integer.valueOf(1).equals(t.getConfiguredFlag())
                    && Integer.valueOf(1).equals(t.getChildDeviceType() == null ? fallbackTypes.get(t.getChildDeviceId()) : t.getChildDeviceType())).count());
            long routes = routeByGateway.getOrDefault(bind.getDeviceId(), 0L)
                    + routeByBind.getOrDefault(bind.getId(), 0L);
            long pending = pendingByGateway.getOrDefault(bind.getDeviceId(), 0L);
            vo.setUnbindAllowed(children.isEmpty() && routes == 0L && pending == 0L);
            // 最终权限、归属、待处理指令与关系仍由事务内解绑接口重新校验。
            rows.add(vo);
        }
        return rows;
    }


    /**
     * 搜索 h_device 中的真实网关，绝不因为已绑定而在 SQL 中排除。
     * 支持 MAC / SN / 名称 / 产品名模糊查询；按设备表硬件版本判别 WiFi/蓝牙。
     * 最多 50 条；使用第二次批量查询匹配有效绑定（设备 ID 或 MAC），避免 N+1。
     * 当前绑定的门店/房号仅对有对应门店权限的管理员展示。
     */
    public List<StoreGatewayCandidateRespVO> candidates(Long storeId, String subType, String keyword) {
        return searchCandidates(storeId, subType, keyword, true);
    }

    /** 房间绑定不受“位置网关”的历史 0 号唯一索引限制。 */
    public List<StoreGatewayCandidateRespVO> roomCandidates(Long storeId, String subType, String keyword) {
        return searchCandidates(storeId, subType, keyword, false);
    }

    private List<StoreGatewayCandidateRespVO> searchCandidates(Long storeId, String subType,
                                                                 String keyword, boolean forPosition) {
        requireStore(storeId);
        String type = subType == null ? "" : subType.trim().toUpperCase(Locale.ROOT);
        if (!type.isEmpty() && GatewaySubTypeEnum.fromCode(type) == null) {
            throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_185);
        }
        String raw = keyword == null ? "" : keyword.trim();
        // 房间绑定允许输入短中文名称（如“网关”）自动模糊搜索；
        // 位置绑定旧页面继续维持至少 4 字符的既有约束。
        int minKeywordLength = forPosition ? 4 : 2;
        if (raw.length() < minKeywordLength || raw.length() > 100) {
            throw exception(forPosition ? HOTEL_STORE_GATEWAY_POSITION_MANAGE_186 : HOTEL_ROOM_GATEWAY_552);
        }
        // 不能从中文产品名称提取 A-F 拼凑 MAC 关键字，以免出现无关命中。
        String macKey = raw.matches("[0-9a-fA-F:：\\-\\s]+")
                ? raw.replaceAll("[^0-9a-fA-F]", "").toUpperCase(Locale.ROOT) : "";
        LambdaQueryWrapper<DeviceDO> query = new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceType, 7)
                .eq(DeviceDO::getDeleted, false)
                .and(w -> {
                    w.like(DeviceDO::getDeviceName, raw)
                            .or().like(DeviceDO::getDeviceSn, raw)
                            .or().like(DeviceDO::getProductName, raw);
                    if (macKey.length() >= 4) w.or().like(DeviceDO::getDeviceMac, macKey);
                });
        if (!type.isEmpty()) {
            query.in(DeviceDO::getHardwareVersion, GatewaySubTypeEnum.fromCode(type).getHardwareVersions());
        }
        query.orderByDesc(DeviceDO::getId).last("LIMIT 50");
        List<DeviceDO> devices = deviceMapper.selectList(query);
        if (devices == null || devices.isEmpty()) return Collections.emptyList();

        Set<Long> ids = devices.stream().map(DeviceDO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<String> macs = devices.stream().map(d -> normalizedMac(d.getDeviceMac()))
                .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        List<RoomDeviceBindDO> active = Collections.emptyList();
        if (!ids.isEmpty() || !macs.isEmpty()) {
            LambdaQueryWrapper<RoomDeviceBindDO> boundQuery = new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .and(w -> {
                        if (!ids.isEmpty()) w.in(RoomDeviceBindDO::getDeviceId, ids);
                        if (!ids.isEmpty() && !macs.isEmpty()) w.or();
                        if (!macs.isEmpty()) w.in(RoomDeviceBindDO::getDeviceMac, macs);
                    });
            active = bindMapper.selectList(boundQuery);
        }
        if (active == null) active = Collections.emptyList();
        Map<Long, List<RoomDeviceBindDO>> byId = new HashMap<>();
        Map<String, List<RoomDeviceBindDO>> byMac = new HashMap<>();
        for (RoomDeviceBindDO bind : active) {
            if (bind.getDeviceId() != null) byId.computeIfAbsent(bind.getDeviceId(), x -> new ArrayList<>()).add(bind);
            String mac = normalizedMac(bind.getDeviceMac());
            if (!mac.isEmpty()) byMac.computeIfAbsent(mac, x -> new ArrayList<>()).add(bind);
        }

        // 只读取本账号有权限的门店、房间名字；绝不泄露其它门店的具体位置。
        Set<Long> allowedStoreIds = new HashSet<>();
        Set<Long> allowedRoomIds = new HashSet<>();
        for (RoomDeviceBindDO b : active) {
            if (b.getStoreId() != null && userStoreService.hasStorePermission(b.getStoreId())) {
                allowedStoreIds.add(b.getStoreId());
                if (b.getRoomId() != null && b.getRoomId() > 0) allowedRoomIds.add(b.getRoomId());
            }
        }
        Map<Long, StoreDO> stores = allowedStoreIds.isEmpty() ? Collections.emptyMap()
                : storeMapper.selectBatchIds(allowedStoreIds).stream()
                .collect(Collectors.toMap(StoreDO::getId, Function.identity(), (x,y) -> x));
        Map<Long, RoomDO> rooms = allowedRoomIds.isEmpty() ? Collections.emptyMap()
                : roomMapper.selectBatchIds(allowedRoomIds).stream()
                .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (x,y) -> x));

        // Display and submission must honor the SAME physical constraint.
        // Before the DB migration, the original index reserves (0,GATEWAY,1)
        // for a single location gateway across all stores, even if the device is free.
        boolean legacySlotOccupied = forPosition && bindMapper.countLegacyPositionSlotIndex() > 0
                && bindMapper.countLegacyPositionSlotOccupancy() > 0;
        List<StoreGatewayCandidateRespVO> result = new ArrayList<>(devices.size());
        for (DeviceDO d : devices) {
            StoreGatewayCandidateRespVO vo = new StoreGatewayCandidateRespVO();
            vo.setId(d.getId()); vo.setDeviceMac(normalizedMac(d.getDeviceMac()));
            vo.setDeviceName(d.getDeviceName()); vo.setProductName(d.getProductName());
            vo.setDeviceSn(d.getDeviceSn()); vo.setHardwareVersion(d.getHardwareVersion());
            vo.setOnlineStatus(d.getOnlineStatus());
            GatewaySubTypeEnum gatewayType = GatewaySubTypeEnum.fromHardwareVersion(d.getHardwareVersion());
            vo.setSubType(gatewayType == null ? "UNKNOWN" : gatewayType.getCode());
            Set<RoomDeviceBindDO> matches = new LinkedHashSet<>();
            matches.addAll(byId.getOrDefault(d.getId(), Collections.emptyList()));
            matches.addAll(byMac.getOrDefault(normalizedMac(d.getDeviceMac()), Collections.emptyList()));
            if (matches.size() > 1) {
                vo.setBindable(false); vo.setBindStatus("CONFLICT");
                vo.setBindingDescription("存在多条有效绑定关系");
                vo.setBindHint("数据冲突，须先由管理员修复绑定关系");
            } else if (!matches.isEmpty()) {
                RoomDeviceBindDO bound = matches.iterator().next();
                vo.setBindable(false);
                boolean isRoom = bound.getRoomId() != null && bound.getRoomId() > 0L;
                vo.setBindStatus(isRoom ? "ROOM" : "POSITION");
                if (bound.getStoreId() == null || !allowedStoreIds.contains(bound.getStoreId())) {
                    vo.setBindingDescription("已绑定其他门店（位置无权查看）");
                } else {
                    StoreDO store = stores.get(bound.getStoreId());
                    String storeName = store == null ? "当前授权门店" : store.getName();
                    if (isRoom) {
                        RoomDO room = rooms.get(bound.getRoomId());
                        String roomName = room == null ? null : room.getNum();
                        if (roomName == null || roomName.trim().isEmpty()) roomName = room == null ? null : room.getNickNum();
                        if (roomName == null || roomName.trim().isEmpty()) roomName = room == null ? null : room.getName();
                        vo.setBindingDescription(storeName + " / 房间 " + (roomName == null ? "房号未记录" : roomName));
                    } else {
                        vo.setBindingDescription(storeName + " / 固定位置 " +
                                (bound.getPosition() == null || bound.getPosition().trim().isEmpty()
                                        ? "未记录位置" : bound.getPosition()));
                    }
                }
                vo.setBindHint("该网关已有有效归属，必须先走正常解绑流程；不可直接覆盖绑定");
            } else if (gatewayType == null || !normalizedMac(d.getDeviceMac()).matches("[0-9A-F]{12}")) {
                vo.setBindable(false); vo.setBindStatus("INVALID");
                vo.setBindingDescription("未绑定");
                vo.setBindHint(gatewayType == null ? "硬件版本不属于支持的 WiFi/蓝牙网关，请核对产品型号"
                        : "设备 MAC 必须为 12 位十六进制字符");
            } else if (legacySlotOccupied) {
                vo.setBindable(false); vo.setBindStatus("INDEX_BLOCKED");
                vo.setBindingDescription("设备未绑定 · 暂不可用");
                vo.setBindHint("当前数据库仍使用旧版位置唯一索引，需管理员完成索引升级");
            } else {
                vo.setBindable(true); vo.setBindStatus("AVAILABLE");
                vo.setBindingDescription("未绑定"); vo.setBindHint("可绑定");
            }
            result.add(vo);
        }
        return result;
    }

    /** 服务端只信任设备ID；房间归属/型号/MAC 均重查数据库，真正的锁和唯一性由 RoomDeviceBindService 负责。 */
    @Transactional(rollbackFor = Exception.class)
    public void bindRoom(RoomGatewayBindReqVO req) {
        if (req == null) throw exception(HOTEL_ROOM_GATEWAY_545);
        requireStore(req.getStoreId());
        RoomDO room = req.getRoomId() == null ? null : roomMapper.selectById(req.getRoomId());
        if (room == null || !Objects.equals(room.getStoreId(), req.getStoreId())) {
            throw exception(HOTEL_ROOM_GATEWAY_545);
        }
        DeviceDO device = req.getDeviceId() == null ? null : deviceMapper.selectById(req.getDeviceId());
        if (device == null || !Integer.valueOf(7).equals(device.getDeviceType())
                || GatewaySubTypeEnum.fromHardwareVersion(device.getHardwareVersion()) == null
                || !normalizedMac(device.getDeviceMac()).matches("[0-9A-F]{12}")) {
            throw exception(HOTEL_ROOM_GATEWAY_546);
        }
        RoomBindDeviceReqVO bindReq = new RoomBindDeviceReqVO();
        bindReq.setStoreId(req.getStoreId());
        bindReq.setRoomId(req.getRoomId());
        bindReq.setDeviceMac(normalizedMac(device.getDeviceMac()));
        bindReq.setBindRole("GATEWAY");
        bindReq.setPositionNo(1);
        bindReq.setPrimaryFlag(1);
        bindReq.setForceRebind(false);
        bindReq.setRemark("房间管理-设备统计-固定房间网关绑定（平台归属，不发送MQTT）");
        roomDeviceBindService.bindDevice(bindReq);
    }

    /** 必须同时匹配店、房、绑定ID及网关角色，阻止过期页面误解绑或伪造参数。 */
    @Transactional(rollbackFor = Exception.class)
    public void unbindRoom(Long storeId, Long roomId, Long bindId) {
        requireStore(storeId);
        RoomDeviceBindDO bind = bindId == null ? null : bindMapper.selectById(bindId);
        if (bind == null || Boolean.TRUE.equals(bind.getDeleted())
                || roomId == null || roomId <= 0
                || !Objects.equals(bind.getStoreId(), storeId)
                || !Objects.equals(bind.getRoomId(), roomId)
                || !Integer.valueOf(7).equals(bind.getDeviceType())
                || !"GATEWAY".equals(bind.getBindRole())) {
            throw exception(HOTEL_ROOM_GATEWAY_548);
        }
        RoomUnbindDeviceReqVO req = new RoomUnbindDeviceReqVO();
        req.setStoreId(storeId);
        req.setRoomId(roomId);
        req.setBindId(bindId);
        req.setBindRole("GATEWAY");
        req.setRemark("房间管理-设备统计-解除固定房间网关绑定");
        roomDeviceBindService.unbindDevice(req);
    }

    private String normalizedMac(String mac) {
        return mac == null ? "" : mac.replace(":", "").replace("-", "")
                .replace(" ", "").trim().toUpperCase(Locale.ROOT);
    }

    @Transactional(rollbackFor = Exception.class)
    public void bind(GatewayStoreBindReqVO req) {
        requireStore(req.getStoreId());
        roomDeviceBindService.bindGatewayToStore(req.getStoreId(), req.getDeviceId(), req.getDeviceMac(),
                req.getSubType(), req.getPosition());
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbind(Long storeId, Long bindId) {
        requireStore(storeId);
        RoomDeviceBindDO bind = bindMapper.selectById(bindId);
        if (bind == null || Boolean.TRUE.equals(bind.getDeleted()) || !storeId.equals(bind.getStoreId())
                || !Integer.valueOf(7).equals(bind.getDeviceType())
                || !"GATEWAY".equals(bind.getBindRole())
                || (bind.getRoomId() != null && bind.getRoomId() != 0L)) {
            throw exception(HOTEL_STORE_GATEWAY_POSITION_MANAGE_187);
        }
        roomDeviceBindService.unbindGatewayFromStore(bindId);
    }
}
