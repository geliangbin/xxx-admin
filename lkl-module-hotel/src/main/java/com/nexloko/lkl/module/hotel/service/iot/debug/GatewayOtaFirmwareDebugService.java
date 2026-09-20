package com.nexloko.lkl.module.hotel.service.iot.debug;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareOptionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareProbeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaManifestRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayOtaProtocolVersionCodec;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Objects;

/**
 * MQTT 调试台 F1/09 固件选择与服务端最终解析。
 *
 * <p>设计原则：</p>
 * <ol>
 *   <li>版本号、协议版本、URL 全部从 version 表读取，浏览器提交值不作为可信来源；</li>
 *   <li>网关已入库时按 modelId / deviceType + hardwareVersion 过滤，避免刷错型号；</li>
 *   <li>网关未入库时仅返回启用的网关产品固件，供纯 MQTT 联调选择；</li>
 *   <li>当前工程 F1/09 的 wire content 固定 1B，继续遵循现有协议实现：从 version.protocol 取值；</li>
 *   <li>version.url 用于升级文件来源、审计和网关侧下载，不把 URL 强行拼进 1B F1/09 content。</li>
 * </ol>
 */
@Service
public class GatewayOtaFirmwareDebugService {

    private static final int DEVICE_TYPE_GATEWAY = 7;

    @Resource private DeviceMapper deviceMapper;
    @Resource private VersionMapper versionMapper;

    private final HttpClient firmwareProbeClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public List<LklGatewayOtaFirmwareOptionRespVO> listOptions(String gatewayMac) {
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = activeGateway(normalizedMac);
        List<VersionDO> candidates;
        if (gateway != null) {
            candidates = versionMapper.selectGatewayOtaEnabledList(
                    gateway.getModelId(), gateway.getDeviceType(), normalizeVersion(gateway.getHardwareVersion()));
        } else {
            candidates = versionMapper.selectList(new LambdaQueryWrapper<VersionDO>()
                    .eq(VersionDO::getFileType, VersionFileTypeEnum.PRODUCT_FIRMWARE.getType())
                    .eq(VersionDO::getStatus, 1)
                    .eq(VersionDO::getDeviceType, DEVICE_TYPE_GATEWAY)
                    .orderByDesc(VersionDO::getId));
        }
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<LklGatewayOtaFirmwareOptionRespVO> result = new ArrayList<>(candidates.size());
        for (VersionDO candidate : candidates) {
            result.add(toOption(candidate, gateway));
        }
        return result;
    }

    /**
     * 下发前最终解析。即使前端已经选择并生成 contentHex，这里仍按 versionId 重新取库并覆盖。
     */
    public ResolvedFirmware resolveForPublish(String gatewayMac, Long versionId) {
        if (versionId == null) {
            throw new IllegalArgumentException("F1/09 请先从版本管理选择目标固件版本");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = activeGateway(normalizedMac);
        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("F1/09 目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("F1/09 仅允许选择网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }
        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件缺少固件版本号: versionId=" + versionId);
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }
        // OTA 下发前必须先验证 version.url 真正可下载。
        // 以前这里只验证“URL 字符串非空”，导致 MQTT 已成功投递、设备随后却在 esp_https_ota 阶段 404。
        LklGatewayOtaFirmwareProbeRespVO probe = probeUrl(firmware);
        if (!Boolean.TRUE.equals(probe.getReachable())) {
            throw new IllegalArgumentException("F1/09 固件下载地址不可用，已阻止下发: HTTP="
                    + probe.getHttpStatus() + ", url=" + firmware.getUrl() + ", reason=" + probe.getMessage());
        }

        int contentByte = GatewayOtaProtocolVersionCodec.toProtocolByte(firmware.getProtocol());
        String contentHex = String.format("%02X", contentByte & 0xFF);
        return new ResolvedFirmware(firmware, contentHex);
    }

