package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotOtaTaskRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceProfileDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotOtaTaskDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceProfileMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotOtaTaskMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 自有 IoT OTA 编排器（无定时任务版）。
 *
 * <p>设计约束：</p>
 * <ul>
 *   <li>OTA 不新增 MQTT Topic；下行固定复用 sys/{productKey}/{gatewayMac}/thing/service。</li>
 *   <li>OTA 回执固定复用 sys/{productKey}/{gatewayMac}/thing/event。</li>
 *   <li>不创建任何 OTA 后台调度任务，不扫描等待在线任务。</li>
 *   <li>管理员点击升级时即时检查父网关在线状态；离线直接拒绝本次 OTA。</li>
 *   <li>固件元数据（含下载URL）统一从 version 表读取，不接受前端直接传 URL。</li>
 *   <li>协议 PDF 定义的网关 OTA 为 F1/09 + 1B 固件版本；该字节由 version.version 转换为 1Byte HEX（例如 v2.3 -> 0x23）。</li>
 *   <li>C2/04=升级成功，C2/05=准备升级，C2/06=无需升级，C2/07=失败；目标版本心跳亦可补偿确认。</li>
 * </ul>
 */
@Slf4j
@Component
public class SelfIotOtaManager {

    public static final int STATUS_SENT = 1;
    public static final int STATUS_DOWNLOADING = 2;
    public static final int STATUS_UPGRADING = 3;
    public static final int STATUS_SUCCESS = 4;
    public static final int STATUS_FAILED = 5;
    public static final int STATUS_TIMEOUT = 7;

    private static final int DEVICE_TYPE_GATEWAY = 7;
    private static final long OTA_COMMAND_EXPIRE_SECONDS = 30 * 60L;

    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotOtaTaskMapper otaTaskMapper;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private IotDeviceProfileMapper deviceProfileMapper;
    @Resource private IotProductMapper productMapper;
    @Resource private IotDeviceSessionMapper sessionMapper;
    @Resource private GatewayCommandService gatewayCommandService;
    @Resource private SelfIotGatewayDispatchProperties dispatchProperties;

