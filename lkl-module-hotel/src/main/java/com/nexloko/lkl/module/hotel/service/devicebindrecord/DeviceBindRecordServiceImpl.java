package com.nexloko.lkl.module.hotel.service.devicebindrecord;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.util.MyBatisUtils;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo.DeviceBindRecordSaveReqVO;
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
 * <p>核心原则：</p>
 * <ul>
 *     <li>不依赖顶部门店；</li>
 *     <li>只查询当前账号有权限的门店；</li>
 *     <li>一行代表一次绑定关系变更事件，而不是某一类设备的“当前关系”；</li>
 *     <li>维度名称按一页数据批量查询，避免 N+1。</li>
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

    @Override
    public PageResult<DeviceBindRecordRespVO> getDeviceBindRecordPage(DeviceBindRecordPageReqVO req) {
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        if (CollUtil.isEmpty(authorizedStoreIds)) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        Long filterStoreId = req.getStoreId();
        if (filterStoreId != null && !authorizedStoreIds.contains(filterStoreId)) {
            // 页面门店筛选只能在当前账号授权范围内，越权条件按空结果处理，不泄露门店是否存在。
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        LocalDateTime beginTime = null;
        LocalDateTime endTime = null;
        if (req.getCreateTime() != null && req.getCreateTime().length > 0) {
            beginTime = req.getCreateTime()[0];
            if (req.getCreateTime().length > 1) {
                endTime = req.getCreateTime()[1];
            }
        }

        IPage<DeviceBindRecordDO> mpPage = MyBatisUtils.buildPage(req);
        deviceBindRecordMapper.selectAuditPage(
                mpPage,
                req,
                filterStoreId,
                authorizedStoreIds,
                StrUtil.trim(req.getKeyword()),
                beginTime,
                endTime
        );

        if (CollUtil.isEmpty(mpPage.getRecords())) {
            return new PageResult<>(Collections.emptyList(), mpPage.getTotal());
        }

        Set<Long> authorizedStoreSet = new HashSet<>(authorizedStoreIds);
        List<DeviceBindRecordRespVO> rows = buildRespList(mpPage.getRecords(), authorizedStoreSet);
        return new PageResult<>(rows, mpPage.getTotal());
    }

    private List<DeviceBindRecordRespVO> buildRespList(List<DeviceBindRecordDO> records,
                                                        Set<Long> authorizedStoreIds) {
        Set<Long> deviceIds = new HashSet<>();
        Set<Long> storeIds = new HashSet<>();
        Set<Long> roomIds = new HashSet<>();

        for (DeviceBindRecordDO record : records) {
            addIfNotNull(deviceIds, record.getDeviceId());
            addIfNotNull(deviceIds, record.getGatewayDeviceId());
            if (isAuthorized(authorizedStoreIds, record.getOldStoreId())) {
                addIfNotNull(storeIds, record.getOldStoreId());
                addIfNotNull(roomIds, record.getOldRoomId());
            }
            if (isAuthorized(authorizedStoreIds, record.getNewStoreId())) {
                addIfNotNull(storeIds, record.getNewStoreId());
                addIfNotNull(roomIds, record.getNewRoomId());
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
            resp.setDeviceTypeName(DeviceTypeEnum.ofType(record.getDeviceType()).getName());
            resp.setActionTypeName(actionTypeName(record.getActionType()));

            String relationType = StrUtil.blankToDefault(record.getRelationType(), RELATION_ROOM).toUpperCase(Locale.ROOT);
            resp.setRelationType(relationType);
            resp.setRelationTypeName(RELATION_GATEWAY.equals(relationType) ? "网关绑定" : "房间绑定");
            resp.setBindSourceName(bindSourceName(record.getBindSource()));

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

            DeviceDO gateway = deviceMap.get(record.getGatewayDeviceId());
            String gatewayName = gateway == null ? null : gateway.getDeviceName();
            resp.setGatewayName(StrUtil.blankToDefault(gatewayName,
                    StrUtil.isNotBlank(record.getGatewayMac()) ? "历史网关" : null));
            // ROOM 换绑记录的网关快照来自新绑定侧；如果新门店无权限，连网关快照也一起隐藏。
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
            String gatewayText = gatewayText(resp.getGatewayName(), record.getGatewayMac());
            resp.setBindingObject(RELATION_GATEWAY.equals(relationType)
                    ? gatewayText
                    : (Objects.equals(record.getActionType(), 2) ? oldLocation : newLocation));
            resp.setChangeSummary(changeSummary(record, relationType, oldLocation, newLocation, gatewayText));
            result.add(resp);
        }
        return result;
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

    private static void addIfNotNull(Set<Long> set, Long value) {
        if (value != null) set.add(value);
    }

    private static String dash(String value) {
        return StrUtil.blankToDefault(value, "-");
    }
}
