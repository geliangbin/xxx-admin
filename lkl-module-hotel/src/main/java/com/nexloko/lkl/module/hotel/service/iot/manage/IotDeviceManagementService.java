package com.nexloko.lkl.module.hotel.service.iot.manage;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.commont.StorePermissionHelper;
import com.nexloko.lkl.module.hotel.commont.StoreRequestUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.*;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import com.nexloko.lkl.module.hotel.util.iot.IotMacUtils;
import com.nexloko.lkl.module.hotel.util.iot.IotMqttSecretKeyValidator;
import com.nexloko.lkl.module.hotel.util.iot.IotSecretUtils;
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
    private DeviceMapper deviceMapper;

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

    /**
     * 当前登录用户门店权限校验。
     *
     * <p>设备主表 h_device 没有 store_id，设备归属由 h_room_device_bind 的当前有效绑定确定，
     * 因此这里不能直接在 DeviceDO 上套普通门店字段过滤，必须先校验门店权限，再通过 EXISTS 子查询限定设备集合。</p>
     */
    @Resource
    private StorePermissionHelper storePermissionHelper;

    @Resource
    private SelfIotGatewayTopologyService topologyService;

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
                page.getList()
                        .stream()
                        .map(this::resp)
                        .collect(Collectors.toList()),
                page.getTotal()
        );
    }

    public IotDeviceRespVO get(Long id) {
        return resp(check(id));
    }

    public long count(Long productId) {
        IotProductDO p = checkProduct(productId);

        Long c = deviceMapper.selectCount(
                new LambdaQueryWrapper<DeviceDO>()
                        .eq(DeviceDO::getModelId, p.getModelId())
                        .eq(DeviceDO::getDeleted, false)
        );

        return c == null ? 0 : c;
    }

    public List<IotDeviceRespVO> simple(Integer connectType, Long productId) {
        IotDevicePageReqVO r = new IotDevicePageReqVO();

        r.setDeviceType(connectType);
        r.setProductId(productId);
        r.setPageSize(200);

        return deviceMapper.selectList(deviceWrapper(r))
                .stream()
                .map(this::resp)
                .collect(Collectors.toList());
    }

    public List<IotDeviceRespVO> locations() {
        return deviceMapper.selectList(
                        new LambdaQueryWrapper<DeviceDO>()
                                .eq(DeviceDO::getDeleted, false)
                )
                .stream()
                .map(this::resp)
                .filter(x -> x.getLatitude() != null && x.getLongitude() != null)
                .collect(Collectors.toList());
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(IotDeviceSaveReqVO req) {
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
            throw new IllegalArgumentException(
                    "设备创建后禁止直接切换产品/硬件型号，请新建设备或走设备迁移流程"
            );
        }

        String mac = IotMacUtils.normalize(req.getDeviceMac());

        if (!Objects.equals(mac, d.getDeviceMac())) {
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

        validateGatewayLocation(gatewayBind);
        validateCurrentStorePermission(gatewayBind.getStoreId());

        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            DeviceDO sub = check(subId);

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

            validateChildLocation(childBind);
            validateStoreScope(gatewayBind, childBind);

            childBind.setGatewayBindId(gatewayBind.getId());
            childBind.setGatewayDeviceId(gateway.getId());
            childBind.setGatewayMac(gateway.getDeviceMac());

            bindMapper.updateById(childBind);

            // 设备管理只建立通用逻辑拓扑，不擅自把门锁之外的子设备编码成 F004。
            // 物理 BLE_DIRECT/F004 配置由自有IoT房间绑定/配置流程负责。
            topologyService.ensureLogicalTopology(
                    sub,
                    gateway,
                    childBind,
                    gatewayBind
            );

            Map<String, Object> logPayload = new LinkedHashMap<>();

            logPayload.put("gatewayId", gateway.getId());
            logPayload.put("gatewayMac", gateway.getDeviceMac());
            logPayload.put("childId", sub.getId());
            logPayload.put("childType", sub.getDeviceType());
            logPayload.put("storeId", childBind.getStoreId());
            logPayload.put("roomId", childBind.getRoomId());

            projectionService.recordManagementMessage(
                    subId,
                    "thing.topo.add",
                    logPayload,
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    "设备级网关拓扑已建立"
            );
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void unbindGateway(IotGatewayBindReqVO req) {
        DeviceDO gateway = check(req.getGatewayId());

        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        for (Long subId : new LinkedHashSet<>(req.getSubIds())) {
            DeviceDO sub = check(subId);

            SelfIotGatewayTopologyDO topology =
                    topologyService.getActiveByChildDeviceId(subId);

            if (topology != null
                    && topology.getGatewayDeviceId() != null
                    && !Objects.equals(
                    topology.getGatewayDeviceId(),
                    gateway.getId()
            )) {
                continue;
            }

            topologyService.deleteTopologyByChildDeviceId(
                    subId,
                    "iot-device-management"
            );

            RoomDeviceBindDO childBind =
                    bindMapper.selectActiveByDeviceId(subId);

            if (childBind != null
                    && (childBind.getGatewayDeviceId() == null
                    || Objects.equals(
                    childBind.getGatewayDeviceId(),
                    gateway.getId()
            ))) {

                childBind.setGatewayBindId(null);
                childBind.setGatewayDeviceId(null);
                childBind.setGatewayMac(null);

                bindMapper.updateById(childBind);
            }

            projectionService.recordManagementMessage(
                    sub.getId(),
                    "thing.topo.delete",
                    Collections.singletonMap(
                            "gatewayId",
                            gateway.getId()
                    ),
                    true,
                    IdUtil.getSnowflakeNextIdStr(),
                    "设备级网关拓扑已解除"
            );
        }
    }

    public List<IotDeviceRespVO> subDevices(Long gatewayId) {
        DeviceDO gateway = check(gatewayId);

        if (connectType(gateway) != 2) {
            throw exception(IOT_MANAGE_GATEWAY_INVALID);
        }

        LinkedHashSet<Long> childIds =
                topologyService.listActiveChildrenByGatewayDeviceId(gatewayId)
                        .stream()
                        .map(SelfIotGatewayTopologyDO::getChildDeviceId)
                        .filter(Objects::nonNull)
                        .collect(
                                Collectors.toCollection(LinkedHashSet::new)
                        );

        // 兼容历史数据：旧版本只有 h_room_device_bind.gateway_bind_id 时也能继续显示。
        RoomDeviceBindDO gatewayBind =
                bindMapper.selectActiveByDeviceId(gatewayId);

        if (gatewayBind != null) {
            bindMapper.selectActiveChildrenByGatewayBindId(gatewayBind.getId())
                    .stream()
                    .map(RoomDeviceBindDO::getDeviceId)
                    .filter(Objects::nonNull)
                    .forEach(childIds::add);
        }

        return childIds.stream()
                .map(deviceMapper::selectById)
                .filter(Objects::nonNull)
                .filter(d -> !Boolean.TRUE.equals(d.getDeleted()))
                .map(this::resp)
                .collect(Collectors.toList());
    }

    public PageResult<IotDeviceRespVO> unboundSubDevices(
            IotDevicePageReqVO req) {

        req.setDeviceType(1);

        LambdaQueryWrapperX<DeviceDO> wrapper = deviceWrapper(req);

        wrapper.notExists(
                "SELECT 1 FROM h_self_iot_gateway_topology t " +
                        "WHERE t.deleted=0 " +
                        "AND t.child_device_id=h_device.id"
        );

        // 兼容历史 room bind 关系，避免未迁移数据被重复绑定。
        wrapper.notExists(
                "SELECT 1 FROM h_room_device_bind b " +
                        "WHERE b.deleted=0 " +
                        "AND b.device_id=h_device.id " +
                        "AND b.gateway_device_id IS NOT NULL"
        );

        if (req.getGatewayId() != null) {
            DeviceDO gateway = check(req.getGatewayId());

            if (connectType(gateway) != 2) {
                throw exception(IOT_MANAGE_GATEWAY_INVALID);
            }

            RoomDeviceBindDO gatewayBind =
                    bindMapper.selectActiveByDeviceId(gateway.getId());

            validateGatewayLocation(gatewayBind);
            validateCurrentStorePermission(gatewayBind.getStoreId());

            long storeId = gatewayBind.getStoreId();

            // 网关绑定弹窗只展示“当前门店且已绑定房间”的子设备。
            // 未绑定房间的库存设备没有 room_id，既不具备明确业务归属，也无法写入
            // h_self_iot_gateway_topology(room_id NOT NULL)，因此必须在候选查询阶段排除。
            wrapper.exists(
                    "SELECT 1 FROM h_room_device_bind rb " +
                            "WHERE rb.deleted=0 " +
                            "AND rb.device_id=h_device.id " +
                            "AND rb.store_id=" + storeId + " " +
                            "AND rb.room_id IS NOT NULL"
            );
        }

        PageResult<DeviceDO> page =
                deviceMapper.selectPage(req, wrapper);

        return new PageResult<>(
                page.getList()
                        .stream()
                        .map(this::resp)
                        .collect(Collectors.toList()),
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
     * 网关与子设备允许跨房间，但必须属于同一门店。
     *
     * <p>网关安装房间用于表达网关自身的物理安装位置；子设备房间用于表达被控设备的业务位置。
     * 两者不要求相同，避免“一个网关只能服务一个房间”的错误建模。</p>
     */
    private void validateStoreScope(
            RoomDeviceBindDO gatewayBind,
            RoomDeviceBindDO childBind) {

        if (!Objects.equals(
                childBind.getStoreId(),
                gatewayBind.getStoreId()
        )) {
            throw exception(IOT_MANAGE_TOPOLOGY_STORE_MISMATCH);
        }
    }

    /**
     * 网关必须先有明确安装位置。
     */
    private void validateGatewayLocation(RoomDeviceBindDO gatewayBind) {
        if (gatewayBind == null
                || gatewayBind.getStoreId() == null
                || gatewayBind.getRoomId() == null) {
            throw exception(IOT_MANAGE_GATEWAY_LOCATION_REQUIRED);
        }
    }

    /**
     * 子设备必须先绑定房间，未绑定房间的库存设备不进入网关候选列表。
     */
    private void validateChildLocation(RoomDeviceBindDO childBind) {
        if (childBind == null
                || childBind.getStoreId() == null
                || childBind.getRoomId() == null) {
            throw exception(IOT_MANAGE_SUBDEVICE_ROOM_REQUIRED);
        }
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
                throw new IllegalArgumentException(
                        "正式私有协议下行要求设备已绑定房间"
                );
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

        throw new IllegalArgumentException(
                "当前设备使用私有二进制协议：真实下行必须携带 cmdType、cmdSubType，" +
                        "以及 contentHex/contentText；普通物模型属性设置只作为管理模型，" +
                        "不能伪造物理指令"
        );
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
            );
        }

        if (req.getProductId() != null) {
            IotProductDO p =
                    checkProduct(req.getProductId());

            w.eq(
                    DeviceDO::getModelId,
                    p.getModelId()
            );
        } else if (req.getDeviceType() != null) {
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

        if (StrUtil.isNotBlank(req.getNickname())) {
            String nickname =
                    req.getNickname().replace("'", "''");

            w.exists(
                    "SELECT 1 FROM iot_device_profile p " +
                            "WHERE p.deleted=0 " +
                            "AND p.device_id=h_device.id " +
                            "AND p.nickname LIKE '%" + nickname + "%'"
            );
        }

        if (req.getGroupId() != null) {
            w.exists(
                    "SELECT 1 FROM iot_device_group_rel gr " +
                            "WHERE gr.device_id=h_device.id " +
                            "AND gr.group_id=" + req.getGroupId()
            );
        }

        return w;
    }

    /**
     * 按顶部当前门店限定设备集合。
     *
     * <p>归属定义：设备在 {@code h_room_device_bind} 中存在 deleted=0 且 store_id=当前门店
     * 的有效绑定，即认为属于当前门店。这样网关、门锁、取电开关、门禁等所有已经进入门店业务
     * 上下文的设备都使用同一套规则；网关可以与同门店不同房间的多个子设备建立拓扑，不要求同房间。</p>
     *
     * <p>兼容策略：请求参数 storeId 优先，其次读取 Axios 自动携带的 X-Store-Id。
     * 若两者都没有，则保持历史全局查询行为，避免影响后台任务或已有非门店场景调用。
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

    private IotDeviceRespVO resp(DeviceDO d) {
        IotDeviceRespVO r = new IotDeviceRespVO();

        r.setId(d.getId());
        r.setDeviceMac(d.getDeviceMac());
        r.setDeviceName(d.getDeviceName());
        r.setBusinessDeviceType(d.getDeviceType());
        r.setFirmwareVersion(d.getFirmwareVersion());
        r.setSerialNumber(d.getDeviceSn());
        r.setCreateTime(d.getCreateTime());

        r.setState(
                Integer.valueOf(1).equals(d.getOnlineStatus())
                        ? 1
                        : (
                        Integer.valueOf(1).equals(
                                d.getActivationStatus()
                        )
                        ? 0
                        : 2
                )
        );

        IotProductDO product = d.getModelId() == null
                ? null
                : productMapper.selectByModelId(d.getModelId());

        if (product != null) {
            r.setProductId(product.getId());
            r.setProductName(product.getProductName());
            r.setProductKey(product.getProductKey());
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
                r.setIp(session.getPeerHost());
            }
        }

        RoomDeviceBindDO bind =
                bindMapper.selectActiveByDeviceId(d.getId());

        if (bind != null) {
            r.setBindId(bind.getId());
            r.setStoreId(bind.getStoreId());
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

        return d;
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

