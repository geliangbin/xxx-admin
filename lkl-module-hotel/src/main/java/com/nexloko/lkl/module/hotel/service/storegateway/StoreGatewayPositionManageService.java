package com.nexloko.lkl.module.hotel.service.storegateway;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayPositionSummaryVO;
import com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo.StoreGatewayCandidateRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreBindReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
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
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private RoomDeviceBindService roomDeviceBindService;
    @Resource private UserStoreService userStoreService;

    private void requireStore(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw new IllegalArgumentException("当前账号无该门店操作权限");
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
        if (keyword.length() > 100) throw new IllegalArgumentException("搜索关键词过长");
        Set<Long> eligibleIds = null;
        LambdaQueryWrapper<DeviceDO> dq = new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceType, 7).eq(DeviceDO::getDeleted, false);
        boolean filteredDevice = false;
        if (req.getOnlineStatus() != null) {
            if (req.getOnlineStatus() != 0 && req.getOnlineStatus() != 1) throw new IllegalArgumentException("在线状态不合法");
            dq.eq(DeviceDO::getOnlineStatus, req.getOnlineStatus()); filteredDevice = true;
        }
        if (req.getSubType() != null && !req.getSubType().trim().isEmpty()) {
            String subtype = req.getSubType().trim().toUpperCase(Locale.ROOT);
            if (!"BLE".equals(subtype) && !"WIFI".equals(subtype)) throw new IllegalArgumentException("网关类型不合法");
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
     * PC 位置绑定候选设备。按网关硬件类型 + 搜索词查询，固定上限 50 条；
     * 不依赖 h_device.bind_status（可能滞后），而是查询真实有效绑定关系。
     * 仅查询未被任何门店或房间绑定的网关；不提供跨门店已绑定设备搜索。
     */
    public List<StoreGatewayCandidateRespVO> candidates(Long storeId, String subType, String keyword) {
        requireStore(storeId);
        String type = subType == null ? "" : subType.trim().toUpperCase(Locale.ROOT);
        if (!"WIFI".equals(type) && !"BLE".equals(type)) {
            throw new IllegalArgumentException("请选择 WiFi 或 BLE 网关类型");
        }
        String raw = keyword == null ? "" : keyword.trim();
        if (raw.length() < 4 || raw.length() > 100) {
            throw new IllegalArgumentException("请输入至少 4 位且不超过 100 位的设备标识、名称或 MAC");
        }
        String normalizedMacKeyword = raw.replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
        LambdaQueryWrapper<DeviceDO> wrapper = new LambdaQueryWrapper<DeviceDO>()
                .eq(DeviceDO::getDeviceType, 7)
                .eq(DeviceDO::getDeleted, false)
                .eq(DeviceDO::getHardwareVersion, "WIFI".equals(type) ? "50" : "51")
                .and(w -> {
                    w.like(DeviceDO::getDeviceName, raw)
                            .or().like(DeviceDO::getDeviceSn, raw);
                    if (!normalizedMacKeyword.isEmpty()) {
                        w.or().like(DeviceDO::getDeviceMac, normalizedMacKeyword);
                    }
                })
                .notExists("SELECT 1 FROM h_room_device_bind b WHERE b.deleted = 0 "
                        + "AND (b.device_id = h_device.id OR b.device_mac = h_device.device_mac)")
                .orderByDesc(DeviceDO::getId)
                .last("LIMIT 50"); // 上限是代码常量，不接受客户端的 SQL 参数
        return deviceMapper.selectList(wrapper).stream().map(d -> {
            StoreGatewayCandidateRespVO vo = new StoreGatewayCandidateRespVO();
            vo.setId(d.getId());
            vo.setDeviceMac(d.getDeviceMac());
            vo.setDeviceName(d.getDeviceName());
            vo.setHardwareVersion(d.getHardwareVersion());
            vo.setOnlineStatus(d.getOnlineStatus());
            return vo;
        }).collect(Collectors.toList());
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
            throw new IllegalArgumentException("网关绑定已改变，请刷新后操作");
        }
        roomDeviceBindService.unbindGatewayFromStore(bindId);
    }
}
