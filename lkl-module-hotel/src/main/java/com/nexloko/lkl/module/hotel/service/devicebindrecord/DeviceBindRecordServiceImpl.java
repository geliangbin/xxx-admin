package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.util.MyBatisUtils;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordHistoryPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.DEVICE_BIND_RECORD_NOT_EXISTS;

/**
 * 设备绑定历史记录 Service 实现。
 *
 * <p>绑定历史分成两条完全独立的业务轨迹：</p>
 * <ul>
 *     <li>设备流转轨迹（ROOM）：设备本身从哪个门店/房间流转到哪个门店/房间；</li>
 *     <li>网关拓扑轨迹（GATEWAY）：某个网关绑定/解绑了哪些门锁或其它子设备；</li>
 *     <li>外层设备列表只聚合 ROOM，绝不把 GATEWAY 拓扑动作混入设备自身流转。</li>
 * </ul>
 */
@Service
@Validated
public class DeviceBindRecordServiceImpl implements DeviceBindRecordService {

    private static final String RELATION_ROOM = "ROOM";
    private static final String RELATION_GATEWAY = "GATEWAY";

    @Resource
    private DeviceBindRecordMapper deviceBindRecordMapper;
    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private UserStoreService userStoreService;

    @Override
    public Long createDeviceBindRecord(DeviceBindRecordSaveReqVO createReqVO) {
        DeviceBindRecordDO deviceBindRecord = BeanUtils.toBean(createReqVO, DeviceBindRecordDO.class);
        deviceBindRecordMapper.insert(deviceBindRecord);
        return deviceBindRecord.getId();
    }

    @Override
    public void updateDeviceBindRecord(DeviceBindRecordSaveReqVO updateReqVO) {
        validateDeviceBindRecordExists(updateReqVO.getId());
        deviceBindRecordMapper.updateById(BeanUtils.toBean(updateReqVO, DeviceBindRecordDO.class));
    }

    @Override
    public void deleteDeviceBindRecord(Long id) {
        validateDeviceBindRecordExists(id);
        deviceBindRecordMapper.deleteById(id);
    }

    @Override
    public void deleteDeviceBindRecordListByIds(List<Long> ids) {
        deviceBindRecordMapper.deleteByIds(ids);
    }

