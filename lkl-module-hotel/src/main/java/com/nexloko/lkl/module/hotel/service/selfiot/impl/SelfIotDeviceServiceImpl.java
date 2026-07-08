package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.*;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.*;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 自有IoT设备服务。
 *
 * 关键原则：
 * 1. h_device 是设备主数据，MAC 全局唯一；
 * 2. h_device_model 是型号白名单，绑定时必须按 deviceType + protocolVersion + hardwareVersion 命中；
 * 3. h_room_device_bind 是当前有效绑定关系，同房间同设备类型只允许一个；
 * 4. 网关是一类设备，但也是父设备；子设备必须挂到当前房间已绑定的网关；
 * 5. 翼数同步来的 beancomm 绑定不覆盖、不重复同步，自有后台只做自己的绑定和控制。
 */
@Slf4j
@Service
@Validated
public class SelfIotDeviceServiceImpl implements SelfIotDeviceService {

    private static final int DEVICE_TYPE_LOCK = 1;
    private static final int DEVICE_TYPE_DRY_CONTACT = 2;
    private static final int DEVICE_TYPE_LOCK_MODULE = 3;
    private static final int DEVICE_TYPE_POWER_SWITCH = 4;
    private static final int DEVICE_TYPE_BLE_485 = 5;
    private static final int DEVICE_TYPE_CARD_READER = 6;
    private static final int DEVICE_TYPE_GATEWAY = 7;
    private static final int DEVICE_TYPE_ELEVATOR = 8;
    private static final int DEVICE_TYPE_ACCESS_CONTROL = 9;

    private static final int BIND_SOURCE_SELF = 1;
    private static final String CHANNEL_SELF_GATEWAY = "SELF_GATEWAY";

    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceModelMapper deviceModelMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private DeviceBindRecordMapper deviceBindRecordMapper;
    @Resource private UserStoreService userStoreService;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotDeviceConfigMapper selfIotDeviceConfigMapper;
    @Resource private SelfIotFirmwareMapper firmwareMapper;
    @Resource private SelfIotOtaTaskMapper otaTaskMapper;
    @Resource private SelfIotCommandDispatcher commandDispatcher;