    /**
     * 调试台显式预检 version.url。
     * 页面选择版本后调用它，用户在真正下发 F1/09 之前即可看到 200/404/超时等结果。
     */
    public LklGatewayOtaFirmwareProbeRespVO probeForDebug(String gatewayMac, Long versionId) {
        if (versionId == null) {
            throw new IllegalArgumentException("firmwareId不能为空");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = activeGateway(normalizedMac);
        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("仅允许检测网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }
        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }
        return probeUrl(firmware);
    }

    /**
     * 网关收到 F1/09 + 1B versionByte 后，按 MAC + versionByte 获取真实下载 URL。
     *
     * <p>这是测试平台解决“后台选择了 version.url，但 1B MQTT 帧并没有携带 URL”这一协议断层的
     * 推荐桥接方式。正式环境可迁移到独立、鉴权的 OTA manifest API。</p>
     */
    public LklGatewayOtaManifestRespVO manifestForDevice(String gatewayMac, String versionHex) {
        String normalizedMac = normalizeMac(gatewayMac);
        String normalizedVersionHex = normalizeProtocolHex(versionHex);
        LklGatewayOtaFirmwareOptionRespVO option = listOptions(normalizedMac).stream()
                .filter(item -> Boolean.TRUE.equals(item.getSelectable()))
                .filter(item -> normalizedVersionHex.equalsIgnoreCase(item.getContentHex()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "未找到与F1/09版本字节匹配的可用固件: gatewayMac=" + normalizedMac
                                + ", versionHex=" + normalizedVersionHex));

        VersionDO firmware = versionMapper.selectEnabledById(option.getVersionId());
        if (firmware == null) {
            throw new IllegalArgumentException("固件记录已失效: versionId=" + option.getVersionId());
        }
        LklGatewayOtaFirmwareProbeRespVO probe = probeUrl(firmware);
        if (!Boolean.TRUE.equals(probe.getReachable())) {
            throw new IllegalArgumentException("固件下载地址不可用: HTTP=" + probe.getHttpStatus()
                    + ", url=" + firmware.getUrl() + ", reason=" + probe.getMessage());
        }

        LklGatewayOtaManifestRespVO manifest = new LklGatewayOtaManifestRespVO();
        manifest.setGatewayMac(normalizedMac);
        manifest.setVersionId(firmware.getId());
        manifest.setFirmwareVersion(firmware.getVersion());
        manifest.setProtocolVersion(firmware.getProtocol());
        manifest.setContentHex(normalizedVersionHex);
        manifest.setFileUrl(firmware.getUrl());
        manifest.setFileMd5(firmware.getFileMd5());
        manifest.setFileSizeBytes(firmware.getFileSizeBytes());
        manifest.setReachable(true);
        manifest.setHttpStatus(probe.getHttpStatus());
        return manifest;
    }

    private String normalizeProtocolHex(String value) {
        if (value == null) {
            throw new IllegalArgumentException("versionHex不能为空");
        }
        String hex = value.trim().replace("0x", "").replace("0X", "").toUpperCase();
        if (!hex.matches("^[0-9A-F]{2}$")) {
            throw new IllegalArgumentException("versionHex必须为1字节HEX，例如35");
        }
        return hex;
    }

    private LklGatewayOtaFirmwareProbeRespVO probeUrl(VersionDO firmware) {
        long start = System.currentTimeMillis();
        LklGatewayOtaFirmwareProbeRespVO vo = new LklGatewayOtaFirmwareProbeRespVO();
        vo.setVersionId(firmware.getId());
        vo.setFirmwareVersion(firmware.getVersion());
        vo.setProtocolVersion(firmware.getProtocol());
        vo.setFileUrl(firmware.getUrl());
        try {
            URI uri = URI.create(firmware.getUrl().trim());
            String scheme = uri.getScheme();
            if (!("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))) {
                throw new IllegalArgumentException("只支持HTTP/HTTPS固件下载地址");
            }

            HttpResponse<Void> response = sendProbe(uri, "HEAD");
            // 某些对象存储/反代不开放 HEAD；此时用 Range GET 验证真实下载路径，避免误判。
            if (response.statusCode() == 403 || response.statusCode() == 405 || response.statusCode() == 501) {
                response = sendProbe(uri, "GET");
            }
            int status = response.statusCode();
            vo.setHttpStatus(status);
            vo.setFinalUrl(response.uri() == null ? firmware.getUrl() : response.uri().toString());
            vo.setContentType(response.headers().firstValue("content-type").orElse(null));
            vo.setContentLength(parseContentLength(response.headers().firstValue("content-length").orElse(null)));
            boolean reachable = status >= 200 && status < 300;
            vo.setReachable(reachable);
            vo.setMessage(reachable
                    ? "固件下载地址可访问"
                    : (status == 404 ? "固件文件不存在(404)，请重新上传或修正版本管理URL" : "固件下载地址HTTP状态异常: " + status));
        } catch (Exception ex) {
            vo.setReachable(false);
            vo.setMessage(ex.getClass().getSimpleName() + ": " + ex.getMessage());
        } finally {
            vo.setElapsedMs(System.currentTimeMillis() - start);
        }
        return vo;
    }

    private HttpResponse<Void> sendProbe(URI uri, String method) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", "Nexloko-OTA-Preflight/1.0")
                .header("Accept", "application/octet-stream,*/*");
        if ("GET".equals(method)) {
            builder.header("Range", "bytes=0-0").GET();
        } else {
            builder.method("HEAD", HttpRequest.BodyPublishers.noBody());
        }
        return firmwareProbeClient.send(builder.build(), HttpResponse.BodyHandlers.discarding());
    }

    private Long parseContentLength(String value) {
        if (StrUtil.isBlank(value)) return null;
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private LklGatewayOtaFirmwareOptionRespVO toOption(VersionDO firmware, DeviceDO gateway) {
        LklGatewayOtaFirmwareOptionRespVO vo = new LklGatewayOtaFirmwareOptionRespVO();
        vo.setVersionId(firmware.getId());
        vo.setAlias(firmware.getAlias());
        vo.setFirmwareVersion(firmware.getVersion());
        vo.setProtocolVersion(firmware.getProtocol());
        vo.setHardwareVersion(firmware.getDeviceModel());
        vo.setReleaseType(firmware.getReleaseType());
        vo.setFileUrl(firmware.getUrl());
        vo.setFileSizeBytes(firmware.getFileSizeBytes());
        vo.setFileMd5(firmware.getFileMd5());
        try {
            assertCompatible(firmware, gateway);
            if (StrUtil.isBlank(firmware.getVersion())) {
                throw new IllegalArgumentException("缺少固件版本号");
            }
            if (StrUtil.isBlank(firmware.getUrl())) {
                throw new IllegalArgumentException("缺少固件下载URL");
            }
            vo.setContentHex(String.format("%02X",
                    GatewayOtaProtocolVersionCodec.toProtocolByte(firmware.getProtocol()) & 0xFF));
            vo.setSelectable(true);
        } catch (RuntimeException ex) {
            vo.setSelectable(false);
            vo.setUnavailableReason(ex.getMessage());
        }
        return vo;
    }

    private void assertCompatible(VersionDO firmware, DeviceDO gateway) {
        if (gateway == null) {
            return; // 纯联调网关可能尚未进入 h_device；仍然只允许 deviceType=7 的启用产品固件。
        }
        if (gateway.getDeviceType() != null && !Objects.equals(gateway.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("当前MAC在h_device中不是网关设备: deviceType=" + gateway.getDeviceType());
        }
        if (firmware.getModelId() != null && gateway.getModelId() != null
                && !Objects.equals(firmware.getModelId(), gateway.getModelId())) {
            throw new IllegalArgumentException("固件型号与当前网关modelId不匹配");
        }
        String firmwareHardware = normalizeVersion(firmware.getDeviceModel());
        String gatewayHardware = normalizeVersion(gateway.getHardwareVersion());
        if (StrUtil.isNotBlank(firmwareHardware) && StrUtil.isNotBlank(gatewayHardware)
                && !firmwareHardware.equals(gatewayHardware)) {
            throw new IllegalArgumentException("固件硬件型号与当前网关不匹配: firmware="
                    + firmware.getDeviceModel() + ", gateway=" + gateway.getHardwareVersion());
        }
    }

    private DeviceDO activeGateway(String gatewayMac) {
        DeviceDO device = deviceMapper.selectByDeviceMac(gatewayMac);
        return device != null && !Boolean.TRUE.equals(device.getDeleted()) ? device : null;
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (!value.matches("^[0-9A-F]{12}$")) {
            throw new IllegalArgumentException("gatewayMac必须为12位HEX: " + mac);
        }
        return value;
    }

    private String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }

    @Data
    @AllArgsConstructor
    public static class ResolvedFirmware {
        private VersionDO firmware;
        private String contentHex;
    }
}