    private void validateDeviceBindRecordExists(Long id) {
        if (deviceBindRecordMapper.selectById(id) == null) {
            throw exception(DEVICE_BIND_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public DeviceBindRecordDO getDeviceBindRecord(Long id) {
        return deviceBindRecordMapper.selectById(id);
    }

    /**
     * 原始动作级分页，保留给历史调用方与 Excel 导出。
     */
    @Override
    public PageResult<DeviceBindRecordRespVO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO req) {
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(authorizedStoreIds)) {
            return emptyPage();
        }

        Long filterStoreId = validateFilterStore(req.getStoreId(), authorizedStoreIds);
        if (req.getStoreId() != null && filterStoreId == null) {
            return emptyPage();
        }

        LocalDateTime[] timeRange = resolveTimeRange(req.getCreateTime());
        IPage<DeviceBindRecordDO> mpPage = MyBatisUtils.buildPage(req);
        deviceBindRecordMapper.selectAuditPage(
                mpPage,
                req,
                filterStoreId,
                authorizedStoreIds,
                StrUtil.trim(req.getKeyword()),
                timeRange[0],
                timeRange[1]
        );

        if (CollUtil.isEmpty(mpPage.getRecords())) {
            return new PageResult<>(Collections.emptyList(), mpPage.getTotal());
        }
        List<DeviceBindRecordRespVO> rows = buildRespList(mpPage.getRecords(), new HashSet<>(authorizedStoreIds));
        return new PageResult<>(rows, mpPage.getTotal());
    }

    /**
     * 外层设备流转分页。
     *
     * <p>只聚合 ROOM 设备归属变更，再按标准化 MAC 聚合。
     * 同一 MAC 无论发生多少次绑定、解绑、换绑，外层始终只出现一行；
     * GATEWAY 拓扑动作不会参与外层最近动作、动作数、搜索和排序。</p>
     */
    @Override
    public PageResult<DeviceBindRecordSummaryRespVO> getDeviceBindRecordSummaryPage(DeviceBindRecordPageReqVO req) {
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(authorizedStoreIds)) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        Long filterStoreId = validateFilterStore(req.getStoreId(), authorizedStoreIds);
        if (req.getStoreId() != null && filterStoreId == null) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        LocalDateTime[] timeRange = resolveTimeRange(req.getCreateTime());
        String keyword = StrUtil.trim(req.getKeyword());
        Long total = deviceBindRecordMapper.countDeviceSummary(
                req, filterStoreId, authorizedStoreIds, keyword, timeRange[0], timeRange[1]);
        if (total == null || total <= 0) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        int pageSize = req.getPageSize();
        long offset = (long) (req.getPageNo() - 1) * pageSize;
        List<DeviceBindRecordSummaryRespVO> aggregates = deviceBindRecordMapper.selectDeviceSummaryPage(
                req, filterStoreId, authorizedStoreIds, keyword, timeRange[0], timeRange[1], offset, pageSize);
        if (CollUtil.isEmpty(aggregates)) {
            return new PageResult<>(Collections.emptyList(), total);
        }

        List<Long> latestRecordIds = aggregates.stream()
                .map(DeviceBindRecordSummaryRespVO::getLatestRecordId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
        List<DeviceBindRecordDO> latestRecords = CollUtil.isEmpty(latestRecordIds)
                ? Collections.emptyList()
                : deviceBindRecordMapper.selectBatchIds(latestRecordIds);

        Set<Long> authorizedStoreSet = new HashSet<>(authorizedStoreIds);
        Map<Long, DeviceBindRecordRespVO> latestRespMap = buildRespList(latestRecords, authorizedStoreSet).stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(DeviceBindRecordRespVO::getId, item -> item, (a, b) -> a));

        List<DeviceBindRecordSummaryRespVO> result = new ArrayList<>(aggregates.size());
        for (DeviceBindRecordSummaryRespVO aggregate : aggregates) {
            DeviceBindRecordRespVO latest = latestRespMap.get(aggregate.getLatestRecordId());
            DeviceBindRecordSummaryRespVO row = latest == null
                    ? new DeviceBindRecordSummaryRespVO()
                    : BeanUtils.toBean(latest, DeviceBindRecordSummaryRespVO.class);
            row.setDeviceKey(aggregate.getDeviceKey());
            row.setLatestRecordId(aggregate.getLatestRecordId());
            row.setActionCount(aggregate.getActionCount());
            row.setRoomActionCount(aggregate.getRoomActionCount());
            row.setGatewayActionCount(aggregate.getGatewayActionCount());
            row.setFirstActionTime(aggregate.getFirstActionTime());
            row.setLastActionTime(aggregate.getLastActionTime());
            sanitizeDeviceFlowResp(row);
            result.add(row);
        }
        return new PageResult<>(result, total);
    }

    /**
     * 某个设备 MAC 的门店/房间流转轨迹。
     * 这里只返回 ROOM：门锁、网关和其它设备都只体现“设备自身位置怎么流转”，
     * 不展示该设备作为子设备时与上级网关的拓扑关系。
     */
    @Override
    public PageResult<DeviceBindRecordRespVO> getDeviceBindRecordHistoryPage(DeviceBindRecordHistoryPageReqVO req) {
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(authorizedStoreIds) || !hasDeviceIdentity(req)) {
            return emptyPage();
        }

