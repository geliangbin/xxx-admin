package com.nexloko.lkl.module.hotel.service.iot.manage;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.util.MyBatisUtils;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.commont.StoreRequestUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.*;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Observation;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.iot.business.GatewayPhysicalBindingService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.iot.IotMacUtils;
import com.nexloko.lkl.module.hotel.util.iot.IotMqttSecretKeyValidator;
import com.nexloko.lkl.module.hotel.util.iot.IotSecretUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.*;

@Service
public class IotDeviceManagementService {

    @Resource
    private GatewayPhysicalBindingService physicalBindingService;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private LockBroadcastReadService lockBroadcastReadService;

    @Resource
    private DeviceBindRecordMapper deviceBindRecordMapper;

    @Resource
    private DeviceModelMapper modelMapper;

    @Resource
    private IotProductMapper productMapper;

    @Resource
    private IotDeviceProfileMapper profileMapper;

    @Resource
    private IotDeviceGroupRelMapper groupRelMapper;

    @Resource
    private IotDeviceAuthMapper authMapper;

    @Resource
    private IotDeviceSessionMapper sessionMapper;

    @Resource
    private RoomDeviceBindMapper bindMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private StoreMapper storeMapper;

    /**
     * 当前登录用户门店权限校验。
     *
     * <p>设备主表 h_device 没有 store_id，设备归属由 h_room_device_bind 的当前有效绑定确定，
     * 因此这里不能直接在 DeviceDO 上套普通门店字段过滤，必须先校验门店权限，再通过 EXISTS 子查询限定设备集合。</p>
     */
    @Resource
    private StorePermissionHelper storePermissionHelper;

    /**
     * 设备管理的独立门店筛选与权限来源；不读取顶部 X-Store-Id。
     */
    @Resource
    private UserStoreService userStoreService;

    @Resource
    private GatewayOnlineGuardService gatewayOnlineGuardService;

    @Resource
    private SelfIotGatewayTopologyService topologyService;

    @Resource
    private SelfIotGatewayTopologyMapper topologyMapper;

    @Resource
    private SelfIotCommandMapper commandMapper;

    @Resource
    private SelfIotDeviceStatusMapper selfIotDeviceStatusMapper;

    @Resource
    private IotDevicePropertyLatestMapper latestMapper;

    @Resource
    private IotDevicePropertyHistoryMapper historyMapper;

    @Resource
    private IotThingModelMapper thingModelMapper;

    @Resource
    private IotDeviceMessageLogMapper iotDeviceMessageLogMapper;

    @Resource
    private IotDeviceProjectionService projectionService;

    @Resource
    private SelfIotDeviceService selfIotDeviceService;

    @Value("${lkl.iot.mqtt.secret-key:}")
    private String mqttSecretKey;

    public PageResult<IotDeviceRespVO> page(IotDevicePageReqVO req) {
        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(req);
        appendCurrentStoreScope(wrapper, req.getStoreId());
        PageResult<DeviceDO> page = deviceMapper.selectPage(req, wrapper);

        return new PageResult<>(
                respList(page.getList()),
                page.getTotal()
        );
    }

    /**
     * “设备管理”独立分页：未选门店时返回授权范围内的全部设备。
     * 超级管理员可查看 h_device 库存（含尚未归属任何门店的设备）；
     * 普通门店角色只允许查看其授权门店中已归属的设备。
     * 指定 storeId 时，所有角色均须通过服务端门店权限验证。
     */
    public PageResult<IotDeviceRespVO> managementPage(IotDevicePageReqVO req) {
        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(req);
        appendManagementStoreScope(wrapper, req.getStoreId());
        if (Boolean.TRUE.equals(req.getLowPowerOnly())) {
            // 数据库端过滤保证分页 total 与页面实际记录一致；只统计有效门锁绑定。
            // 状态快照不存在时使用设备基础电量兜底，且拒绝 255/未知等协议占位值。
            wrapper.eq(DeviceDO::getDeviceType, 1)
                    .exists("SELECT 1 FROM h_room_device_bind rb WHERE rb.deleted=0 " +
                            "AND rb.store_id IS NOT NULL AND rb.room_id IS NOT NULL " +
                            "AND (rb.bind_role='MASTER_LOCK' OR rb.device_type=1) " +
                            "AND (rb.device_id=h_device.id OR rb.device_mac=h_device.device_mac)")
                    .apply("((EXISTS (SELECT 1 FROM h_self_iot_device_status ds " +
                            "WHERE ds.device_id=h_device.id AND ds.deleted=0 " +
                            "AND ds.power >= 0 AND ds.power < 20)) " +
                            "OR (NOT EXISTS (SELECT 1 FROM h_self_iot_device_status ds " +
                            "WHERE ds.device_id=h_device.id AND ds.deleted=0 AND ds.power BETWEEN 0 AND 100) " +
                            "AND h_device.power >= 0 AND h_device.power < 20))");
        }
        PageResult<DeviceDO> page = deviceMapper.selectPage(req, wrapper);

        List<IotDeviceRespVO> rows = respList(page.getList());
        var latest = lockBroadcastReadService.latestForDevices(page.getList(), req.getStoreId());
        rows.forEach(row -> applyLockBroadcast(row, latest.get(row.getId())));
        return new PageResult<>(rows, page.getTotal());
    }

    public IotDeviceRespVO get(Long id) {
        DeviceDO device = check(id);
        IotDeviceRespVO row = resp(device);
        applyLockBroadcast(row, lockBroadcastReadService.latestForDevices(List.of(device), null).get(device.getId()));
        return row;
    }

    private void applyLockBroadcast(IotDeviceRespVO row, Observation observation) {
        if (observation != null) {
            row.setLastBroadcastTime(observation.observedAt());
            row.setBroadcastPower(observation.power());
        }
    }

