package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttPublishRequest;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotUpgradeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandIdGenerator;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayOtaProtocolVersionCodec;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * OTA 即时发布器。
 *
 * <p>当前阶段不创建 h_self_iot_ota_task，也不新增升级记录表；点击升级后直接发布。
 * 网关自身沿用当前工程已联调的网关OTA指令；门锁子设备统一走 F3/01：
 * childMac(6B) + 门锁OTA扩展正文，不再把裸 JSON 直接发布到 thing/service。</p>
 */
@Slf4j
@Service
public class SelfIotOtaDirectService {

    private static final int OTA_QOS = 1;
    private static final long OTA_MESSAGE_EXPIRY_SECONDS = 60L;

    private final ObjectProvider<LklMqttTemplate> mqttTemplateProvider;
    @Resource
    private SelfIotGatewayDispatchProperties dispatchProperties;
    @Resource
    private GatewayCommandIdGenerator commandIdGenerator;

    public SelfIotOtaDirectService(ObjectProvider<LklMqttTemplate> mqttTemplateProvider) {
        this.mqttTemplateProvider = mqttTemplateProvider;
    }

    public SelfIotUpgradeRespVO publishGateway(DeviceDO device, VersionDO release) {
        String gatewayMac = normalizeMac(device.getDeviceMac());
        LklMqttTemplate mqttTemplate = requireReadyTemplate();
        // F1/09 的 1B content 不是“固件展示版本” version.version，
        // 而是版本管理里的“协议版本” version.protocol。
        // 例如页面协议版本=25，则实际下发 content=0x25。
        int targetProtocolVersionByte = GatewayOtaProtocolVersionCodec.toProtocolByte(release.getProtocol());
        String targetProtocolVersionHex = String.format("%02X", targetProtocolVersionByte);
        String topic = LklMqttTopicBuilder.service(productKey(), gatewayMac);
        long commandId = commandIdGenerator.next(gatewayMac);
        byte[] payload = LklGatewayMqttFrameCodec.buildDownlink(
                gatewayMac, commandId, 0xF1, 0x09, new byte[]{(byte) (targetProtocolVersionByte & 0xFF)});
        publish(mqttTemplate, topic, payload);

        SelfIotUpgradeRespVO resp = baseResp(device, release, gatewayMac, null);
        resp.setRequestNo("OTA" + IdUtil.getSnowflakeNextIdStr());
        resp.setTargetType("gateway");
        resp.setGatewayDeviceId(device.getId());
        resp.setTopic(topic);
        resp.setProtocol("F1/09 + 1B protocolVersion（直接取version.protocol；例如25->0x25）");
        resp.setMessage("网关 OTA 触发已发送；下发协议版本=0x" + targetProtocolVersionHex
                + "，固件版本=" + release.getVersion() + "，等待设备完成升级并回报实际版本");
        log.info("[SelfIotOTA][gateway-direct][requestNo={}, gatewayMac={}, firmwareVersion={}, protocolVersion={}, protocolVersionHex={}, url={}]",
                resp.getRequestNo(), gatewayMac, release.getVersion(), release.getProtocol(), targetProtocolVersionHex, release.getUrl());
        return resp;
    }