    /**
     * 创建并立即下发 OTA。
     *
     * <p>这里故意不提供“离线等待后自动补发”：OTA 是高风险运维动作，设备离线时直接报错，
     * 由管理员在设备恢复在线后重新点击升级，避免设备在非预期时间突然执行 OTA。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public SelfIotOtaTaskDO createTask(RoomDeviceBindDO bind, DeviceDO device,
                                       VersionDO firmware, String requestedMode) {
        if (bind == null || firmware == null) {
            throw new IllegalArgumentException("OTA绑定和固件不能为空");
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("version表中的固件URL不能为空；OTA固件必须有稳定下载地址");
        }
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件版本不能为空");
        }
        String mode = normalizeMode(requestedMode, firmware.getUpgradeMode());
        if (!"gateway".equals(mode) && !"mqtt".equals(mode)) {
            throw new IllegalArgumentException("当前自有IoT OTA仅支持MQTT远程升级(gateway/mqtt)，不支持: " + mode);
        }

        RoomDeviceBindDO gateway = resolveGateway(bind);
        if (gateway == null) {
            throw new IllegalArgumentException("未找到OTA承载网关，请先建立网关拓扑关系");
        }
        String gatewayProductKey = resolveProductKey(gateway);
        if (StrUtil.isBlank(gatewayProductKey)) {
            throw new IllegalArgumentException("网关未配置MQTT ProductKey，无法执行OTA");
        }
        String gatewayMac = normalizeMac(gateway.getDeviceMac());
        if (!isGatewayOnline(gateway, gatewayProductKey)) {
            throw new IllegalArgumentException("父网关当前离线，无法执行OTA升级，请设备上线后重新操作：" + gatewayMac);
        }
        ensureNoActiveTask(bind.getDeviceId());

        if (!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            // 当前用户提供的协议 PDF 只定义 F1/09 WiFi 主控 OTA，没有给出门锁/其它子设备的 OTA
            // 寻址或 BLE 透传格式。mqtt-client-test 的 topology/ota JSON 又是另一套 Topic 合约，
            // 不能在既有 thing/service 二进制协议里凭空混用，因此这里 fail-closed。
            throw new UnsupportedOperationException(
                    "当前协议仅确认网关F1/09 OTA；子设备OTA协议/寻址未确认，已禁止下发，避免把F1/08语音等指令误当OTA");
        }
        String targetMac = normalizeMac(bind.getDeviceMac());
        String publishProductKey = StrUtil.blankToDefault(dispatchProperties.getProductKey(), gatewayProductKey);
        String targetProductKey = resolveProductKey(bind);
        if (StrUtil.isBlank(targetProductKey)) {
            targetProductKey = publishProductKey;
        }
        String topic = LklMqttTopicBuilder.service(publishProductKey, gatewayMac);
        String taskNo = "OTA" + IdUtil.getSnowflakeNextIdStr();
        LocalDateTime now = LocalDateTime.now();

        Map<String, Object> payload = buildOtaPayload(taskNo, firmware, bind, targetProductKey, targetMac);

        GatewayCommandRequest commandRequest = new GatewayCommandRequest();
        commandRequest.setStoreId(bind.getStoreId());
        commandRequest.setRoomId(bind.getRoomId());
        commandRequest.setBindId(bind.getId());
        commandRequest.setDeviceId(bind.getDeviceId());
        commandRequest.setDeviceMac(targetMac);
        commandRequest.setGatewayDeviceId(gateway.getDeviceId());
        commandRequest.setGatewayMac(gatewayMac);
        commandRequest.setCommandType("ota");
        commandRequest.setCommandName("网关OTA升级");
        commandRequest.setAction("upgrade");
        commandRequest.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        commandRequest.setPayload(payload);
        commandRequest.setExpireSeconds((int) OTA_COMMAND_EXPIRE_SECONDS);
        commandRequest.setResultMsg("OTA命令已进入公共GatewayCommandService，等待统一Dispatcher按F1/09发布");
        SelfIotCommandDO command = gatewayCommandService.submit(commandRequest);

        SelfIotOtaTaskDO task = new SelfIotOtaTaskDO();
        task.setTaskNo(taskNo);
        task.setFirmwareId(firmware.getId());
        task.setDeviceId(bind.getDeviceId());
        task.setDeviceMac(targetMac);
        task.setStoreId(bind.getStoreId());
        task.setRoomId(bind.getRoomId());
        task.setBindId(bind.getId());
        task.setUpgradeMode("gateway");
        task.setStatus(STATUS_SENT);
        task.setProgress(0);
        task.setOldVersion(device == null ? null : device.getFirmwareVersion());
        task.setTargetVersion(firmware.getVersion());
        task.setCommandNo(command.getCommandNo());
        task.setStartTime(now);
        task.setResultMsg("设备在线，OTA已进入公共GatewayCommandService；协议=F1/09，Topic=" + topic);
        task.setDeleted(false);
        otaTaskMapper.insert(task);

        log.info("[SelfIotOTA][公共Service立即下发][taskNo={}, commandNo={}, targetType={}, topic={}, gatewayMac={}, targetMac={}, positionNo={}, filepath={}]",
                taskNo, command.getCommandNo(), payload.get("targetType"), topic, gatewayMac, targetMac,
                bind.getPositionNo(), firmware.getUrl());
        return otaTaskMapper.selectById(task.getId());
    }

    private Map<String, Object> buildOtaPayload(String taskNo, VersionDO firmware,
                                                RoomDeviceBindDO bind, String targetProductKey, String targetMac) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskNo", taskNo);
        payload.put("firmwareId", firmware.getId());
        payload.put("firmwareVersion", firmware.getVersion());
        payload.put("hardwareVersion", firmware.getDeviceModel());
        payload.put("fileUrl", firmware.getUrl());
        payload.put("fileMd5", firmware.getFileMd5());
        payload.put("fileSize", firmware.getFileSizeBytes());

        // 当前 PDF 模式的实际 MQTT 帧发送 F1/09 + 1B 固件版本。
        // 该字节必须由 version.version（固件版本）转换得到，例如 v2.3 -> 0x23；version.protocol 仅作为固件元数据。
        // URL 的唯一可信来源仍是 version.url，绝不接受前端在升级请求中直接指定 filepath。
        payload.put("productId", targetProductKey);
        payload.put("deviceId", targetMac);
        payload.put("hardwareversion", firmware.getDeviceModel());
        payload.put("filepath", firmware.getUrl());
        payload.put("softwareversion", firmware.getVersion());
        payload.put("protocolVersion", firmware.getProtocol());
        payload.put("time", System.currentTimeMillis());

        payload.put("upgradeMode", "gateway");
        payload.put("targetType", Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY) ? "gateway" : "subdevice");
        payload.put("targetMac", targetMac);
        payload.put("positionNo", bind.getPositionNo());
        return payload;
    }

    /**
     * MQTT 调试台 F1/09 创建轻量 OTA 跟踪任务。
     *
     * <p>调试命令过去只创建 h_self_iot_command，不创建 h_self_iot_ota_task，
     * 因此 C2/04~07 会出现“event回执未找到任务”，而真实升级成功后也无法利用
     * 网关重新上报 firmwareVersion 来把命令收敛为成功。这里补齐同一套事件驱动状态机。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public SelfIotOtaTaskDO ensureDebugTrackingTask(SelfIotCommandDO command, DeviceDO gatewayDevice, VersionDO firmware) {
        if (command == null || StrUtil.isBlank(command.getCommandNo()) || firmware == null) return null;
        SelfIotOtaTaskDO existing = otaTaskMapper.selectByCommandNo(command.getCommandNo());
        if (existing != null) return existing;

        SelfIotOtaTaskDO task = new SelfIotOtaTaskDO();
        task.setTaskNo("DBGOTA" + IdUtil.getSnowflakeNextIdStr());
        task.setFirmwareId(firmware.getId());
        task.setDeviceId(command.getDeviceId());
        task.setDeviceMac(command.getDeviceMac());
        task.setStoreId(command.getStoreId());
        task.setRoomId(command.getRoomId());
        task.setBindId(command.getBindId());
        task.setUpgradeMode("debug");
        task.setStatus(STATUS_SENT);
        task.setProgress(0);
        task.setOldVersion(gatewayDevice == null ? null : gatewayDevice.getFirmwareVersion());
        task.setTargetVersion(firmware.getVersion());
        task.setCommandNo(command.getCommandNo());
        task.setStartTime(LocalDateTime.now());
        task.setResultMsg("MQTT调试台F1/09已建立OTA跟踪；C2/04确认升级成功，C2/05表示准备升级");
        task.setDeleted(false);
        otaTaskMapper.insert(task);

        // submitDynamic 内部已经同步发布 MQTT。极端情况下设备过程/失败回执可能在本方法插入 task 前到达，
        // 因此创建后立即用 command 当前 resultCode 补偿一次，避免“命令已C2/07失败但task仍停在SENT”。
        SelfIotCommandDO latest = commandMapper.selectByCommandNo(command.getCommandNo());
        String latestCode = latest == null ? null : latest.getResultCode();
        if ("C2/04".equalsIgnoreCase(latestCode)) {
            if (otaTaskMapper.markTerminal(task.getId(), STATUS_SUCCESS, 100, "设备C2/04确认OTA升级成功") > 0) {
                updateTargetFirmwareVersion(task);
            }
        } else if ("C2/05".equalsIgnoreCase(latestCode)) {
            otaTaskMapper.updateProgress(task.getId(), STATUS_UPGRADING, 60, "设备上报C2/05：准备升级，等待C2/04成功或C2/07失败");
        } else if ("C2/06".equalsIgnoreCase(latestCode)) {
            otaTaskMapper.markTerminal(task.getId(), STATUS_SUCCESS, 100, "版本一致，无需重复升级");
            updateTargetFirmwareVersion(task);
        } else if ("C2/07".equalsIgnoreCase(latestCode)) {
            otaTaskMapper.markTerminal(task.getId(), STATUS_FAILED, 0, "设备上报OTA升级失败");
        }

        log.info("[SelfIotOTA][DEBUG跟踪任务已创建][taskNo={}, commandNo={}, gatewayMac={}, targetVersion={}, initialResultCode={}]",
                task.getTaskNo(), command.getCommandNo(), command.getGatewayMac(), firmware.getVersion(), latestCode);
        return otaTaskMapper.selectById(task.getId());
    }

    /**
     * 处理既有 thing/event 上的 OTA C2/04~07 事件。
     * UplinkEventLogService 已完成 logId -> commandNo 严格匹配，不按 MAC 猜测任务。
     */
    public void handleUplinkProgress(UplinkEventContext context) {
        if (context == null || !"OTA".equals(context.getCategory()) || StrUtil.isBlank(context.getMatchedCommandNo())) {
            return;
        }
        SelfIotOtaTaskDO task = otaTaskMapper.selectByCommandNo(context.getMatchedCommandNo());
        if (task == null) {
            // MQTT 调试台 F1/09 会创建 h_self_iot_command，但不会创建正式 h_self_iot_ota_task。
            // 这种情况下 C2/04~07 已由 CommandAckMatcher 正确更新命令状态，不应误报警“OTA任务丢失”。
            SelfIotCommandDO debugCommand = commandMapper.selectByCommandNo(context.getMatchedCommandNo());
            if (debugCommand != null
                    && CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(debugCommand.getSourceType())) {
                log.debug("[SelfIotOTA][DEBUG回执无需OTA任务][commandNo={}, type={}/{}]",
                        context.getMatchedCommandNo(), context.getLogTypeHex(), context.getLogSubTypeHex());
                return;
            }
            log.warn("[SelfIotOTA][event回执未找到任务][commandNo={}, type={}/{}]",
                    context.getMatchedCommandNo(), context.getLogTypeHex(), context.getLogSubTypeHex());
            return;
        }
        Integer subType = context.getLogSubType();
        if (subType == null) return;

        if (subType == 0x04) {
            // 回复协议第1页明确 C2/04=升级成功；只能在匹配到本次 commandNo 后执行。
            // markTerminal 对1/2/3状态作 CAS，迟到的C2/05无法回滚已成功任务。
            if (otaTaskMapper.markTerminal(task.getId(), STATUS_SUCCESS, 100, "设备C2/04确认OTA升级成功") > 0) {
                updateTargetFirmwareVersion(task);
                markCommandVersionConfirmed(task, task.getTargetVersion(), "ota_event_c2_04");
            }
            return;
        }
        if (subType == 0x05) {
            otaTaskMapper.updateProgress(task.getId(), STATUS_UPGRADING,
                    Math.max(valueOrZero(task.getProgress()), 60), "设备上报C2/05：准备升级，等待C2/04成功或C2/07失败");
            return;
        }
        if (subType == 0x06) {
            otaTaskMapper.markTerminal(task.getId(), STATUS_SUCCESS, 100, "版本一致，无需重复升级");
            updateTargetFirmwareVersion(task);
            markCommandVersionConfirmed(task, task.getTargetVersion(), "ota_event_c2_06");
            return;
        }
        if (subType == 0x07) {
            otaTaskMapper.markTerminal(task.getId(), STATUS_FAILED, task.getProgress(), "设备上报OTA升级失败");
        }
    }

