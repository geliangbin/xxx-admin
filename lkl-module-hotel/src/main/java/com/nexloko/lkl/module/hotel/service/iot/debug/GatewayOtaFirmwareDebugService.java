package com.nexloko.lkl.module.hotel.service.iot.debug;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareOptionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareProbeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaManifestRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.service.version.VersionService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayFirmwareVersionCodec;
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
 *   <li>固件版本、协议版本、URL 全部从 version 表读取，作为固件兼容性与下载地址的可信来源；</li>
 *   <li>version.version 转换出的 1B 值（例如 v2.3 -> 0x23）作为 F1/09 正确参考值；调试台可手工改成其它合法 1B HEX 做异常测试；</li>
 *   <li>后台根据 gatewayMac 自动取得当前网关 hardwareVersion/deviceModel（例如 51），按硬件型号查询可升级固件；</li>
 *   <li>网关未入库时仍只返回启用的网关产品固件，供纯 MQTT 联调；</li>
 *   <li>version.url 用于升级文件来源、审计和网关侧下载，不把 URL 强行拼进 1B F1/09 content。</li>
 * </ol>
 */
@Service
public class GatewayOtaFirmwareDebugService {

    private static final int DEVICE_TYPE_GATEWAY = 7;

    @Resource private DeviceMapper deviceMapper;
    @Resource private VersionMapper versionMapper;
    @Resource private VersionService versionService;