    @Override
    public List<SelfIotRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId) {
        requireStorePermission(storeId);
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
        List<SelfIotRoomDeviceRespVO> list = new ArrayList<>();
        for (RoomDeviceBindDO bind : binds) {
            list.add(buildRoomDeviceResp(bind, statusMapper.selectByDeviceId(bind.getDeviceId())));
        }
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotBindRespVO bindDevice(SelfIotBindReqVO reqVO) {
        if (reqVO == null) {
            throw new IllegalArgumentException("绑定参数不能为空");
        }
        requireStorePermission(reqVO.getStoreId());

        String mac = normalizeMac(reqVO.getDeviceMac());
        if (StrUtil.isBlank(mac)) {
            throw new IllegalArgumentException("设备MAC不能为空");
        }

        RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw new IllegalArgumentException("房间不存在，或房间不属于当前门店");
        }

        RoomDeviceBindDO roomBeancommBind = roomDeviceBindMapper.selectActiveBeancommByRoom(reqVO.getStoreId(), reqVO.getRoomId());
        if (roomBeancommBind != null) {
            throw new IllegalArgumentException("当前房间存在翼数同步设备，只允许查看状态，不允许在自有后台继续绑定/换绑设备");
        }

        Integer deviceType = reqVO.getDeviceType();
        String protocolVersion = normalizeVersion(reqVO.getProtocolVersion());
        String hardwareVersion = normalizeVersion(reqVO.getHardwareVersion());
        DeviceModelDO model = deviceModelMapper.selectByTypeProtocolHardware(deviceType, protocolVersion, hardwareVersion);
        if (model == null) {
            throw new IllegalArgumentException("设备型号未维护或已停用，请先在设备型号表维护：deviceType="
                    + deviceType + ", protocol=" + protocolVersion + ", hardware=" + hardwareVersion);
        }
        if (reqVO.getModelId() != null && !Objects.equals(reqVO.getModelId(), model.getId())) {
            throw new IllegalArgumentException("前端传入的modelId与协议/硬件型号不一致，请刷新型号后重试");
        }
        validateModelForRoomBind(model);

        String expectedRole = resolveBindRole(deviceType);
        String bindRole = StrUtil.blankToDefault(reqVO.getBindRole(), expectedRole);
        if (!Objects.equals(bindRole, expectedRole) && deviceType != 99) {
            throw new IllegalArgumentException("设备类型与绑定角色不匹配：" + typeName(deviceType) + " 应绑定为 " + roleName(expectedRole));
        }

        RoomDeviceBindDO oldDeviceBind = roomDeviceBindMapper.selectActiveByDeviceMac(mac);
        if (oldDeviceBind != null
                && Objects.equals(oldDeviceBind.getStoreId(), reqVO.getStoreId())
                && Objects.equals(oldDeviceBind.getRoomId(), reqVO.getRoomId())
                && Objects.equals(oldDeviceBind.getDeviceType(), deviceType)) {
            SelfIotBindRespVO resp = new SelfIotBindRespVO();
            resp.setBindId(oldDeviceBind.getId());
            resp.setDeviceId(oldDeviceBind.getDeviceId());
            resp.setDeviceMac(oldDeviceBind.getDeviceMac());
            resp.setMessage("设备已经绑定在当前房间，无需重复绑定");
            return resp;
        }
        if (oldDeviceBind != null) {
            if (!hasStorePermission(oldDeviceBind.getStoreId())) {
                throw new IllegalArgumentException("该设备已被其它门店绑定，当前账号无权限查看或换绑");
            }
            if (isBeancommBind(oldDeviceBind)) {
                throw new IllegalArgumentException("该设备来自翼数同步，只允许查看状态，不能在自有后台换绑");
            }
            if (Objects.equals(oldDeviceBind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
                Long childCount = roomDeviceBindMapper.countActiveChildrenByGatewayBindId(oldDeviceBind.getId());
                if (childCount != null && childCount > 0) {
                    throw new IllegalArgumentException("该网关原房间下面还有 " + childCount + " 个子设备，请先解绑子设备后再换绑网关");
                }
            }
            if (!Boolean.TRUE.equals(reqVO.getForceRebind())) {
                throw new IllegalArgumentException("该设备已绑定到其它房间，请确认是否换绑：bindId=" + oldDeviceBind.getId());
            }
            roomDeviceBindMapper.logicDeleteById(oldDeviceBind.getId(), operatorName());
            deviceMapper.updateBindStatus(oldDeviceBind.getDeviceId(), 0, operatorName());
            saveRecord(oldDeviceBind, null, 2, "换绑前自动解绑旧绑定");
        }

        RoomDeviceBindDO sameTypeBind = roomDeviceBindMapper.selectActiveByRoomDeviceType(reqVO.getStoreId(), reqVO.getRoomId(), deviceType);
        if (sameTypeBind != null) {
            String source = isBeancommBind(sameTypeBind) ? "翼数同步" : "自有后台";
            throw new IllegalArgumentException("当前房间已存在同类型设备，来源=" + source + "，请先解绑后再绑定："
                    + typeName(deviceType) + "，bindId=" + sameTypeBind.getId());
        }

        RoomDeviceBindDO gatewayBind = null;
        boolean gatewayDevice = isGatewayModel(model);
        if (!gatewayDevice) {
            gatewayBind = resolveGatewayBind(reqVO);
            if (isBeancommBind(gatewayBind)) {
                throw new IllegalArgumentException("当前房间网关来自翼数同步，自有后台不能继续绑定子设备");
            }
        }

        DeviceDO device = loadAndValidateDevice(reqVO, model, mac);
        RoomDeviceBindDO bind = buildBind(reqVO, room, model, device, bindRole, gatewayBind);
        roomDeviceBindMapper.insert(bind);
        deviceMapper.updateBindStatus(device.getId(), 1, operatorName());

        upsertStatus(device, bind, gatewayBind, Collections.emptyMap(), "bind");
        insertEvent(device, bind, gatewayBind == null ? null : gatewayBind.getDeviceMac(), "bind", "后台绑定设备", JsonUtils.toJsonString(reqVO), LocalDateTime.now());
        saveRecord(null, bind, oldDeviceBind == null ? 1 : 3, reqVO.getRemark());

        SelfIotBindRespVO resp = new SelfIotBindRespVO();
        resp.setBindId(bind.getId());
        resp.setDeviceId(device.getId());
        resp.setDeviceMac(device.getDeviceMac());
        resp.setMessage("绑定成功");
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean unbindDevice(SelfIotUnbindReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        if (reqVO.getStoreId() != null && !Objects.equals(reqVO.getStoreId(), bind.getStoreId())) {
            throw new IllegalArgumentException("解绑门店与设备绑定门店不一致，请刷新页面后重试");
        }
        assertSelfManaged(bind, "解绑");

        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            Long childCount = roomDeviceBindMapper.countActiveChildrenByGatewayBindId(bind.getId());
            if (childCount != null && childCount > 0) {
                throw new IllegalArgumentException("该网关下面还有 " + childCount + " 个子设备，请先解绑子设备，子设备清空后才能解绑主设备");
            }
        }

        roomDeviceBindMapper.logicDeleteById(bind.getId(), operatorName());
        deviceMapper.updateBindStatus(bind.getDeviceId(), 0, operatorName());
        saveRecord(bind, null, 2, reqVO.getRemark());
        insertEvent(null, bind, bind.getGatewayMac(), "unbind", "后台解绑设备", JsonUtils.toJsonString(reqVO), LocalDateTime.now());

        if (Boolean.TRUE.equals(reqVO.getSendCommand())) {
            createAndDispatchCommand(bind, "unbind", "解除绑定", "unbind", Collections.emptyMap(), 30);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO control(SelfIotControlReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "控制");
        if (!Objects.equals(bind.getStoreId(), reqVO.getStoreId()) || !Objects.equals(bind.getRoomId(), reqVO.getRoomId())) {
            throw new IllegalArgumentException("设备绑定不属于当前门店/房间");
        }
        validateAction(bind.getDeviceType(), reqVO.getAction());
        return createAndDispatchCommand(bind, "control", "后台控制设备", reqVO.getAction(), reqVO.getPayload(), reqVO.getExpireSeconds());
    }

    @Override
    public SelfIotRoomDeviceRespVO getStatus(Long bindId) {
        RoomDeviceBindDO bind = requireBind(bindId);
        requireStorePermission(bind.getStoreId());
        return buildRoomDeviceResp(bind, statusMapper.selectByBindId(bindId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO applyConfig(SelfIotConfigApplyReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "配置");
        SelfIotDeviceConfigDO config = selfIotDeviceConfigMapper.selectByDeviceAndType(bind.getDeviceId(), reqVO.getConfigType());
        if (config == null) {
            config = new SelfIotDeviceConfigDO();
            config.setDeviceId(bind.getDeviceId());
            config.setDeviceMac(bind.getDeviceMac());
            config.setStoreId(bind.getStoreId());
            config.setRoomId(bind.getRoomId());
            config.setConfigType(reqVO.getConfigType());
            config.setConfigVersion(1);
            config.setDeleted(false);
        } else {
            config.setConfigVersion(config.getConfigVersion() == null ? 1 : config.getConfigVersion() + 1);
        }
        config.setConfigJson(JsonUtils.toJsonString(reqVO.getConfig()));
        config.setApplyStatus(Boolean.TRUE.equals(reqVO.getSendNow()) ? 1 : 0);
        if (config.getId() == null) {
            selfIotDeviceConfigMapper.insert(config);
        } else {
            selfIotDeviceConfigMapper.updateById(config);
        }

        if (!Boolean.TRUE.equals(reqVO.getSendNow())) {
            SelfIotCommandRespVO resp = new SelfIotCommandRespVO();
            resp.setStatus(0);
            resp.setMessage("配置已保存，未下发");
            return resp;
        }
        SelfIotCommandRespVO resp = createAndDispatchCommand(bind, "config", "下发设备配置", "apply_config", reqVO.getConfig(), 60);
        config.setLastCommandNo(resp.getCommandNo());
        config.setLastApplyTime(LocalDateTime.now());
        selfIotDeviceConfigMapper.updateById(config);
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotOtaTaskRespVO upgrade(SelfIotUpgradeReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "升级");
        SelfIotFirmwareDO firmware = firmwareMapper.selectEnabledById(reqVO.getFirmwareId());
        if (firmware == null) {
            throw new IllegalArgumentException("固件不存在或已停用");
        }
        DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), bind.getDeviceType())) {
            throw new IllegalArgumentException("固件设备类型与当前设备不匹配");
        }
        if (StrUtil.isNotBlank(firmware.getHardwareVersion()) && device != null
                && StrUtil.isNotBlank(device.getHardwareVersion())
                && !Objects.equals(normalizeVersion(firmware.getHardwareVersion()), normalizeVersion(device.getHardwareVersion()))) {
            throw new IllegalArgumentException("固件硬件版本与当前设备不匹配");
        }

        SelfIotOtaTaskDO task = new SelfIotOtaTaskDO();
        task.setTaskNo("OTA" + IdUtil.getSnowflakeNextIdStr());
        task.setFirmwareId(firmware.getId());
        task.setDeviceId(bind.getDeviceId());
        task.setDeviceMac(bind.getDeviceMac());
        task.setStoreId(bind.getStoreId());
        task.setRoomId(bind.getRoomId());
        task.setBindId(bind.getId());
        task.setUpgradeMode(firstNonBlank(reqVO.getUpgradeMode(), firmware.getUpgradeMode()));
        task.setStatus(0);
        task.setProgress(0);
        task.setOldVersion(device == null ? null : device.getFirmwareVersion());
        task.setTargetVersion(firmware.getFirmwareVersion());
        task.setDeleted(false);
        otaTaskMapper.insert(task);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskNo", task.getTaskNo());
        payload.put("firmwareId", firmware.getId());
        payload.put("firmwareVersion", firmware.getFirmwareVersion());
        payload.put("fileUrl", firmware.getFileUrl());
        payload.put("fileMd5", firmware.getFileMd5());
        payload.put("fileSize", firmware.getFileSize());
        payload.put("upgradeMode", task.getUpgradeMode());

        SelfIotCommandRespVO cmd = createAndDispatchCommand(bind, "ota", "设备OTA升级", "upgrade", payload, 300);
        task.setCommandNo(cmd.getCommandNo());
        task.setStatus(1);
        task.setStartTime(LocalDateTime.now());
        otaTaskMapper.updateById(task);

        SelfIotOtaTaskRespVO resp = new SelfIotOtaTaskRespVO();
        resp.setTaskNo(task.getTaskNo());
        resp.setCommandNo(cmd.getCommandNo());
        resp.setStatus(task.getStatus());
        resp.setProgress(task.getProgress());
        resp.setMessage("升级任务已创建并下发");
        return resp;
    }

    private RoomDeviceBindDO resolveGatewayBind(SelfIotBindReqVO reqVO) {
        RoomDeviceBindDO gatewayBind;
        if (reqVO.getGatewayBindId() != null) {
            gatewayBind = roomDeviceBindMapper.selectActiveGatewayByBindId(reqVO.getStoreId(), reqVO.getRoomId(), reqVO.getGatewayBindId());
        } else {
            gatewayBind = roomDeviceBindMapper.selectActiveGatewayByRoom(reqVO.getStoreId(), reqVO.getRoomId());
        }
        if (gatewayBind == null) {
            throw new IllegalArgumentException("请先给当前房间绑定网关，再绑定子设备");
        }
        if (StrUtil.isNotBlank(reqVO.getGatewayMac()) && !Objects.equals(normalizeMac(reqVO.getGatewayMac()), gatewayBind.getDeviceMac())) {
            throw new IllegalArgumentException("选择的网关MAC与网关绑定记录不一致");
        }
        return gatewayBind;
    }

    private DeviceDO loadAndValidateDevice(SelfIotBindReqVO reqVO, DeviceModelDO model, String mac) {
        DeviceDO device = reqVO.getDeviceId() == null ? deviceMapper.selectByDeviceMac(mac) : deviceMapper.selectById(reqVO.getDeviceId());
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            throw new IllegalArgumentException("设备主数据不存在，请先在设备管理/工厂测试中录入该设备MAC，再进行房间绑定：" + mac);
        }
        if (StrUtil.isNotBlank(device.getDeviceMac()) && !Objects.equals(normalizeMac(device.getDeviceMac()), mac)) {
            throw new IllegalArgumentException("deviceId 与 deviceMac 不一致，请刷新设备数据后重试");
        }
        if (device.getStatus() != null && device.getStatus() != 1) {
            throw new IllegalArgumentException("设备状态不是正常状态，不能绑定。当前状态=" + device.getStatus());
        }
        if (!Objects.equals(device.getDeviceType(), reqVO.getDeviceType())) {
            throw new IllegalArgumentException("设备主数据类型与本次绑定型号不一致。设备主数据=" + typeName(device.getDeviceType())
                    + "，本次选择=" + typeName(reqVO.getDeviceType()));
        }
        String reqProtocol = normalizeVersion(reqVO.getProtocolVersion());
        String reqHardware = normalizeVersion(reqVO.getHardwareVersion());
        String deviceProtocol = normalizeVersion(device.getProtocolVersion());
        String deviceHardware = normalizeVersion(device.getHardwareVersion());
        if (!Objects.equals(deviceProtocol, reqProtocol) || !Objects.equals(deviceHardware, reqHardware)) {
            throw new IllegalArgumentException("设备主数据型号与本次选择不匹配。设备主数据=协议"
                    + firstNonBlank(deviceProtocol, "空") + "/硬件" + firstNonBlank(deviceHardware, "空")
                    + "，本次选择=协议" + reqProtocol + "/硬件" + reqHardware);
        }

        device.setModelId(model.getId());
        device.setDeviceSn(firstNonBlank(reqVO.getDeviceSn(), device.getDeviceSn()));
        device.setDeviceName(firstNonBlank(reqVO.getDeviceName(), device.getDeviceName()));
        device.setProductName(firstNonBlank(reqVO.getProductName(), model.getProductName()));
        device.setProtocolVersion(reqProtocol);
        device.setHardwareVersion(reqHardware);
        device.setFirmwareVersion(firstNonBlank(reqVO.getFirmwareVersion(), device.getFirmwareVersion()));
        device.setHardwareConfig(model.getHardwareConfig());
        device.setFunctionDesc(model.getFunctionDesc());
        device.setBindStatus(1);
        deviceMapper.updateById(device);
        return device;
    }

    private RoomDeviceBindDO buildBind(SelfIotBindReqVO reqVO, RoomDO room, DeviceModelDO model, DeviceDO device,
                                       String bindRole, RoomDeviceBindDO gatewayBind) {
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setStoreId(reqVO.getStoreId());
        bind.setRoomId(reqVO.getRoomId());
        bind.setBuildId(room.getBuildId());
        bind.setFloorId(room.getFloorId());
        bind.setDeviceId(device.getId());
        bind.setModelId(model.getId());
        bind.setDeviceMac(device.getDeviceMac());
        bind.setDeviceSn(device.getDeviceSn());
        bind.setDeviceType(device.getDeviceType());
        bind.setProductName(device.getProductName());
        bind.setBindRole(bindRole);
        bind.setPositionNo(reqVO.getPositionNo() == null ? 1 : reqVO.getPositionNo());
        bind.setPrimaryFlag(Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY) ? 1 : (reqVO.getPrimaryFlag() == null ? 0 : reqVO.getPrimaryFlag()));
        if (gatewayBind != null) {
            bind.setGatewayBindId(gatewayBind.getId());
            bind.setGatewayDeviceId(gatewayBind.getDeviceId());
            bind.setGatewayMac(gatewayBind.getDeviceMac());
        }
        bind.setBindSource(BIND_SOURCE_SELF);
        bind.setControlChannel(StrUtil.blankToDefault(model.getControlChannelDefault(), CHANNEL_SELF_GATEWAY));
        bind.setBindTime(LocalDateTime.now());
        bind.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        bind.setOperatorName(operatorName());
        bind.setRemark(reqVO.getRemark());
        bind.setCreator(operatorName());
        bind.setUpdater(operatorName());
        bind.setCreateTime(LocalDateTime.now());
        bind.setUpdateTime(LocalDateTime.now());
        bind.setDeleted(false);
        return bind;
    }

    private SelfIotCommandRespVO createAndDispatchCommand(RoomDeviceBindDO bind, String commandType, String commandName,
                                                          String action, Object payload, Integer expireSeconds) {
        RoomDeviceBindDO gateway = resolveCommandGateway(bind);
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setCommandNo("CMD" + IdUtil.getSnowflakeNextIdStr());
        command.setStoreId(bind.getStoreId());
        command.setRoomId(bind.getRoomId());
        command.setBindId(bind.getId());
        command.setDeviceId(bind.getDeviceId());
        command.setDeviceMac(bind.getDeviceMac());
        command.setGatewayDeviceId(gateway == null ? null : gateway.getDeviceId());
        command.setGatewayMac(gateway == null ? bind.getDeviceMac() : gateway.getDeviceMac());
        command.setCommandType(commandType);
        command.setCommandName(commandName);
        command.setAction(action);
        command.setPayloadJson(JsonUtils.toJsonString(payload == null ? Collections.emptyMap() : payload));
        command.setStatus(0);
        command.setRetryCount(0);
        command.setMaxRetry(0);
        command.setExpireTime(LocalDateTime.now().plusSeconds(expireSeconds == null ? 30 : expireSeconds));
        command.setDeleted(false);
        commandMapper.insert(command);

        boolean sent = commandDispatcher.dispatch(command);
        command.setStatus(sent ? 1 : 3);
        command.setSendTime(LocalDateTime.now());
        command.setResultMsg(sent ? "命令已投递到网关，等待设备回执" : "命令投递失败");
        commandMapper.updateById(command);

        SelfIotCommandRespVO resp = new SelfIotCommandRespVO();
        resp.setCommandId(command.getId());
        resp.setCommandNo(command.getCommandNo());
        resp.setStatus(command.getStatus());
        resp.setMessage(command.getResultMsg());
        return resp;
    }

    private RoomDeviceBindDO resolveCommandGateway(RoomDeviceBindDO bind) {
        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return bind;
        }
        if (bind.getGatewayBindId() == null) {
            throw new IllegalArgumentException("当前设备没有关联房间网关，无法远程控制");
        }
        RoomDeviceBindDO gateway = roomDeviceBindMapper.selectActiveGatewayByBindId(bind.getStoreId(), bind.getRoomId(), bind.getGatewayBindId());
        if (gateway == null) {
            throw new IllegalArgumentException("关联网关已解绑或不存在，无法远程控制");
        }
        SelfIotDeviceStatusDO gatewayStatus = statusMapper.selectByDeviceId(gateway.getDeviceId());
        if (gatewayStatus != null && gatewayStatus.getOnlineStatus() != null && gatewayStatus.getOnlineStatus() == 0) {
            throw new IllegalArgumentException("房间网关离线，无法下发指令");
        }
        return gateway;
    }

    private RoomDeviceBindDO requireBind(Long bindId) {
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectById(bindId);
        if (bind == null || Boolean.TRUE.equals(bind.getDeleted())) {
            throw new IllegalArgumentException("设备绑定不存在或已解绑");
        }
        return bind;
    }

    private void upsertStatus(DeviceDO device, RoomDeviceBindDO bind, RoomDeviceBindDO gatewayBind, Object payload, Object event) {
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        if (status == null) {
            status = new SelfIotDeviceStatusDO();
            status.setDeviceId(device.getId());
            status.setDeviceMac(device.getDeviceMac());
            status.setDeleted(false);
        }
        status.setStoreId(bind.getStoreId());
        status.setRoomId(bind.getRoomId());
        status.setBindId(bind.getId());
        status.setGatewayDeviceId(gatewayBind == null ? null : gatewayBind.getDeviceId());
        status.setGatewayMac(gatewayBind == null ? null : gatewayBind.getDeviceMac());
        status.setOnlineStatus(device.getOnlineStatus() == null ? 0 : device.getOnlineStatus());
        status.setWorkStatus(String.valueOf(event));
        status.setFirmwareVersion(device.getFirmwareVersion());
        status.setHardwareVersion(device.getHardwareVersion());
        status.setProtocolVersion(device.getProtocolVersion());
        status.setLastPropertyJson(JsonUtils.toJsonString(payload == null ? Collections.emptyMap() : payload));
        status.setLastReportTime(LocalDateTime.now());
        status.setLastSeenTime(LocalDateTime.now());
        if (status.getId() == null) {
            statusMapper.insert(status);
        } else {
            statusMapper.updateById(status);
        }
    }

    private void insertEvent(DeviceDO device, RoomDeviceBindDO bind, String gatewayMac, String eventType, String eventName, String json, LocalDateTime reportTime) {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(device == null ? bind.getDeviceId() : device.getId());
        event.setDeviceMac(device == null ? bind.getDeviceMac() : device.getDeviceMac());
        event.setStoreId(bind.getStoreId());
        event.setRoomId(bind.getRoomId());
        event.setBindId(bind.getId());
        event.setGatewayMac(normalizeMac(gatewayMac));
        event.setEventType(eventType);
        event.setEventName(eventName);
        event.setPayloadJson(json);
        event.setReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        event.setReceiveTime(LocalDateTime.now());
        event.setDeleted(false);
        eventMapper.insert(event);
    }

    private void saveRecord(RoomDeviceBindDO oldBind, RoomDeviceBindDO newBind, Integer actionType, String remark) {
        RoomDeviceBindDO source = newBind != null ? newBind : oldBind;
        if (source == null) {
            return;
        }
        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(source.getDeviceId());
        record.setDeviceMac(source.getDeviceMac());
        record.setDeviceType(source.getDeviceType());
        record.setProductName(source.getProductName());
        record.setActionType(actionType);
        if (oldBind != null) {
            record.setOldBindId(oldBind.getId());
            record.setOldStoreId(oldBind.getStoreId());
            record.setOldRoomId(oldBind.getRoomId());
            record.setOldBuildId(oldBind.getBuildId());
            record.setOldFloorId(oldBind.getFloorId());
        }
        if (newBind != null) {
            record.setNewBindId(newBind.getId());
            record.setNewStoreId(newBind.getStoreId());
            record.setNewRoomId(newBind.getRoomId());
            record.setNewBuildId(newBind.getBuildId());
            record.setNewFloorId(newBind.getFloorId());
        }
        record.setBindRole(source.getBindRole());
        record.setPositionNo(source.getPositionNo());
        record.setPrimaryFlag(source.getPrimaryFlag());
        record.setGatewayBindId(source.getGatewayBindId());
        record.setGatewayDeviceId(source.getGatewayDeviceId());
        record.setGatewayMac(source.getGatewayMac());
        record.setBindSource(source.getBindSource());
        record.setControlChannel(source.getControlChannel());
        record.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        record.setOperatorName(operatorName());
        record.setRemark(StrUtil.blankToDefault(remark, defaultRecordRemark(actionType)));
        record.setCreator(operatorName());
        record.setUpdater(operatorName());
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }

    private SelfIotRoomDeviceRespVO buildRoomDeviceResp(RoomDeviceBindDO bind, SelfIotDeviceStatusDO status) {
        SelfIotRoomDeviceRespVO resp = new SelfIotRoomDeviceRespVO();
        resp.setBindId(bind.getId());
        resp.setStoreId(bind.getStoreId());
        resp.setRoomId(bind.getRoomId());
        resp.setBuildId(bind.getBuildId());
        resp.setFloorId(bind.getFloorId());
        resp.setDeviceId(bind.getDeviceId());
        resp.setDeviceMac(bind.getDeviceMac());
        resp.setDeviceSn(bind.getDeviceSn());
        resp.setProductName(bind.getProductName());
        resp.setDeviceType(bind.getDeviceType());
        resp.setDeviceTypeName(typeName(bind.getDeviceType()));
        resp.setBindRole(bind.getBindRole());
        resp.setBindRoleName(roleName(bind.getBindRole()));
        resp.setPositionNo(bind.getPositionNo());
        resp.setPrimaryFlag(bind.getPrimaryFlag());
        resp.setModelId(bind.getModelId());
        resp.setGatewayBindId(bind.getGatewayBindId());
        resp.setGatewayDeviceId(bind.getGatewayDeviceId());
        resp.setGatewayMac(bind.getGatewayMac());
        resp.setBindSource(bind.getBindSource());
        resp.setBindSourceName(sourceName(bind.getBindSource()));
        resp.setControlChannel(bind.getControlChannel());
        boolean externalLocked = isBeancommBind(bind);
        resp.setGateway(Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY));
        resp.setSubDevice(!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY));
        resp.setExternalSourceLocked(externalLocked);
        resp.setManageMessage(externalLocked ? "翼数同步设备只展示状态，不允许在自有后台绑定、解绑、配置、升级或控制" : null);
        resp.setCanControl(canControl(bind));
        resp.setCanConfig(canConfig(bind));
        resp.setCanUpgrade(canUpgrade(bind));
        resp.setCanUnbind(canUnbind(bind));
        resp.setControlActions(externalLocked ? Collections.emptyList() : resolveActions(bind.getDeviceType()));
        if (status != null) {
            resp.setGatewayDeviceId(status.getGatewayDeviceId() == null ? resp.getGatewayDeviceId() : status.getGatewayDeviceId());
            resp.setGatewayMac(firstNonBlank(status.getGatewayMac(), resp.getGatewayMac()));
            resp.setOnlineStatus(status.getOnlineStatus());
            resp.setWorkStatus(status.getWorkStatus());
            resp.setPower(status.getPower());
            resp.setSignalStrength(status.getSignalStrength());
            resp.setProtocolVersion(status.getProtocolVersion());
            resp.setHardwareVersion(status.getHardwareVersion());
            resp.setFirmwareVersion(status.getFirmwareVersion());
            resp.setLastProperty(JsonUtils.parseObject(status.getLastPropertyJson(), Map.class));
            resp.setLastEvent(JsonUtils.parseObject(status.getLastEventJson(), Map.class));
            resp.setLastReportTime(status.getLastReportTime());
            resp.setLastSeenTime(status.getLastSeenTime());
        } else {
            DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
            if (device != null) {
                resp.setProtocolVersion(device.getProtocolVersion());
                resp.setHardwareVersion(device.getHardwareVersion());
                resp.setFirmwareVersion(device.getFirmwareVersion());
                resp.setOnlineStatus(device.getOnlineStatus());
            }
        }
        return resp;
    }

    private void validateModelForRoomBind(DeviceModelDO model) {
        if (model == null) {
            throw new IllegalArgumentException("设备型号不能为空");
        }
        Integer level = model.getDeviceLevel() == null ? inferDeviceLevel(model.getDeviceType()) : model.getDeviceLevel();
        Integer roomBindable = model.getRoomBindable() == null ? (Objects.equals(level, 3) ? 0 : 1) : model.getRoomBindable();
        if (Objects.equals(roomBindable, 0)) {
            throw new IllegalArgumentException("该设备型号不允许绑定到房间：" + model.getProductName() + " / 硬件" + model.getHardwareVersion());
        }
        if (Objects.equals(level, 1) && !Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("主设备当前只允许网关类型，请检查设备型号配置：" + model.getProductName());
        }
        if (Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY) && !Objects.equals(level, 1)) {
            throw new IllegalArgumentException("网关型号必须配置为主设备，请检查 h_device_model.device_level");
        }
    }

    private boolean isGatewayModel(DeviceModelDO model) {
        Integer level = model.getDeviceLevel() == null ? inferDeviceLevel(model.getDeviceType()) : model.getDeviceLevel();
        return Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY) && Objects.equals(level, 1);
    }

    private int inferDeviceLevel(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) {
            return 1;
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_CARD_READER)) {
            return 3;
        }
        return 2;
    }

    private void assertSelfManaged(RoomDeviceBindDO bind, String operationName) {
        if (isBeancommBind(bind)) {
            throw new IllegalArgumentException("翼数同步设备只展示状态，不允许在自有后台" + operationName);
        }
    }

    private boolean canUnbind(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind);
    }

    private boolean canConfig(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind) && Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY);
    }

    private boolean canUpgrade(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind) && Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY);
    }

    private boolean canControl(RoomDeviceBindDO bind) {
        if (isBeancommBind(bind)) {
            return false;
        }
        return Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY)
                && !resolveActions(bind.getDeviceType()).isEmpty();
    }

    private void validateAction(Integer deviceType, String action) {
        if (!resolveActions(deviceType).contains(action)) {
            throw new IllegalArgumentException("当前设备类型不支持该动作：" + typeName(deviceType) + " / " + action);
        }
    }

    private List<String> resolveActions(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) {
            return Arrays.asList("query_status", "reboot");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK) || Objects.equals(deviceType, DEVICE_TYPE_LOCK_MODULE)) {
            return Arrays.asList("open", "query_status");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) {
            return Arrays.asList("turn_on", "turn_off", "query_status");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)) {
            return Arrays.asList("open", "close", "query_status");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_ACCESS_CONTROL) || Objects.equals(deviceType, DEVICE_TYPE_ELEVATOR)) {
            return Arrays.asList("open", "query_status");
        }
        return Collections.singletonList("query_status");
    }

    private String resolveBindRole(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK)) return "MASTER_LOCK";
        if (Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)) return "DRY_CONTACT";
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK_MODULE)) return "DOOR_LOCK_MODULE";
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) return "POWER_SWITCH";
        if (Objects.equals(deviceType, DEVICE_TYPE_BLE_485)) return "BLE_485";
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) return "GATEWAY";
        if (Objects.equals(deviceType, DEVICE_TYPE_ELEVATOR)) return "ELEVATOR";
        if (Objects.equals(deviceType, DEVICE_TYPE_ACCESS_CONTROL)) return "ACCESS_CONTROL";
        return "OTHER";
    }

    private String typeName(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK)) return "门锁";
        if (Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)) return "干接点模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK_MODULE)) return "门锁模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) return "取电开关";
        if (Objects.equals(deviceType, DEVICE_TYPE_BLE_485)) return "蓝牙485模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_CARD_READER)) return "发卡器";
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) return "网关";
        if (Objects.equals(deviceType, DEVICE_TYPE_ELEVATOR)) return "梯禁";
        if (Objects.equals(deviceType, DEVICE_TYPE_ACCESS_CONTROL)) return "门禁";
        return "未知设备";
    }

    private String roleName(String role) {
        if ("MASTER_LOCK".equals(role)) return "主门锁";
        if ("POWER_SWITCH".equals(role)) return "取电开关";
        if ("GATEWAY".equals(role)) return "网关";
        if ("ACCESS_CONTROL".equals(role)) return "门禁";
        if ("ELEVATOR".equals(role)) return "梯禁";
        if ("BLE_485".equals(role)) return "蓝牙485模块";
        if ("DRY_CONTACT".equals(role)) return "干接点模块";
        if ("DOOR_LOCK_MODULE".equals(role)) return "门锁模块";
        return "其他";
    }

    private String sourceName(Integer source) {
        if (source == null) return "未知";
        if (source == 1) return "自有后台";
        if (source == 2) return "翼数同步";
        if (source == 3) return "工厂导入";
        if (source == 4) return "历史迁移";
        return "未知";
    }

    private boolean isBeancommBind(RoomDeviceBindDO bind) {
        return bind != null && (Objects.equals(bind.getBindSource(), 2)
                || bind.getBeancommSyncStatus() != null && bind.getBeancommSyncStatus() == 1
                || StrUtil.isNotBlank(bind.getBeancommMac())
                || StrUtil.isNotBlank(bind.getBeancommDeviceType()));
    }

    private void requireStorePermission(Long storeId) {
        if (!hasStorePermission(storeId)) {
            throw new IllegalArgumentException("无当前门店权限");
        }
    }

    private boolean hasStorePermission(Long storeId) {
        return storeId != null && userStoreService != null && userStoreService.hasStorePermission(storeId);
    }

    private String operatorName() {
        String displayName = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isNotBlank(displayName)) return displayName;
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        return loginUserId == null ? "system" : String.valueOf(loginUserId);
    }

    private String defaultRecordRemark(Integer actionType) {
        if (Objects.equals(actionType, 1)) return "自有后台绑定设备";
        if (Objects.equals(actionType, 2)) return "自有后台解绑设备";
        if (Objects.equals(actionType, 3)) return "自有后台换绑设备";
        return "自有后台设备绑定操作";
    }

    private static String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    private static String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }

    private static String firstNonBlank(String a, String b) {
        return StrUtil.isNotBlank(a) ? a : b;
    }
}