    /**
     * 设备心跳/属性/C1网关状态重新上报固件版本时即时确认 OTA 成功。
     * 不扫描数据库，不依赖任何后台定时任务。
     */
    public void handleFirmwareReported(Long deviceId, String reportedVersion) {
        if (deviceId == null || StrUtil.isBlank(reportedVersion)) return;
        SelfIotOtaTaskDO task = otaTaskMapper.selectLatestInFlightByDeviceId(deviceId);
        if (task == null || !sameFirmwareVersion(reportedVersion, task.getTargetVersion())) return;

        int rows = otaTaskMapper.markTerminal(task.getId(), STATUS_SUCCESS, 100,
                "设备已重新上报目标固件版本：" + reportedVersion);
        if (rows <= 0) return;
        markCommandVersionConfirmed(task, reportedVersion, "firmware_report");
        log.info("[SelfIotOTA][版本上报确认成功][taskNo={}, deviceId={}, reportedVersion={}, targetVersion={}]",
                task.getTaskNo(), deviceId, reportedVersion, task.getTargetVersion());
    }

    /** MQTT C1/01 网关状态包可直接按 MAC 触发版本确认。 */
    public void handleFirmwareReportedByMac(String deviceMac, String reportedVersion) {
        if (StrUtil.isBlank(deviceMac) || StrUtil.isBlank(reportedVersion)) return;
        DeviceDO device = deviceMapper.selectByDeviceMac(normalizeMac(deviceMac));
        if (device != null) {
            handleFirmwareReported(device.getId(), reportedVersion);
        }
    }