    /**
     * Room statistics gateway entry; resolve its authoritative device ID from active room ownership.
     * Do not resolve a gateway by a client-provided MAC or by an unscoped device search.
     */
    public IotDeviceRespVO getRoomGatewayForBinding(Long storeId, Long roomId) {
        if (storeId == null || roomId == null || storeId <= 0 || roomId <= 0) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_378);
        }
        validateCurrentStorePermission(storeId);
        RoomDeviceBindDO bind = bindMapper.selectActiveGatewayByRoom(storeId, roomId);
        if (bind == null || bind.getDeviceId() == null) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_379);
        }
        DeviceDO gateway = check(bind.getDeviceId());
        if (connectType(gateway) != 2 || !Integer.valueOf(7).equals(gateway.getDeviceType())) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_380);
        }
        // The active record may have changed between the room statistics request and this lookup.
        RoomDeviceBindDO actual = bindMapper.selectActiveByDeviceId(gateway.getId());
        if (actual == null || !Objects.equals(storeId, actual.getStoreId())
                || !Objects.equals(roomId, actual.getRoomId())
                || !Objects.equals(bind.getId(), actual.getId())) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_381);
        }
        return resp(gateway);
    }

    public long count(Long productId) {
        IotProductDO p = checkProduct(productId);

        LambdaQueryWrapperX<DeviceDO> wrapper = new LambdaQueryWrapperX<DeviceDO>()
                .eq(DeviceDO::getModelId, p.getModelId())
                .eq(DeviceDO::getDeleted, false);
        appendManagementStoreScope(wrapper, null);
        Long c = deviceMapper.selectCount(wrapper);

        return c == null ? 0 : c;
    }

    public List<IotDeviceRespVO> simple(Integer connectType, Long productId) {
        IotDevicePageReqVO r = new IotDevicePageReqVO();

        r.setDeviceType(connectType);
        r.setProductId(productId);
        r.setPageSize(200);

        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(r);
        appendManagementStoreScope(wrapper, null);
        return deviceMapper.selectList(wrapper)
                .stream()
                .map(this::resp)
                .collect(Collectors.toList());
    }

    public List<IotDeviceRespVO> locations() {
        LambdaQueryWrapperX<DeviceDO> wrapper = new LambdaQueryWrapperX<DeviceDO>()
                .eq(DeviceDO::getDeleted, false);
        appendManagementStoreScope(wrapper, null);
        return deviceMapper.selectList(wrapper)
                .stream()
                .map(this::resp)
                .filter(x -> x.getLatitude() != null && x.getLongitude() != null)
                .collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IotDeviceSaveReqVO req) {
        requireGlobalInventoryAccess();
        IotProductDO product = checkProduct(req.getProductId());
        DeviceModelDO model = checkModel(product.getModelId());
        String mac = IotMacUtils.normalize(req.getDeviceMac());

        if (deviceMapper.selectByDeviceMac(mac) != null) {
            throw exception(IOT_MANAGE_DEVICE_MAC_USED);
        }

        DeviceDO d = new DeviceDO();

        d.setDeviceMac(mac);
        d.setDeviceSn(StrUtil.trim(req.getSerialNumber()));
        d.setDeviceName(
                StrUtil.blankToDefault(
                        StrUtil.trim(req.getDeviceName()),
                        mac
                )
        );

        d.setProductName(product.getProductName());
        d.setModelId(model.getId());
        d.setDeviceType(model.getDeviceType());
        d.setDeviceSource(3);
        d.setProtocolVersion(model.getProtocolVersion());
        d.setHardwareVersion(model.getHardwareVersion());
        d.setHardwareConfig(model.getHardwareConfig());
        d.setFunctionDesc(model.getFunctionDesc());
        d.setActivationStatus(1);
        d.setTestStatus(0);
        d.setBindStatus(0);
        d.setOnlineStatus(0);
        d.setStatus(1);
        d.setDeleted(false);

        deviceMapper.insert(d);

        upsertProfile(
                d.getId(),
                product.getId(),
                req
        );

        replaceGroups(
                Collections.singletonList(d.getId()),
                req.getGroupIds()
        );

        return d.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(IotDeviceSaveReqVO req) {
        DeviceDO d = check(req.getId());
        IotProductDO product = checkProduct(req.getProductId());

        if (!Objects.equals(d.getModelId(), product.getModelId())) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_382);
        }

        String mac = IotMacUtils.normalize(req.getDeviceMac());

        if (!Objects.equals(mac, d.getDeviceMac())) {
            if (!hasGlobalStoreAccess()) {
                throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
            }
            if (authMapper.selectByDeviceDbId(d.getId()) != null) {
                throw exception(IOT_DEVICE_MAC_CHANGED_NEED_RESET);
            }

            if (deviceMapper.selectByDeviceMac(mac) != null) {
                throw exception(IOT_MANAGE_DEVICE_MAC_USED);
            }

            d.setDeviceMac(mac);
        }

        d.setDeviceName(
                StrUtil.blankToDefault(
                        StrUtil.trim(req.getDeviceName()),
                        mac
                )
        );
        d.setDeviceSn(StrUtil.trim(req.getSerialNumber()));

        deviceMapper.updateById(d);

        upsertProfile(
                d.getId(),
                product.getId(),
                req
        );

        replaceGroups(
                Collections.singletonList(d.getId()),
                req.getGroupIds()
        );
    }

    /**
     * Excel 批量导入设备。
     *
     * <p>导入只维护设备基础身份和昵称，不自动绑定门店/房间/网关。
     * 这样与当前“未绑定房间的设备不在门店设备页展示”的规则保持一致。</p>
     */
    public IotDeviceImportRespVO importDevices(List<IotDeviceImportExcelVO> rows, boolean updateSupport) {
        requireGlobalInventoryAccess();
        List<String> created = new ArrayList<>();
        List<String> updated = new ArrayList<>();
        Map<String, String> failed = new LinkedHashMap<>();

        if (rows == null || rows.isEmpty()) {
            return IotDeviceImportRespVO.builder()
                    .createDeviceNames(created)
                    .updateDeviceNames(updated)
                    .failureDeviceNames(failed)
                    .build();
        }

        for (IotDeviceImportExcelVO row : rows) {
            String displayName = row == null ? "空行" : StrUtil.blankToDefault(
                    StrUtil.trim(row.getDeviceName()),
                    StrUtil.blankToDefault(StrUtil.trim(row.getDeviceMac()), "未知设备")
            );
            try {
                if (row == null) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_383);
                }
                String productKey = StrUtil.trim(row.getProductKey());
                if (StrUtil.isBlank(productKey)) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_384);
                }
                IotProductDO product = productMapper.selectByProductKey(productKey);
                if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_385, productKey);
                }

                String mac = IotMacUtils.normalize(row.getDeviceMac());
                if (StrUtil.isBlank(mac)) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_386);
                }
                displayName = StrUtil.blankToDefault(StrUtil.trim(row.getDeviceName()), mac);

                DeviceDO existing = deviceMapper.selectByDeviceMac(mac);
                if (existing == null) {
                    IotDeviceSaveReqVO req = new IotDeviceSaveReqVO();
                    req.setProductId(product.getId());
                    req.setDeviceMac(mac);
                    req.setDeviceName(StrUtil.trim(row.getDeviceName()));
                    req.setSerialNumber(StrUtil.trim(row.getSerialNumber()));
                    req.setNickname(StrUtil.trim(row.getNickname()));
                    create(req);
                    created.add(displayName);
                    continue;
                }

                if (!updateSupport) {
                    failed.put(displayName, "设备MAC已存在；如需覆盖基础信息请勾选‘是否更新已经存在的设备数据’");
                    continue;
                }

                if (!Objects.equals(existing.getModelId(), product.getModelId())) {
                    failed.put(displayName, "设备已存在且所属产品/硬件型号不同，禁止通过导入直接迁移产品");
                    continue;
                }

                if (StrUtil.isNotBlank(row.getDeviceName())) {
                    existing.setDeviceName(StrUtil.trim(row.getDeviceName()));
                }
                if (row.getSerialNumber() != null) {
                    existing.setDeviceSn(StrUtil.trim(row.getSerialNumber()));
                }
                deviceMapper.updateById(existing);

                IotDeviceProfileDO profile = profileMapper.selectByDeviceId(existing.getId());
                if (profile == null) {
                    profile = new IotDeviceProfileDO();
                    profile.setDeviceId(existing.getId());
                    profile.setProductId(product.getId());
                    profile.setDeleted(false);
                    profile.setNickname(StrUtil.trim(row.getNickname()));
                    profileMapper.insert(profile);
                } else {
                    profile.setProductId(product.getId());
                    if (row.getNickname() != null) {
                        profile.setNickname(StrUtil.trim(row.getNickname()));
                    }
                    profileMapper.updateById(profile);
                }
                updated.add(displayName);
            } catch (Exception ex) {
                String message = StrUtil.blankToDefault(ex.getMessage(), ex.getClass().getSimpleName());
                failed.put(displayName, message);
            }
        }

        return IotDeviceImportRespVO.builder()
                .createDeviceNames(created)
                .updateDeviceNames(updated)
                .failureDeviceNames(failed)
                .build();
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        DeviceDO d = check(id);

        if (bindMapper.selectActiveByDeviceId(id) != null) {
            throw exception(IOT_MANAGE_DEVICE_BOUND);
        }

        if (topologyService.hasActiveTopologyForDevice(id)) {
            throw exception(IOT_MANAGE_DEVICE_TOPOLOGY_BOUND);
        }

        groupRelMapper.deleteByDeviceId(id);

        IotDeviceProfileDO p = profileMapper.selectByDeviceId(id);

        if (p != null) {
            profileMapper.deleteById(p);
        }

        deviceMapper.deleteById(d);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteList(List<Long> ids) {
        if (ids == null) {
            return;
        }

        for (Long id : ids) {
            delete(id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateGroups(IotDeviceGroupUpdateReqVO req) {
        for (Long id : req.getIds()) {
            check(id);
        }

        replaceGroups(
                req.getIds(),
                req.getGroupIds()
        );
    }

    public IotDeviceAuthInfoRespVO authInfo(Long id) {
        DeviceDO d = check(id);
        IotDeviceAuthDO a = authMapper.selectByDeviceDbId(id);

        if (a == null) {
            return null;
        }

        IotDeviceAuthInfoRespVO r = new IotDeviceAuthInfoRespVO();

        r.setClientId(a.getClientId());
        r.setUsername(a.getUsername());
        r.setProductKey(a.getProductKey());
        r.setDeviceMac(a.getDeviceMac());
        r.setTopicPrefix(a.getTopicPrefix());
        r.setTopicFilter(a.getTopicFilter());

        try {
            r.setPassword(
                    IotSecretUtils.decryptDeviceSecret(
                            a.getDeviceSecretCipher(),
                            IotMqttSecretKeyValidator.requireValid(mqttSecretKey)
                    )
            );
        } catch (Exception ignored) {
            r.setPassword(a.getDeviceSecretMask());
        }

        return r;
    }

    @Transactional(rollbackFor = Exception.class)
    public void bindGateway(IotGatewayBindReqVO req) {
        DeviceDO gateway = check(req.getGatewayId());

        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        RoomDeviceBindDO gatewayBind =
                bindMapper.selectActiveByDeviceId(gateway.getId());

        validateGatewayManagementPermission(gatewayBind);
        // 兼容旧的 /iot/device/bind-gateway 入口：BLE门锁一律转入正式F004流程，
        // 不允许再由旧 ensureTopologyForManagementBind 在设备回执前插入有效拓扑。
        List<Long> physicalLocks = new ArrayList<>();
        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            DeviceDO candidate = check(subId);
            if (Objects.equals(candidate.getDeviceType(), 1)) physicalLocks.add(subId);
        }
        if (!physicalLocks.isEmpty()) {
            if (physicalLocks.size() != new LinkedHashSet<>(req.getSubIds()).size()) {
                throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_387);
            }
            if (Boolean.FALSE.equals(req.getSendConfigCommand()) || Boolean.TRUE.equals(req.getForcePlatformOnly())) {
                throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_388);
            }
            physicalBindingService.bind(gateway.getId(), physicalLocks);
        }
        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            DeviceDO sub = check(subId);
            if (Objects.equals(sub.getDeviceType(), 1)) continue; // 已由正式F004入口提交

            if (Objects.equals(sub.getId(), gateway.getId())
                    || connectType(sub) != 1) {
                throw exception(IOT_MANAGE_SUBDEVICE_INVALID);
            }

            validateParentCompatibility(sub, gateway);

            SelfIotGatewayTopologyDO oldTopology =
                    topologyService.getActiveByChildDeviceId(subId);

            if (oldTopology != null
                    && oldTopology.getGatewayDeviceId() != null
                    && !Objects.equals(
                    oldTopology.getGatewayDeviceId(),
                    gateway.getId()
            )) {
                throw exception(IOT_MANAGE_TOPOLOGY_CHILD_BOUND);
            }

            RoomDeviceBindDO childBind =
                    bindMapper.selectActiveByDeviceId(subId);
            if (Objects.equals(sub.getDeviceType(), 1)) {
                requirePhysicalGatewayOwnership(gateway, gatewayBind);
                if (deviceMapper.lockGatewayForPhysicalBinding(gateway.getId()) == null) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_389);
                }
                if (childBind == null || childBind.getStoreId() == null) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_390);
                }
                assertNoConcurrentF004(gateway.getDeviceMac(), sub.getDeviceMac());
                if (oldTopology != null && Integer.valueOf(1).equals(oldTopology.getConfiguredFlag())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_391);
                }
            }

            boolean alreadyBoundToGateway = oldTopology != null
                    && (Objects.equals(oldTopology.getGatewayDeviceId(), gateway.getId())
                    || (gatewayBind != null && Objects.equals(oldTopology.getGatewayBindId(), gatewayBind.getId())));
            if (!alreadyBoundToGateway && childBind != null) {
                alreadyBoundToGateway = Objects.equals(childBind.getGatewayDeviceId(), gateway.getId())
                        || (childBind.getGatewayDeviceId() == null
                        && gatewayBind != null
                        && Objects.equals(childBind.getGatewayBindId(), gatewayBind.getId()));
            }

            // 关键时序：物理 BLE_DIRECT 关系不能在设备回执前写成“已绑定”。
            // h_self_iot_gateway_topology 先作为 slot/command 的“待确认占位记录”(configured_flag=0)，
            // h_room_device_bind.gateway_* 暂不修改；只有收到与 commandId + childMac 匹配的成功业务回执后，
            // CommandAckMatcher 才原子提交 room gateway 路由 + configured_flag=1。
            validateTopologyBindingPermission(gatewayBind, childBind);

            topologyService.ensureTopologyForManagementBind(sub, gateway, childBind, gatewayBind);

            SelfIotGatewayTopologyDO newTopology = topologyService.getActiveByChildDeviceId(subId);
            boolean bleDirectLock = newTopology != null
                    && "BLE_DIRECT".equals(newTopology.getLinkMode())
                    && newTopology.getSlotNo() != null;

            if (bleDirectLock) {
                if (childBind == null) {
                    // 当前 F004 业务命令仍需要 child 的有效业务绑定上下文。
                    // 这里仅取消“网关必须先绑门店/房间”的限制；库存门锁若连 childBind 都没有，
                    // 仍不能伪造酒店/房间上下文下发正式业务命令。
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_392);
                }
                if (Boolean.FALSE.equals(req.getSendConfigCommand())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_393);
                }
                Map<String, Object> config = new LinkedHashMap<>();
                config.put("gatewayMac", gateway.getDeviceMac());
                config.put("targetMac", sub.getDeviceMac());
                config.put("childMac", sub.getDeviceMac());
                config.put("deviceType", childBind.getDeviceType());
                config.put("positionNo", newTopology.getSlotNo());
                config.put("directIndex", newTopology.getDirectIndex());
                config.put("configProtocol", "F004_SLOT+MAC");

                // 每一次正式重发都重新进入 PENDING。不能沿用历史 configured=1/direct=1，
                // 否则“命令尚未回执”和“平台显示已配置成功”会同时存在。
                topologyMapper.markBindPendingByChildDeviceId(subId,
                        "bind_child_pending", "F0/04绑定已下发，等待C3/C5业务回执");
                selfIotDeviceService.requestGatewayBind(childBind.getId(), gateway.getId(), config, 60);
            } else {
                // 没有已确认设备侧协议的 LOGICAL 关系维持纯平台语义；无需伪造 MQTT。
                if (childBind != null) {
                    childBind.setGatewayBindId(gatewayBind == null ? null : gatewayBind.getId());
                    childBind.setGatewayDeviceId(gateway.getId());
                    childBind.setGatewayMac(gateway.getDeviceMac());
                    bindMapper.updateById(childBind);
                }
                topologyMapper.updateConfiguredFlagByChildDeviceId(subId, 1,
                        "platform_logical_bind", "纯平台逻辑关系已建立");
                if (!alreadyBoundToGateway) {
                    saveGatewayRelationRecord(sub, childBind, newTopology, gatewayBind, gateway, 1,
                            "设备管理绑定上级网关");
                }
            }

            Map<String, Object> logPayload = new LinkedHashMap<>();

            logPayload.put("gatewayId", gateway.getId());
            logPayload.put("gatewayMac", gateway.getDeviceMac());
            logPayload.put("childId", sub.getId());
            logPayload.put("childType", sub.getDeviceType());
            logPayload.put("storeId", childBind != null ? childBind.getStoreId() : (gatewayBind == null ? null : gatewayBind.getStoreId()));
            logPayload.put("roomId", childBind == null ? null : childBind.getRoomId());

            projectionService.recordManagementMessage(
                    subId,
                    bleDirectLock ? "thing.topo.bind.requested" : "thing.topo.add",
                    logPayload,
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    bleDirectLock ? "设备侧绑定请求已下发，等待网关业务回执" : "设备级网关拓扑已建立"
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbindGateway(IotGatewayBindReqVO req) {
        DeviceDO gateway = check(req.getGatewayId());

        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        RoomDeviceBindDO gatewayBind = bindMapper.selectActiveByDeviceId(gateway.getId());
        if (gatewayBind != null && gatewayBind.getStoreId() != null) {
            validateCurrentStorePermission(gatewayBind.getStoreId());
        }

        // 拆分执行可以避免同一数据库事务内物理指令已发送、后续逻辑设备却失败而回滚。
        int physicalCount = 0;
        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            SelfIotGatewayTopologyDO t = topologyService.getActiveByChildDeviceId(subId);
            if (t != null && "BLE_DIRECT".equals(t.getLinkMode())) physicalCount++;
        }
        if (physicalCount > 0 && physicalCount != new LinkedHashSet<>(req.getSubIds()).size()) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_394);
        }
        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            DeviceDO sub = check(subId);
            SelfIotGatewayTopologyDO topology = topologyService.getActiveByChildDeviceId(subId);
            if (Objects.equals(sub.getDeviceType(), 1) && topology != null
                    && "BLE_DIRECT".equals(topology.getLinkMode())) {
                if (Boolean.FALSE.equals(req.getSendConfigCommand()) || Boolean.TRUE.equals(req.getForcePlatformOnly())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_395);
                }
                physicalBindingService.unbind(gateway.getId(), Collections.singletonList(subId));
                continue;
            }
            RoomDeviceBindDO childBind = bindMapper.selectActiveByDeviceId(subId);

            // 明确属于其它网关时绝不误解绑。
            if (topology != null && topology.getGatewayDeviceId() != null
                    && !Objects.equals(topology.getGatewayDeviceId(), gateway.getId())) {
                continue;
            }
            if (childBind != null && childBind.getGatewayDeviceId() != null
                    && !Objects.equals(childBind.getGatewayDeviceId(), gateway.getId())) {
                continue;
            }

            boolean topologyMatched = topology != null
                    && (Objects.equals(topology.getGatewayDeviceId(), gateway.getId())
                    || (gatewayBind != null && Objects.equals(topology.getGatewayBindId(), gatewayBind.getId())));
            boolean roomBindMatched = childBind != null
                    && (Objects.equals(childBind.getGatewayDeviceId(), gateway.getId())
                    || (childBind.getGatewayDeviceId() == null && gatewayBind != null
                    && Objects.equals(childBind.getGatewayBindId(), gatewayBind.getId())));

            if (!topologyMatched && !roomBindMatched) {
                if (Objects.equals(sub.getDeviceType(), 1)) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_396, sub.getDeviceMac());
                }
                continue;
            }

            boolean bleDirect = topologyMatched && topology != null && "BLE_DIRECT".equals(topology.getLinkMode());
            boolean forcePlatformOnly = Boolean.TRUE.equals(req.getForcePlatformOnly());

            if (bleDirect) {
                requirePhysicalGatewayOwnership(gateway, gatewayBind);
                if (deviceMapper.lockGatewayForPhysicalBinding(gateway.getId()) == null) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_389);
                }
                if (forcePlatformOnly) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_397);
                }
                if (!Integer.valueOf(1).equals(topology.getConfiguredFlag())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_398);
                }
                assertNoConcurrentF004(gateway.getDeviceMac(), sub.getDeviceMac());
                if (childBind == null) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_399);
                }
                if (Boolean.FALSE.equals(req.getSendConfigCommand())) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_400);
                }
                Integer slotNo = topology.getSlotNo();

                // 当前协议：F0/04 长度仍为 0x07；content = 00 + 目标门锁真实MAC(6B)。
                // 解绑定位以 childMac 为准，不再把原slot或 FFFFFFFFFFFF 作为下行定位数据。
                // slotNo/directIndex 仅保留在事务与审计上下文中，便于排障和对照 C5/02 上报。
                Map<String, Object> config = new LinkedHashMap<>();
                config.put("gatewayMac", gateway.getDeviceMac());
                config.put("targetMac", sub.getDeviceMac());
                config.put("childMac", sub.getDeviceMac());
                config.put("deviceType", childBind.getDeviceType());
                if (slotNo != null) {
                    config.put("positionNo", slotNo);
                }
                config.put("directIndex", topology.getDirectIndex());
                config.put("topologyId", topology.getId());
                config.put("configProtocol", "F004_00+MAC");

                selfIotDeviceService.requestGatewayUnbind(childBind.getId(), gateway.getId(), config, 60);

                Map<String, Object> logPayload = new LinkedHashMap<>();
                logPayload.put("gatewayId", gateway.getId());
                logPayload.put("gatewayMac", gateway.getDeviceMac());
                logPayload.put("childId", sub.getId());
                logPayload.put("childMac", sub.getDeviceMac());
                logPayload.put("slotNo", slotNo);
                logPayload.put("deviceSideUnbindProtocol", "F004_00+MAC");
                logPayload.put("platformRelationDeferred", true);
                projectionService.recordManagementMessage(
                        sub.getId(),
                        "thing.topo.unbind.requested",
                        logPayload,
                        true,
                        IdUtil.getSnowflakeNextIdStr(),
                        "门锁解绑指令已下发（F0/04 + 00 + MAC），等待C5/02断开事件后解除平台关系"
                );
                // 正常物理解绑至此结束。平台关系必须等 CommandAckMatcher
                // 收到同网关、同门锁MAC的 C5/02 断开回执后再原子清除。
                continue;
            }

            // LOGICAL 关系，或显式 forcePlatformOnly 运维逃生：只处理平台关系。
            // forcePlatformOnly 不伪造设备成功，调用者必须确认设备侧已经人工清理。
            if (topologyMatched) {
                topologyService.deleteTopologyByChildDeviceId(subId, currentOperatorName());
            }
            if (roomBindMatched) {
                int affected = bindMapper.clearGatewayRelation(
                        childBind.getId(), childBind.getGatewayDeviceId(), childBind.getGatewayBindId());
                if (affected <= 0) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_401, childBind.getId());
                }
            }

            saveGatewayRelationRecord(sub, childBind, topology, gatewayBind, gateway, 2,
                    forcePlatformOnly ? "运维强制仅解除平台关系" : "设备管理解除逻辑上级网关");

            Map<String, Object> logPayload = new LinkedHashMap<>();
            logPayload.put("gatewayId", gateway.getId());
            logPayload.put("gatewayBindId", gatewayBind == null ? null : gatewayBind.getId());
            logPayload.put("childId", sub.getId());
            logPayload.put("topologyCleared", topologyMatched);
            logPayload.put("roomGatewayRouteCleared", roomBindMatched);
            logPayload.put("deviceSideUnbindProtocol", forcePlatformOnly ? "FORCE_PLATFORM_ONLY" : "NOT_REQUIRED");
            logPayload.put("forcePlatformOnly", forcePlatformOnly);

            projectionService.recordManagementMessage(
                    sub.getId(), "thing.topo.delete", logPayload, true, IdUtil.getSnowflakeNextIdStr(),
                    forcePlatformOnly ? "平台关系已强制解除（设备侧状态需人工确认）" : "设备级逻辑网关拓扑已解除"
            );
        }
    }

    public List<IotDeviceRespVO> subDevices(Long gatewayId) {
        DeviceDO gateway = check(gatewayId);

        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        // 绑定弹窗必须展示“待设备回执”的占位拓扑。
        // configured_flag=0 不是“没有绑定关系”，而是“绑定请求已创建/已下发，设备侧尚未确认”。
        // 旧实现把 configured_flag=0 从已绑定列表过滤掉，同时候选列表又会排除任何 active topology，
        // 导致设备既不在“已绑定”里，也不在“可绑定”里，形成前端不可见的悬空状态。
        LinkedHashSet<Long> childIds =
                topologyService.listActiveChildrenByGatewayDeviceId(gatewayId)
                        .stream()
                        .map(SelfIotGatewayTopologyDO::getChildDeviceId)
                        .filter(Objects::nonNull)
                        .collect(
                                Collectors.toCollection(LinkedHashSet::new)
                        );

        // 兼容历史数据：
        // 1) 老数据可能只保存 gateway_bind_id；
        // 2) 网关本身允许不绑定门店/房间，此时 gateway_bind_id 为空，但 child 仍可能已经保存 gateway_device_id。
        RoomDeviceBindDO gatewayBind =
                bindMapper.selectActiveByDeviceId(gatewayId);

        // 网关允许未归属门店/房间；已归属时按门店校验，未归属时仅平台角色可管理。
        validateGatewayManagementPermission(gatewayBind);

        bindMapper.selectActiveChildrenByGatewayDeviceId(gatewayId)
                .stream()
                .map(RoomDeviceBindDO::getDeviceId)
                .filter(Objects::nonNull)
                .forEach(childIds::add);

        if (gatewayBind != null) {
            bindMapper.selectActiveChildrenByGatewayBindId(gatewayBind.getId())
                    .stream()
                    .map(RoomDeviceBindDO::getDeviceId)
                    .filter(Objects::nonNull)
                    .forEach(childIds::add);
        }

        if (childIds.isEmpty()) {
            return Collections.emptyList();
        }

        Map<Long, DeviceDO> childById = deviceMapper.selectBatchIds(childIds)
                .stream()
                .filter(Objects::nonNull)
                .filter(d -> !Boolean.TRUE.equals(d.getDeleted()))
                .collect(Collectors.toMap(DeviceDO::getId, d -> d, (a, b) -> a));

        List<DeviceDO> children = childIds.stream()
                .map(childById::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        return respList(children);
    }

    /**
     * 查询网关绑定历史。
     *
     * <p>不新增重复的“绑定记录表”，直接复用 h_self_iot_gateway_topology 的绑定生命周期：
     * create_time/creator 是绑定时间、绑定人；逻辑删除后的 update_time/updater 是解绑时间、解绑人。
     * 查询时只返回当前门店的数据，避免网关历史跨门店泄露。</p>
     */
    public List<IotGatewayBindingHistoryRespVO> gatewayBindingHistory(Long gatewayId) {
        DeviceDO gateway = check(gatewayId);
        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        RoomDeviceBindDO gatewayBind = bindMapper.selectActiveByDeviceId(gatewayId);
        validateGatewayManagementPermission(gatewayBind);

        Long currentStoreId = gatewayBind == null ? null : gatewayBind.getStoreId();
        List<SelfIotGatewayTopologyDO> histories = topologyService.listHistoryByGatewayDeviceId(gatewayId)
                .stream()
                .filter(x -> currentStoreId == null || Objects.equals(currentStoreId, x.getStoreId()))
                .collect(Collectors.toList());
        if (histories.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> childIds = histories.stream()
                .map(SelfIotGatewayTopologyDO::getChildDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, DeviceDO> childById = childIds.isEmpty()
                ? Collections.emptyMap()
                : deviceMapper.selectBatchIds(childIds).stream()
                        .filter(Objects::nonNull)
                        .collect(Collectors.toMap(DeviceDO::getId, x -> x, (a, b) -> a));

        Set<Long> modelIds = childById.values().stream()
                .map(DeviceDO::getModelId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, IotProductDO> productByModelId = modelIds.isEmpty()
                ? Collections.emptyMap()
                : productMapper.selectList(new LambdaQueryWrapper<IotProductDO>()
                                .in(IotProductDO::getModelId, modelIds)
                                .eq(IotProductDO::getDeleted, false)
                                .orderByDesc(IotProductDO::getId))
                        .stream()
                        .filter(x -> x.getModelId() != null)
                        .collect(Collectors.toMap(IotProductDO::getModelId, x -> x, (a, b) -> a));

        Set<Long> roomIds = histories.stream()
                .map(SelfIotGatewayTopologyDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, RoomDO> roomById = roomIds.isEmpty()
                ? Collections.emptyMap()
                : roomMapper.selectBatchIds(roomIds).stream()
                        .filter(Objects::nonNull)
                        .collect(Collectors.toMap(RoomDO::getId, x -> x, (a, b) -> a));

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(currentStoreId);
        String storeName = store == null ? null : store.getName();
        String gatewayName = StrUtil.blankToDefault(gateway.getDeviceName(), gateway.getDeviceMac());

        List<IotGatewayBindingHistoryRespVO> result = new ArrayList<>(histories.size());
        for (SelfIotGatewayTopologyDO topology : histories) {
            DeviceDO child = childById.get(topology.getChildDeviceId());
            IotProductDO product = child == null ? null : productByModelId.get(child.getModelId());
            RoomDO room = roomById.get(topology.getRoomId());

            IotGatewayBindingHistoryRespVO item = new IotGatewayBindingHistoryRespVO();
            item.setTopologyId(topology.getId());
            item.setStoreId(topology.getStoreId());
            item.setStoreName(storeName);
            item.setGatewayDeviceId(topology.getGatewayDeviceId());
            item.setGatewayBindId(topology.getGatewayBindId());
            item.setGatewayName(gatewayName);
            item.setGatewayMac(StrUtil.blankToDefault(topology.getGatewayMac(), gateway.getDeviceMac()));
            item.setChildDeviceId(topology.getChildDeviceId());
            item.setChildBindId(topology.getChildBindId());
            item.setChildDeviceName(child == null
                    ? StrUtil.blankToDefault(topology.getChildMac(), "历史子设备")
                    : StrUtil.blankToDefault(child.getDeviceName(), child.getDeviceMac()));
            item.setChildMac(StrUtil.blankToDefault(topology.getChildMac(), child == null ? null : child.getDeviceMac()));
            item.setChildDeviceType(topology.getChildDeviceType());
            item.setChildProductName(product == null ? (child == null ? null : child.getProductName()) : product.getProductName());
            item.setChildRoomId(topology.getRoomId());
            if (room != null) {
                item.setChildRoomName(room.getName());
                item.setChildRoomNum(room.getNum());
                item.setChildRoomNickNum(room.getNickNum());
            }
            item.setBindRole(topology.getBindRole());
            item.setPositionNo(topology.getPositionNo());
            item.setLinkMode(topology.getLinkMode());
            item.setSlotNo(topology.getSlotNo());

            boolean unbound = Boolean.TRUE.equals(topology.getDeleted());
            item.setRelationStatus(unbound ? "UNBOUND" : "BOUND");
            item.setBindTime(topology.getCreateTime());
            item.setBindOperator(StrUtil.blankToDefault(topology.getCreator(), "system"));
            if (unbound) {
                item.setUnbindTime(topology.getUpdateTime());
                item.setUnbindOperator(StrUtil.blankToDefault(topology.getUpdater(), "system"));
            }

            String roomLabel = room == null
                    ? (topology.getRoomId() == null ? "未记录房间" : "房间ID " + topology.getRoomId())
                    : StrUtil.blankToDefault(room.getNickNum(),
                    StrUtil.blankToDefault(room.getNum(), StrUtil.blankToDefault(room.getName(), "房间ID " + room.getId())));
            String childLabel = item.getChildDeviceName() + "(" + StrUtil.blankToDefault(item.getChildMac(), "无MAC") + ")";
            String productLabel = StrUtil.blankToDefault(item.getChildProductName(), "未知产品");
            String linkLabel = StrUtil.blankToDefault(item.getLinkMode(), "LOGICAL");
            String relation = "网关 " + gatewayName + "(" + StrUtil.blankToDefault(item.getGatewayMac(), "无MAC") + ")"
                    + " → 子设备 " + childLabel
                    + "，产品：" + productLabel
                    + "，房间：" + roomLabel
                    + "，关系：" + linkLabel;
            item.setBindContent("绑定 " + relation);
            item.setUnbindContent(unbound ? "解绑 " + relation : null);
            // 绑定历史不变；实时状态从现有设备主表投影，网关一离线子设备立即视为不可达。
            if (!unbound) {
                int gatewayOnline = gateway != null && Integer.valueOf(1).equals(gateway.getOnlineStatus()) ? 1 : 0;
                boolean recentBle = topology.getLastSeenTime() != null
                        && !topology.getLastSeenTime().isBefore(LocalDateTime.now().minusSeconds(960))
                        && !topology.getLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1));
                item.setGatewayOnlineStatus(gatewayOnline);
                item.setChildOnlineStatus(gatewayOnline == 1
                        && Integer.valueOf(1).equals(topology.getDirectConnectStatus() == null
                        ? topology.getOnlineStatus() : topology.getDirectConnectStatus()) && recentBle ? 1 : 0);
            }
            result.add(item);
        }

        result.sort(Comparator.comparing(
                (IotGatewayBindingHistoryRespVO x) ->
                        x.getUnbindTime() == null ? x.getBindTime() : x.getUnbindTime(),
                Comparator.nullsLast(Comparator.reverseOrder())
        ));
        return result;
    }

    /**
     * 独立“绑定记录”菜单分页查询。
     *
     * <p>与单个网关弹窗查询不同，这里从当前门店维度统一分页展示所有网关的
     * 绑定/解绑生命周期；分页在数据库完成，避免门店设备量上来以后出现
     * “先查所有网关、再逐网关 N 次查询”的性能问题。</p>
     */
    public PageResult<IotGatewayBindingHistoryRespVO> gatewayBindingHistoryPage(
            IotGatewayBindingHistoryPageReqVO req) {
        Long headerStoreId = StoreRequestUtils.getRequestStoreId();
        if (req.getStoreId() != null && headerStoreId != null
                && !Objects.equals(req.getStoreId(), headerStoreId)) {
            throw exception(IOT_MANAGE_TOPOLOGY_STORE_MISMATCH);
        }

        Long storeId = req.getStoreId() != null ? req.getStoreId() : headerStoreId;
        if (storeId == null) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }
        if (!storePermissionHelper.hasStorePermission(storeId)) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }

        Boolean deleted = null;
        if ("BOUND".equalsIgnoreCase(StrUtil.trim(req.getRelationStatus()))) {
            deleted = false;
        } else if ("UNBOUND".equalsIgnoreCase(StrUtil.trim(req.getRelationStatus()))) {
            deleted = true;
        }

        IPage<SelfIotGatewayTopologyDO> mpPage = MyBatisUtils.buildPage(req);
        topologyMapper.selectHistoryPage(
                mpPage,
                storeId,
                req.getGatewayId(),
                deleted,
                StrUtil.trim(req.getKeyword())
        );

        return new PageResult<>(
                buildGatewayBindingHistoryPageRows(mpPage.getRecords(), storeId),
                mpPage.getTotal()
        );
    }

    /**
     * 批量补齐绑定记录页面需要的展示字段。
     *
     * <p>网关、子设备、产品、房间均批量查询，单页 SQL 数量保持常数级；
     * 历史设备/房间已经删除时，继续使用拓扑快照中的 MAC/ID 兜底，确保审计记录不丢。</p>
     */
    private List<IotGatewayBindingHistoryRespVO> buildGatewayBindingHistoryPageRows(
            List<SelfIotGatewayTopologyDO> histories, Long storeId) {
        if (histories == null || histories.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> gatewayIds = histories.stream()
                .map(SelfIotGatewayTopologyDO::getGatewayDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, DeviceDO> gatewayById = gatewayIds.isEmpty()
                ? Collections.emptyMap()
                : deviceMapper.selectBatchIds(gatewayIds).stream()
                        .filter(Objects::nonNull)
                        .collect(Collectors.toMap(DeviceDO::getId, x -> x, (a, b) -> a));

        Set<Long> childIds = histories.stream()
                .map(SelfIotGatewayTopologyDO::getChildDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, DeviceDO> childById = childIds.isEmpty()
                ? Collections.emptyMap()
                : deviceMapper.selectBatchIds(childIds).stream()
                        .filter(Objects::nonNull)
                        .collect(Collectors.toMap(DeviceDO::getId, x -> x, (a, b) -> a));

        Set<Long> modelIds = childById.values().stream()
                .map(DeviceDO::getModelId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, IotProductDO> productByModelId = modelIds.isEmpty()
                ? Collections.emptyMap()
                : productMapper.selectList(new LambdaQueryWrapper<IotProductDO>()
                                .in(IotProductDO::getModelId, modelIds)
                                .eq(IotProductDO::getDeleted, false)
                                .orderByDesc(IotProductDO::getId))
                        .stream()
                        .filter(x -> x.getModelId() != null)
                        .collect(Collectors.toMap(IotProductDO::getModelId, x -> x, (a, b) -> a));

        Set<Long> roomIds = histories.stream()
                .map(SelfIotGatewayTopologyDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, RoomDO> roomById = roomIds.isEmpty()
                ? Collections.emptyMap()
                : roomMapper.selectBatchIds(roomIds).stream()
                        .filter(Objects::nonNull)
                        .collect(Collectors.toMap(RoomDO::getId, x -> x, (a, b) -> a));

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        String storeName = store == null ? null : store.getName();
        List<IotGatewayBindingHistoryRespVO> result = new ArrayList<>(histories.size());

        for (SelfIotGatewayTopologyDO topology : histories) {
            DeviceDO gateway = gatewayById.get(topology.getGatewayDeviceId());
            DeviceDO child = childById.get(topology.getChildDeviceId());
            IotProductDO product = child == null ? null : productByModelId.get(child.getModelId());
            RoomDO room = roomById.get(topology.getRoomId());

            String gatewayMac = StrUtil.blankToDefault(
                    topology.getGatewayMac(), gateway == null ? null : gateway.getDeviceMac());
            String gatewayName = gateway == null
                    ? StrUtil.blankToDefault(gatewayMac, "历史网关")
                    : StrUtil.blankToDefault(gateway.getDeviceName(), gateway.getDeviceMac());
            String childMac = StrUtil.blankToDefault(
                    topology.getChildMac(), child == null ? null : child.getDeviceMac());
            String childName = child == null
                    ? StrUtil.blankToDefault(childMac, "历史子设备")
                    : StrUtil.blankToDefault(child.getDeviceName(), child.getDeviceMac());
            String productName = product == null
                    ? (child == null ? null : child.getProductName())
                    : product.getProductName();

            IotGatewayBindingHistoryRespVO item = new IotGatewayBindingHistoryRespVO();
            item.setTopologyId(topology.getId());
            item.setStoreId(topology.getStoreId());
            item.setStoreName(storeName);
            item.setGatewayDeviceId(topology.getGatewayDeviceId());
            item.setGatewayBindId(topology.getGatewayBindId());
            item.setGatewayName(gatewayName);
            item.setGatewayMac(gatewayMac);
            item.setChildDeviceId(topology.getChildDeviceId());
            item.setChildBindId(topology.getChildBindId());
            item.setChildDeviceName(childName);
            item.setChildMac(childMac);
            item.setChildDeviceType(topology.getChildDeviceType());
            item.setChildProductName(productName);
            item.setChildRoomId(topology.getRoomId());
            if (room != null) {
                item.setChildRoomName(room.getName());
                item.setChildRoomNum(room.getNum());
                item.setChildRoomNickNum(room.getNickNum());
            }
            item.setBindRole(topology.getBindRole());
            item.setPositionNo(topology.getPositionNo());
            item.setLinkMode(topology.getLinkMode());
            item.setSlotNo(topology.getSlotNo());

            boolean unbound = Boolean.TRUE.equals(topology.getDeleted());
            item.setRelationStatus(unbound ? "UNBOUND" : "BOUND");
            item.setBindTime(topology.getCreateTime());
            item.setBindOperator(StrUtil.blankToDefault(topology.getCreator(), "system"));
            if (unbound) {
                item.setUnbindTime(topology.getUpdateTime());
                item.setUnbindOperator(StrUtil.blankToDefault(topology.getUpdater(), "system"));
            }

            String roomLabel = room == null
                    ? (topology.getRoomId() == null ? "未记录房间" : "房间ID " + topology.getRoomId())
                    : StrUtil.blankToDefault(room.getNickNum(),
                    StrUtil.blankToDefault(room.getNum(), StrUtil.blankToDefault(room.getName(), "房间ID " + room.getId())));
            String childLabel = childName + "(" + StrUtil.blankToDefault(childMac, "无MAC") + ")";
            String productLabel = StrUtil.blankToDefault(productName, "未知产品");
            String linkLabel = StrUtil.blankToDefault(topology.getLinkMode(), "LOGICAL");
            String relation = "网关 " + gatewayName + "(" + StrUtil.blankToDefault(gatewayMac, "无MAC") + ")"
                    + " → 子设备 " + childLabel
                    + "，产品：" + productLabel
                    + "，房间：" + roomLabel
                    + "，关系：" + linkLabel;
            item.setBindContent("绑定 " + relation);
            item.setUnbindContent(unbound ? "解绑 " + relation : null);
            // 绑定历史不变；实时状态从现有设备主表投影，网关一离线子设备立即视为不可达。
            if (!unbound) {
                int gatewayOnline = gateway != null && Integer.valueOf(1).equals(gateway.getOnlineStatus()) ? 1 : 0;
                boolean recentBle = topology.getLastSeenTime() != null
                        && !topology.getLastSeenTime().isBefore(LocalDateTime.now().minusSeconds(960))
                        && !topology.getLastSeenTime().isAfter(LocalDateTime.now().plusMinutes(1));
                item.setGatewayOnlineStatus(gatewayOnline);
                item.setChildOnlineStatus(gatewayOnline == 1
                        && Integer.valueOf(1).equals(topology.getDirectConnectStatus() == null
                        ? topology.getOnlineStatus() : topology.getDirectConnectStatus()) && recentBle ? 1 : 0);
            }
            result.add(item);
        }
        return result;
    }

    /**
     * 网关绑定门锁：状态搜索（不排除已经绑定的设备，也不创建/修改拓扑）。
     * 搜索只提供展示与预检，真正绑定仍必须走 GatewayPhysicalBindingService 事务校验。
     */
    public PageResult<IotDeviceRespVO> searchGatewayLocks(IotDevicePageReqVO req) {
        return searchGatewayLocks(req, false);
    }

    /**
     * excludeConfirmedCurrent=true 时，在 SQL 分页前排除本网关已确认 BLE 直连门锁。
     * 不使用前端分页后过滤，避免 total 错误和空白分页；pending 状态仍保留以展示异步进度。
     */
    public PageResult<IotDeviceRespVO> searchGatewayLocks(IotDevicePageReqVO req,
                                                             boolean excludeConfirmedCurrent) {
        if (req.getGatewayId() == null) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_402);
        }
        DeviceDO gateway = check(req.getGatewayId());
        if (connectType(gateway) != 2 || !Integer.valueOf(7).equals(gateway.getDeviceType())) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }
        RoomDeviceBindDO gatewayOwnership = bindMapper.selectActiveByDeviceId(gateway.getId());
        validateGatewayManagementPermission(gatewayOwnership);

        String keyword = StrUtil.trim(req.getKeyword());
        if (StrUtil.length(keyword) < 2) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }
        // 以业务硬件类型筛选门锁，不以产品 connect_type 排除型号配置不正确的历史门锁。
        // 型号不可绑定时仍返回候选，并显示准确阻断原因。
        req.setKeyword(keyword);
        // 新的房间网关绑定入口按门锁硬件类型全局检索：不要求、不继承任何产品筛选。
        req.setProductId(null);
        req.setDeviceType(null);
        req.setBusinessDeviceType(1);
        req.setBindStatus(null);
        req.setStoreId(null);
        req.setDeviceName(null);
        req.setDeviceMac(null);
        req.setState(null);
        req.setStatus(null);
        req.setOnlineStatus(null);
        req.setNickname(null);
        req.setRoomKeyword(null);
        req.setGroupId(null);
        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(req);
        if (excludeConfirmedCurrent) {
            // 占用状态来自真实拓扑。仅排除已确认（flag=1）的本网关设备，不误排待确认/其它网关设备。
            // 使用 MyBatis-Plus 的 {0} 绑定变量，避免拼接 gatewayId 导致 SQL 注入。
            wrapper.apply("NOT EXISTS (SELECT 1 FROM h_self_iot_gateway_topology topo "
                            + "WHERE topo.child_device_id = h_device.id AND topo.gateway_device_id = {0} "
                            + "AND topo.link_mode = 'BLE_DIRECT' AND topo.configured_flag = 1 "
                            + "AND topo.deleted = 0)", gateway.getId());
        }
        // 超级管理员可跨授权域检查物理占用；门店角色只能看到自己授权门店的设备。
        if (!hasGlobalStoreAccess()) {
            List<Long> authorized = userStoreService.getLoginAuthorizedStoreIds();
            if (authorized == null || authorized.isEmpty()) {
                return new PageResult<>(Collections.emptyList(), 0L);
            }
            appendStoreExists(wrapper, authorized);
        }
        PageResult<DeviceDO> page = deviceMapper.selectPage(req, wrapper);
        List<IotDeviceRespVO> rows = respList(page.getList());
        Map<Long, DeviceDO> pageDevices = page.getList().stream()
                .collect(Collectors.toMap(DeviceDO::getId, d -> d, (a, b) -> a));
        for (IotDeviceRespVO row : rows) {
            RoomDeviceBindDO ownership = bindMapper.selectActiveByDeviceId(row.getId());
            SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(row.getId());
            Long boundGatewayId = topology == null ? null : topology.getGatewayDeviceId();
            String boundGatewayMac = topology == null ? null : topology.getGatewayMac();
            if (boundGatewayId == null && ownership != null) {
                boundGatewayId = ownership.getGatewayDeviceId();
                boundGatewayMac = ownership.getGatewayMac();
                if (boundGatewayId == null && ownership.getGatewayBindId() != null) {
                    RoomDeviceBindDO legacyGateway = bindMapper.selectById(ownership.getGatewayBindId());
                    if (legacyGateway != null && !Boolean.TRUE.equals(legacyGateway.getDeleted())) {
                        boundGatewayId = legacyGateway.getDeviceId();
                        boundGatewayMac = legacyGateway.getDeviceMac();
                    }
                }
            }
            row.setBindingGatewayId(boundGatewayId);
            row.setBindingGatewayMac(boundGatewayMac);
            if (boundGatewayId != null) {
                DeviceDO parent = deviceMapper.selectById(boundGatewayId);
                row.setBindingGatewayName(parent == null ? null : parent.getDeviceName());
                RoomDeviceBindDO parentBind = bindMapper.selectActiveByDeviceId(boundGatewayId);
                if (parentBind != null && parentBind.getStoreId() != null
                        && (hasGlobalStoreAccess() || storePermissionHelper.hasStorePermission(parentBind.getStoreId()))) {
                    StoreDO store = storeMapper.selectByIdAndDeletedFalse(parentBind.getStoreId());
                    row.setBindingGatewayStoreName(resolveDeviceStoreName(parentBind.getStoreId(), store));
                    List<String> location = new ArrayList<>();
                    if (parentBind.getBuildId() != null) {
                        BuildDO building = buildMapper.selectById(parentBind.getBuildId());
                        location.add(building == null ? "楼栋ID " + parentBind.getBuildId()
                                : StrUtil.blankToDefault(building.getName(), "楼栋ID " + building.getId()));
                    }
                    if (parentBind.getFloorId() != null) {
                        FloorDO floor = floorMapper.selectById(parentBind.getFloorId());
                        location.add(floor == null ? "楼层ID " + parentBind.getFloorId()
                                : StrUtil.blankToDefault(floor.getName(), "楼层ID " + floor.getId()));
                    }
                    if (parentBind.getRoomId() != null) {
                        RoomDO room = roomMapper.selectById(parentBind.getRoomId());
                        location.add(room == null ? "房间ID " + parentBind.getRoomId()
                                : StrUtil.blankToDefault(room.getNickNum(),
                                        StrUtil.blankToDefault(room.getNum(),
                                                StrUtil.blankToDefault(room.getName(), "房间ID " + room.getId()))));
                    }
                    row.setBindingGatewayRoomName(location.isEmpty() ? "门店/其他区域（非房间）"
                            : String.join(" / ", location));
                } else {
                    row.setBindingGatewayStoreName("无权限查看位置或未归属门店");
                    // 普通门店用户不得由一条历史跨店拓扑反查外部门店的网关身份。
                    if (!hasGlobalStoreAccess()) {
                        row.setBindingGatewayId(null);
                        row.setBindingGatewayMac(null);
                        row.setBindingGatewayName("已被其他网关占用（身份受限）");
                    }
                }
            } else if (StrUtil.isNotBlank(boundGatewayMac)) {
                row.setBindingGatewayName("历史关联（网关记录缺失）");
                row.setBindingGatewayStoreName("需核验历史数据");
            }
            String status;
            String reason;
            if (topology != null || boundGatewayId != null || StrUtil.isNotBlank(boundGatewayMac)
                    || (ownership != null && ownership.getGatewayBindId() != null)) {
                boolean same = Objects.equals(boundGatewayId, gateway.getId());
                if (topology != null && !Integer.valueOf(1).equals(topology.getConfiguredFlag())) {
                    status = same ? "PENDING_CURRENT" : "PENDING_OTHER";
                    reason = same ? "本网关已有待确认F0/04任务，不能重复选择，请在上方重试" : "其他网关已有待确认占位，需核查命令/设备状态";
                } else if (topology != null && "BLE_DIRECT".equals(topology.getLinkMode()) && same) {
                    status = "BOUND_CURRENT";
                    reason = "已绑定本网关，可在上方解除关系";
                } else if (topology != null && "BLE_DIRECT".equals(topology.getLinkMode()) && !same) {
                    status = "BOUND_OTHER";
                    reason = "已绑定其他网关，不允许重复绑定";
                } else {
                    status = "LEGACY_BOUND";
                    reason = "存在历史平台/房间网关关系，需核验后才能重新绑定";
                }
            } else if (ownership == null || ownership.getStoreId() == null) {
                status = "UNASSIGNED";
                reason = "门锁未建立业务归属，请先绑定到门店或区域";
            } else if (gatewayOwnership == null || gatewayOwnership.getStoreId() == null) {
                status = "GATEWAY_UNASSIGNED";
                reason = "网关未建立业务归属，不能正式绑定";
            } else if (!Objects.equals(ownership.getStoreId(), gatewayOwnership.getStoreId())) {
                status = "STORE_MISMATCH";
                reason = "门锁与当前网关不在同一门店";
            } else if (!Integer.valueOf(1).equals(row.getDeviceType())) {
                status = "INVALID_PRODUCT_TYPE";
                reason = "门锁产品连接形态不是网关子设备，请检查产品型号";
            } else if ((normalizeMacLoose(row.getDeviceMac()) == null
                    || !normalizeMacLoose(row.getDeviceMac()).matches("[0-9A-F]{12}"))) {
                status = "INVALID_MAC";
                reason = "门锁MAC不是有效的12位HEX，需修正设备资料";
            } else if (pageDevices.get(row.getId()) == null
                    || pageDevices.get(row.getId()).getModelId() == null
                    || !isUsableGatewayChildModel(pageDevices.get(row.getId()).getModelId())) {
                status = "INVALID_MODEL";
                reason = "门锁型号不存在或已禁用";
            } else {
                status = "AVAILABLE";
                reason = "未绑定网关，满足归属和型号条件；最终提交仍需校验网关在线和并发状态";
            }
            // 新正式F004绑定没有预插有效拓扑；待确认状态直接来自命令表。
            // 只有原本可绑定的门锁才覆盖为PENDING，避免遮蔽门店/型号错误信息。
            if ("AVAILABLE".equals(status)) {
                List<SelfIotCommandDO> pendingCommands = commandMapper.selectPendingPhysicalByChild(
                        row.getId(), LocalDateTime.now());
                if (!pendingCommands.isEmpty()) {
                    SelfIotCommandDO pending = pendingCommands.get(0);
                    boolean currentGateway = Objects.equals(pending.getGatewayDeviceId(), gateway.getId());
                    status = currentGateway ? "PENDING_CURRENT" : "PENDING_OTHER";
                    reason = "门锁有未完成的正式F0/04操作（" + pending.getAction() + "），commandNo="
                            + pending.getCommandNo() + "；请等待本轮设备回执";
                    // 跨门店时不向普通账号暴露其它网关MAC，实际权限校验仍由后端完成。
                    if (currentGateway || hasGlobalStoreAccess()) {
                        row.setBindingGatewayId(pending.getGatewayDeviceId());
                        row.setBindingGatewayMac(pending.getGatewayMac());
                    }
                }
            }
            row.setGatewayBindingStatus(status);
            row.setGatewayBindingReason(reason);
        }
        return new PageResult<>(rows, page.getTotal());
    }

    private boolean isUsableGatewayChildModel(Long modelId) {
        DeviceModelDO model = modelMapper.selectById(modelId);
        return model != null && Integer.valueOf(1).equals(model.getStatus());
    }

    public PageResult<IotDeviceRespVO> unboundSubDevices(
            IotDevicePageReqVO req) {

        req.setDeviceType(1);

        // 候选设备改为“搜索驱动”，防止打开弹窗就扫描/返回整个库存。
        // 前端要求至少 2 个字符；后端再次兜底，避免其它调用方绕过前端造成大查询。
        String keyword = StrUtil.trim(req.getKeyword());
        if (StrUtil.length(keyword) < 2) {
            return new PageResult<>(Collections.emptyList(), 0L);
        }
        req.setKeyword(keyword);

        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(req);

        // 当前已经存在任何有效父网关拓扑的设备一律不再作为候选。
        // 这是“一个子设备同一时刻只能属于一个网关”的最终过滤条件。
        wrapper.notExists(
                "SELECT 1 FROM h_self_iot_gateway_topology t " +
                        "WHERE t.deleted=0 " +
                        "AND t.child_device_id=h_device.id"
        );

        // 兼容历史 room bind 关系，避免尚未迁移到 topology 表的数据被重复绑定。
        wrapper.notExists(
                "SELECT 1 FROM h_room_device_bind b " +
                        "WHERE b.deleted=0 " +
                        "AND b.device_id=h_device.id " +
                        "AND (b.gateway_device_id IS NOT NULL OR b.gateway_bind_id IS NOT NULL)"
        );

        if (req.getGatewayId() != null) {
            DeviceDO gateway = check(req.getGatewayId());

            if (connectType(gateway) != 2) {
                throw exception(IOT_MANAGE_GATEWAY_INVALID);
            }

            RoomDeviceBindDO gatewayBind =
                    bindMapper.selectActiveByDeviceId(gateway.getId());

            // 网关安装位置不再作为搜索前置条件：
            // 1) 已归属门店：候选限定为同门店设备 + 未分配库存；
            // 2) 未归属门店/房间：平台角色可按全局库存搜索；门店角色只能搜索其授权门店设备。
            validateGatewayManagementPermission(gatewayBind);

            if (gatewayBind != null && gatewayBind.getStoreId() != null) {
                long storeId = gatewayBind.getStoreId();
                wrapper.and(scope -> scope
                        .exists("SELECT 1 FROM h_room_device_bind rb " +
                                "WHERE rb.deleted=0 " +
                                "AND rb.device_id=h_device.id " +
                                "AND rb.store_id=" + storeId)
                        .or()
                        .notExists("SELECT 1 FROM h_room_device_bind rb2 " +
                                "WHERE rb2.deleted=0 " +
                                "AND rb2.device_id=h_device.id"));
            } else if (!hasGlobalStoreAccess()) {
                List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
                appendStoreExists(wrapper, authorizedStoreIds == null ? Collections.emptyList() : authorizedStoreIds);
            }
        }

        PageResult<DeviceDO> page =
                deviceMapper.selectPage(req, wrapper);

        return new PageResult<>(
                respList(page.getList()),
                page.getTotal()
        );
    }

    private void validateParentCompatibility(
            DeviceDO child,
            DeviceDO gateway) {

        DeviceModelDO childModel = child.getModelId() == null
                ? null
                : modelMapper.selectById(child.getModelId());

        if (childModel == null
                || Boolean.TRUE.equals(childModel.getDeleted())) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }

        if (Integer.valueOf(1).equals(childModel.getParentRequired())
                && childModel.getParentDeviceType() != null
                && !Objects.equals(
                childModel.getParentDeviceType(),
                gateway.getDeviceType()
        )) {
            throw exception(IOT_MANAGE_TOPOLOGY_PARENT_MISMATCH);
        }
    }

    /**
     * 网关绑定权限：安装房间不是前置条件。
     *
     * <p>已归属门店的网关按门店权限校验；完全未归属的网关属于平台库存，
     * 仅平台角色允许直接建立网关拓扑，避免普通门店账号越权操作公共库存。</p>
     */
    /** 位置无须落到房间，至少已归属某门店且网关真实在线；库存网关不可进入正式F004。 */
    private void requirePhysicalGatewayOwnership(DeviceDO gateway, RoomDeviceBindDO gatewayBind) {
        if (gatewayBind == null || gatewayBind.getStoreId() == null) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_403);
        }
        validateCurrentStorePermission(gatewayBind.getStoreId());
        IotDeviceAuthDO auth = authMapper.selectByDeviceDbId(gateway.getId());
        if (auth == null || StrUtil.isBlank(auth.getProductKey())) {
            throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_404);
        }
        gatewayOnlineGuardService.requireOnline(auth.getProductKey(), gateway.getDeviceMac());
    }

    private void assertNoConcurrentF004(String gatewayMac, String childMac) {
        String targetMac = IotMacUtils.normalize(childMac);
        for (String action : Arrays.asList("bind_child", "unbind_child")) {
            for (SelfIotCommandDO pending : commandMapper.selectPendingByGatewayMacAndAction(
                    gatewayMac, action, LocalDateTime.now(), 100)) {
                if (Objects.equals(targetMac,
                        IotMacUtils.normalize(pending.getDeviceMac()))) {
                    throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_405, pending.getCommandNo());
                }
            }
        }
    }

    private void validateGatewayManagementPermission(RoomDeviceBindDO gatewayBind) {
        if (gatewayBind != null && gatewayBind.getStoreId() != null) {
            validateCurrentStorePermission(gatewayBind.getStoreId());
            return;
        }
        if (!hasGlobalStoreAccess()) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
    }

    /**
     * 建立网关拓扑时的门店边界。
     *
     * <p>网关有门店时，已归属门店的子设备必须与网关同门店；子设备未归属时允许作为库存设备绑定。
     * 网关未归属时，由平台角色直接操作；若子设备已有门店，则还必须拥有该门店权限。</p>
     */
    private void validateTopologyBindingPermission(RoomDeviceBindDO gatewayBind, RoomDeviceBindDO childBind) {
        Long gatewayStoreId = gatewayBind == null ? null : gatewayBind.getStoreId();
        Long childStoreId = childBind == null ? null : childBind.getStoreId();

        if (gatewayStoreId != null) {
            if (childStoreId != null && !Objects.equals(gatewayStoreId, childStoreId)) {
                throw exception(IOT_MANAGE_TOPOLOGY_STORE_MISMATCH);
            }
            return;
        }

        if (!hasGlobalStoreAccess()) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
        if (childStoreId != null && !storePermissionHelper.hasStorePermission(childStoreId)) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
    }

    private boolean hasGlobalStoreAccess() {
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        return loginUserId != null && userStoreService.hasGlobalStoreAccess();
    }

    /**
     * 写操作必须落在当前账号有权限的门店内，并与顶部当前门店保持一致。
     */
    private void validateCurrentStorePermission(Long storeId) {
        if (!storePermissionHelper.hasStorePermission(storeId)) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }

        Long requestStoreId = StoreRequestUtils.getRequestStoreId();
        if (requestStoreId != null
                && !Objects.equals(requestStoreId, storeId)) {
            throw exception(IOT_MANAGE_TOPOLOGY_STORE_MISMATCH);
        }
    }

    public List<IotDevicePropertyRespVO> latestProperties(Long deviceId) {
        check(deviceId);

        Map<String, IotThingModelDO> defs =
                thingDefinitions(deviceId);

        List<IotDevicePropertyRespVO> out =
                new ArrayList<>();

        for (IotDevicePropertyLatestDO d :
                latestMapper.selectListByDeviceId(deviceId)) {

            IotDevicePropertyRespVO r =
                    new IotDevicePropertyRespVO();

            r.setIdentifier(d.getIdentifier());
            r.setValue(parseJson(d.getValueJson()));
            r.setUpdateTime(d.getReportTime());

            IotThingModelDO tm = defs.get(d.getIdentifier());

            if (tm != null) {
                r.setName(tm.getName());

                Object prop = parseJson(tm.getProperty());

                if (prop instanceof Map) {
                    Map<?, ?> m = (Map<?, ?>) prop;

                    Object dt = m.get("dataType");

                    if (dt != null) {
                        r.setDataType(String.valueOf(dt));
                    }

                    r.setDataSpecs(m.get("dataSpecs"));
                    r.setDataSpecsList(m.get("dataSpecsList"));
                }
            }

            out.add(r);
        }

        return out;
    }

    public List<IotDevicePropertyRespVO> history(
            Long deviceId,
            String identifier,
            Integer limit) {

        check(deviceId);

        return historyMapper.selectRecent(
                        deviceId,
                        identifier,
                        limit
                )
                .stream()
                .map(d -> {
                    IotDevicePropertyRespVO r =
                            new IotDevicePropertyRespVO();

                    r.setIdentifier(d.getIdentifier());
                    r.setValue(parseJson(d.getValueJson()));
                    r.setUpdateTime(d.getReportTime());

                    return r;
                })
                .collect(Collectors.toList());
    }

    public PageResult<IotDeviceMessageRespVO> messages(
            IotDeviceMessagePageReqVO req) {
        if (req.getDeviceId() == null) {
            requireGlobalInventoryAccess();
        } else {
            check(req.getDeviceId());
        }

        PageResult<IotDeviceMessageLogDO> p =
                iotDeviceMessageLogMapper.selectPage(
                        req,
                        req.getDeviceId(),
                        req.getMethod(),
                        req.getUpstream()
                );

        return new PageResult<>(
                p.getList()
                        .stream()
                        .map(this::messageResp)
                        .collect(Collectors.toList()),
                p.getTotal()
        );
    }

    @SuppressWarnings("unchecked")
    @Transactional(rollbackFor = Exception.class)
    public Object sendMessage(IotDeviceMessageSendReqVO req) {
        DeviceDO d = check(req.getDeviceId());

        String method = req.getMethod();
        Object params = req.getParams();

        if (method.startsWith("thing.property.post")) {
            if (params instanceof Map) {
                Map<String, Object> m =
                        (Map<String, Object>) params;

                for (Map.Entry<String, Object> e : m.entrySet()) {
                    projectionService.reportProperty(
                            d.getId(),
                            e.getKey(),
                            e.getValue(),
                            LocalDateTime.now(),
                            "MANAGEMENT_SIMULATOR"
                    );
                }
            }

            projectionService.recordManagementMessage(
                    d.getId(),
                    method,
                    params,
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    "管理端模拟上行（不冒充物理设备）"
            );

            return true;
        }

        if (method.equals("thing.state.update")) {
            if (params instanceof Map) {
                Object state =
                        ((Map<?, ?>) params).get("state");

                boolean online =
                        state != null
                                && Integer.parseInt(
                                String.valueOf(state)
                        ) == 1;

                projectionService.reportOnline(
                        d.getId(),
                        online,
                        LocalDateTime.now(),
                        "MANAGEMENT_SIMULATOR"
                );
            }

            projectionService.recordManagementMessage(
                    d.getId(),
                    method,
                    params,
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    "管理端状态模拟"
            );

            return true;
        }

        if (method.startsWith("thing.event.post")) {
            projectionService.recordManagementMessage(
                    d.getId(),
                    method,
                    params,
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    "管理端事件模拟"
            );

            return true;
        }

        if (params instanceof Map
                && ((Map<?, ?>) params).get("cmdType") != null
                && ((Map<?, ?>) params).get("cmdSubType") != null) {

            RoomDeviceBindDO bind =
                    bindMapper.selectActiveByDeviceId(d.getId());

            if (bind == null) {
                throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_406);
            }

            Map<?, ?> m = (Map<?, ?>) params;

            SelfIotMqttCommandReqVO raw =
                    new SelfIotMqttCommandReqVO();

            raw.setBindId(bind.getId());

            raw.setCmdType(
                    String.valueOf(m.get("cmdType"))
            );

            raw.setCmdSubType(
                    String.valueOf(m.get("cmdSubType"))
            );

            if (m.get("contentHex") != null) {
                raw.setContentHex(
                        String.valueOf(m.get("contentHex"))
                );
            }

            if (m.get("contentText") != null) {
                raw.setContentText(
                        String.valueOf(m.get("contentText"))
                );
            }

            if (m.get("expireSeconds") != null) {
                raw.setExpireSeconds(
                        Integer.valueOf(
                                String.valueOf(
                                        m.get("expireSeconds")
                                )
                        )
                );
            }

            return selfIotDeviceService.sendMqttCommand(raw);
        }

        projectionService.recordManagementMessage(
                d.getId(),
                method,
                params,
                false,
                IdUtil.getSnowflakeNextIdStr(),
                "仅记录云端期望值；未配置私有协议 cmdType/cmdSubType，不发送物理指令"
        );

        throw exception(HOTEL_IOT_DEVICE_MANAGEMENT_407);
    }

    private LambdaQueryWrapperX<DeviceDO> deviceWrapper(
            IotDevicePageReqVO req) {

        LambdaQueryWrapperX<DeviceDO> w =
                new LambdaQueryWrapperX<DeviceDO>()
                        .likeIfPresent(
                                DeviceDO::getDeviceName,
                                req.getDeviceName()
                        )
                        .likeIfPresent(
                                DeviceDO::getDeviceMac,
                                normalizeMacLoose(req.getDeviceMac())
                        )
                        .eq(
                                DeviceDO::getDeleted,
                                false
                        )
                        .orderByDesc(DeviceDO::getId);

        if (StrUtil.isNotBlank(req.getKeyword())) {
            String k = req.getKeyword().trim();
            String mac = normalizeMacLoose(k);

            w.and(
                    x -> x.like(DeviceDO::getDeviceName, k)
                            .or()
                            .like(DeviceDO::getDeviceSn, k)
                            .or()
                            .like(DeviceDO::getDeviceMac, mac)
                            .or()
                            .like(DeviceDO::getProductName, k)
            );
        }

        if (req.getProductId() != null) {
            IotProductDO p =
                    checkProduct(req.getProductId());

            w.eq(
                    DeviceDO::getModelId,
                    p.getModelId()
            );
        }

        // 连接形态允许与产品筛选组合；尤其网关绑定候选会强制 deviceType=1，
        // 不能因为同时选择了 productId 就绕过“必须是网关子设备”的约束。
        if (req.getDeviceType() != null) {
            List<Long> mids =
                    productMapper.selectList(
                                    new LambdaQueryWrapper<IotProductDO>()
                                            .eq(
                                                    IotProductDO::getConnectType,
                                                    req.getDeviceType()
                                            )
                                            .eq(
                                                    IotProductDO::getDeleted,
                                                    false
                                            )
                            )
                            .stream()
                            .map(IotProductDO::getModelId)
                            .filter(Objects::nonNull)
                            .collect(Collectors.toList());

            if (mids.isEmpty()) {
                w.eq(DeviceDO::getId, -1L);
            } else {
                w.in(DeviceDO::getModelId, mids);
            }
        }

        // 门锁/取电开关/网关等业务硬件类型来自 h_device.device_type，
        // 与 iot_product.connect_type（直连/网关子设备/网关）严格分开。
        if (req.getBusinessDeviceType() != null) {
            if (Integer.valueOf(99).equals(req.getBusinessDeviceType())) {
                // “未知”不仅包含显式 99，也兼容历史 NULL/超出当前枚举范围的数据。
                w.and(x -> x.isNull(DeviceDO::getDeviceType)
                        .or()
                        .notIn(DeviceDO::getDeviceType, Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9)));
            } else {
                w.eq(DeviceDO::getDeviceType, req.getBusinessDeviceType());
            }
        }

        // 门店归属状态以有效绑定记录的非空 store_id 为准；
        // 仅有未指定门店的绑定记录仍属于“未绑定门店”。
        if (req.getBindStatus() != null) {
            if (Integer.valueOf(1).equals(req.getBindStatus())) {
                w.exists(
                        "SELECT 1 FROM h_room_device_bind bind_scope " +
                                "WHERE bind_scope.deleted=0 AND bind_scope.store_id IS NOT NULL " +
                                "AND (bind_scope.device_id=h_device.id " +
                                "OR bind_scope.device_mac=h_device.device_mac)"
                );
            } else if (Integer.valueOf(0).equals(req.getBindStatus())) {
                w.notExists(
                        "SELECT 1 FROM h_room_device_bind bind_scope " +
                                "WHERE bind_scope.deleted=0 AND bind_scope.store_id IS NOT NULL " +
                                "AND (bind_scope.device_id=h_device.id " +
                                "OR bind_scope.device_mac=h_device.device_mac)"
                );
            }
        }

        // 新页面“在线状态”直接映射 h_device.online_status，避免把激活状态与在线状态混用。
        if (req.getOnlineStatus() != null) {
            if (Integer.valueOf(1).equals(req.getOnlineStatus())) {
                w.eq(DeviceDO::getOnlineStatus, 1);
            } else {
                // 历史数据 online_status 可能为 NULL，统一按离线处理。
                w.and(x -> x.isNull(DeviceDO::getOnlineStatus)
                        .or()
                        .ne(DeviceDO::getOnlineStatus, 1));
            }
        } else {
            // 兼容旧页面 state/status 参数。
            Integer queryState = req.getState() != null
                    ? req.getState()
                    : req.getStatus();

            if (queryState != null) {
                if (queryState == 1) {
                    w.eq(DeviceDO::getOnlineStatus, 1);
                } else if (queryState == 2) {
                    w.ne(DeviceDO::getOnlineStatus, 1);
                } else if (queryState == 0) {
                    w.eq(DeviceDO::getActivationStatus, 1);
                }
            }
        }

        if (StrUtil.isNotBlank(req.getNickname())) {
            String nickname = req.getNickname().trim();

            w.apply(
                    "EXISTS (" +
                            "SELECT 1 FROM iot_device_profile p " +
                            "WHERE p.deleted=0 " +
                            "AND p.device_id=h_device.id " +
                            "AND p.nickname LIKE CONCAT('%',{0},'%')" +
                            ")",
                    nickname
            );
        }

        if (StrUtil.isNotBlank(req.getRoomKeyword())) {
            String roomKeyword = req.getRoomKeyword().trim();

            // 使用绑定参数，不直接拼接用户输入；房间号、别名、名称任一匹配即可。
            w.apply(
                    "EXISTS (" +
                            "SELECT 1 FROM h_room_device_bind room_bind " +
                            "INNER JOIN h_room room ON room.id=room_bind.room_id AND room.deleted=0 " +
                            "WHERE room_bind.deleted=0 " +
                            "AND (room_bind.device_id=h_device.id " +
                            "OR room_bind.device_mac=h_device.device_mac) " +
                            "AND (room.num LIKE CONCAT('%',{0},'%') " +
                            "OR room.nickNum LIKE CONCAT('%',{0},'%') " +
                            "OR room.name LIKE CONCAT('%',{0},'%'))" +
                            ")",
                    roomKeyword
            );
        }

        if (req.getGroupId() != null) {
            w.apply(
                    "EXISTS (" +
                            "SELECT 1 FROM iot_device_group_rel gr " +
                            "WHERE gr.device_id=h_device.id " +
                            "AND gr.group_id={0}" +
                            ")",
                    req.getGroupId()
            );
        }

        return w;
    }

    /**
     * “设备管理”专用数据隔离，不使用 X-Store-Id：
     * 1. 未登录：一律空结果；
     * 2. 指定门店：必须是正整数、确有对应门店权限，只查该门店的有效绑定设备；
     * 3. 未指定门店：超级管理员查全部 h_device（包括未归属库存）；
     *    非平台角色只查其授权门店的有效绑定设备，没有授权时查空。
     *
     * 权限来源必须是服务端鉴权服务，不得信任浏览器传入的门店清单。
     */
    private void appendManagementStoreScope(
            LambdaQueryWrapperX<DeviceDO> wrapper,
            Long requestStoreId) {

        if (SecurityFrameworkUtils.getLoginUserId() == null) {
            wrapper.eq(DeviceDO::getId, -1L);
            return;
        }

        if (requestStoreId != null) {
            if (requestStoreId <= 0 || !userStoreService.hasStorePermission(requestStoreId)) {
                wrapper.eq(DeviceDO::getId, -1L);
                return;
            }
            appendStoreExists(wrapper, Collections.singletonList(requestStoreId));
            return;
        }

        if (hasGlobalStoreAccess()) {
            // 超级管理员可查看入库但尚未建立门店/房间绑定的设备。
            return;
        }

        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
        appendStoreExists(wrapper, authorizedStoreIds == null
                ? Collections.emptyList() : authorizedStoreIds);
    }

    /**
     * 通过当前有效房间绑定将 h_device 映射到一个或多个授权门店。
     * storeIds 来自服务端权限服务，不接收客户端原始字符串。
     */
    private void appendStoreExists(
            LambdaQueryWrapperX<DeviceDO> wrapper,
            Collection<Long> storeIds) {

        String ids = storeIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        if (ids.isEmpty()) {
            wrapper.eq(DeviceDO::getId, -1L);
            return;
        }

        wrapper.apply(
                "EXISTS (" +
                        "SELECT 1 FROM h_room_device_bind management_store_bind " +
                        "WHERE management_store_bind.deleted=0 " +
                        "AND (management_store_bind.device_id=h_device.id " +
                        "OR management_store_bind.device_mac=h_device.device_mac) " +
                        "AND management_store_bind.store_id IN (" + ids + ")" +
                        ")"
        );
    }

    /**
     * 按顶部当前门店限定设备集合。
     *
     * <p>归属定义：设备在 {@code h_room_device_bind} 中存在 deleted=0 且 store_id=当前门店
     * 的有效绑定，即认为属于当前门店。这样网关、门锁、取电开关、门禁等所有已经进入门店业务
     * 上下文的设备都使用同一套规则；网关可以与同门店不同房间的多个子设备建立拓扑，不要求同房间。</p>
     *
     * <p>兼容策略：请求参数 storeId 优先，其次读取 Axios 自动携带的 X-Store-Id。
     * 若两者都没有，则仍按服务端有效授权过滤；只有超级管理员拥有全局库存范围。
     * 一旦指定门店，必须先校验当前登录用户是否有该门店权限；无权限时强制返回空结果，
     * 防止伪造 storeId/X-Store-Id 越权查看其它门店设备。</p>
     */
    private void appendCurrentStoreScope(
            LambdaQueryWrapperX<DeviceDO> wrapper,
            Long requestStoreId) {

        Long headerStoreId = StoreRequestUtils.getRequestStoreId();

        // 页面 storeId 与全局请求头必须保持一致；出现不一致时宁可返回空，也不能串到其它门店。
        if (requestStoreId != null
                && headerStoreId != null
                && !Objects.equals(requestStoreId, headerStoreId)) {
            wrapper.eq(DeviceDO::getId, -1L);
            return;
        }

        Long storeId = requestStoreId != null
                ? requestStoreId
                : headerStoreId;

        if (storeId == null) {
            appendManagementStoreScope(wrapper, null);
            return;
        }

        if (!storePermissionHelper.hasStorePermission(storeId)) {
            wrapper.eq(DeviceDO::getId, -1L);
            return;
        }

        wrapper.apply(
                "EXISTS (" +
                        "SELECT 1 FROM h_room_device_bind store_bind " +
                        "WHERE store_bind.deleted=0 " +
                        "AND store_bind.device_id=h_device.id " +
                        "AND store_bind.store_id={0}" +
                        ")",
                storeId
        );
    }

    /**
     * 设备列表批量组装。
     *
     * <p>原 page() 对每一行调用 resp()，会逐条查询产品、Profile、分组、认证、Session、
     * 房间绑定、门店、房间、拓扑和网关子设备数量，20 行分页很容易放大成上百次 SQL。
     * 列表页面实际只需要产品/房间/网关/在线时间/拓扑等摘要字段，因此这里一次性批量预取，
     * 将 SQL 数量控制为常数级；详情页仍使用 resp()，保持完整字段兼容。</p>
     */
    private List<IotDeviceRespVO> respList(List<DeviceDO> devices) {
        if (devices == null || devices.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> deviceIds = devices.stream()
                .map(DeviceDO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        Set<Long> modelIds = devices.stream()
                .map(DeviceDO::getModelId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        Map<Long, IotProductDO> productByModelId = modelIds.isEmpty()
                ? Collections.emptyMap()
                : productMapper.selectList(
                                new LambdaQueryWrapper<IotProductDO>()
                                        .in(IotProductDO::getModelId, modelIds)
                                        .eq(IotProductDO::getDeleted, false)
                                        .orderByDesc(IotProductDO::getId)
                        )
                        .stream()
                        .filter(x -> x.getModelId() != null)
                        .collect(Collectors.toMap(
                                IotProductDO::getModelId,
                                x -> x,
                                (left, right) -> left,
                                LinkedHashMap::new
                        ));

        Set<String> deviceMacs = devices.stream()
                .map(DeviceDO::getDeviceMac)
                .filter(StrUtil::isNotBlank)
                .map(this::normalizeMacLoose)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<RoomDeviceBindDO> activeBinds;
        if (deviceIds.isEmpty()) {
            activeBinds = Collections.emptyList();
        } else {
            LambdaQueryWrapper<RoomDeviceBindDO> bindQuery = new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .and(q -> {
                        q.in(RoomDeviceBindDO::getDeviceId, deviceIds);
                        if (!deviceMacs.isEmpty()) {
                            q.or().in(RoomDeviceBindDO::getDeviceMac, deviceMacs);
                        }
                    })
                    .orderByDesc(RoomDeviceBindDO::getId);
            activeBinds = bindMapper.selectList(bindQuery);
        }

        // 正常数据优先通过 device_id 关联；兼容历史仅保存 device_mac 的绑定记录。
        Map<Long, RoomDeviceBindDO> bindByDeviceId = new LinkedHashMap<>();
        Map<String, RoomDeviceBindDO> bindByDeviceMac = new LinkedHashMap<>();
        for (RoomDeviceBindDO bind : activeBinds) {
            if (bind.getDeviceId() != null) {
                bindByDeviceId.putIfAbsent(bind.getDeviceId(), bind);
            }
            String bindMac = normalizeMacLoose(bind.getDeviceMac());
            if (StrUtil.isNotBlank(bindMac)) {
                bindByDeviceMac.putIfAbsent(bindMac, bind);
            }
        }

        Set<Long> storeIds = activeBinds.stream()
                .map(RoomDeviceBindDO::getStoreId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, StoreDO> storeById = storeIds.isEmpty()
                ? Collections.emptyMap()
                : storeMapper.selectBatchIds(storeIds).stream()
                        .filter(Objects::nonNull)
                        .filter(x -> !Boolean.TRUE.equals(x.getDeleted()))
                        .collect(Collectors.toMap(StoreDO::getId, x -> x, (a, b) -> a));

        Set<Long> roomIds = activeBinds.stream()
                .map(RoomDeviceBindDO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, RoomDO> roomById = roomIds.isEmpty()
                ? Collections.emptyMap()
                : roomMapper.selectBatchIds(roomIds).stream()
                        .filter(Objects::nonNull)
                        .filter(x -> !Boolean.TRUE.equals(x.getDeleted()))
                        .collect(Collectors.toMap(RoomDO::getId, x -> x, (a, b) -> a));

        Map<Long, IotDeviceProfileDO> profileByDeviceId = deviceIds.isEmpty()
                ? Collections.emptyMap()
                : profileMapper.selectList(
                                new LambdaQueryWrapper<IotDeviceProfileDO>()
                                        .in(IotDeviceProfileDO::getDeviceId, deviceIds)
                                        .eq(IotDeviceProfileDO::getDeleted, false)
                                        .orderByDesc(IotDeviceProfileDO::getId)
                        )
                        .stream()
                        .filter(x -> x.getDeviceId() != null)
                        .collect(Collectors.toMap(
                                IotDeviceProfileDO::getDeviceId,
                                x -> x,
                                (left, right) -> left,
                                LinkedHashMap::new
                        ));

        Map<Long, List<Long>> groupIdsByDeviceId = deviceIds.isEmpty()
                ? Collections.emptyMap()
                : groupRelMapper.selectList(
                                new LambdaQueryWrapper<IotDeviceGroupRelDO>()
                                        .in(IotDeviceGroupRelDO::getDeviceId, deviceIds)
                        )
                        .stream()
                        .filter(x -> x.getDeviceId() != null && x.getGroupId() != null)
                        .collect(Collectors.groupingBy(
                                IotDeviceGroupRelDO::getDeviceId,
                                LinkedHashMap::new,
                                Collectors.mapping(IotDeviceGroupRelDO::getGroupId, Collectors.toList())
                        ));

        Map<Long, IotDeviceAuthDO> authByDeviceId = deviceIds.isEmpty()
                ? Collections.emptyMap()
                : authMapper.selectList(
                                new LambdaQueryWrapper<IotDeviceAuthDO>()
                                        .in(IotDeviceAuthDO::getDeviceDbId, deviceIds)
                                        .eq(IotDeviceAuthDO::getDeleted, false)
                                        .orderByDesc(IotDeviceAuthDO::getId)
                        )
                        .stream()
                        .filter(x -> x.getDeviceDbId() != null)
                        .collect(Collectors.toMap(
                                IotDeviceAuthDO::getDeviceDbId,
                                x -> x,
                                (left, right) -> left,
                                LinkedHashMap::new
                        ));

        Map<Long, IotDeviceSessionDO> sessionByDeviceId = deviceIds.isEmpty()
                ? Collections.emptyMap()
                : sessionMapper.selectList(
                                new LambdaQueryWrapper<IotDeviceSessionDO>()
                                        .in(IotDeviceSessionDO::getDeviceDbId, deviceIds)
                                        .eq(IotDeviceSessionDO::getDeleted, false)
                                        .orderByDesc(IotDeviceSessionDO::getId)
                        )
                        .stream()
                        .filter(x -> x.getDeviceDbId() != null)
                        .collect(Collectors.toMap(
                                IotDeviceSessionDO::getDeviceDbId,
                                x -> x,
                                (left, right) -> left,
                                LinkedHashMap::new
                        ));

        // 电量、固件优先使用自有 IoT 最近一次上报快照；没有快照时再回退 h_device。
        Map<Long, SelfIotDeviceStatusDO> statusByDeviceId = deviceIds.isEmpty()
                ? Collections.emptyMap()
                : selfIotDeviceStatusMapper.selectList(
                                new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                                        .in(SelfIotDeviceStatusDO::getDeviceId, deviceIds)
                                        .eq(SelfIotDeviceStatusDO::getDeleted, false)
                                        .orderByDesc(SelfIotDeviceStatusDO::getId)
                        )
                        .stream()
                        .filter(x -> x.getDeviceId() != null)
                        .collect(Collectors.toMap(
                                SelfIotDeviceStatusDO::getDeviceId,
                                x -> x,
                                (left, right) -> left,
                                LinkedHashMap::new
                        ));

        List<SelfIotGatewayTopologyDO> topologies = deviceIds.isEmpty()
                ? Collections.emptyList()
                : topologyService.listActiveByDeviceIds(deviceIds);

        Map<Long, SelfIotGatewayTopologyDO> topologyByChildId = topologies.stream()
                .filter(x -> x.getChildDeviceId() != null)
                .sorted(Comparator.comparing(SelfIotGatewayTopologyDO::getId).reversed())
                .collect(Collectors.toMap(
                        SelfIotGatewayTopologyDO::getChildDeviceId,
                        x -> x,
                        (left, right) -> left,
                        LinkedHashMap::new
                ));

        Map<Long, Integer> childCountByGatewayId = new HashMap<>();
        for (SelfIotGatewayTopologyDO topology : topologies) {
            if (topology.getGatewayDeviceId() != null) {
                childCountByGatewayId.merge(topology.getGatewayDeviceId(), 1, Integer::sum);
            }
        }

        List<IotDeviceRespVO> result = new ArrayList<>(devices.size());
        for (DeviceDO d : devices) {
            IotDeviceRespVO r = new IotDeviceRespVO();
            r.setId(d.getId());
            r.setDeviceMac(d.getDeviceMac());
            r.setDeviceName(d.getDeviceName());
            r.setBusinessDeviceType(d.getDeviceType());
            r.setSerialNumber(d.getDeviceSn());
            r.setCreateTime(d.getCreateTime());
            // “在线状态”只表达 MQTT 连接态：1 在线，0 离线；旧 state 字段仅保留 1/2 兼容字典。
            // 不再把 activation_status=1 映射成“未激活”，避免一个连接态字段混入生命周期状态。
            r.setOnlineStatus(normalizeOnlineStatus(d.getOnlineStatus()));
            r.setState(toLegacyConnectionState(r.getOnlineStatus()));

            IotProductDO product = productByModelId.get(d.getModelId());
            if (product != null) {
                r.setProductId(product.getId());
                r.setProductName(product.getProductName());
                r.setProductKey(product.getProductKey());
                r.setProductStatus(product.getStatus());
                r.setProductProtocolType(product.getProtocolType());
                r.setDeviceType(product.getConnectType());
            }

            IotDeviceProfileDO profile = profileByDeviceId.get(d.getId());
            if (profile != null) {
                r.setNickname(profile.getNickname());
                r.setLatitude(profile.getLatitude());
                r.setLongitude(profile.getLongitude());
                r.setAreaId(profile.getAreaId());
                r.setArea(profile.getArea());
                r.setAddress(profile.getAddress());
                r.setConfig(parseJson(profile.getConfigJson()));
            }

            r.setGroupIds(groupIdsByDeviceId.getOrDefault(d.getId(), Collections.emptyList()));

            IotDeviceAuthDO auth = authByDeviceId.get(d.getId());
            if (auth != null) {
                r.setMqttClientId(auth.getClientId());
                r.setMqttUsername(auth.getUsername());
            }

            IotDeviceSessionDO session = sessionByDeviceId.get(d.getId());
            if (session != null) {
                r.setOnlineTime(session.getConnectedAt());
                r.setOfflineTime(session.getDisconnectedAt());
                r.setHeartbeatLastSeenAt(session.getHeartbeatLastSeenAt());
                r.setHeartbeatDeadlineAt(session.getHeartbeatDeadlineAt());
                r.setOnlineSource(session.getOnlineSource());
                r.setIp(session.getPeerHost());
                if (session.getOnlineStatus() != null) {
                    r.setOnlineStatus(normalizeOnlineStatus(session.getOnlineStatus()));
                    r.setState(toLegacyConnectionState(r.getOnlineStatus()));
                }
            }

            applyRuntimeSnapshot(r, d, statusByDeviceId.get(d.getId()));

            RoomDeviceBindDO bind = bindByDeviceId.get(d.getId());
            if (bind == null) {
                bind = bindByDeviceMac.get(normalizeMacLoose(d.getDeviceMac()));
            }
            if (bind != null) {
                r.setBindId(bind.getId());
                r.setStoreId(bind.getStoreId());
                r.setRoomId(bind.getRoomId());
                r.setBindRole(bind.getBindRole());
                r.setPositionNo(bind.getPositionNo());
                r.setGatewayId(bind.getGatewayDeviceId());
                r.setGatewayMac(bind.getGatewayMac());

                // 设备所属门店来自该设备自身当前生效的 h_room_device_bind.store_id。
                // 门店名称异常时保留门店 ID，避免绑定弹窗将已归属设备误显示为未归属。
                r.setStoreName(resolveDeviceStoreName(bind.getStoreId(), storeById.get(bind.getStoreId())));

                RoomDO room = roomById.get(bind.getRoomId());
                if (room != null) {
                    r.setRoomName(room.getName());
                    r.setRoomNum(room.getNum());
                    r.setRoomNickNum(room.getNickNum());
                }
            }

            SelfIotGatewayTopologyDO topology = topologyByChildId.get(d.getId());
            if (topology != null) {
                r.setTopologyId(topology.getId());
                r.setTopologyLinkMode(topology.getLinkMode());
                r.setTopologySlotNo(topology.getSlotNo());
                r.setTopologyConfiguredFlag(topology.getConfiguredFlag());
                r.setTopologyOnlineStatus(topology.getOnlineStatus());
                if (r.getGatewayId() == null) {
                    r.setGatewayId(topology.getGatewayDeviceId());
                    r.setGatewayMac(topology.getGatewayMac());
                }
            }

            if (connectType(d) == 2) {
                r.setSubDeviceCount(childCountByGatewayId.getOrDefault(d.getId(), 0));
            }

            result.add(r);
        }

        return result;
    }

    /**
     * 设备真实门店的展示名称。门店不存在/被软删除时仅回退展示 ID；
     * 不从所绑定的父网关或历史拓扑推测门店归属，也不改变业务可绑定状态判断。
     */
    private String resolveDeviceStoreName(Long storeId, StoreDO store) {
        if (storeId == null) {
            return null;
        }
        return store != null && StrUtil.isNotBlank(store.getName())
                ? store.getName() : "门店ID " + storeId + "（名称不可用）";
    }

    private IotDeviceRespVO resp(DeviceDO d) {
        IotDeviceRespVO r = new IotDeviceRespVO();

        r.setId(d.getId());
        r.setDeviceMac(d.getDeviceMac());
        r.setDeviceName(d.getDeviceName());
        r.setBusinessDeviceType(d.getDeviceType());
        r.setSerialNumber(d.getDeviceSn());
        r.setCreateTime(d.getCreateTime());

        r.setOnlineStatus(normalizeOnlineStatus(d.getOnlineStatus()));
        r.setState(toLegacyConnectionState(r.getOnlineStatus()));

        IotProductDO product = d.getModelId() == null
                ? null
                : productMapper.selectByModelId(d.getModelId());

        if (product != null) {
            r.setProductId(product.getId());
            r.setProductName(product.getProductName());
            r.setProductKey(product.getProductKey());
            r.setProductStatus(product.getStatus());
            r.setProductProtocolType(product.getProtocolType());
            r.setDeviceType(product.getConnectType());
        }

        IotDeviceProfileDO profile =
                profileMapper.selectByDeviceId(d.getId());

        if (profile != null) {
            r.setNickname(profile.getNickname());
            r.setLatitude(profile.getLatitude());
            r.setLongitude(profile.getLongitude());
            r.setAreaId(profile.getAreaId());
            r.setArea(profile.getArea());
            r.setAddress(profile.getAddress());
            r.setConfig(parseJson(profile.getConfigJson()));
        }

        r.setGroupIds(
                groupRelMapper.selectGroupIdsByDeviceId(d.getId())
        );

        IotDeviceAuthDO auth =
                authMapper.selectByDeviceDbId(d.getId());

        if (auth != null) {
            r.setMqttClientId(auth.getClientId());
            r.setMqttUsername(auth.getUsername());
        }

        if (product != null) {
            IotDeviceSessionDO session =
                    sessionMapper.selectByProductKeyAndDeviceMac(
                            product.getProductKey(),
                            d.getDeviceMac()
                    );

            if (session != null) {
                r.setOnlineTime(session.getConnectedAt());
                r.setOfflineTime(session.getDisconnectedAt());
                r.setHeartbeatLastSeenAt(session.getHeartbeatLastSeenAt());
                r.setHeartbeatDeadlineAt(session.getHeartbeatDeadlineAt());
                r.setOnlineSource(session.getOnlineSource());
                r.setIp(session.getPeerHost());
                if (session.getOnlineStatus() != null) {
                    r.setOnlineStatus(normalizeOnlineStatus(session.getOnlineStatus()));
                    r.setState(toLegacyConnectionState(r.getOnlineStatus()));
                }
            }
        }

        applyRuntimeSnapshot(r, d, selfIotDeviceStatusMapper.selectByDeviceId(d.getId()));

        RoomDeviceBindDO bind =
                bindMapper.selectActiveByDeviceId(d.getId());

        if (bind != null) {
            r.setBindId(bind.getId());
            r.setStoreId(bind.getStoreId());
            if (bind.getStoreId() != null) {
                StoreDO store = storeMapper.selectByIdAndDeletedFalse(bind.getStoreId());
                r.setStoreName(resolveDeviceStoreName(bind.getStoreId(), store));
            }
            r.setRoomId(bind.getRoomId());
            r.setBindRole(bind.getBindRole());
            r.setPositionNo(bind.getPositionNo());
            r.setGatewayId(bind.getGatewayDeviceId());
            r.setGatewayMac(bind.getGatewayMac());

            if (bind.getRoomId() != null) {
                RoomDO room =
                        roomMapper.selectById(bind.getRoomId());

                if (room != null
                        && !Boolean.TRUE.equals(room.getDeleted())) {

                    r.setRoomName(room.getName());
                    r.setRoomNum(room.getNum());
                    r.setRoomNickNum(room.getNickNum());
                }
            }
        }

        SelfIotGatewayTopologyDO topology =
                topologyService.getActiveByChildDeviceId(d.getId());

        if (topology != null) {
            r.setTopologyId(topology.getId());
            r.setTopologyLinkMode(topology.getLinkMode());
            r.setTopologySlotNo(topology.getSlotNo());
            r.setTopologyConfiguredFlag(
                    topology.getConfiguredFlag()
            );
            r.setTopologyOnlineStatus(
                    topology.getOnlineStatus()
            );

            if (r.getGatewayId() == null) {
                r.setGatewayId(
                        topology.getGatewayDeviceId()
                );
                r.setGatewayMac(
                        topology.getGatewayMac()
                );
            }
        }

        if (connectType(d) == 2) {
            r.setSubDeviceCount(
                    topologyService
                            .listActiveChildrenByGatewayDeviceId(d.getId())
                            .size()
            );
        }

        return r;
    }

    /** MQTT 在线值收敛成二态：只有 1 是在线，其余（NULL/0/历史异常值）统一离线。 */
    private int normalizeOnlineStatus(Integer onlineStatus) {
        return Integer.valueOf(1).equals(onlineStatus) ? 1 : 0;
    }

    /**
     * 兼容既有 IOT_DEVICE_STATE 字典：1=在线，2=离线。
     * 设备管理不再返回 0=未激活；激活状态应由独立生命周期字段表达。
     */
    private int toLegacyConnectionState(Integer onlineStatus) {
        return Integer.valueOf(1).equals(onlineStatus) ? 1 : 2;
    }

    /**
     * 统一设备列表/详情页的电量与固件取值规则。
     *
     * <p>优先使用 h_self_iot_device_status 的最近一次上报快照；没有上报值时回退 h_device。
     * 协议层 0xFF=255 代表未知电量，任何小于0或大于100的值均不对前端展示。</p>
     */
    private void applyRuntimeSnapshot(IotDeviceRespVO resp, DeviceDO device, SelfIotDeviceStatusDO status) {
        // 网关通常是外接供电，设备管理中的“电池/电量”没有业务含义。
        // 历史数据或协议兼容代码可能曾给网关写入 100，此处在 API 语义层统一清空，
        // 避免前端、导出或其它管理端把伪电量继续当成真实电池数据。
        boolean gateway = DeviceTypeEnum.GATEWAY.getType().equals(resp.getBusinessDeviceType())
                || Integer.valueOf(2).equals(resp.getDeviceType());
        if (gateway) {
            resp.setPower(null);
            resp.setPowerReportTime(null);
        } else {
            Integer statusPower = status == null ? null : normalizePower(status.getPower());
            Integer devicePower = device == null ? null : normalizePower(device.getPower());
            resp.setPower(statusPower != null ? statusPower : devicePower);
            if (status != null && statusPower != null) {
                resp.setPowerReportTime(status.getLastReportTime() != null
                        ? status.getLastReportTime()
                        : status.getLastSeenTime());
            }
        }

        // 通用固件字段继续保留，避免影响详情页、OTA 以及既有调用方。
        String reportedFirmware = status == null ? null : StrUtil.trim(status.getFirmwareVersion());
        String deviceFirmware = device == null ? null : StrUtil.trim(device.getFirmwareVersion());
        String genericFirmware = StrUtil.blankToDefault(reportedFirmware, deviceFirmware);
        resp.setFirmwareVersion(genericFirmware);

        // 设备管理列表拆成两列：网关同时展示 WiFi + 蓝牙/Mesh；门锁只展示蓝牙；无对应版本返回 null。
        if (gateway) {
            String wifiFirmware = status == null ? null : StrUtil.trim(status.getWifiFirmwareVersion());
            String bluetoothFirmware = status == null ? null : StrUtil.trim(status.getBluetoothFirmwareVersion());
            resp.setWifiFirmwareVersion(StrUtil.blankToDefault(wifiFirmware, genericFirmware));
            resp.setBluetoothFirmwareVersion(StrUtil.blankToDefault(bluetoothFirmware, null));
        } else if (DeviceTypeEnum.DOOR_LOCK.getType().equals(resp.getBusinessDeviceType())) {
            resp.setWifiFirmwareVersion(null);
            resp.setBluetoothFirmwareVersion(genericFirmware);
        } else {
            resp.setWifiFirmwareVersion(null);
            resp.setBluetoothFirmwareVersion(null);
        }
    }

    private Integer normalizePower(Integer power) {
        return power != null && power >= 0 && power <= 100 ? power : null;
    }

    /**
     * 记录“子设备 - 上级网关”关系事件。
     *
     * <p>h_room_device_bind / h_self_iot_gateway_topology 保存当前状态；
     * h_device_bind_record 只做 append-only 历史审计，不能反过来承担当前关系状态。</p>
     */
    private void saveGatewayRelationRecord(DeviceDO child,
                                           RoomDeviceBindDO childBind,
                                           SelfIotGatewayTopologyDO topology,
                                           RoomDeviceBindDO gatewayBind,
                                           DeviceDO gateway,
                                           int actionType,
                                           String remark) {
        if (child == null || gateway == null) {
            return;
        }

        // 库存门锁可能尚无 room/store，审计事件仍须归属网关所属门店，否则门店审计分页无法查到。
        Long storeId = childBind != null ? childBind.getStoreId()
                : (topology == null ? null : topology.getStoreId());
        if (storeId == null && gatewayBind != null) storeId = gatewayBind.getStoreId();
        Long roomId = childBind != null ? childBind.getRoomId()
                : (topology == null ? null : topology.getRoomId());
        Long buildId = childBind == null ? null : childBind.getBuildId();
        Long floorId = childBind == null ? null : childBind.getFloorId();
        Long childBindId = childBind != null ? childBind.getId()
                : (topology == null ? null : topology.getChildBindId());

        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(child.getId());
        record.setDeviceMac(child.getDeviceMac());
        record.setDeviceType(child.getDeviceType());
        record.setProductName(child.getProductName());
        record.setActionType(actionType);
        record.setRelationType("GATEWAY");

        if (actionType == 2) {
            record.setOldBindId(childBindId);
            record.setOldStoreId(storeId);
            record.setOldRoomId(roomId);
            record.setOldBuildId(buildId);
            record.setOldFloorId(floorId);
        } else {
            record.setNewBindId(childBindId);
            record.setNewStoreId(storeId);
            record.setNewRoomId(roomId);
            record.setNewBuildId(buildId);
            record.setNewFloorId(floorId);
        }

        record.setBindRole(childBind != null ? childBind.getBindRole()
                : (topology == null ? null : topology.getBindRole()));
        record.setPositionNo(childBind != null ? childBind.getPositionNo()
                : (topology == null ? null : topology.getPositionNo()));
        record.setPrimaryFlag(childBind == null ? null : childBind.getPrimaryFlag());
        record.setGatewayBindId(gatewayBind != null ? gatewayBind.getId()
                : (topology == null ? null : topology.getGatewayBindId()));
        record.setGatewayDeviceId(gateway.getId());
        record.setGatewayMac(gateway.getDeviceMac());
        record.setBindSource(childBind != null && childBind.getBindSource() != null
                ? childBind.getBindSource() : 1);
        record.setControlChannel(StrUtil.blankToDefault(
                childBind == null ? null : childBind.getControlChannel(),
                "SELF_GATEWAY"));
        record.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        String operator = currentOperatorName();
        record.setOperatorName(operator);
        record.setRemark(remark);
        record.setCreator(operator);
        record.setUpdater(operator);
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }

    private String currentOperatorName() {
        String displayName = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isNotBlank(displayName)) {
            return displayName;
        }
        String username = SecurityFrameworkUtils.getLoginUsername();
        return StrUtil.blankToDefault(username, "system");
    }

    private void upsertProfile(
            Long deviceId,
            Long productId,
            IotDeviceSaveReqVO r) {

        IotDeviceProfileDO p =
                profileMapper.selectByDeviceId(deviceId);

        if (p == null) {
            p = new IotDeviceProfileDO();

            p.setDeviceId(deviceId);
            p.setDeleted(false);
        }

        p.setProductId(productId);
        p.setNickname(r.getNickname());
        p.setPicUrl(r.getPicUrl());
        p.setLatitude(r.getLatitude());
        p.setLongitude(r.getLongitude());
        p.setAreaId(r.getAreaId());
        p.setArea(r.getArea());
        p.setAddress(r.getAddress());

        p.setConfigJson(
                r.getConfig() == null
                        ? null
                        : JsonUtils.toJsonString(r.getConfig())
        );

        if (p.getId() == null) {
            profileMapper.insert(p);
        } else {
            profileMapper.updateById(p);
        }
    }

    private void replaceGroups(
            List<Long> ids,
            List<Long> groups) {

        for (Long id : ids) {
            groupRelMapper.deleteByDeviceId(id);

            if (groups != null) {
                for (Long gid : groups) {
                    if (gid == null) {
                        continue;
                    }

                    IotDeviceGroupRelDO rel =
                            new IotDeviceGroupRelDO();

                    rel.setDeviceId(id);
                    rel.setGroupId(gid);
                    rel.setCreateTime(LocalDateTime.now());

                    groupRelMapper.insert(rel);
                }
            }
        }
    }

    private int connectType(DeviceDO d) {
        IotProductDO p = d.getModelId() == null
                ? null
                : productMapper.selectByModelId(d.getModelId());

        return p == null || p.getConnectType() == null
                ? 0
                : p.getConnectType();
    }

    private Map<String, IotThingModelDO> thingDefinitions(
            Long deviceId) {

        DeviceDO d = check(deviceId);

        IotProductDO p = d.getModelId() == null
                ? null
                : productMapper.selectByModelId(d.getModelId());

        if (p == null) {
            return Collections.emptyMap();
        }

        return thingModelMapper
                .selectListByProductId(p.getId())
                .stream()
                .filter(
                        x -> Integer.valueOf(1)
                                .equals(x.getType())
                )
                .collect(
                        Collectors.toMap(
                                IotThingModelDO::getIdentifier,
                                x -> x,
                                (a, b) -> a,
                                LinkedHashMap::new
                        )
                );
    }

    private IotDeviceMessageRespVO messageResp(
            IotDeviceMessageLogDO d) {

        IotDeviceMessageRespVO r =
                new IotDeviceMessageRespVO();

        r.setId(d.getId());
        r.setDeviceId(d.getDeviceId());
        r.setGatewayDeviceId(d.getGatewayDeviceId());
        r.setRequestId(d.getRequestId());
        r.setMethod(d.getMethod());
        r.setUpstream(d.getUpstream());
        r.setReply(d.getReply());
        r.setParams(parseJson(d.getParamsJson()));
        r.setCode(d.getCode());
        r.setMsg(d.getMsg());
        r.setData(parseJson(d.getDataJson()));
        r.setRawHex(d.getRawHex());
        r.setSource(d.getSource());
        r.setReportTime(d.getReportTime());
        r.setTs(d.getReportTime());
        r.setCreateTime(d.getCreateTime());

        return r;
    }

    private DeviceDO check(Long id) {
        DeviceDO d = id == null
                ? null
                : deviceMapper.selectById(id);

        if (d == null
                || Boolean.TRUE.equals(d.getDeleted())) {
            throw exception(IOT_DEVICE_NOT_IN_STOCK);
        }

        requireDeviceStoreScope(d);
        return d;
    }

    private void requireGlobalInventoryAccess() {
        if (!hasGlobalStoreAccess()) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
    }

    /** Resolve device ownership from active persisted bindings, never request store IDs. */
    private void requireDeviceStoreScope(DeviceDO device) {
        if (hasGlobalStoreAccess()) {
            return;
        }
        List<Long> authorized = userStoreService.getLoginAuthorizedStoreIds();
        if (authorized == null || authorized.isEmpty()) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
        List<RoomDeviceBindDO> owners = bindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(owner -> {
                    owner.eq(RoomDeviceBindDO::getDeviceId, device.getId());
                    if (StrUtil.isNotBlank(device.getDeviceMac())) {
                        owner.or().eq(RoomDeviceBindDO::getDeviceMac, normalizeMacLoose(device.getDeviceMac()));
                    }
                }));
        if (owners == null || owners.isEmpty() || owners.stream().anyMatch(owner ->
                owner.getStoreId() == null || !authorized.contains(owner.getStoreId()))) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
        List<SelfIotGatewayTopologyDO> topology = topologyMapper.selectList(
                new LambdaQueryWrapper<SelfIotGatewayTopologyDO>()
                        .eq(SelfIotGatewayTopologyDO::getDeleted, false)
                        .and(link -> link.eq(SelfIotGatewayTopologyDO::getGatewayDeviceId, device.getId())
                                .or().eq(SelfIotGatewayTopologyDO::getChildDeviceId, device.getId())));
        if (topology != null && topology.stream().anyMatch(link ->
                link.getStoreId() == null || !authorized.contains(link.getStoreId()))) {
            throw exception(IOT_MANAGE_STORE_PERMISSION_DENIED);
        }
    }

    private IotProductDO checkProduct(Long id) {
        IotProductDO p = id == null
                ? null
                : productMapper.selectById(id);

        if (p == null
                || Boolean.TRUE.equals(p.getDeleted())) {
            throw exception(IOT_MANAGE_PRODUCT_NOT_FOUND);
        }

        return p;
    }

    private DeviceModelDO checkModel(Long id) {
        DeviceModelDO m = id == null
                ? null
                : modelMapper.selectById(id);

        if (m == null
                || Boolean.TRUE.equals(m.getDeleted())) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }

        return m;
    }

    private Object parseJson(String json) {
        if (StrUtil.isBlank(json)) {
            return null;
        }

        try {
            return JsonUtils.parseObject(
                    json,
                    Object.class
            );
        } catch (Exception e) {
            return json;
        }
    }

    private String normalizeMacLoose(String mac) {
        return mac == null
                ? null
                : mac.trim()
                  .replace(":", "")
                  .replace("-", "")
                  .replace(" ", "")
                  .toUpperCase();
    }

}