        IPage<DeviceBindRecordDO> mpPage = MyBatisUtils.buildPage(req);
        deviceBindRecordMapper.selectDeviceHistoryPage(
                mpPage,
                req.getDeviceId(),
                normalizeMac(req.getDeviceMac()),
                authorizedStoreIds
        );
        if (CollUtil.isEmpty(mpPage.getRecords())) {
            return new PageResult<>(Collections.emptyList(), mpPage.getTotal());
        }
        List<DeviceBindRecordRespVO> rows = buildRespList(mpPage.getRecords(), new HashSet<>(authorizedStoreIds));
        rows.forEach(DeviceBindRecordServiceImpl::sanitizeDeviceFlowResp);
        return new PageResult<>(rows, mpPage.getTotal());
    }

    /**
     * 网关-子设备独立绑定记录：当前选中设备作为“上级网关”，
     * 查询它绑定/解绑门锁及其它子设备的 GATEWAY 动作。
     */
    @Override
    public PageResult<DeviceBindRecordRespVO> getGatewayTopologyHistoryPage(DeviceBindRecordHistoryPageReqVO req) {
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(authorizedStoreIds) || !hasDeviceIdentity(req)) {
            return emptyPage();
        }

        IPage<DeviceBindRecordDO> mpPage = MyBatisUtils.buildPage(req);
        deviceBindRecordMapper.selectGatewayTopologyHistoryPage(
                mpPage,
                req,
                req.getDeviceId(),
                normalizeMac(req.getDeviceMac()),
                authorizedStoreIds,
                StrUtil.trim(req.getKeyword())
        );
        if (CollUtil.isEmpty(mpPage.getRecords())) {
            return new PageResult<>(Collections.emptyList(), mpPage.getTotal());
        }
        return new PageResult<>(buildRespList(mpPage.getRecords(), new HashSet<>(authorizedStoreIds)), mpPage.getTotal());
    }

    private List<DeviceBindRecordRespVO> buildRespList(List<DeviceBindRecordDO> records,
                                                        Set<Long> authorizedStoreIds) {
        if (CollUtil.isEmpty(records)) {
            return Collections.emptyList();
        }

        Set<Long> deviceIds = new HashSet<>();
        Set<Long> storeIds = new HashSet<>();
        Set<Long> roomIds = new HashSet<>();

        for (DeviceBindRecordDO record : records) {
            addIfNotNull(deviceIds, record.getDeviceId());
            addIfNotNull(deviceIds, record.getGatewayDeviceId());
            if (isAuthorized(authorizedStoreIds, record.getOldStoreId())) {
                addIfNotNull(storeIds, record.getOldStoreId());
                addRealRoomId(roomIds, record.getOldRoomId());
            }
            if (isAuthorized(authorizedStoreIds, record.getNewStoreId())) {
                addIfNotNull(storeIds, record.getNewStoreId());
                addRealRoomId(roomIds, record.getNewRoomId());
            }
        }

        Map<Long, DeviceDO> deviceMap = CollUtil.isEmpty(deviceIds) ? Collections.emptyMap()
                : deviceMapper.selectBatchIds(deviceIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(DeviceDO::getId, item -> item, (a, b) -> a));
        Map<Long, StoreDO> storeMap = CollUtil.isEmpty(storeIds) ? Collections.emptyMap()
                : storeMapper.selectBatchIds(storeIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(StoreDO::getId, item -> item, (a, b) -> a));
        Map<Long, RoomDO> roomMap = CollUtil.isEmpty(roomIds) ? Collections.emptyMap()
                : roomMapper.selectBatchIds(roomIds).stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(RoomDO::getId, item -> item, (a, b) -> a));

        List<DeviceBindRecordRespVO> result = new ArrayList<>(records.size());
        for (DeviceBindRecordDO record : records) {
            DeviceBindRecordRespVO resp = BeanUtils.toBean(record, DeviceBindRecordRespVO.class);

            DeviceDO device = deviceMap.get(record.getDeviceId());
            resp.setDeviceName(device == null ? null : device.getDeviceName());
            if (StrUtil.isBlank(resp.getDeviceName())) {
                resp.setDeviceName(StrUtil.blankToDefault(record.getDeviceMac(), "历史设备"));
            }
            if (device != null) {
                resp.setOnlineStatus(Integer.valueOf(1).equals(device.getOnlineStatus()) ? 1 : 0);
                resp.setDeviceMac(StrUtil.blankToDefault(device.getDeviceMac(), record.getDeviceMac()));
                resp.setDeviceType(device.getDeviceType() == null ? record.getDeviceType() : device.getDeviceType());
                resp.setProductName(StrUtil.blankToDefault(device.getProductName(), record.getProductName()));
            }
            resp.setDeviceTypeName(DeviceTypeEnum.ofType(resp.getDeviceType()).getName());
            resp.setActionTypeName(actionTypeName(record.getActionType()));

            String relationType = StrUtil.blankToDefault(record.getRelationType(), RELATION_ROOM).toUpperCase(Locale.ROOT);
            resp.setRelationType(relationType);
            resp.setRelationTypeName(RELATION_GATEWAY.equals(relationType) ? "网关绑定" : "房间绑定");
            resp.setBindSourceName(bindSourceName(record.getBindSource()));
            // position 是发生动作时的历史快照，不允许用设备当前绑定位置替换。
            // 在授权门店判断后再暴露给客户端，避免跨门店历史位置泄漏。
            resp.setPosition(null);

            boolean oldAuthorized = isAuthorized(authorizedStoreIds, record.getOldStoreId());
            boolean newAuthorized = isAuthorized(authorizedStoreIds, record.getNewStoreId());
            if (oldAuthorized) {
                resp.setOldStoreName(storeName(storeMap, record.getOldStoreId()));
                resp.setOldRoomLabel(roomLabel(roomMap.get(record.getOldRoomId()), record.getOldRoomId()));
            } else {
                maskOldLocation(resp);
            }
            if (newAuthorized) {
                resp.setNewStoreName(storeName(storeMap, record.getNewStoreId()));
                resp.setNewRoomLabel(roomLabel(roomMap.get(record.getNewRoomId()), record.getNewRoomId()));
            } else {
                maskNewLocation(resp);
            }
            // 门店位置网关的 room_id=0 不是实际房间。这里统一处理历史/新流水，
            // 同时规范化早期解绑流水误写 new_store_id/new_room_id 的展示方向。
            decorateStorePositionBinding(record, resp, relationType, oldAuthorized, newAuthorized);

            DeviceDO gateway = deviceMap.get(record.getGatewayDeviceId());
            if (gateway != null && RELATION_GATEWAY.equals(relationType)) {
                int gatewayOnline = Integer.valueOf(1).equals(gateway.getOnlineStatus()) ? 1 : 0;
                resp.setGatewayOnlineStatus(gatewayOnline);
                // 网关断线，即使门锁自身缓存还标为在线也不可认为可达。
                if (gatewayOnline == 0) resp.setOnlineStatus(0);
            }
            String gatewayName = gateway == null ? null : gateway.getDeviceName();
            resp.setGatewayName(StrUtil.blankToDefault(gatewayName,
                    StrUtil.isNotBlank(record.getGatewayMac()) ? "历史网关" : null));

            // ROOM 换绑记录的网关快照来自新绑定侧；如果新门店无权限，网关快照也一起隐藏。
            if (RELATION_ROOM.equals(relationType)
                    && !Objects.equals(record.getActionType(), 2)
                    && record.getNewStoreId() != null
                    && !newAuthorized) {
                resp.setGatewayBindId(null);
                resp.setGatewayDeviceId(null);
                resp.setGatewayMac(null);
                resp.setGatewayName(null);
            }

            String oldLocation = locationText(resp.getOldStoreName(), resp.getOldRoomLabel());
            String newLocation = locationText(resp.getNewStoreName(), resp.getNewRoomLabel());
            String gatewayText = gatewayText(resp.getGatewayName(), resp.getGatewayMac());
            resp.setBindingObject(RELATION_GATEWAY.equals(relationType)
                    ? gatewayText
                    : (Objects.equals(record.getActionType(), 2) ? oldLocation : newLocation));
            resp.setChangeSummary(changeSummary(record, relationType, oldLocation, newLocation, gatewayText));
            result.add(resp);
        }
        return result;
    }

    /**
     * 门店级网关位置展示（非网关-子设备 GATEWAY 拓扑记录）。
     * room_id=0 是位置绑定哨兵值，不能作为真实房间 ID 参与展示。
     *
     * 历史版本的解绑事件曾把原归属错误写入 new_store_id；仅在解绑且
     * old_store_id 为空时把它调整为“原门店/位置”，不改动历史数据库内容。
     * 位置为空的历史记录只显示“位置未记录”，绝不推测过去的位置。
     */
    static void decorateStorePositionBinding(DeviceBindRecordDO record, DeviceBindRecordRespVO resp,
                                             String relationType, boolean oldAuthorized, boolean newAuthorized) {
        if (!RELATION_ROOM.equals(relationType)
                || !"GATEWAY".equalsIgnoreCase(StrUtil.nullToEmpty(record.getBindRole()))
                || !(Objects.equals(record.getOldRoomId(), 0L)
                     || Objects.equals(record.getNewRoomId(), 0L))) {
            return;
        }

        String position = StrUtil.trimToNull(record.getPosition());
        String locationLabel = StrUtil.isBlank(position) ? "位置未记录" : "位置：" + position;
        boolean unbind = Objects.equals(record.getActionType(), 2);

        if (unbind && record.getOldStoreId() == null && !oldAuthorized && newAuthorized) {
            // 兼容旧版本解绑流水：解绑时原归属被放在 new_* 字段。
            resp.setOldStoreId(resp.getNewStoreId());
            resp.setOldRoomId(null);
            resp.setOldStoreName(resp.getNewStoreName());
            resp.setOldRoomLabel(locationLabel);
            resp.setOldPosition(position);
            resp.setNewStoreId(null);
            resp.setNewRoomId(null);
            resp.setNewStoreName(null);
            resp.setNewRoomLabel(null);
            resp.setNewPosition(null);
            resp.setPosition(position);
            return;
        }

        if (oldAuthorized && Objects.equals(record.getOldRoomId(), 0L)) {
            resp.setOldRoomId(null);
            resp.setOldRoomLabel(locationLabel);
            resp.setOldPosition(position);
            resp.setPosition(position);
        }
        if (newAuthorized && Objects.equals(record.getNewRoomId(), 0L)) {
            // 正常绑定只展示在“新位置”；如果是极端旧解绑流水但旧侧已有值，
            // 不覆盖原始两侧归属，避免拼造没有依据的流转信息。
            resp.setNewRoomId(null);
            resp.setNewRoomLabel(locationLabel);
            resp.setNewPosition(position);
            resp.setPosition(position);
        }
    }

    /**
     * ROOM 设备流转接口对外不暴露网关快照字段，避免 UI 或后续调用方再次把
     * “设备自身位置流转”和“网关-子设备拓扑关系”混为一谈。
     * 原始审计接口仍保留底层快照，不破坏兼容性。
     */
    private static void sanitizeDeviceFlowResp(DeviceBindRecordRespVO resp) {
        if (resp == null) {
            return;
        }
        resp.setRelationType(RELATION_ROOM);
        resp.setRelationTypeName("设备流转");
        resp.setGatewayBindId(null);
        resp.setGatewayDeviceId(null);
        resp.setGatewayName(null);
        resp.setGatewayMac(null);
        resp.setBindingObject(Objects.equals(resp.getActionType(), 2)
                ? locationText(resp.getOldStoreName(), resp.getOldRoomLabel())
                : locationText(resp.getNewStoreName(), resp.getNewRoomLabel()));
    }

    private Long validateFilterStore(Long storeId, List<Long> authorizedStoreIds) {
        if (storeId == null) {
            return null;
        }
        return authorizedStoreIds.contains(storeId) ? storeId : null;
    }

    private static LocalDateTime[] resolveTimeRange(LocalDateTime[] source) {
        LocalDateTime begin = null;
        LocalDateTime end = null;
        if (source != null && source.length > 0) {
            begin = source[0];
            if (source.length > 1) {
                end = source[1];
            }
        }
        return new LocalDateTime[]{begin, end};
    }

    private static boolean hasDeviceIdentity(DeviceBindRecordHistoryPageReqVO req) {
        return req != null && (req.getDeviceId() != null || StrUtil.isNotBlank(req.getDeviceMac()));
    }

    private static String normalizeMac(String mac) {
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        String value = mac.replace(":", "").replace("-", "").replace(" ", "").trim();
        return StrUtil.isBlank(value) ? null : value.toUpperCase(Locale.ROOT);
    }

    private static <T> PageResult<T> emptyPage() {
        return new PageResult<>(Collections.emptyList(), 0L);
    }

    private static String actionTypeName(Integer actionType) {
        if (Objects.equals(actionType, 1)) return "绑定";
        if (Objects.equals(actionType, 2)) return "解绑";
        if (Objects.equals(actionType, 3)) return "换绑";
        return "未知";
    }

    private static String bindSourceName(Integer source) {
        if (Objects.equals(source, 1)) return "自有后台";
        if (Objects.equals(source, 2)) return "翼数同步";
        if (Objects.equals(source, 3)) return "工厂导入";
        if (Objects.equals(source, 4)) return "历史迁移";
        return "-";
    }

    private static String changeSummary(DeviceBindRecordDO record, String relationType,
                                        String oldLocation, String newLocation, String gatewayText) {
        String device = StrUtil.blankToDefault(record.getDeviceMac(), "设备");
        if (RELATION_GATEWAY.equals(relationType)) {
            if (Objects.equals(record.getActionType(), 2)) {
                return device + " 解除上级网关 " + dash(gatewayText);
            }
            if (Objects.equals(record.getActionType(), 3)) {
                return device + " 更换上级网关为 " + dash(gatewayText);
            }
            return device + " 绑定上级网关 " + dash(gatewayText);
        }
        if (Objects.equals(record.getActionType(), 2)) {
            return device + " 从 " + dash(oldLocation) + " 解绑";
        }
        if (Objects.equals(record.getActionType(), 3)) {
            return device + "：" + dash(oldLocation) + " → " + dash(newLocation);
        }
        return device + " 绑定到 " + dash(newLocation);
    }

    private static String locationText(String storeName, String roomLabel) {
        if (StrUtil.isBlank(storeName) && StrUtil.isBlank(roomLabel)) return null;
        if (StrUtil.isBlank(storeName)) return roomLabel;
        if (StrUtil.isBlank(roomLabel)) return storeName;
        return storeName + " / " + roomLabel;
    }

    private static String gatewayText(String name, String mac) {
        if (StrUtil.isBlank(name) && StrUtil.isBlank(mac)) return null;
        if (StrUtil.isBlank(name)) return mac;
        if (StrUtil.isBlank(mac)) return name;
        return name + " (" + mac + ")";
    }

    private static String storeName(Map<Long, StoreDO> storeMap, Long id) {
        if (id == null) return null;
        StoreDO store = storeMap.get(id);
        return store == null ? "门店ID " + id : store.getName();
    }

    private static String roomLabel(RoomDO room, Long id) {
        if (id == null) return null;
        if (room == null) return "房间ID " + id;
        return StrUtil.blankToDefault(room.getNickNum(),
                StrUtil.blankToDefault(room.getNum(),
                        StrUtil.blankToDefault(room.getName(), "房间ID " + id)));
    }

    private static void maskOldLocation(DeviceBindRecordRespVO resp) {
        resp.setOldStoreId(null);
        resp.setOldRoomId(null);
        resp.setOldBuildId(null);
        resp.setOldFloorId(null);
        resp.setOldStoreName(null);
        resp.setOldRoomLabel(null);
    }

    private static void maskNewLocation(DeviceBindRecordRespVO resp) {
        resp.setNewStoreId(null);
        resp.setNewRoomId(null);
        resp.setNewBuildId(null);
        resp.setNewFloorId(null);
        resp.setNewStoreName(null);
        resp.setNewRoomLabel(null);
    }

    private static boolean isAuthorized(Set<Long> authorizedStoreIds, Long storeId) {
        return storeId != null && authorizedStoreIds.contains(storeId);
    }

    private static void addRealRoomId(Set<Long> set, Long value) {
        if (value != null && value > 0L) set.add(value);
    }

    private static void addIfNotNull(Set<Long> set, Long value) {
        if (value != null) set.add(value);
    }

    private static String dash(String value) {
        return StrUtil.blankToDefault(value, "-");
    }
}
