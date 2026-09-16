package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotUpgradeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayOtaProtocolVersionCodec;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * OTA 命令适配器。
 *
 * <p>保留原类名以避免上层接口扩散，但不再直接调用 MQTT publish。
 * 网关 F1/09 与门锁 F3/01 都统一进入 {@link GatewayCommandService}，
 * 因而会先创建 h_self_iot_command，再由统一 Dispatcher 发布 thing/service。</p>
 *
 * <p>当前阶段仍不创建 h_self_iot_ota_task，也不新增独立升级记录表。</p>
 */
@Slf4j
@Service
public class SelfIotOtaDirectService {

    private final GatewayCommandService gatewayCommandService;
    private final SelfIotGatewayDispatchProperties dispatchProperties;

    public SelfIotOtaDirectService(GatewayCommandService gatewayCommandService,
                                   SelfIotGatewayDispatchProperties dispatchProperties) {
        this.gatewayCommandService = gatewayCommandService;
        this.dispatchProperties = dispatchProperties;
    }

    public SelfIotUpgradeRespVO publishGateway(DeviceDO device, VersionDO release) {
        String gatewayMac = normalizeMac(device.getDeviceMac());
        int targetProtocolVersionByte = GatewayOtaProtocolVersionCodec.toProtocolByte(release.getProtocol());
        String targetProtocolVersionHex = String.format("%02X", targetProtocolVersionByte);

        GatewayDynamicCommandRequest request = baseRequest(device, gatewayMac, device.getId());
        request.setCommandType("ota");
        request.setCommandName("网关OTA升级 " + release.getVersion());
        request.setAction("upgrade");
        request.setCmdTypeHex("F1");
        request.setCmdSubTypeHex("09");
        request.setContentHex(targetProtocolVersionHex);
        request.setExpireSeconds(60);
        request.setResultMsg("网关OTA已进入公共GatewayCommandService，等待统一Dispatcher投递");
        GatewayDynamicCommandResult submitted = gatewayCommandService.submitDynamic(request);

        SelfIotUpgradeRespVO resp = baseResp(device, release, gatewayMac, null);
        resp.setRequestNo(submitted.getPersistedCommand().getCommandNo());
        resp.setTargetType("gateway");
        resp.setGatewayDeviceId(device.getId());
        resp.setTopic(LklMqttTopicBuilder.service(productKey(), gatewayMac));
        resp.setProtocol("F1/09 + 1B protocolVersion（统一GatewayCommandService）");
        resp.setMessage("网关 OTA 命令已进入公共Service；commandNo=" + resp.getRequestNo()
                + "，下发协议版本=0x" + targetProtocolVersionHex
                + "，固件版本=" + release.getVersion() + "，等待设备完成升级并回报实际版本");
        log.info("[SelfIotOTA][gateway-common-service][commandNo={}, gatewayMac={}, firmwareVersion={}, protocolVersion={}, protocolVersionHex={}, url={}]",
                resp.getRequestNo(), gatewayMac, release.getVersion(), release.getProtocol(), targetProtocolVersionHex, release.getUrl());
        return resp;
    }

    public SelfIotUpgradeRespVO publishSubdevice(DeviceDO device, VersionDO release,
                                                  SelfIotGatewayTopologyDO topology) {
        String gatewayMac = normalizeMac(topology.getGatewayMac());
        String childMac = normalizeMac(device.getDeviceMac());

        Map<String, Object> ota = new LinkedHashMap<>();
        ota.put("type", "ota_upgrade");
        ota.put("version", release.getVersion());
        ota.put("url", release.getUrl());
        if (StrUtil.isNotBlank(release.getFileMd5())) ota.put("md5", release.getFileMd5());
        if (release.getFileSizeBytes() != null) ota.put("size", release.getFileSizeBytes());
        byte[] childCommand = JsonUtils.toJsonString(ota).getBytes(StandardCharsets.UTF_8);

        GatewayDynamicCommandRequest request = baseRequest(device, gatewayMac, topology.getGatewayDeviceId());
        request.setStoreId(topology.getStoreId());
        request.setRoomId(topology.getRoomId());
        request.setBindId(topology.getChildBindId());
        request.setCommandType("ota");
        request.setCommandName("门锁OTA透传 " + release.getVersion());
        request.setAction("upgrade");
        request.setCmdTypeHex("F3");
        request.setCmdSubTypeHex("01");
        request.setContentHex(childMac + LklHexUtils.toHex(childCommand));
        request.setExpireSeconds(60);
        request.setResultMsg("门锁OTA已进入公共GatewayCommandService，等待网关F3/01透传");
        GatewayDynamicCommandResult submitted = gatewayCommandService.submitDynamic(request);

        SelfIotUpgradeRespVO resp = baseResp(device, release, gatewayMac, topology);
        resp.setRequestNo(submitted.getPersistedCommand().getCommandNo());
        resp.setTargetType("subdevice");
        resp.setGatewayDeviceId(topology.getGatewayDeviceId());
        resp.setTopic(LklMqttTopicBuilder.service(productKey(), gatewayMac));
        resp.setProtocol("F3/01 + childMac(6B) + OTA扩展正文（统一GatewayCommandService）");
        resp.setMessage("门锁 OTA 已通过公共Service进入绑定网关 F3/01 透传；commandNo=" + resp.getRequestNo()
                + "，等待 C4/01 OTA 回执更新设备实际 firmwareVersion");
        log.info("[SelfIotOTA][subdevice-common-service][commandNo={}, gatewayMac={}, childMac={}, positionNo={}, targetVersion={}, url={}]",
                resp.getRequestNo(), gatewayMac, childMac, resp.getPositionNo(), release.getVersion(), release.getUrl());
        return resp;
    }

    private GatewayDynamicCommandRequest baseRequest(DeviceDO device, String gatewayMac, Long gatewayDeviceId) {
        GatewayDynamicCommandRequest request = new GatewayDynamicCommandRequest();
        request.setDeviceId(device.getId());
        request.setDeviceMac(normalizeMac(device.getDeviceMac()));
        request.setGatewayDeviceId(gatewayDeviceId);
        request.setGatewayMac(gatewayMac);
        request.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        return request;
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

    private String productKey() {
        return StrUtil.blankToDefault(dispatchProperties.getProductKey(), "GATEWAY_BASIC").trim();
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