    private void markCommandVersionConfirmed(SelfIotOtaTaskDO task, String reportedVersion, String source) {
        if (task == null || StrUtil.isBlank(task.getCommandNo())) return;
        SelfIotCommandDO command = commandMapper.selectByCommandNo(task.getCommandNo());
        if (command == null) return;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("source", source);
        result.put("reportedVersion", reportedVersion);
        result.put("targetVersion", task.getTargetVersion());
        commandMapper.markAckResult(command.getId(), true, LocalDateTime.now(),
                "OTA_VERSION_CONFIRMED", "设备已上报目标固件版本", JsonUtils.toJsonString(result));
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private void updateTargetFirmwareVersion(SelfIotOtaTaskDO task) {
        if (task == null || task.getDeviceId() == null || StrUtil.isBlank(task.getTargetVersion())) return;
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

    private boolean sameFirmwareVersion(String reported, String target) {
        String left = normalizeVersionText(reported);
        String right = normalizeVersionText(target);
        if (left == null || right == null) return false;
        if (left.equalsIgnoreCase(right)) return true;

        Integer reportedByte = parseReportedVersionByte(left);
        Integer targetByte = parseTargetVersionByte(right);
        return reportedByte != null && targetByte != null && reportedByte.equals(targetByte);
    }

    private String normalizeVersionText(String value) {
        if (StrUtil.isBlank(value)) return null;
        String text = value.trim();
        if ((text.startsWith("V") || text.startsWith("v")) && text.length() > 1) text = text.substring(1);
        return text;
    }

    private Integer parseReportedVersionByte(String value) {
        String text = value.trim();
        if (text.matches("(?i)^0x[0-9a-f]{2}$")) return Integer.parseInt(text.substring(2), 16);
        if (text.matches("(?i)^[0-9a-f]{2}$")) return Integer.parseInt(text, 16);
        if (text.matches("^\\d{1,3}$")) {
            int n = Integer.parseInt(text);
            return n <= 255 ? n : null;
        }
        return null;
    }

    private Integer parseTargetVersionByte(String value) {
        String text = value.trim();
        if (text.matches("(?i)^0x[0-9a-f]{2}$")) return Integer.parseInt(text.substring(2), 16);
        if (text.matches("(?i)^[0-9a-f]{2}$")) return Integer.parseInt(text, 16);
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("(\\d{1,3})$").matcher(text);
        if (!matcher.find()) return null;
        int n = Integer.parseInt(matcher.group(1));
        return n <= 255 ? n : null;
    }

    public SelfIotOtaTaskRespVO toResp(SelfIotOtaTaskDO task) {
        if (task == null) return null;
        SelfIotOtaTaskRespVO resp = new SelfIotOtaTaskRespVO();
        resp.setTaskNo(task.getTaskNo());
        resp.setCommandNo(task.getCommandNo());
        resp.setStatus(task.getStatus());
        resp.setProgress(task.getProgress());
        resp.setMessage(task.getResultMsg());
        resp.setFirmwareId(task.getFirmwareId());
        resp.setBindId(task.getBindId());
        resp.setDeviceId(task.getDeviceId());
        resp.setDeviceMac(task.getDeviceMac());
        resp.setUpgradeMode(task.getUpgradeMode());
        resp.setOldVersion(task.getOldVersion());
        resp.setTargetVersion(task.getTargetVersion());
        resp.setStartTime(task.getStartTime());
        resp.setFinishTime(task.getFinishTime());
        resp.setCreateTime(task.getCreateTime());
        return resp;
    }

    /**
     * 同一设备只允许一个进行中的 OTA。
     *
     * <p>不依赖 OTA 专用定时任务：如果上一次命令已经被通用命令超时机制标记为 TIMEOUT，
     * 或者 expireTime 已经过期，则在新建任务前同步收敛旧 OTA，避免僵尸任务永久阻塞。</p>
     */
    private void ensureNoActiveTask(Long deviceId) {
        SelfIotOtaTaskDO active = otaTaskMapper.selectLatestInFlightByDeviceId(deviceId);
        if (active == null) return;

        SelfIotCommandDO command = StrUtil.isBlank(active.getCommandNo())
                ? null : commandMapper.selectByCommandNo(active.getCommandNo());
        LocalDateTime now = LocalDateTime.now();
        boolean commandTimedOut = command != null && Integer.valueOf(4).equals(command.getStatus());
        boolean expiredButPending = command != null
                && command.getExpireTime() != null
                && !command.getExpireTime().isAfter(now)
                && (Integer.valueOf(0).equals(command.getStatus()) || Integer.valueOf(1).equals(command.getStatus()));
        if (expiredButPending) {
            commandMapper.markTimeout(command.getId(), "OTA命令已过期；创建新OTA前同步收敛：commandNo=" + command.getCommandNo());
            commandTimedOut = true;
        }
        if (commandTimedOut) {
            otaTaskMapper.markTerminal(active.getId(), STATUS_TIMEOUT, active.getProgress(),
                    "OTA命令等待设备版本/进度回执超时");
            return;
        }
        throw new IllegalStateException("设备存在进行中的OTA任务，请等待结束后再升级：taskNo=" + active.getTaskNo());
    }

    private RoomDeviceBindDO resolveGateway(RoomDeviceBindDO bind) {
        if (bind == null) return null;
        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) return bind;
        if (bind.getGatewayBindId() != null) {
            RoomDeviceBindDO gateway = roomDeviceBindMapper.selectActiveGatewayByStoreAndBindId(
                    bind.getStoreId(), bind.getGatewayBindId());
            if (gateway != null) return gateway;
        }
        return roomDeviceBindMapper.selectActiveGatewayByRoom(bind.getStoreId(), bind.getRoomId());
    }

    private String resolveProductKey(RoomDeviceBindDO bind) {
        if (bind == null) return null;
        IotProductDO product = null;
        IotDeviceProfileDO profile = deviceProfileMapper.selectByDeviceId(bind.getDeviceId());
        if (profile != null && profile.getProductId() != null) {
            product = productMapper.selectById(profile.getProductId());
        }
        if (product == null && bind.getModelId() != null) {
            product = productMapper.selectByModelId(bind.getModelId());
        }
        if (product != null && Integer.valueOf(1).equals(product.getStatus()) && StrUtil.isNotBlank(product.getProductKey())) {
            return product.getProductKey().trim();
        }
        String fallbackProductKey = dispatchProperties.getProductKey();
        return StrUtil.isBlank(fallbackProductKey) ? null : fallbackProductKey.trim();
    }

    private boolean isGatewayOnline(RoomDeviceBindDO gateway, String productKey) {
        String mac = normalizeMac(gateway.getDeviceMac());
        if (StrUtil.isNotBlank(productKey)) {
            IotDeviceSessionDO session = sessionMapper.selectByProductKeyAndDeviceMac(productKey, mac);
            if (session != null) return Integer.valueOf(1).equals(session.getOnlineStatus());
        }
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(gateway.getDeviceId());
        if (status != null && status.getOnlineStatus() != null) return Integer.valueOf(1).equals(status.getOnlineStatus());
        DeviceDO device = deviceMapper.selectById(gateway.getDeviceId());
        return device != null && Integer.valueOf(1).equals(device.getOnlineStatus());
    }

    /** 子设备只有在后台明确记录为离线时阻止升级；未知状态交由在线父网关最终判断。 */
    private boolean isExplicitlyOffline(RoomDeviceBindDO bind, DeviceDO device) {
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(bind.getDeviceId());
        if (status != null && Integer.valueOf(0).equals(status.getOnlineStatus())) return true;
        return status == null && device != null && Integer.valueOf(0).equals(device.getOnlineStatus());
    }

    private String normalizeMode(String requestedMode, String firmwareMode) {
        String mode = firstNonBlank(requestedMode, firmwareMode, "gateway");
        if ("mqtt".equalsIgnoreCase(mode)) return "mqtt";
        return mode == null ? "gateway" : mode.trim().toLowerCase();
    }

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) if (StrUtil.isNotBlank(value)) return value.trim();
        return null;
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