    private final HttpClient firmwareProbeClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** @deprecated 旧版手工 deviceModel 查询入口；新版使用 {@link #listOptionsByGateway(String)}。 */
    @Deprecated
    public List<LklGatewayOtaFirmwareOptionRespVO> listOptions(String gatewayMac, String deviceModel) {
        String normalizedMac = normalizeMac(gatewayMac);
        String targetDeviceModel = normalizeTargetDeviceModel(deviceModel);
        DeviceDO gateway = activeGateway(normalizedMac);

        // 与兼容旧接口 /list?deviceModel=xxx 使用同一套环境隔离逻辑：
        // test/dev 只返回 test，prod 只返回 release。
        List<VersionDO> candidates = versionService.getEnabledVersionListByDeviceModel(targetDeviceModel);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<LklGatewayOtaFirmwareOptionRespVO> result = new ArrayList<>(candidates.size());
        for (VersionDO candidate : candidates) {
            if (candidate.getDeviceType() != null && !Objects.equals(candidate.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
                continue;
            }
            result.add(toOption(candidate, gateway, targetDeviceModel));
        }
        return result;
    }

    /**
     * F1/09 新主流程：只根据当前网关查询可升级固件。
     *
     * <p>当前网关 hardwareVersion/deviceModel 用于定位兼容固件；真正下发的 1B content
     * 由每条 version.version 通过 {@link GatewayFirmwareVersionCodec} 转换得到。
     * 例如固件版本 v2.3 => contentHex=23。</p>
     */
    public List<LklGatewayOtaFirmwareOptionRespVO> listOptionsByGateway(String gatewayMac) {
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = requireActiveGateway(normalizedMac);
        String currentDeviceModel = requireCurrentDeviceModel(gateway);

        List<VersionDO> candidates = versionService.getEnabledVersionListByDeviceModel(currentDeviceModel);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<LklGatewayOtaFirmwareOptionRespVO> result = new ArrayList<>();
        for (VersionDO candidate : candidates) {
            if (candidate.getDeviceType() != null && !Objects.equals(candidate.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
                continue;
            }
            result.add(toFirmwareVersionOption(candidate, gateway, currentDeviceModel));
        }
        return result;
    }

    /**
     * 旧版兼容查询：按 protocol 过滤候选固件。
     *
     * <p>仅为兼容旧浏览器保留；新版页面必须使用 {@link #listOptionsByGateway(String)}，
     * F1/09 的 content 不再取 version.protocol。</p>
     *
     * @deprecated 使用 {@link #listOptionsByGateway(String)}
     */
    @Deprecated
    public List<LklGatewayOtaFirmwareOptionRespVO> listOptionsByProtocol(String gatewayMac, String protocol) {
        String normalizedMac = normalizeMac(gatewayMac);
        String targetProtocol = normalizeProtocolHex(protocol);
        DeviceDO gateway = requireActiveGateway(normalizedMac);
        String currentDeviceModel = requireCurrentDeviceModel(gateway);

        // 复用版本管理现有环境隔离：test/dev 只取 test，prod 只取 release。
        // 注意这里按“当前网关硬件型号”查，不再错误地把用户输入的 67 当作 deviceModel。
        List<VersionDO> candidates = versionService.getEnabledVersionListByDeviceModel(currentDeviceModel);
        if (candidates == null || candidates.isEmpty()) {
            return Collections.emptyList();
        }

        List<LklGatewayOtaFirmwareOptionRespVO> result = new ArrayList<>();
        for (VersionDO candidate : candidates) {
            if (candidate.getDeviceType() != null && !Objects.equals(candidate.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
                continue;
            }
            String candidateProtocol;
            try {
                candidateProtocol = normalizeProtocolHex(candidate.getProtocol());
            } catch (RuntimeException ignored) {
                continue;
            }
            if (!targetProtocol.equals(candidateProtocol)) {
                continue;
            }
            result.add(toProtocolOption(candidate, gateway, targetProtocol, currentDeviceModel));
        }
        return result;
    }

    /**
     * F1/09 新主流程下发前固件解析：firmwareId 用于验证网关/固件兼容性并得到正确 1B 参考值。
     * 真正下发的手工 contentHex 由 Controller 校验为合法 1B HEX 后保留，不在这里覆盖。
     * 服务端重新读取 version 表，校验网关硬件型号/产品家族，并把 version.version 转换成 1B HEX。
     */
    public ResolvedFirmware resolveForPublishByFirmwareVersion(String gatewayMac, Long versionId) {
        if (versionId == null) {
            throw new IllegalArgumentException("F1/09 请先选择版本管理中的目标固件");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        DeviceDO gateway = requireActiveGateway(normalizedMac);
        String currentDeviceModel = requireCurrentDeviceModel(gateway);

        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("F1/09 目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("F1/09 仅允许选择网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }

        String firmwareDeviceModel = normalizeVersion(firmware.getDeviceModel());
        if (!currentDeviceModel.equals(firmwareDeviceModel)) {
            throw new IllegalArgumentException("F1/09 固件硬件型号与当前网关不匹配: gateway.deviceModel="
                    + currentDeviceModel + ", version.deviceModel=" + firmwareDeviceModel);
        }
        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件缺少固件版本号: versionId=" + versionId);
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }

        String contentHex = GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion());
        LklGatewayOtaFirmwareProbeRespVO probe = probeUrl(firmware);
        if (!Boolean.TRUE.equals(probe.getReachable())) {
            throw new IllegalArgumentException("F1/09 固件下载地址不可用，已阻止下发: HTTP="
                    + probe.getHttpStatus() + ", url=" + firmware.getUrl() + ", reason=" + probe.getMessage());
        }

        return new ResolvedFirmware(firmware, contentHex);
    }

    /**
     * 旧版按 protocol 下发前解析，仅为兼容旧调用保留。新版实际下发已经改为
     * {@link #resolveForPublishByFirmwareVersion(String, Long)}。
     *
     * @deprecated F1/09 不再使用 protocol 作为 payload
     */
    @Deprecated
    public ResolvedFirmware resolveForPublishByProtocol(String gatewayMac, Long versionId, String protocol) {
        if (versionId == null) {
            throw new IllegalArgumentException("F1/09 请先输入目标协议版本并选择匹配固件");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        String targetProtocol = normalizeProtocolHex(protocol);
        DeviceDO gateway = requireActiveGateway(normalizedMac);
        String currentDeviceModel = requireCurrentDeviceModel(gateway);

        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("F1/09 目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("F1/09 仅允许选择网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }

        String firmwareProtocol = normalizeProtocolHex(firmware.getProtocol());
        if (!targetProtocol.equals(firmwareProtocol)) {
            throw new IllegalArgumentException("F1/09 手工输入协议版本与版本记录不一致: input="
                    + targetProtocol + ", version.protocol=" + firmwareProtocol);
        }

        String firmwareDeviceModel = normalizeVersion(firmware.getDeviceModel());
        if (!currentDeviceModel.equals(firmwareDeviceModel)) {
            throw new IllegalArgumentException("F1/09 固件硬件型号与当前网关不匹配: gateway.deviceModel="
                    + currentDeviceModel + ", version.deviceModel=" + firmwareDeviceModel);
        }

        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件缺少固件版本号: versionId=" + versionId);
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }
        LklGatewayOtaFirmwareProbeRespVO probe = probeUrl(firmware);
        if (!Boolean.TRUE.equals(probe.getReachable())) {
            throw new IllegalArgumentException("F1/09 固件下载地址不可用，已阻止下发: HTTP="
                    + probe.getHttpStatus() + ", url=" + firmware.getUrl() + ", reason=" + probe.getMessage());
        }

        // 即使旧入口仍按 protocol 过滤候选固件，最后 1B 也统一取 version.version 的固件版本编码。
        return new ResolvedFirmware(firmware, GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion()));
    }

    /**
     * 旧版手工 deviceModel 下发入口；这里仍按 versionId 重新取库计算参考 contentHex，
     * wire content 统一使用固件版本编码。
     *
     * @deprecated 新版使用 {@link #resolveForPublishByFirmwareVersion(String, Long)}
     */
    @Deprecated
    public ResolvedFirmware resolveForPublish(String gatewayMac, Long versionId, String deviceModel) {
        if (versionId == null) {
            throw new IllegalArgumentException("F1/09 请先输入目标deviceModel并选择匹配固件");
        }
        String normalizedMac = normalizeMac(gatewayMac);
        String targetDeviceModel = normalizeTargetDeviceModel(deviceModel);
        DeviceDO gateway = activeGateway(normalizedMac);
        VersionDO firmware = versionMapper.selectEnabledById(versionId);
        if (firmware == null) {
            throw new IllegalArgumentException("F1/09 目标固件不存在、已禁用或不是产品固件: versionId=" + versionId);
        }
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("F1/09 仅允许选择网关固件，当前 version.deviceType=" + firmware.getDeviceType());
        }
        String firmwareDeviceModel = normalizeTargetDeviceModel(firmware.getDeviceModel());
        if (!targetDeviceModel.equals(firmwareDeviceModel)) {
            throw new IllegalArgumentException("F1/09 手工输入deviceModel与版本记录不一致: input="
                    + targetDeviceModel + ", version.deviceModel=" + firmwareDeviceModel);
        }
        assertCompatible(firmware, gateway);
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("目标固件缺少固件版本号: versionId=" + versionId);
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("目标固件缺少下载URL: versionId=" + versionId);
        }
        LklGatewayOtaFirmwareProbeRespVO probe = probeUrl(firmware);
        if (!Boolean.TRUE.equals(probe.getReachable())) {
            throw new IllegalArgumentException("F1/09 固件下载地址不可用，已阻止下发: HTTP="
                    + probe.getHttpStatus() + ", url=" + firmware.getUrl() + ", reason=" + probe.getMessage());
        }

        // 旧版入口仍只把 deviceModel 当作候选固件过滤条件；真正 wire content 统一取固件版本 version.version 的 1B 编码。
        return new ResolvedFirmware(firmware, GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion()));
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
        LklGatewayOtaFirmwareOptionRespVO option = listOptionsByGateway(normalizedMac).stream()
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