    public SelfIotUpgradeRespVO publishSubdevice(DeviceDO device, VersionDO release,
                                                  SelfIotGatewayTopologyDO topology) {
        String gatewayMac = normalizeMac(topology.getGatewayMac());
        String childMac = normalizeMac(device.getDeviceMac());
        LklMqttTemplate mqttTemplate = requireReadyTemplate();
        String topic = LklMqttTopicBuilder.service(productKey(), gatewayMac);

        // 门锁OTA正文是平台与网关/门锁固件之间的扩展契约；外层严格使用网关协议已定义的 F3/01 透传。
        // version.url 是唯一固件下载地址来源；不再把裸 JSON 当 MQTT payload 直接发给网关。
        Map<String, Object> ota = new LinkedHashMap<>();
        ota.put("type", "ota_upgrade");
        ota.put("version", release.getVersion());
        ota.put("url", release.getUrl());
        if (StrUtil.isNotBlank(release.getFileMd5())) ota.put("md5", release.getFileMd5());
        if (release.getFileSizeBytes() != null) ota.put("size", release.getFileSizeBytes());
        byte[] childCommand = JsonUtils.toJsonString(ota).getBytes(StandardCharsets.UTF_8);

        long commandId = commandIdGenerator.next(gatewayMac);
        byte[] payload = LklGatewayBleProtocol.buildBlePassthroughDownlink(
                gatewayMac, commandId, childMac, childCommand);
        publish(mqttTemplate, topic, payload);

        SelfIotUpgradeRespVO resp = baseResp(device, release, gatewayMac, topology);
        resp.setRequestNo("OTA" + IdUtil.getSnowflakeNextIdStr());
        resp.setTargetType("subdevice");
        resp.setGatewayDeviceId(topology.getGatewayDeviceId());
        resp.setTopic(topic);
        resp.setProtocol("F3/01 + childMac(6B) + OTA扩展正文(JSON UTF-8: type/version/url[/md5/size])");
        resp.setMessage("门锁 OTA 已通过绑定网关 F3/01 透传下发；等待 C4/01 OTA 回执更新设备实际 firmwareVersion");
        log.info("[SelfIotOTA][subdevice-direct][requestNo={}, gatewayMac={}, childMac={}, positionNo={}, targetVersion={}, url={}]",
                resp.getRequestNo(), gatewayMac, childMac, resp.getPositionNo(), release.getVersion(), release.getUrl());
        return resp;
    }

    private SelfIotUpgradeRespVO baseResp(DeviceDO device, VersionDO release, String gatewayMac,
                                           SelfIotGatewayTopologyDO topology) {
        SelfIotUpgradeRespVO resp = new SelfIotUpgradeRespVO();
        resp.setDeviceId(device.getId());
        resp.setDeviceMac(normalizeMac(device.getDeviceMac()));
        resp.setGatewayMac(gatewayMac);
        resp.setPositionNo(resolvePositionNo(topology));
        resp.setHardwareVersion(device.getHardwareVersion());
        resp.setCurrentVersion(device.getFirmwareVersion());
        resp.setVersionId(release.getId());
        resp.setTargetVersion(release.getVersion());
        resp.setReleaseType(release.getReleaseType());
        resp.setFileUrl(release.getUrl());
        resp.setFileSize(release.getFileSizeBytes());
        resp.setFileMd5(release.getFileMd5());
        return resp;
    }

    private Integer resolvePositionNo(SelfIotGatewayTopologyDO topology) {
        if (topology == null) return null;
        if (topology.getPositionNo() != null) return topology.getPositionNo();
        if (topology.getSlotNo() != null) return topology.getSlotNo();
        return topology.getDirectIndex();
    }

    private void publish(LklMqttTemplate mqttTemplate, String topic, byte[] payload) {
        long timeout = dispatchProperties.getMqttPublishTimeoutMillis() == null
                ? 10000L : Math.max(1000L, dispatchProperties.getMqttPublishTimeoutMillis());
        try {
            mqttTemplate.publish(LklMqttPublishRequest.of(topic, payload)
                            .qos(OTA_QOS)
                            .retained(false)
                            .messageExpiry(Duration.ofSeconds(OTA_MESSAGE_EXPIRY_SECONDS)))
                    .get(timeout, TimeUnit.MILLISECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException("OTA MQTT发布失败: " + ex.getMessage(), ex);
        }
    }

    private LklMqttTemplate requireReadyTemplate() {
        LklMqttTemplate mqttTemplate = mqttTemplateProvider.getIfAvailable();
        if (mqttTemplate == null) {
            throw new IllegalStateException("后台未启用 MQTT 客户端，无法下发 OTA");
        }
        if (!mqttTemplate.isConnected()) {
            throw new IllegalStateException("后台 MQTT 客户端未 READY，无法下发 OTA: " + mqttTemplate.diagnostics());
        }
        return mqttTemplate;
    }

    private String productKey() {
        return StrUtil.blankToDefault(dispatchProperties.getProductKey(), "GATEWAY_BASIC").trim();
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
