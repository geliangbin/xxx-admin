package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotOtaTaskDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotOtaTaskMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * 网关上报处理。
 *
 * 重点修复：
 * 1. 未绑定设备上报不能 NPE，需要先记录成“未绑定设备状态/事件”；
 * 2. 已绑定子设备上报时，如果上报 gatewayMac 与绑定关系不一致，要记录告警日志，不直接覆盖绑定关系；
 * 3. 命令回执、OTA 进度仍以 commandNo/taskNo 为准更新业务表。
 */
@Slf4j
@Service
public class SelfIotGatewayServiceImpl implements SelfIotGatewayService {

    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotOtaTaskMapper otaTaskMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotOtaManager otaManager;
    @Resource private SelfIotFirmwareVersionReportService firmwareVersionReportService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean heartbeat(SelfIotHeartbeatReqDTO reqDTO) {
        DeviceDO device = ensureDevice(reqDTO.getDeviceMac(), reqDTO.getFirmwareVersion(), reqDTO.getHardwareVersion(), reqDTO.getProtocolVersion());
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
        warnIfGatewayMismatch(bind, reqDTO.getGatewayMac(), "heartbeat");
        upsertStatus(device, bind, reqDTO.getGatewayMac(), reqDTO.getOnlineStatus(), null, null,
                reqDTO.getSignalStrength(), reqDTO.getFirmwareVersion(), reqDTO.getHardwareVersion(), reqDTO.getProtocolVersion(),
                JsonUtils.toJsonString(reqDTO.getPayload()), reqDTO.getReportTime());
        insertEvent(device, bind, reqDTO.getGatewayMac(), "heartbeat", "心跳", JsonUtils.toJsonString(reqDTO), reqDTO.getReportTime());
        otaManager.handleFirmwareReported(device.getId(), reqDTO.getFirmwareVersion());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean reportProperty(SelfIotPropertyReportReqDTO reqDTO) {
        DeviceDO device = ensureDevice(reqDTO.getDeviceMac(), reqDTO.getFirmwareVersion(), reqDTO.getHardwareVersion(), reqDTO.getProtocolVersion());
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
        warnIfGatewayMismatch(bind, reqDTO.getGatewayMac(), "property");
        upsertStatus(device, bind, reqDTO.getGatewayMac(), reqDTO.getOnlineStatus(), reqDTO.getWorkStatus(), reqDTO.getPower(),
                reqDTO.getSignalStrength(), reqDTO.getFirmwareVersion(), reqDTO.getHardwareVersion(), reqDTO.getProtocolVersion(),
                JsonUtils.toJsonString(reqDTO.getProperties()), reqDTO.getReportTime());
        insertEvent(device, bind, reqDTO.getGatewayMac(), "property", "属性上报", JsonUtils.toJsonString(reqDTO), reqDTO.getReportTime());
        otaManager.handleFirmwareReported(device.getId(), reqDTO.getFirmwareVersion());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean reportEvent(SelfIotEventReportReqDTO reqDTO) {
        DeviceDO device = ensureDevice(reqDTO.getDeviceMac(), null, null, null);
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
        warnIfGatewayMismatch(bind, reqDTO.getGatewayMac(), "event");
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        if (status != null) {
            status.setLastEventJson(JsonUtils.toJsonString(reqDTO.getPayload()));
            status.setLastReportTime(reqDTO.getReportTime() == null ? LocalDateTime.now() : reqDTO.getReportTime());
            status.setLastSeenTime(LocalDateTime.now());
            statusMapper.updateById(status);
        } else {
            upsertStatus(device, bind, reqDTO.getGatewayMac(), 1, null, null,
                    null, null, null, null, null, reqDTO.getReportTime());
        }
        insertEvent(device, bind, reqDTO.getGatewayMac(), "event", reqDTO.getEventName(), JsonUtils.toJsonString(reqDTO), reqDTO.getReportTime());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean ack(SelfIotCommandAckReqDTO reqDTO) {
        SelfIotCommandDO command = commandMapper.selectByCommandNo(reqDTO.getCommandNo());
        if (command == null) {
            log.warn("[SelfIotGateway][ack][命令不存在][commandNo={}, body={}]", reqDTO.getCommandNo(), JsonUtils.toJsonString(reqDTO));
            return true;
        }
        // 禁止其它业务ACK入口绕过0x51本轮C3/02 + C5/01/02校验而提交正式物理绑定。
        if ("BUSINESS".equalsIgnoreCase(command.getSourceType())
                && ("bind_child".equals(command.getAction()) || "unbind_child".equals(command.getAction()))) {
            throw exception(HOTEL_SELF_IOT_GATEWAY_470, command.getCommandNo());
        }
        boolean success = reqDTO.getStatus() == null || reqDTO.getStatus() == 2;
        LocalDateTime ackTime = reqDTO.getAckTime() == null ? LocalDateTime.now() : reqDTO.getAckTime();
        String resultJson = JsonUtils.toJsonString(reqDTO.getResult());
        int rows = commandMapper.markAckResult(command.getId(), success, ackTime,
                reqDTO.getResultCode(), reqDTO.getResultMsg(), resultJson);
        if (rows == 0) {
            log.warn("[SelfIotGateway][ack][迟到ACK或命令已进入终态，不覆盖][commandNo={}, currentStatus={}]",
                    command.getCommandNo(), command.getStatus());
            return true;
        }
        if ("bind_child".equals(command.getAction()) && command.getDeviceId() != null) {
            topologyMapper.updateConfiguredFlagByChildDeviceId(command.getDeviceId(), success ? 1 : 0,
                    success ? "config_ack" : "config_ack_failed",
                    success ? "网关确认子设备配置成功" : "网关确认子设备配置失败");
        }
        insertEvent(null, buildVirtualBind(command), reqDTO.getGatewayMac(), "ack", "命令回执",
                JsonUtils.toJsonString(reqDTO), ackTime);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean otaProgress(SelfIotOtaProgressReqDTO reqDTO) {
        SelfIotOtaTaskDO task = otaTaskMapper.selectByTaskNo(reqDTO.getTaskNo());
        if (task == null) {
            log.warn("[SelfIotGateway][otaProgress][任务不存在][taskNo={}, body={}]", reqDTO.getTaskNo(), JsonUtils.toJsonString(reqDTO));
            return true;
        }
        task.setStatus(reqDTO.getStatus() == null ? task.getStatus() : reqDTO.getStatus());
        task.setProgress(reqDTO.getProgress() == null ? task.getProgress() : reqDTO.getProgress());
        task.setResultMsg(reqDTO.getResultMsg());
        boolean terminal = task.getStatus() != null && (task.getStatus() == 4 || task.getStatus() == 5 || task.getStatus() == 7);
        if (terminal) {
            task.setFinishTime(LocalDateTime.now());
        }
        otaTaskMapper.updateById(task);

        // 保留 HTTP 进度接口作为既有 thing/event(C2/04~07) 的辅助回执通道：任务、正式命令、设备版本三者必须同步收敛。
        if (StrUtil.isNotBlank(task.getCommandNo())) {
            SelfIotCommandDO command = commandMapper.selectByCommandNo(task.getCommandNo());
            if (command != null) {
                String resultJson = JsonUtils.toJsonString(reqDTO);
                if (Integer.valueOf(4).equals(task.getStatus())) {
                    commandMapper.markAckResult(command.getId(), true, LocalDateTime.now(), "OTA_SUCCESS",
                            StrUtil.blankToDefault(reqDTO.getResultMsg(), "OTA升级成功"), resultJson);
                } else if (Integer.valueOf(5).equals(task.getStatus()) || Integer.valueOf(7).equals(task.getStatus())) {
                    commandMapper.markAckResult(command.getId(), false, LocalDateTime.now(), "OTA_FAILED",
                            StrUtil.blankToDefault(reqDTO.getResultMsg(), "OTA升级失败/超时"), resultJson);
                } else {
                    commandMapper.markAckProgress(command.getId(), "OTA_PROGRESS",
                            StrUtil.blankToDefault(reqDTO.getResultMsg(), "OTA升级进行中"), resultJson);
                }
            }
        }
        if (Integer.valueOf(4).equals(task.getStatus()) && task.getDeviceId() != null && StrUtil.isNotBlank(task.getTargetVersion())) {
            DeviceDO device = deviceMapper.selectById(task.getDeviceId());
            if (device != null) {
                device.setFirmwareVersion(task.getTargetVersion());
                deviceMapper.updateById(device);
            }
            SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(task.getDeviceId());
            if (status != null) {
                status.setFirmwareVersion(task.getTargetVersion());
                status.setLastSeenTime(LocalDateTime.now());
                statusMapper.updateById(status);
            }
        }
        insertEvent(null, buildVirtualBind(task), null, "ota", "升级进度", JsonUtils.toJsonString(reqDTO), reqDTO.getReportTime());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean otaReply(SelfIotOtaReplyReqDTO reqDTO) {
        String deviceMac = normalizeMac(reqDTO.getDeviceMac());
        DeviceDO device = deviceMapper.selectByDeviceMac(deviceMac);
        if (device == null) {
            throw exception(HOTEL_SELF_IOT_GATEWAY_471, deviceMac);
        }

        // 子设备回执必须来自当前有效父网关，防止错误网关把别的设备版本改掉。
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(device.getId());
        if (topology != null) {
            String expectedGatewayMac = normalizeMac(topology.getGatewayMac());
            String reportedGatewayMac = normalizeMac(reqDTO.getGatewayMac());
            if (StrUtil.isBlank(reportedGatewayMac)) {
                throw exception(HOTEL_SELF_IOT_GATEWAY_472);
            }
            if (!expectedGatewayMac.equals(reportedGatewayMac)) {
                throw exception(HOTEL_SELF_IOT_GATEWAY_473, expectedGatewayMac, reportedGatewayMac);
            }
        }

        if (!Boolean.TRUE.equals(reqDTO.getSuccess())) {
            log.warn("[SelfIotOTA][reply-failed][deviceMac={}, gatewayMac={}, code={}, msg={}]",
                    deviceMac, reqDTO.getGatewayMac(), reqDTO.getResultCode(), reqDTO.getResultMsg());
            return true;
        }
        if (StrUtil.isBlank(reqDTO.getFirmwareVersion())) {
            throw exception(HOTEL_SELF_IOT_GATEWAY_474);
        }

        String firmwareVersion = reqDTO.getFirmwareVersion().trim();
        boolean gatewaySelf = Integer.valueOf(7).equals(device.getDeviceType());
        firmwareVersionReportService.updateByMac(deviceMac, firmwareVersion,
                gatewaySelf ? firmwareVersion : null, null, reqDTO.getReportTime());
        log.info("[SelfIotOTA][reply-success][deviceMac={}, gatewayMac={}, firmwareVersion={}]",
                deviceMac, reqDTO.getGatewayMac(), firmwareVersion);
        return true;
    }

    private DeviceDO ensureDevice(String rawMac, String firmware, String hardware, String protocol) {
        String mac = normalizeMac(rawMac);
        if (StrUtil.isBlank(mac)) {
            throw exception(HOTEL_SELF_IOT_GATEWAY_475);
        }
        DeviceDO device = deviceMapper.selectByDeviceMac(mac);
        if (device == null) {
            device = new DeviceDO();
            device.setDeviceMac(mac);
            device.setDeviceSource(5);
            device.setActivationStatus(2);
            device.setBindStatus(0);
            device.setOnlineStatus(1);
            device.setFirmwareVersion(firmware);
            device.setHardwareVersion(normalizeVersion(hardware));
            device.setProtocolVersion(normalizeVersion(protocol));
            device.setStatus(0);
            device.setDeleted(false);
            deviceMapper.insert(device);
        } else {
            device.setOnlineStatus(1);
            if (StrUtil.isNotBlank(firmware)) device.setFirmwareVersion(firmware);
            if (StrUtil.isNotBlank(hardware)) device.setHardwareVersion(normalizeVersion(hardware));
            if (StrUtil.isNotBlank(protocol)) device.setProtocolVersion(normalizeVersion(protocol));
            deviceMapper.updateById(device);
        }
        return device;
    }

    private void upsertStatus(DeviceDO device, RoomDeviceBindDO bind, String gatewayMac, Integer online, String workStatus,
                              Integer power, Integer signal, String firmware, String hardware, String protocol,
                              String propertyJson, LocalDateTime reportTime) {
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        if (status == null) {
            status = new SelfIotDeviceStatusDO();
            status.setDeviceId(device.getId());
            status.setDeviceMac(device.getDeviceMac());
            status.setDeleted(false);
        }
        if (bind != null) {
            status.setStoreId(bind.getStoreId());
            status.setRoomId(bind.getRoomId());
            status.setBindId(bind.getId());
            status.setGatewayDeviceId(bind.getGatewayDeviceId());
        }
        status.setGatewayMac(normalizeMac(gatewayMac));
        status.setOnlineStatus(online == null ? 1 : online);
        status.setWorkStatus(workStatus == null ? status.getWorkStatus() : workStatus);
        status.setPower(power == null ? status.getPower() : power);
        status.setSignalStrength(signal == null ? status.getSignalStrength() : signal);
        status.setFirmwareVersion(firmware == null ? status.getFirmwareVersion() : firmware);
        status.setHardwareVersion(hardware == null ? status.getHardwareVersion() : normalizeVersion(hardware));
        status.setProtocolVersion(protocol == null ? status.getProtocolVersion() : normalizeVersion(protocol));
        status.setLastPropertyJson(propertyJson == null ? status.getLastPropertyJson() : propertyJson);
        status.setLastReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        status.setLastSeenTime(LocalDateTime.now());
        if (status.getId() == null) statusMapper.insert(status); else statusMapper.updateById(status);
    }

    private void insertEvent(DeviceDO device, RoomDeviceBindDO bind, String gatewayMac, String eventType, String eventName, String json, LocalDateTime reportTime) {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(device != null ? device.getId() : bind == null ? null : bind.getDeviceId());
        event.setDeviceMac(device != null ? device.getDeviceMac() : bind == null ? null : bind.getDeviceMac());
        if (bind != null) {
            event.setStoreId(bind.getStoreId());
            event.setRoomId(bind.getRoomId());
            event.setBindId(bind.getId());
        }
        event.setGatewayMac(normalizeMac(gatewayMac));
        event.setEventType(eventType);
        event.setEventName(eventName);
        event.setPayloadJson(json);
        event.setReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        event.setReceiveTime(LocalDateTime.now());
        event.setDeleted(false);
        eventMapper.insert(event);
    }

    private void warnIfGatewayMismatch(RoomDeviceBindDO bind, String reportGatewayMac, String eventType) {
        if (bind == null || StrUtil.isBlank(bind.getGatewayMac()) || StrUtil.isBlank(reportGatewayMac)) {
            return;
        }
        String boundGatewayMac = normalizeMac(bind.getGatewayMac());
        String realGatewayMac = normalizeMac(reportGatewayMac);
        if (!boundGatewayMac.equals(realGatewayMac)) {
            log.warn("[SelfIotGateway][{}][上报网关与绑定网关不一致][bindId={}, deviceMac={}, boundGatewayMac={}, reportGatewayMac={}]",
                    eventType, bind.getId(), bind.getDeviceMac(), boundGatewayMac, realGatewayMac);
        }
    }

    private RoomDeviceBindDO buildVirtualBind(SelfIotCommandDO command) {
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setId(command.getBindId());
        bind.setDeviceId(command.getDeviceId());
        bind.setDeviceMac(command.getDeviceMac());
        bind.setStoreId(command.getStoreId());
        bind.setRoomId(command.getRoomId());
        bind.setGatewayDeviceId(command.getGatewayDeviceId());
        bind.setGatewayMac(command.getGatewayMac());
        return bind;
    }

    private RoomDeviceBindDO buildVirtualBind(SelfIotOtaTaskDO task) {
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setId(task.getBindId());
        bind.setDeviceId(task.getDeviceId());
        bind.setDeviceMac(task.getDeviceMac());
        bind.setStoreId(task.getStoreId());
        bind.setRoomId(task.getRoomId());
        return bind;
    }

    private static String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    private static String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }
}