    private LklGatewayOtaFirmwareOptionRespVO toFirmwareVersionOption(
            VersionDO firmware, DeviceDO gateway, String currentDeviceModel) {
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
            String firmwareDeviceModel = normalizeVersion(firmware.getDeviceModel());
            if (!currentDeviceModel.equals(firmwareDeviceModel)) {
                throw new IllegalArgumentException("version.deviceModel与当前网关硬件型号不一致");
            }
            assertCompatible(firmware, gateway);
            if (StrUtil.isBlank(firmware.getVersion())) {
                throw new IllegalArgumentException("缺少固件版本号");
            }
            if (StrUtil.isBlank(firmware.getUrl())) {
                throw new IllegalArgumentException("缺少固件下载URL");
            }
            vo.setContentHex(GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion()));
            vo.setSelectable(true);
        } catch (RuntimeException ex) {
            vo.setSelectable(false);
            vo.setUnavailableReason(ex.getMessage());
        }
        return vo;
    }

    private LklGatewayOtaFirmwareOptionRespVO toProtocolOption(
            VersionDO firmware, DeviceDO gateway, String targetProtocol, String currentDeviceModel) {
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
            String firmwareProtocol = normalizeProtocolHex(firmware.getProtocol());
            if (!targetProtocol.equals(firmwareProtocol)) {
                throw new IllegalArgumentException("version.protocol与输入目标协议版本不一致");
            }
            String firmwareDeviceModel = normalizeVersion(firmware.getDeviceModel());
            if (!currentDeviceModel.equals(firmwareDeviceModel)) {
                throw new IllegalArgumentException("version.deviceModel与当前网关硬件型号不一致");
            }
            assertCompatible(firmware, gateway);
            if (StrUtil.isBlank(firmware.getVersion())) {
                throw new IllegalArgumentException("缺少固件版本号");
            }
            if (StrUtil.isBlank(firmware.getUrl())) {
                throw new IllegalArgumentException("缺少固件下载URL");
            }
            vo.setContentHex(GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion()));
            vo.setSelectable(true);
        } catch (RuntimeException ex) {
            vo.setSelectable(false);
            vo.setUnavailableReason(ex.getMessage());
        }
        return vo;
    }

    private LklGatewayOtaFirmwareOptionRespVO toOption(VersionDO firmware, DeviceDO gateway, String targetDeviceModel) {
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
            String firmwareDeviceModel = normalizeTargetDeviceModel(firmware.getDeviceModel());
            if (!targetDeviceModel.equals(firmwareDeviceModel)) {
                throw new IllegalArgumentException("version.deviceModel与输入硬件型号不一致");
            }
            assertCompatible(firmware, gateway);
            if (StrUtil.isBlank(firmware.getVersion())) {
                throw new IllegalArgumentException("缺少固件版本号");
            }
            if (StrUtil.isBlank(firmware.getUrl())) {
                throw new IllegalArgumentException("缺少固件下载URL");
            }
            vo.setContentHex(GatewayFirmwareVersionCodec.toFirmwareVersionHex(firmware.getVersion()));
            vo.setSelectable(true);
        } catch (RuntimeException ex) {
            vo.setSelectable(false);
            vo.setUnavailableReason(ex.getMessage());
        }
        return vo;
    }

    private void assertCompatible(VersionDO firmware, DeviceDO gateway) {
        if (gateway == null) {
            return; // 纯联调网关可能尚未进入 h_device。
        }
        if (gateway.getDeviceType() != null && !Objects.equals(gateway.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("当前MAC在h_device中不是网关设备: deviceType=" + gateway.getDeviceType());
        }

        // 硬件型号匹配由 F1/09 查询/下发方法单独校验；这里负责产品家族二次保护：
        // WiFi 网关只能刷 WiFi 网关包，蓝牙网关只能刷蓝牙网关包。
        String gatewayFamily = gatewayFamily(gateway.getProductName());
        String firmwareFamily = gatewayFamily(firmware.getProductName());
        if (StrUtil.isNotBlank(gatewayFamily) && StrUtil.isNotBlank(firmwareFamily)
                && !gatewayFamily.equals(firmwareFamily)) {
            throw new IllegalArgumentException("固件产品类型与当前网关不匹配: firmware="
                    + firmware.getProductName() + ", gateway=" + gateway.getProductName());
        }
        if (StrUtil.isBlank(gatewayFamily) && StrUtil.isNotBlank(gateway.getProductName())
                && StrUtil.isNotBlank(firmware.getProductName())
                && !gateway.getProductName().trim().equalsIgnoreCase(firmware.getProductName().trim())) {
            throw new IllegalArgumentException("当前网关产品无法识别为WiFi/蓝牙网关，且固件产品名称不一致");
        }
    }

    private String gatewayFamily(String productName) {
        if (StrUtil.isBlank(productName)) return null;
        String value = productName.toLowerCase().replace(" ", "").replace("_", "").replace("-", "");
        if (value.contains("蓝牙网关") || value.contains("bluetoothgateway") || value.contains("blegateway")) return "bluetooth";
        if (value.contains("wifi网关") || value.contains("无线网关") || value.contains("wifigateway")) return "wifi";
        return null;
    }

    private DeviceDO requireActiveGateway(String gatewayMac) {
        DeviceDO gateway = activeGateway(gatewayMac);
        if (gateway == null) {
            throw new IllegalArgumentException("当前网关未入库，无法自动确定硬件型号: gatewayMac=" + gatewayMac);
        }
        if (gateway.getDeviceType() != null && !Objects.equals(gateway.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("当前MAC在h_device中不是网关设备: deviceType=" + gateway.getDeviceType());
        }
        return gateway;
    }

    private String requireCurrentDeviceModel(DeviceDO gateway) {
        String currentDeviceModel = normalizeVersion(gateway == null ? null : gateway.getHardwareVersion());
        if (StrUtil.isBlank(currentDeviceModel)) {
            throw new IllegalArgumentException("当前网关未维护硬件型号 hardwareVersion/deviceModel，无法匹配F1/09固件");
        }
        return currentDeviceModel;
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

    private String normalizeTargetDeviceModel(String value) {
        if (value == null) {
            throw new IllegalArgumentException("deviceModel不能为空");
        }
        String hex = value.trim().replace("0x", "").replace("0X", "").toUpperCase();
        if (!hex.matches("^[0-9A-F]{2}$")) {
            throw new IllegalArgumentException("F1/09 deviceModel必须为1字节HEX，例如67");
        }
        return hex;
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
