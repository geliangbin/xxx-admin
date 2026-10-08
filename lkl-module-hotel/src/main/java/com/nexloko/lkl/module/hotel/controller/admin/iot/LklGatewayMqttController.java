package com.nexloko.lkl.module.hotel.controller.admin.iot;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishEventReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishEventRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugPublishRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugWifiConfigReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugWifiConfigRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugCommandTraceRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugDeviceIdentityRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugSubscribeInfoRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareOptionRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaFirmwareProbeRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayOtaManifestRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandHistoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttEventRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugF004RelationService;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugDeviceIdentityService;
import com.nexloko.lkl.module.hotel.service.iot.debug.GatewayOtaFirmwareDebugService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotOtaManager;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayHeartbeatProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.List;
import java.util.Arrays;
import java.util.stream.Collectors;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.error;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * LKL 网关 MQTT 业务接口（第一阶段：沿用已验证的测试平台逻辑）。
 *
 * <p>由 {@link LklGatewayMqttDebugController} 独立复制，接口前缀为
 * /iot/mqtt-gateway；原测试接口 /iot/mqtt-gateway/debug 保留。
 * 本类不受 lkl.iot.gateway.debug.enabled 控制，后续业务调整在本类中逐项进行。</p>
 *
 * <p>当前保留原有请求/响应 VO、Service、校验规则、命令来源及权限注解。
 * 命令仍使用 SOURCE_DEBUG，F0/04 仍使用独立调试关系，尚未切换到正式业务拓扑；
 * 查询、模拟上行、OTA 手工版本字节等行为也与测试控制类一致。
 * 保留带 Debug 的依赖和方法名称，是为了避免本阶段改变现有处理链路。</p>
 */
@Tag(name = "管理后台 - LKL网关MQTT业务")
@PermitAll
@Slf4j
@RestController
@RequestMapping("/iot/mqtt-gateway")
@Validated
public class LklGatewayMqttController {

    private static final int DEFAULT_QOS = 1;
    private static final long PUBLISH_TIMEOUT_SECONDS = 10L;
    private static final int DEBUG_RESPONSE_TIMEOUT_SECONDS = 120;

    @Resource private LklMqttTemplate lklMqttTemplate;
    @Resource private Environment environment;
    @Resource private GatewayHeartbeatProperties gatewayHeartbeatProperties;
    @Resource private GatewayCommandService gatewayCommandService;
    @Resource private SelfIotCommandMapper commandMapper;

    @PermitAll
    @GetMapping("/server-time")
    @Operation(summary = "业务：获取服务器权威时间，供浏览器校时并消除客户端时钟/时区偏差")
    public CommonResult<Map<String, Object>> getServerTime() {
        Instant now = Instant.now();
        ZoneId zoneId = ZoneId.systemDefault();
        ZoneOffset offset = zoneId.getRules().getOffset(now);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serverEpochMillis", now.toEpochMilli());
        result.put("serverEpochSeconds", now.getEpochSecond());
        result.put("serverTimeIso", now.toString());
        result.put("serverZoneId", zoneId.getId());
        result.put("serverZoneOffset", offset.getId());
        return success(result);
    }
    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotGatewayDispatchProperties gatewayDispatchProperties;
    @Resource private SelfIotDeviceService selfIotDeviceService;
    @Resource private MqttDebugF004RelationService f004DebugRelationService;
    @Resource private MqttDebugDeviceIdentityService mqttDebugDeviceIdentityService;
    @Resource private GatewayOnlineGuardService gatewayOnlineGuardService;
    @Resource private GatewayOtaFirmwareDebugService gatewayOtaFirmwareDebugService;
    @Resource private SelfIotOtaManager selfIotOtaManager;

    @PermitAll
    @GetMapping("/connection-status")
    @Operation(summary = "业务：查看lkl-server自身MQTT连接状态（不是网关设备在线状态）")
    public CommonResult<Map<String, Object>> connectionStatus() {
        return success(lklMqttTemplate.diagnostics());
    }

    @PermitAll
    @GetMapping("/gateway-online-status")
    @Operation(summary = "业务：查询当前目标网关的真实 MQTT 在线状态")
    public CommonResult<GatewayOnlineGuardService.GatewayOnlineSnapshot> gatewayOnlineStatus(
            @RequestParam("productKey") String productKey,
            @RequestParam("gatewayMac") String gatewayMac) {
        return success(gatewayOnlineGuardService.query(productKey, gatewayMac));
    }

    @PermitAll
    @GetMapping("/device-identity")
    @Operation(summary = "业务：按 MAC 动态识别网关/门锁及具体产品型号")
    public CommonResult<LklGatewayMqttDebugDeviceIdentityRespVO> deviceIdentity(
            @RequestParam("mac") String mac,
            @RequestParam(value = "expectedType", required = false) String expectedType) {
        // 输入阶段返回结构化识别结果，不把“门锁误填网关”当成 HTTP 异常，方便页面实时渲染明确提示。
        return success(mqttDebugDeviceIdentityService.identify(mac, expectedType));
    }

    @PermitAll
    @GetMapping("/ota/firmware-options")
    @Operation(summary = "业务：查询当前网关 F1/09 可选择的版本管理固件")
    public CommonResult<List<LklGatewayOtaFirmwareOptionRespVO>> listGatewayOtaFirmwareOptions(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("deviceModel") String deviceModel) {
        return success(gatewayOtaFirmwareDebugService.listOptions(gatewayMac, deviceModel));
    }

    /**
     * F1/09 当前主查询入口：仅根据 gatewayMac 自动匹配当前网关硬件型号，
     * 返回版本管理中所有可升级固件；每条记录的 contentHex 由固件版本 version.version 转换得到。
     */
    @PermitAll
    @GetMapping("/ota/firmware-options-by-gateway")
    @Operation(summary = "业务：按当前网关查询 F1/09 可升级固件，content取固件版本HEX")
    public CommonResult<List<LklGatewayOtaFirmwareOptionRespVO>> listGatewayOtaFirmwareOptionsByGateway(
            @RequestParam("gatewayMac") String gatewayMac) {
        return success(gatewayOtaFirmwareDebugService.listOptionsByGateway(gatewayMac));
    }

    /**
     * 旧版 protocol 查询入口，仅为兼容旧浏览器保留。
     * 新版页面使用 /ota/firmware-options-by-gateway，F1/09 content 改为固件版本 version.version 的 1B HEX。
     */
    @Deprecated
    @PermitAll
    @GetMapping("/ota/firmware-options-by-protocol")
    @Operation(summary = "业务：兼容旧版按protocol查询F1/09固件（新版不再使用）")
    public CommonResult<List<LklGatewayOtaFirmwareOptionRespVO>> listGatewayOtaFirmwareOptionsByProtocol(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("protocol") String protocol) {
        return success(gatewayOtaFirmwareDebugService.listOptionsByProtocol(gatewayMac, protocol));
    }

    @PermitAll
    @GetMapping("/ota/firmware-probe")
    @Operation(summary = "业务：F1/09 下发前检测版本管理固件URL是否真实可下载")
    public CommonResult<LklGatewayOtaFirmwareProbeRespVO> probeGatewayOtaFirmware(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("firmwareId") Long firmwareId) {
        return success(gatewayOtaFirmwareDebugService.probeForDebug(gatewayMac, firmwareId));
    }

    @PermitAll
    @GetMapping("/ota/manifest")
    @Operation(summary = "业务：网关收到F1/09版本字节后获取真实固件URL")
    public CommonResult<LklGatewayOtaManifestRespVO> getGatewayOtaManifest(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("versionHex") String versionHex) {
        return success(gatewayOtaFirmwareDebugService.manifestForDevice(gatewayMac, versionHex));
    }

    @PermitAll
    @GetMapping("/f004/bindings")
    @Operation(summary = "业务：查询当前网关 F0/04 门锁测试关系（默认仅独立调试关系）")
    public CommonResult<List<MqttDebugF004RelationService.BindingView>> listF004Bindings(
            @RequestParam("gatewayMac") String gatewayMac) {
        return success(f004DebugRelationService.listCurrentBindings(gatewayMac));
    }

    @PermitAll
    @PostMapping("/f004/reset-history")
    @Operation(summary = "业务：清空当前网关F0/04测试关系；保留命令/事件日志，不修改正式业务绑定")
    public CommonResult<MqttDebugF004RelationService.ResetResult> resetF004History(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("confirm") String confirm) {
        if (!"RESET_F004".equals(confirm)) {
            throw new IllegalArgumentException("清空F0/04测试关系必须显式传 confirm=RESET_F004");
        }
        return success(f004DebugRelationService.resetGatewayHistory(gatewayMac));
    }

    @PermitAll
    @GetMapping("/f004/precheck")
    @Operation(summary = "业务：F0/04绑定/解绑前置校验（默认只校验当前网关-门锁关系，不校验入库/酒店/房间/其它网关）")
    public CommonResult<MqttDebugF004RelationService.PrecheckResult> precheckF004(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("childMac") String childMac,
            @RequestParam(value = "slotNo", required = false) Integer slotNo,
            @RequestParam(value = "operation", defaultValue = "BIND") String operation) {
        boolean unbind = "UNBIND".equalsIgnoreCase(operation);
        return success(f004DebugRelationService.precheck(gatewayMac, childMac, slotNo, unbind));
    }

    @PermitAll
    @PostMapping("/publish-wifi-config")
    @Operation(summary = "业务：WiFi名称+密码组合下发（按F0/01 -> F0/02拆成两条真实协议命令）")
    public CommonResult<LklGatewayMqttDebugWifiConfigRespVO> publishWifiConfig(
            @Valid @RequestBody LklGatewayMqttDebugWifiConfigReqVO reqVO) {

        String gatewayMac = normalizeMac(reqVO.getGatewayMac());
        validateWifiConfigPairRequest(reqVO, gatewayMac);

        String batchId = "WIFI-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase();
        int wifiNameBytes = reqVO.getWifiName().getBytes(StandardCharsets.UTF_8).length;
        int wifiPasswordBytes = reqVO.getWifiPassword().getBytes(StandardCharsets.UTF_8).length;

        log.info(
                "[LKL网关MQTT业务][WiFi组合下发][开始]"
                        + "[batchId={}]"
                        + "[gatewayMac={}]"
                        + "[order=F0/01->F0/02]"
                        + "[wifiNameBytes={}]"
                        + "[wifiPasswordBytes={}]",
                batchId, gatewayMac, wifiNameBytes, wifiPasswordBytes
        );

        LklGatewayMqttDebugWifiConfigRespVO resp = new LklGatewayMqttDebugWifiConfigRespVO();
        resp.setBatchId(batchId);
        resp.setComplete(false);
        resp.setSuccessCount(0);
        resp.setDispatchOrder("F0/01 -> F0/02");
        List<Long> replyCommandIds = new ArrayList<>(2);
        resp.setReplyCommandIds(replyCommandIds);
        resp.setExpectedReplyCount(0);

        // 第 1 帧：F0/01 WiFi 名称。
        LklGatewayMqttDebugPublishReqVO wifiNameReq = buildWifiConfigChildRequest(
                reqVO, gatewayMac, batchId, "WIFI_NAME", "01", reqVO.getWifiName());
        LklGatewayMqttDebugPublishRespVO wifiNameResp = publishService(wifiNameReq).getCheckedData();
        resp.setWifiNameCommand(wifiNameResp);
        resp.setSuccessCount(1);
        if (wifiNameResp != null && wifiNameResp.getCommandId() != null) {
            replyCommandIds.add(wifiNameResp.getCommandId());
        }
        resp.setExpectedReplyCount(replyCommandIds.size());

        // 第 2 帧：F0/02 WiFi 密码。
        // 必须紧跟 F0/01 下发；设备可能在应用 F0/02 后立即切换 WiFi/MQTT，会话随后断开属于预期现象。
        try {
            LklGatewayMqttDebugPublishReqVO wifiPasswordReq = buildWifiConfigChildRequest(
                    reqVO, gatewayMac, batchId, "WIFI_PASSWORD", "02", reqVO.getWifiPassword());
            LklGatewayMqttDebugPublishRespVO wifiPasswordResp = publishService(wifiPasswordReq).getCheckedData();
            resp.setWifiPasswordCommand(wifiPasswordResp);
            resp.setSuccessCount(2);
            if (wifiPasswordResp != null && wifiPasswordResp.getCommandId() != null
                    && !replyCommandIds.contains(wifiPasswordResp.getCommandId())) {
                replyCommandIds.add(wifiPasswordResp.getCommandId());
            }
            resp.setExpectedReplyCount(replyCommandIds.size());
            resp.setComplete(true);

            log.info(
                    "[LKL网关MQTT业务][WiFi组合下发][完成]"
                            + "[batchId={}]"
                            + "[gatewayMac={}]"
                            + "[successCount=2]"
                            + "[nameCommandNo={}]"
                            + "[passwordCommandNo={}]",
                    batchId, gatewayMac,
                    wifiNameResp == null ? null : wifiNameResp.getCommandNo(),
                    wifiPasswordResp == null ? null : wifiPasswordResp.getCommandNo()
            );
            return success(resp);
        } catch (RuntimeException ex) {
            // 物理 MQTT 发布不可回滚：F0/01 既然已投递，就不能伪装成“整批从未执行”。
            // 返回可识别的部分失败结果，让前端明确告知用户可单独重试 F0/02。
            resp.setFailedStep("F0/02");
            resp.setErrorMessage("F0/01已下发，但F0/02下发失败：" + safeErrorMessage(ex));
            resp.setExpectedReplyCount(replyCommandIds.size());

            log.error(
                    "[LKL网关MQTT业务][WiFi组合下发][部分失败]"
                            + "[batchId={}]"
                            + "[gatewayMac={}]"
                            + "[successCount=1]"
                            + "[failedStep=F0/02]"
                            + "[error={}]",
                    batchId, gatewayMac, safeErrorMessage(ex), ex
            );
            return success(resp);
        }
    }

    @PermitAll
    @PostMapping("/publish-service")
    @Operation(summary = "业务：通过公共GatewayCommandService创建正式命令并统一发布网关下行")
    public CommonResult<LklGatewayMqttDebugPublishRespVO> publishService(
            @Valid @RequestBody LklGatewayMqttDebugPublishReqVO reqVO) {

        // ============================================================
        // 1. 请求入口：先记录原始 MAC，再做标准化
        // ============================================================
        String rawGatewayMac = reqVO.getGatewayMac();
        String gatewayMac = normalizeMac(rawGatewayMac);

        log.info(
                "[LKL网关MQTT业务][publish-service][请求开始]"
                        + "[rawGatewayMac={}]"
                        + "[gatewayMac={}]"
                        + "[commandId={}]"
                        + "[cmdType={}]"
                        + "[cmdSubType={}]"
                        + "[qos={}]"
                        + "[expireSeconds={}]",
                rawGatewayMac,
                gatewayMac,
                reqVO.getCommandId(),
                reqVO.getCmdTypeHex(),
                reqVO.getCmdSubTypeHex(),
                reqVO.getQos(),
                reqVO.getExpireSeconds()
        );

        /*
         * 注意：
         * 不要在这里直接打印：
         *
         * log.info("req={}", JsonUtils.toJsonString(reqVO));
         *
         * 因为 contentText / contentHex 后面可能包含：
         * 1. WiFi 密码
         * 2. 设备密码
         * 3. 鉴权信息
         *
         * 日志只记录协议元数据。
         */

        try {

            // ========================================================
            // 2. 校验 MQTT 调试传输参数
            // ========================================================
            log.debug(
                    "[LKL网关MQTT业务][传输参数校验][开始]"
                            + "[gatewayMac={}]"
                            + "[cmdType={}]"
                            + "[cmdSubType={}]",
                    gatewayMac,
                    reqVO.getCmdTypeHex(),
                    reqVO.getCmdSubTypeHex()
            );

            validateDebugTransport(reqVO);

            // 先识别并锁定当前网关身份，再执行在线校验和命令构造。
            // 这样即使门锁 MAC 被填入 gatewayMac，也不会进入 EMQX 下发链路。
            mqttDebugDeviceIdentityService.requireGateway(gatewayMac);

            // F1/09 OTA 是“版本管理参考 + 手工 1B HEX”的特殊调试命令：
            // firmwareId 仍用于校验当前网关、固件文件与下载地址；contentHex 则保留用户手工输入。
            // 当手工值与 version.version 计算出的正确值不一致时只记录告警，不拦截，以支持异常值联调。
            GatewayOtaFirmwareDebugService.ResolvedFirmware otaFirmware =
                    resolveAndPrepareF109(reqVO, gatewayMac);

            log.debug(
                    "[LKL网关MQTT业务][传输参数校验][通过]"
                            + "[gatewayMac={}]"
                            + "[cmdType={}]"
                            + "[cmdSubType={}]",
                    gatewayMac,
                    reqVO.getCmdTypeHex(),
                    reqVO.getCmdSubTypeHex()
            );

            // ========================================================
            // 3. 每条指令下发前：强制校验“当前网关”真实在线状态
            //    注意：这是目标网关在线状态，不是 lkl-server 自身 MQTT 连接状态。
            //    必须放在 F0/04 prepareBind/prepareUnbind 之前，避免网关离线时先登记本轮调试意图。
            //    注意：F0/04 prepare 只登记 commandId/操作意图，不会提前改变“已确认绑定关系”。
            // ========================================================
            log.info(
                    ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "
                            + "【当前网关】【下发前在线校验】【开始】"
                            + "[productKey={}]"
                            + "[gatewayMac={}]"
                            + "[cmdType={}]"
                            + "[cmdSubType={}] "
                            + ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>",
                    configuredProductKey(),
                    gatewayMac,
                    reqVO.getCmdTypeHex(),
                    reqVO.getCmdSubTypeHex()
            );

            GatewayOnlineGuardService.GatewayOnlineSnapshot gatewayOnline =
                    gatewayOnlineGuardService.requireOnline(configuredProductKey(), gatewayMac);

            log.info(
                    ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "
                            + "【当前网关】【下发前在线校验】【通过】"
                            + "[productKey={}]"
                            + "[gatewayMac={}]"
                            + "[clientId={}]"
                            + "[lastSeenAt={}] "
                            + ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>",
                    gatewayOnline.getProductKey(),
                    gatewayOnline.getGatewayMac(),
                    gatewayOnline.getClientId(),
                    gatewayOnline.getLastSeenAt()
            );

            // ========================================================
            // 4. F0/04 识别
            //
            // F0/04 必须先识别：
            // 该命令走“纯调试关系”，连 h_device / 房间绑定查询都不作为前置。
            // ========================================================
            // F0/04 与 F3/01 的目标 MAC 必须是门锁；F0/05 是通用“从机广播搜索”，
            // 协议允许 01~2A 槽位且包含微波模式等设备，不能错误地强制识别为门锁。
            // 该校验放在 prepareBind/prepareUnbind 之前，避免错误设备先写入调试关系。
            validateReferencedDeviceTarget(reqVO);
            F004DebugContext f004 = resolveAndPrepareF004(reqVO, gatewayMac);
            F005DebugContext f005 = resolveF005(reqVO);

            if (f004 != null) {

                log.info(
                        "[LKL网关MQTT业务][F0/04识别成功]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[operation={}]"
                                + "[unbind={}]"
                                + "[cmdType={}]"
                                + "[cmdSubType={}]",
                        gatewayMac,
                        f004.childMac,
                        f004.unbind ? "UNBIND" : "BIND",
                        f004.unbind,
                        reqVO.getCmdTypeHex(),
                        reqVO.getCmdSubTypeHex()
                );

            } else {

                log.info(
                        "[LKL网关MQTT业务][普通动态命令]"
                                + "[gatewayMac={}]"
                                + "[cmdType={}]"
                                + "[cmdSubType={}]"
                                + "[F004=false]"
                                + "[F005={}]",
                        gatewayMac,
                        reqVO.getCmdTypeHex(),
                        reqVO.getCmdSubTypeHex(),
                        f005 != null
                );
            }

            // ========================================================
            // 4. 非 F0/04 才查询正式设备 / 房间绑定关系
            // ========================================================
            DeviceDO gatewayDevice = null;
            RoomDeviceBindDO gatewayBind = null;

            if (f004 == null) {

                log.debug(
                        "[LKL网关MQTT业务][主数据查询][开始]"
                                + "[gatewayMac={}]",
                        gatewayMac
                );

                gatewayDevice = deviceMapper.selectByDeviceMac(gatewayMac);

                if (gatewayDevice != null) {

                    log.info(
                            "[LKL网关MQTT业务][网关设备查询]"
                                    + "[gatewayMac={}]"
                                    + "[deviceFound=true]"
                                    + "[deviceId={}]"
                                    + "[deviceMac={}]"
                                    + "[deviceType={}]"
                                    + "[deleted={}]",
                            gatewayMac,
                            gatewayDevice.getId(),
                            gatewayDevice.getDeviceMac(),
                            gatewayDevice.getDeviceType(),
                            gatewayDevice.getDeleted()
                    );

                    if (Boolean.TRUE.equals(gatewayDevice.getDeleted())) {

                        log.warn(
                                "[LKL网关MQTT业务][网关设备已逻辑删除]"
                                        + "[gatewayMac={}]"
                                        + "[deviceId={}]"
                                        + "[deviceMac={}]"
                                        + "，本次按未入库设备处理",
                                gatewayMac,
                                gatewayDevice.getId(),
                                gatewayDevice.getDeviceMac()
                        );

                        gatewayDevice = null;
                    }

                } else {

                    log.info(
                            "[LKL网关MQTT业务][网关设备查询]"
                                    + "[gatewayMac={}]"
                                    + "[deviceFound=false]"
                                    + "，允许继续进行MQTT调试下发",
                            gatewayMac
                    );
                }

                gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(gatewayMac);

                if (gatewayBind != null) {

                    log.info(
                            "[LKL网关MQTT业务][网关房间绑定查询]"
                                    + "[gatewayMac={}]"
                                    + "[bindFound=true]"
                                    + "[bindId={}]"
                                    + "[storeId={}]"
                                    + "[roomId={}]"
                                    + "[deviceId={}]",
                            gatewayMac,
                            gatewayBind.getId(),
                            gatewayBind.getStoreId(),
                            gatewayBind.getRoomId(),
                            gatewayBind.getDeviceId()
                    );

                } else {

                    log.info(
                            "[LKL网关MQTT业务][网关房间绑定查询]"
                                    + "[gatewayMac={}]"
                                    + "[bindFound=false]"
                                    + "，允许继续进行MQTT调试下发",
                            gatewayMac
                    );
                }
            }

            // ========================================================
            // 5. 构造统一 GatewayDynamicCommandRequest
            // ========================================================
            GatewayDynamicCommandRequest commandRequest =
                    new GatewayDynamicCommandRequest();

            if (f004 != null) {

                /*
                 * F0/04 调试关系必须与正式酒店/房间/设备拓扑彻底解耦：
                 *
                 * 即使该 MAC 恰好已存在 h_device / h_room_device_bind，
                 * 也不把这些 ID 写入调试命令。
                 *
                 * 避免 ACK 到达后误改真实业务关系。
                 *
                 * 调试绑定关系：
                 * MqttDebugF004RelationService
                 */

                commandRequest.setStoreId(null);
                commandRequest.setRoomId(null);
                commandRequest.setBindId(null);
                commandRequest.setDeviceId(null);

                // F0/04 下的 deviceMac 是子设备 / 门锁 MAC
                commandRequest.setDeviceMac(f004.childMac);

                commandRequest.setGatewayDeviceId(null);
                commandRequest.setGatewayMac(gatewayMac);

                commandRequest.setCommandType("config");

                commandRequest.setCommandName(
                        f004.unbind
                                ? "MQTT联调-F0/04解绑BLE直连门锁"
                                : "MQTT联调-F0/04绑定BLE直连门锁"
                );

                commandRequest.setAction(
                        f004.unbind
                                ? "unbind_child"
                                : "bind_child"
                );

                log.info(
                        "[LKL网关MQTT业务][F0/04构造命令]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[action={}]"
                                + "[storeId=null]"
                                + "[roomId=null]"
                                + "[bindId=null]"
                                + "[deviceId=null]"
                                + "[gatewayDeviceId=null]",
                        gatewayMac,
                        f004.childMac,
                        commandRequest.getAction()
                );

            } else {

                Long storeId = gatewayBind == null
                        ? null
                        : gatewayBind.getStoreId();

                Long roomId = gatewayBind == null
                        ? null
                        : gatewayBind.getRoomId();

                Long bindId = gatewayBind == null
                        ? null
                        : gatewayBind.getId();

                Long deviceId = gatewayDevice == null
                        ? null
                        : gatewayDevice.getId();

                commandRequest.setStoreId(storeId);
                commandRequest.setRoomId(roomId);
                commandRequest.setBindId(bindId);

                // F0/05 的 deviceMac 表示“本条搜索命令的目标从机”，不是当前网关。
                // 一批 N 个从机在前端会拆成 N 条独立 F0/05，因此数据库中也必须保留 N 个
                // 独立 commandNo / protocolCommandId，后续 C3/03~04 才能按 deviceMac 一对一关联。
                commandRequest.setDeviceId(f005 == null ? deviceId : null);
                commandRequest.setDeviceMac(f005 == null ? gatewayMac : f005.childMac);

                commandRequest.setGatewayDeviceId(deviceId);
                commandRequest.setGatewayMac(gatewayMac);

                commandRequest.setCommandType(otaFirmware == null ? "mqtt_dynamic" : "ota");
                commandRequest.setCommandName(otaFirmware == null
                        ? (f005 == null ? "MQTT联调公共Service" : "MQTT联调-F0/05搜索从机广播")
                        : "MQTT联调-F1/09网关OTA-" + otaFirmware.getFirmware().getVersion());
                commandRequest.setAction(otaFirmware == null
                        ? (f005 == null ? "mqtt_dynamic" : CommandAckPolicyResolver.ACTION_SEARCH_CHILD_BROADCAST)
                        : "upgrade");

                log.info(
                        "[LKL网关MQTT业务][普通命令构造]"
                                + "[gatewayMac={}]"
                                + "[deviceId={}]"
                                + "[gatewayDeviceId={}]"
                                + "[storeId={}]"
                                + "[roomId={}]"
                                + "[bindId={}]"
                            + "[action={}]"
                            + "[targetDeviceMac={}]",
                        gatewayMac,
                        f005 == null ? deviceId : null,
                        deviceId,
                        storeId,
                        roomId,
                        bindId,
                        commandRequest.getAction(),
                        commandRequest.getDeviceMac()
                );
            }

            // ========================================================
            // 6. 设置公共命令属性
            // ========================================================
            commandRequest.setSourceType(
                    CommandAckPolicyResolver.SOURCE_DEBUG
            );

            int expireSeconds =
                    reqVO.getExpireSeconds() == null
                            ? DEBUG_RESPONSE_TIMEOUT_SECONDS
                            : Math.max(
                            DEBUG_RESPONSE_TIMEOUT_SECONDS,
                            reqVO.getExpireSeconds()
                    );
            // OTA 不应沿用普通调试命令 120 秒超时：下载、校验、刷写、重启可能明显更久。
            // 与正式 OTA 任务保持同一数量级，最低 30 分钟，避免设备实际升级中命令先被平台标超时。
            if (otaFirmware != null) {
                expireSeconds = Math.max(expireSeconds, 30 * 60);
            }

            commandRequest.setExpireSeconds(expireSeconds);

            commandRequest.setResultMsg(
                    "Debug命令已进入公共GatewayCommandService，与真实设备控制共用Dispatcher"
            );

            commandRequest.setPayloadHex(reqVO.getPayloadHex());
            commandRequest.setCommandId(reqVO.getCommandId());
            commandRequest.setCmdTypeHex(reqVO.getCmdTypeHex());
            commandRequest.setCmdSubTypeHex(reqVO.getCmdSubTypeHex());
            commandRequest.setContentHex(reqVO.getContentHex());
            commandRequest.setContentText(reqVO.getContentText());
            Map<String, Object> businessMetadata = new LinkedHashMap<>();
            if (StrUtil.isNotBlank(reqVO.getBatchId())) {
                businessMetadata.put("batchId", reqVO.getBatchId().trim());
            }
            if (StrUtil.isNotBlank(reqVO.getBatchStep())) {
                businessMetadata.put("batchStep", reqVO.getBatchStep().trim());
            }
            if (otaFirmware != null) {
                businessMetadata.put("firmwareId", otaFirmware.getFirmware().getId());
                businessMetadata.put("firmwareVersion", otaFirmware.getFirmware().getVersion());
                businessMetadata.put("protocolVersion", otaFirmware.getFirmware().getProtocol());
                businessMetadata.put("hardwareVersion", otaFirmware.getFirmware().getDeviceModel());
                businessMetadata.put("releaseType", otaFirmware.getFirmware().getReleaseType());
                businessMetadata.put("fileUrl", otaFirmware.getFirmware().getUrl());
                businessMetadata.put("fileMd5", otaFirmware.getFirmware().getFileMd5());
                businessMetadata.put("fileSizeBytes", otaFirmware.getFirmware().getFileSizeBytes());
                businessMetadata.put("otaContentHex", otaFirmware.getContentHex());
            }
            if (!businessMetadata.isEmpty()) {
                commandRequest.setBusinessMetadata(businessMetadata);
            }

            log.info(
                    "[LKL网关MQTT业务][命令提交准备]"
                            + "[gatewayMac={}]"
                            + "[childMac={}]"
                            + "[commandId={}]"
                            + "[cmdType={}]"
                            + "[cmdSubType={}]"
                            + "[commandType={}]"
                            + "[commandName={}]"
                            + "[action={}]"
                            + "[sourceType={}]"
                            + "[expireSeconds={}]"
                            + "[payloadHexLength={}]"
                            + "[contentHexLength={}]"
                            + "[contentTextLength={}]",
                    gatewayMac,
                    f004 == null ? null : f004.childMac,
                    reqVO.getCommandId(),
                    reqVO.getCmdTypeHex(),
                    reqVO.getCmdSubTypeHex(),
                    commandRequest.getCommandType(),
                    commandRequest.getCommandName(),
                    commandRequest.getAction(),
                    commandRequest.getSourceType(),
                    expireSeconds,
                    lengthOf(reqVO.getPayloadHex()),
                    lengthOf(reqVO.getContentHex()),
                    lengthOf(reqVO.getContentText())
            );

            // ========================================================
            // 7. 通过公共 GatewayCommandService 提交
            // ========================================================
            GatewayDynamicCommandResult submitted;

            try {

                log.info(
                        ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>> "
                                + "【当前网关】【指令下发之前】"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[commandId={}]"
                                + "[cmdType={}]"
                                + "[cmdSubType={}]"
                                + "[action={}] "
                                + ">>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>>",
                        gatewayMac,
                        f004 == null ? null : f004.childMac,
                        reqVO.getCommandId(),
                        reqVO.getCmdTypeHex(),
                        reqVO.getCmdSubTypeHex(),
                        commandRequest.getAction()
                );

                submitted = gatewayCommandService.submitDynamic(commandRequest);

                log.info(
                        "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<< "
                                + "【当前网关】【指令下发之后】"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[submitted={}] "
                                + "<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<<",
                        gatewayMac,
                        f004 == null ? null : f004.childMac,
                        submitted != null
                );

                if (submitted == null) {

                    log.error(
                            "[LKL网关MQTT业务][命令提交异常]"
                                    + "[gatewayMac={}]"
                                    + "[childMac={}]"
                                    + "[reason=submitted为空]",
                            gatewayMac,
                            f004 == null ? null : f004.childMac
                    );

                    throw new IllegalStateException(
                            "GatewayCommandService.submitDynamic 返回空结果"
                    );
                }

                SelfIotCommandDO persistedCommand =
                        submitted.getPersistedCommand();

                log.info(
                        "[LKL网关MQTT业务][命令提交成功]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[dbCommandId={}]"
                                + "[commandNo={}]"
                                + "[protocolCommandId={}]"
                                + "[status={}]"
                                + "[action={}]"
                                + "[sourceType={}]"
                                + "[ackMode={}]",
                        gatewayMac,
                        f004 == null ? null : f004.childMac,
                        persistedCommand == null
                                ? null
                                : persistedCommand.getId(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getCommandNo(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getProtocolCommandId(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getStatus(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getAction(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getSourceType(),
                        persistedCommand == null
                                ? null
                                : persistedCommand.getAckMode()
                );

                // F1/09 DEBUG 同样建立轻量 OTA 跟踪任务：
                // C2/04、C2/05 只推进过程，C2/07 失败；真实升级成功由重启后的 firmwareVersion 上报确认。
                if (otaFirmware != null && persistedCommand != null) {
                    selfIotOtaManager.ensureDebugTrackingTask(persistedCommand, gatewayDevice, otaFirmware.getFirmware());
                }

                // ====================================================
                // 8. F0/04：仅把本轮 command 挂到“操作意图”；不提前建立/解除已确认关系
                // ====================================================
                if (f004 != null) {

                    log.info(
                            "[LKL网关MQTT业务][F0/04关系挂载][开始]"
                                    + "[gatewayMac={}]"
                                    + "[childMac={}]"
                                    + "[operation={}]"
                                    + "[commandId={}]"
                                    + "[commandNo={}]",
                            gatewayMac,
                            f004.childMac,
                            f004.unbind ? "UNBIND" : "BIND",
                            persistedCommand == null
                                    ? null
                                    : persistedCommand.getId(),
                            persistedCommand == null
                                    ? null
                                    : persistedCommand.getCommandNo()
                    );

                    f004DebugRelationService.attachCommand(
                            gatewayMac,
                            f004.childMac,
                            persistedCommand
                    );

                    log.info(
                            "[LKL网关MQTT业务][F0/04关系挂载][完成]"
                                    + "[gatewayMac={}]"
                                    + "[childMac={}]"
                                    + "[operation={}]"
                                    + "[commandId={}]"
                                    + "[commandNo={}]",
                            gatewayMac,
                            f004.childMac,
                            f004.unbind ? "UNBIND" : "BIND",
                            persistedCommand == null
                                    ? null
                                    : persistedCommand.getId(),
                            persistedCommand == null
                                    ? null
                                    : persistedCommand.getCommandNo()
                    );
                }

            } catch (RuntimeException ex) {

                log.error(
                        "[LKL网关MQTT业务][命令提交失败]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[operation={}]"
                                + "[commandId={}]"
                                + "[cmdType={}]"
                                + "[cmdSubType={}]"
                                + "[error={}]",
                        gatewayMac,
                        f004 == null ? null : f004.childMac,
                        f004 == null
                                ? "NORMAL"
                                : (f004.unbind ? "UNBIND" : "BIND"),
                        reqVO.getCommandId(),
                        reqVO.getCmdTypeHex(),
                        reqVO.getCmdSubTypeHex(),
                        ex.getMessage(),
                        ex
                );

                if (f004 != null) {

                    try {

                        log.warn(
                                "[LKL网关MQTT业务][F0/04标记下发失败][开始]"
                                        + "[gatewayMac={}]"
                                        + "[childMac={}]"
                                        + "[operation={}]"
                                        + "[error={}]",
                                gatewayMac,
                                f004.childMac,
                                f004.unbind ? "UNBIND" : "BIND",
                                ex.getMessage()
                        );

                        f004DebugRelationService.markDispatchFailed(
                                gatewayMac,
                                f004.childMac,
                                reqVO.getCommandId(),
                                f004.unbind,
                                ex.getMessage()
                        );

                        log.warn(
                                "[LKL网关MQTT业务][F0/04标记下发失败][完成]"
                                        + "[gatewayMac={}]"
                                        + "[childMac={}]"
                                        + "[operation={}]",
                                gatewayMac,
                                f004.childMac,
                                f004.unbind ? "UNBIND" : "BIND"
                        );

                    } catch (Exception relationEx) {

                        // 这里不能覆盖真正的 MQTT 下发异常
                        log.error(
                                "[LKL网关MQTT业务][F0/04标记下发失败异常]"
                                        + "[gatewayMac={}]"
                                        + "[childMac={}]"
                                        + "[operation={}]"
                                        + "[originalError={}]"
                                        + "[relationError={}]",
                                gatewayMac,
                                f004.childMac,
                                f004.unbind ? "UNBIND" : "BIND",
                                ex.getMessage(),
                                relationEx.getMessage(),
                                relationEx
                        );
                    }
                }

                throw ex;
            }

            // ========================================================
            // 9. 获取最终 MQTT Frame
            // ========================================================
            LklGatewayMqttFrame frame = submitted.getFrame();

            if (frame == null) {

                log.error(
                        "[LKL网关MQTT业务][Frame异常]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[reason=frame为空]",
                        gatewayMac,
                        f004 == null ? null : f004.childMac
                );

                throw new IllegalStateException(
                        "GatewayCommandService 返回的 MQTT Frame 为空"
                );
            }

            byte[] payload = frame.getRawPayload();

            if (payload == null) {
                payload = new byte[0];
            }

            SelfIotCommandDO persisted =
                    submitted.getPersistedCommand();

            log.info(
                    "[LKL网关MQTT业务][MQTT Frame已生成]"
                            + "[gatewayMac={}]"
                            + "[childMac={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[frameCommandId={}]"
                            + "[frameCommandIdHex={}]"
                            + "[payloadBytes={}]",
                    gatewayMac,
                    f004 == null ? null : f004.childMac,
                    persisted == null
                            ? null
                            : persisted.getCommandNo(),
                    persisted == null
                            ? null
                            : persisted.getProtocolCommandId(),
                    frame.getCommandId(),
                    frame.getCommandIdHex(),
                    payload.length
            );

            // ========================================================
            // 10. 再查询一次数据库最终状态
            // ========================================================
            SelfIotCommandDO latest = null;

            if (persisted != null && persisted.getId() != null) {

                latest = commandMapper.selectById(persisted.getId());

                log.debug(
                        "[LKL网关MQTT业务][命令状态回查]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[commandId={}]"
                                + "[commandNo={}]"
                                + "[dbHit={}]",
                        gatewayMac,
                        f004 == null ? null : f004.childMac,
                        persisted.getId(),
                        persisted.getCommandNo(),
                        latest != null
                );
            }

            if (latest == null) {
                latest = persisted;
            }

            if (latest == null) {

                log.error(
                        "[LKL网关MQTT业务][命令状态异常]"
                                + "[gatewayMac={}]"
                                + "[childMac={}]"
                                + "[reason=最终命令记录为空]",
                        gatewayMac,
                        f004 == null ? null : f004.childMac
                );

                throw new IllegalStateException("MQTT调试命令记录为空");
            }

            // ========================================================
            // 11. MQTT Topic
            // ========================================================
            String productKey = configuredProductKey();
            int qos = configuredQos();

            String topic =
                    LklMqttTopicBuilder.service(
                            productKey,
                            gatewayMac
                    );

            log.info(
                    "[LKL网关MQTT业务][MQTT下行信息]"
                            + "[productKey={}]"
                            + "[gatewayMac={}]"
                            + "[childMac={}]"
                            + "[topic={}]"
                            + "[qos={}]"
                            + "[mqttConnected={}]"
                            + "[protocolVersion={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[payloadBytes={}]",
                    productKey,
                    gatewayMac,
                    f004 == null ? null : f004.childMac,
                    topic,
                    qos,
                    lklMqttTemplate.isConnected(),
                    lklMqttTemplate.protocolVersion() == null
                            ? null
                            : lklMqttTemplate.protocolVersion().name(),
                    latest.getCommandNo(),
                    latest.getProtocolCommandId(),
                    payload.length
            );

            // ========================================================
            // 12. 构造响应
            // ========================================================
            LklGatewayMqttDebugPublishRespVO resp =
                    new LklGatewayMqttDebugPublishRespVO();

            resp.setCommandNo(latest.getCommandNo());
            resp.setStatus(latest.getStatus());
            resp.setResultCode(latest.getResultCode());
            resp.setResultMsg(latest.getResultMsg());
            resp.setAckMode(latest.getAckMode());
            resp.setSourceType(latest.getSourceType());

            resp.setTopic(topic);

            resp.setPayloadHex(
                    LklHexUtils.toHex(payload)
            );

            resp.setPayloadBytes(payload.length);
            if (otaFirmware != null) {
                resp.setFirmwareId(otaFirmware.getFirmware().getId());
                resp.setFirmwareVersion(otaFirmware.getFirmware().getVersion());
                resp.setFirmwareUrl(otaFirmware.getFirmware().getUrl());
                resp.setOtaContentHex(otaFirmware.getContentHex());
            }
            resp.setQos(qos);
            resp.setRetained(false);

            resp.setMqttConnected(
                    lklMqttTemplate.isConnected()
            );

            resp.setProtocolVersion(
                    lklMqttTemplate.protocolVersion() == null
                            ? null
                            : lklMqttTemplate.protocolVersion().name()
            );

            resp.setSubscribeByMqttFx(topic);

            resp.setServerSubscribe(
                    LklMqttTopicBuilder.sharedEvent()
            );

            resp.setCommandId(
                    frame.getCommandId()
            );

            resp.setCommandIdHex(
                    frame.getCommandIdHex()
            );

            resp.setDownlinkTrailerPresent(false);
            resp.setCheckPasswordHex(null);
            resp.setChecksumHex(null);

            // 主页面只展示业务动态参数；完整协议字段保留在 HTTP 响应中，供浏览器 F12 / Network 查看。
            // 这样既不牺牲联调可观测性，也不让 Raw / 协议解析占据操作界面。
            Map<String, Object> protocolDebug = new LinkedHashMap<>();
            protocolDebug.put("frameHeadHex", frame.getFrameHeadHex());
            protocolDebug.put("direction", frame.getDirection() == null ? null : frame.getDirection().name());
            protocolDebug.put("gatewayMac", frame.getGatewayMac());
            protocolDebug.put("commandId", frame.getCommandId());
            protocolDebug.put("commandIdHex", frame.getCommandIdHex());
            protocolDebug.put("cmdTypeHex", frame.getCommandTypeHex());
            protocolDebug.put("cmdSubTypeHex", frame.getCommandSubTypeHex());
            protocolDebug.put("contentLength", frame.getContentLength());
            protocolDebug.put("contentHex", frame.getContentHex());
            protocolDebug.put("payloadBytes", payload.length);
            protocolDebug.put("payloadHex", LklHexUtils.toHex(payload));
            protocolDebug.put("topic", topic);
            protocolDebug.put("qos", qos);
            protocolDebug.put("retained", false);
            resp.setProtocolDebug(protocolDebug);

            // ========================================================
            // 13. 结构化日志
            // ========================================================
            DownlinkCommandContext logContext =
                    DownlinkCommandContext.from(
                            topic,
                            frame
                    );

            logContext.setCommandNo(
                    latest.getCommandNo()
            );

            logContext.setAction(
                    latest.getAction()
            );

            logContext.setQos(qos);
            logContext.setRetained(false);

            logContext.setMqttProtocol(
                    resp.getProtocolVersion()
            );

            logContext.setMqttConnected(
                    resp.getMqttConnected()
            );

            log.info(
                    "[LKL网关MQTT业务]"
                            + "[公共GatewayCommandService]"
                            + "[gatewayMac={}]"
                            + "[childMac={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[ackMode={}]"
                            + "[sourceType={}]"
                            + "[status={}]"
                            + "[resultCode={}]"
                            + "[结构化明细] {}",
                    gatewayMac,
                    f004 == null ? null : f004.childMac,
                    latest.getCommandNo(),
                    latest.getProtocolCommandId(),
                    latest.getAckMode(),
                    latest.getSourceType(),
                    latest.getStatus(),
                    latest.getResultCode(),
                    JsonUtils.toJsonString(
                            logContext.toLogMap()
                    )
            );

            // ========================================================
            // 14. 请求完成日志
            // ========================================================
            log.info(
                    "[LKL网关MQTT业务][publish-service][请求完成]"
                            + "[gatewayMac={}]"
                            + "[childMac={}]"
                            + "[operation={}]"
                            + "[commandDbId={}]"
                            + "[commandNo={}]"
                            + "[protocolCommandId={}]"
                            + "[frameCommandId={}]"
                            + "[status={}]"
                            + "[resultCode={}]"
                            + "[topic={}]"
                            + "[mqttConnected={}]",
                    gatewayMac,
                    f004 == null ? null : f004.childMac,
                    f004 == null
                            ? "NORMAL"
                            : (f004.unbind ? "UNBIND" : "BIND"),
                    latest.getId(),
                    latest.getCommandNo(),
                    latest.getProtocolCommandId(),
                    frame.getCommandId(),
                    latest.getStatus(),
                    latest.getResultCode(),
                    topic,
                    resp.getMqttConnected()
            );

            return success(resp);

        } catch (RuntimeException ex) {

            // 最外层兜底日志。
            // 上面的 submitDynamic catch 虽然已经打印过，
            // 但是 resolveF004 / validateDebugTransport / 查询数据库等异常
            // 都可能发生在 submitDynamic 之前。
            log.error(
                    "[LKL网关MQTT业务][publish-service][请求失败]"
                            + "[rawGatewayMac={}]"
                            + "[gatewayMac={}]"
                            + "[commandId={}]"
                            + "[cmdType={}]"
                            + "[cmdSubType={}]"
                            + "[errorType={}]"
                            + "[error={}]",
                    rawGatewayMac,
                    gatewayMac,
                    reqVO.getCommandId(),
                    reqVO.getCmdTypeHex(),
                    reqVO.getCmdSubTypeHex(),
                    ex.getClass().getSimpleName(),
                    ex.getMessage(),
                    ex
            );

            throw ex;
        }
    }

    private void validateWifiConfigPairRequest(LklGatewayMqttDebugWifiConfigReqVO reqVO, String gatewayMac) {
        if (gatewayMac == null || !gatewayMac.matches("^[0-9A-F]{12}$")) {
            throw new IllegalArgumentException("gatewayMac必须为12位HEX");
        }
        String configuredProductKey = configuredProductKey();
        if (!configuredProductKey.equals(reqVO.getProductKey().trim())) {
            throw new IllegalArgumentException("WiFi组合下发必须与真实业务使用同一个productKey: configured="
                    + configuredProductKey + ", request=" + reqVO.getProductKey());
        }
        int configuredQos = configuredQos();
        if (reqVO.getQos() != null && reqVO.getQos() != configuredQos) {
            throw new IllegalArgumentException("WiFi组合下发QoS必须与真实业务一致: configured="
                    + configuredQos + ", request=" + reqVO.getQos());
        }
        if (Boolean.TRUE.equals(reqVO.getRetained())) {
            throw new IllegalArgumentException("WiFi组合下发必须使用retained=false");
        }

        validateUtf8ProtocolText("WIFI名称", reqVO.getWifiName(), 1, 32);
        validateUtf8ProtocolText("WIFI密码", reqVO.getWifiPassword(), 8, 32);
    }

    private void validateUtf8ProtocolText(String fieldName, String value, int minChars, int maxBytes) {
        if (StrUtil.isBlank(value)) {
            throw new IllegalArgumentException(fieldName + "不能为空");
        }
        if (value.length() < minChars) {
            throw new IllegalArgumentException(fieldName + "长度不能小于" + minChars + "个字符");
        }
        int utf8Bytes = value.getBytes(StandardCharsets.UTF_8).length;
        if (utf8Bytes > maxBytes) {
            throw new IllegalArgumentException(fieldName + "UTF-8长度不能超过" + maxBytes
                    + "B，当前=" + utf8Bytes + "B");
        }
    }

    private LklGatewayMqttDebugPublishReqVO buildWifiConfigChildRequest(
            LklGatewayMqttDebugWifiConfigReqVO source,
            String gatewayMac,
            String batchId,
            String batchStep,
            String cmdSubTypeHex,
            String contentText) {
        LklGatewayMqttDebugPublishReqVO child = new LklGatewayMqttDebugPublishReqVO();
        child.setProductKey(source.getProductKey());
        child.setGatewayMac(gatewayMac);
        child.setCmdTypeHex("F0");
        child.setCmdSubTypeHex(cmdSubTypeHex);
        child.setContentText(contentText);
        child.setQos(source.getQos());
        child.setRetained(false);
        child.setExpireSeconds(source.getExpireSeconds());
        child.setBatchId(batchId);
        child.setBatchStep(batchStep);
        // commandId 故意不复用：两条真实协议帧必须各有独立4B关联ID，便于C3/02一一匹配。
        child.setCommandId(null);
        return child;
    }

    private String safeErrorMessage(Throwable ex) {
        if (ex == null || StrUtil.isBlank(ex.getMessage())) return "未知异常";
        String message = ex.getMessage();
        // 这里只返回异常文本，不拼接请求 content；同时限制长度，避免异常链污染前端。
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    /**
     * 安全获取字符串长度。
     *
     * 调试日志中不直接打印 contentText / contentHex，
     * 避免 WiFi 密码、设备密码等敏感内容进入日志。
     */
    private int lengthOf(String value) {
        return value == null ? 0 : value.length();
    }

    @PermitAll
    @GetMapping("/commands")
    @Operation(summary = "业务：查询当前网关正式下行历史（不要求房间/设备绑定）")
    public CommonResult<List<SelfIotMqttCommandHistoryRespVO>> listDebugCommands(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "cmdType", required = false) String cmdType,
            @RequestParam(value = "cmdSubType", required = false) String cmdSubType,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttCommandsForDebug(
                gatewayMac, cmdType, cmdSubType, limit));
    }

    @PermitAll
    @GetMapping("/events")
    @Operation(summary = "业务：查询当前网关真实上行事件（不要求房间/设备绑定）")
    public CommonResult<List<SelfIotMqttEventRespVO>> listDebugEvents(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "logId", required = false) Long logId,
            @RequestParam(value = "afterId", required = false) Long afterId,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit) {
        return success(selfIotDeviceService.listRecentMqttEventsForDebug(
                gatewayMac, logId, afterId, limit));
    }

    @PermitAll
    @GetMapping("/events/reports")
    @Operation(summary = "业务：查询网关主动上报；严格排除任何已关联下行命令的回复")
    public CommonResult<List<SelfIotMqttEventRespVO>> listDebugDirectReports(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam(value = "afterId", required = false) Long afterId,
            @RequestParam(value = "limit", defaultValue = "50") Integer limit,
            HttpServletResponse response) {
        // 调试台要求始终拿数据库最新主动上报，显式禁止浏览器/反向代理复用旧 GET 响应。
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0L);
        return success(selfIotDeviceService.listRecentMqttReportsForDebug(
                gatewayMac, afterId, limit));
    }

    @PermitAll
    @GetMapping("/events/replies")
    @Operation(summary = "业务：按commandId批量精确补偿设备回复；严格只返回当前commandIds相关回复，兼容F0/04异步logId")
    public CommonResult<List<SelfIotMqttEventRespVO>> listDebugReplies(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("commandIds") String commandIds,
            @RequestParam(value = "limit", defaultValue = "200") Integer limit) {
        List<Long> ids = Arrays.stream(commandIds == null ? new String[0] : commandIds.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> {
                    try {
                        return Long.parseUnsignedLong(value);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("commandIds包含非法uint32值: " + value);
                    }
                })
                .distinct()
                .limit(100)
                .collect(Collectors.toList());
        return success(selfIotDeviceService.listMqttRepliesForDebug(gatewayMac, ids, limit));
    }

    @PermitAll
    @GetMapping("/command-traces")
    @Operation(summary = "业务：按commandId返回一条下发关联的0..N条真实设备回复（不含主动上报）")
    public CommonResult<List<LklGatewayMqttDebugCommandTraceRespVO>> listDebugCommandTraces(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("commandIds") String commandIds,
            @RequestParam(value = "limit", defaultValue = "500") Integer limit) {
        List<Long> ids = Arrays.stream(commandIds == null ? new String[0] : commandIds.split(","))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .map(value -> {
                    try {
                        return Long.parseUnsignedLong(value);
                    } catch (NumberFormatException ex) {
                        throw new IllegalArgumentException("commandIds包含非法uint32值: " + value);
                    }
                })
                .distinct()
                .limit(100)
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return success(new ArrayList<>());
        }

        int safeLimit = limit == null ? 500 : Math.max(1, Math.min(limit, 500));
        List<SelfIotMqttEventRespVO> events = selfIotDeviceService.listMqttRepliesForDebug(
                gatewayMac, ids, safeLimit);
        List<SelfIotMqttCommandHistoryRespVO> commands = selfIotDeviceService.listRecentMqttCommandsForDebug(
                gatewayMac, null, null, 200);

        Set<Long> requested = new HashSet<>(ids);
        Map<Long, SelfIotMqttCommandHistoryRespVO> commandMap = new HashMap<>();
        for (SelfIotMqttCommandHistoryRespVO command : commands) {
            if (command.getProtocolCommandId() != null && requested.contains(command.getProtocolCommandId())) {
                commandMap.putIfAbsent(command.getProtocolCommandId(), command);
            }
        }

        Map<Long, LklGatewayMqttDebugCommandTraceRespVO> traces = new LinkedHashMap<>();
        for (Long id : ids) {
            SelfIotMqttCommandHistoryRespVO command = commandMap.get(id);
            LklGatewayMqttDebugCommandTraceRespVO trace = new LklGatewayMqttDebugCommandTraceRespVO();
            trace.setCommandId(id);
            if (command != null) {
                trace.setCommandNo(command.getCommandNo());
                trace.setCmdType(command.getCmdType());
                trace.setCmdSubType(command.getCmdSubType());
                trace.setCommandName(command.getCommandName());
                trace.setPayloadHex(command.getPayloadHex());
                trace.setStatus(command.getStatus());
                trace.setStatusName(command.getStatusName());
                trace.setSendTime(command.getSendTime());
            }
            traces.put(id, trace);
        }

        for (SelfIotMqttEventRespVO event : events) {
            Long relatedCommandId = event.getMatchedProtocolCommandId();
            if (relatedCommandId == null && event.getLogId() != null && requested.contains(event.getLogId())) {
                relatedCommandId = event.getLogId();
            }
            LklGatewayMqttDebugCommandTraceRespVO trace = traces.get(relatedCommandId);
            if (trace != null) {
                trace.getReports().add(event);
            }
        }

        for (LklGatewayMqttDebugCommandTraceRespVO trace : traces.values()) {
            trace.getReports().sort(Comparator.comparing(
                    SelfIotMqttEventRespVO::getId, Comparator.nullsLast(Long::compareTo)));
            trace.setReplyCount(trace.getReports().size());
            trace.setReportCount(trace.getReports().size()); // 兼容旧前端字段
        }
        return success(new ArrayList<>(traces.values()));
    }

    @PermitAll
    @PostMapping("/publish-event")
    @Operation(summary = "业务：模拟网关发布上行event并返回协议解析结果")
    public CommonResult<LklGatewayMqttDebugPublishEventRespVO> publishEvent(
            @Valid @RequestBody LklGatewayMqttDebugPublishEventReqVO reqVO) throws Exception {
        byte[] protocolPayload = resolveUplinkPayload(reqVO);
        LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseUplink(protocolPayload);
        String gatewayMac = normalizeMac(reqVO.getGatewayMac());
        if (!gatewayMac.equals(frame.getGatewayMac())) {
            throw new IllegalArgumentException("请求gatewayMac与payload内gatewayMac不一致: request="
                    + gatewayMac + ", payload=" + frame.getGatewayMac());
        }

        boolean publishAsHexText = Boolean.TRUE.equals(reqVO.getPublishAsHexText());
        byte[] mqttPayload = publishAsHexText
                ? LklHexUtils.toHex(protocolPayload).getBytes(StandardCharsets.US_ASCII)
                : protocolPayload;
        // 发布前再走一次与真实订阅处理器相同的入口，确保二进制与 ASCII HEX 兼容模式都可解析。
        LklGatewayMqttFrameCodec.parseUplinkPayload(mqttPayload);

        String topic = LklMqttTopicBuilder.event(reqVO.getProductKey(), gatewayMac);
        int qos = reqVO.getQos() == null ? DEFAULT_QOS : reqVO.getQos();
        boolean retained = Boolean.TRUE.equals(reqVO.getRetained());
        if (!lklMqttTemplate.isConnected()) {
            String message = "后台lkl-server的MQTT客户端未READY，无法模拟上行。diagnostics="
                    + lklMqttTemplate.diagnostics();
            log.warn("[LKL网关MQTT业务][模拟上行拒绝][{}]", message);
            return error(500, message);
        }
        try {
            lklMqttTemplate.publish(topic, mqttPayload, qos, retained)
                    .get(PUBLISH_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            Throwable cause = rootCause(ex);
            String message = "后台MQTT发布失败: " + (cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage());
            log.error("[LKL网关MQTT业务][模拟上行发布失败][topic={}, diagnostics={}]",
                    topic, lklMqttTemplate.diagnostics(), cause);
            return error(500, message);
        }

        LklGatewayUplinkContentParser.DecodedContent decoded =
                LklGatewayUplinkContentParser.parse(frame.getCommandType(), frame.getCommandSubType(), frame.getContent());
        LklGatewayMqttDebugPublishEventRespVO resp = new LklGatewayMqttDebugPublishEventRespVO();
        resp.setTopic(topic);
        resp.setPayloadHex(LklHexUtils.toHex(mqttPayload));
        resp.setPayloadBytes(mqttPayload.length);
        resp.setQos(qos);
        resp.setRetained(retained);
        resp.setMqttConnected(lklMqttTemplate.isConnected());
        resp.setProtocolVersion(lklMqttTemplate.protocolVersion() == null
                ? null : lklMqttTemplate.protocolVersion().name());
        resp.setSubscribeByMqttFx(topic);
        resp.setServerSubscribe(LklMqttTopicBuilder.sharedEvent());
        resp.setPayloadEncoding(publishAsHexText ? "ASCII_HEX_TEXT_COMPAT" : "BINARY");
        resp.setProtocolPayloadHex(frame.getRawPayloadHex());
        resp.setProtocolPayloadBytes(frame.getRawPayload().length);
        resp.setUtcSeconds(frame.getUtcSeconds());
        resp.setUtcTime(frame.getUtcInstant() == null ? null : frame.getUtcInstant().toString());
        resp.setLogId(frame.getLogId());
        resp.setLogIdHex(frame.getLogIdHex());
        resp.setLogTypeHex(frame.getCommandTypeHex());
        resp.setLogSubTypeHex(frame.getCommandSubTypeHex());
        resp.setEventName(decoded.getEventName());
        resp.setContentLength(frame.getContentLength());
        resp.setContentHex(frame.getContentHex());
        resp.setDecoded(decoded.getFields());
        resp.setWarnings(decoded.getWarnings());
        if (publishAsHexText) {
            resp.getWarnings().add("本次故意以ASCII HEX文本发布，仅用于验证兼容解析；正式设备应发送原始二进制");
        }

        log.info("[LKL网关MQTT业务][上行发布完成] topic={}, encoding={}, mqttPayloadBytes={}, protocolPayloadHex={}",
                topic, resp.getPayloadEncoding(), mqttPayload.length,
                LklHexUtils.abbreviateHex(protocolPayload, 160));
        return success(resp);
    }

    @PermitAll
    @GetMapping("/subscribe-info")
    @Operation(summary = "业务：查看mqtt.fx订阅/发布Topic与示例Payload")
    public CommonResult<LklGatewayMqttDebugSubscribeInfoRespVO> subscribeInfo(@RequestParam("productKey") String productKey,
                                                                              @RequestParam("gatewayMac") String gatewayMac) {
        String mac = normalizeMac(gatewayMac);
        LklGatewayMqttDebugSubscribeInfoRespVO resp = new LklGatewayMqttDebugSubscribeInfoRespVO();
        resp.setServiceTopic(LklMqttTopicBuilder.service(productKey, mac));
        resp.setEventTopic(LklMqttTopicBuilder.event(productKey, mac));
        String configuredEventSubscription = resolveConfiguredEventSubscription();
        resp.setServerSharedEventTopic(StrUtil.isBlank(configuredEventSubscription)
                ? LklMqttTopicBuilder.sharedEvent() : configuredEventSubscription);
        resp.setServerSharedGroup(resolveSharedGroup(resp.getServerSharedEventTopic()));
        resp.setHeartbeatIntervalSeconds(gatewayHeartbeatProperties.effectiveIntervalSeconds());
        resp.setHeartbeatMissThreshold(gatewayHeartbeatProperties.effectiveMissThreshold());
        resp.setMqttFxGatewaySubscribeTopic(resp.getServiceTopic());
        resp.setMqttFxGatewayPublishTopic(resp.getEventTopic());
        resp.setExampleDownlinkPayloadHex(LklGatewayMqttFrameCodec.payloadHexForDownlink(
                mac, 0x65D46A20L, 0xF0, 0x01,
                "nexloko".getBytes(StandardCharsets.UTF_8)));
        // C1/01 网关5分钟事件包：18字节content，mqtt.fx必须用HEX/Binary模式发送真实byte[]。
        String gatewaySnapshot = mac + "05" + "AABBCCDDEEFF" + "03" + "10" + "01" + "01" + "01";
        resp.setExampleUplinkPayloadHex(LklGatewayMqttFrameCodec.payloadHexForUplink(
                mac, 0x65D46A20L, 1, 0xC1, 0x01, LklHexUtils.fromHex(gatewaySnapshot)));
        return success(resp);
    }

    private String resolveConfiguredEventSubscription() {
        for (int i = 0; i < 16; i++) {
            String value = environment.getProperty("lkl.iot.mqtt5.subscriptions[" + i + "].topic-filter");
            if (StrUtil.isNotBlank(value) && value.contains("/thing/event")) {
                return value.trim();
            }
        }
        return null;
    }

    private String resolveSharedGroup(String topicFilter) {
        if (StrUtil.isBlank(topicFilter) || !topicFilter.startsWith("$share/")) return null;
        String remain = topicFilter.substring("$share/".length());
        int slash = remain.indexOf('/');
        return slash <= 0 ? null : remain.substring(0, slash);
    }


    /**
     * F0/04 调试命令只维护“调试网关 -> 门锁”关系；如果 h_device 已匹配到设备，
     * 则必须确认 device_type=1；如果门锁尚未入库，不因缺少 h_device 记录而阻断。
     * 不要求已绑定酒店/房间，也不检查它在正式业务里是否属于其它网关。MAC 格式、
     * F0/04 7B 格式、槽位范围以及“当前网关不能重复绑定同一门锁”仍属于调试协议/关系层硬约束。
     */
    private F004DebugContext resolveAndPrepareF004(LklGatewayMqttDebugPublishReqVO reqVO, String gatewayMac) {
        if (!"F0".equalsIgnoreCase(StrUtil.trim(reqVO.getCmdTypeHex()))
                || !"04".equalsIgnoreCase(StrUtil.trim(reqVO.getCmdSubTypeHex()))) {
            return null;
        }
        String contentHex = LklHexUtils.toHex(LklHexUtils.fromHex(reqVO.getContentHex()));
        if (contentHex.length() != 14) {
            throw new IllegalArgumentException("F0/04 contentHex必须是7字节：1B槽位/解绑标记 + 6B门锁MAC，实际=" + contentHex);
        }
        int marker = Integer.parseInt(contentHex.substring(0, 2), 16);
        boolean unbind = marker == 0;
        if (!unbind && (marker < 1 || marker > LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS)) {
            throw new IllegalArgumentException("F0/04绑定槽位必须为01~"
                    + String.format("%02X", LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS) + "，实际="
                    + contentHex.substring(0, 2));
        }

        String childMac = normalizeMac(contentHex.substring(2));
        F004DebugContext ctx = new F004DebugContext();
        ctx.childMac = childMac;
        ctx.unbind = unbind;
        if (unbind) {
            // 解绑下行协议本身是 00 + childMac；slot 仅从当前调试关系读取用于页面/诊断，不写入 payload。
            ctx.slotNo = f004DebugRelationService.prepareUnbind(gatewayMac, childMac, reqVO.getCommandId());
        } else {
            ctx.slotNo = marker;
            f004DebugRelationService.prepareBind(gatewayMac, childMac, marker, reqVO.getCommandId());
        }
        return ctx;
    }

    /**
     * 识别 F0/05 单条搜索目标。协议一条命令只能携带一个 slot + 一个从机MAC；
     * “第1...N个从机”必须由调用方拆成 N 条独立命令，而不是把多个MAC拼进一条 content。
     */
    private F005DebugContext resolveF005(LklGatewayMqttDebugPublishReqVO reqVO) {
        String commandType = StrUtil.trim(reqVO.getCmdTypeHex());
        String commandSubType = StrUtil.trim(reqVO.getCmdSubTypeHex());
        String contentHex = reqVO.getContentHex();
        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(
                    LklHexUtils.fromHex(reqVO.getPayloadHex()));
            commandType = frame.getCommandTypeHex();
            commandSubType = frame.getCommandSubTypeHex();
            contentHex = frame.getContentHex();
        }
        String type = commandType == null ? "" : commandType.trim().replace("0x", "")
                .replace("0X", "").toUpperCase();
        String subType = commandSubType == null ? "" : commandSubType.trim().replace("0x", "")
                .replace("0X", "").toUpperCase();
        if (!"F0".equals(type) || !"05".equals(subType)) return null;

        byte[] content = LklHexUtils.fromHex(contentHex == null ? "" : contentHex);
        LklGatewayBleProtocol.validateF005SearchBroadcastContent(content);
        F005DebugContext ctx = new F005DebugContext();
        ctx.slotNo = LklGatewayBleProtocol.f005SearchSlot(content);
        ctx.childMac = LklGatewayBleProtocol.f005SearchMac(content);
        return ctx;
    }

    /**
     * 校验所有已定义“携带目标设备 MAC”的调试报文。
     *
     * <p>当前明确需要门锁身份的协议为：</p>
     * <ul>
     *     <li>F0/04：content = 槽位/解绑标记 + 6B 门锁 MAC；</li>
     *     <li>F3/01：content 前 6B 为目标门锁 MAC，后面是门锁内部透传指令。</li>
     * </ul>
     * <p>F0/05 也是 1B 槽位 + 6B MAC，但它是通用从机广播搜索，协议预留 01~2A，
     * 不能把目标强制限定为门锁；这里只做 7B 与槽位范围校验。</p>
     * <p>完整 payloadHex 也必须经过解析，不能因为使用 Raw 模式绕过类型校验。</p>
     */
    private void validateReferencedDeviceTarget(LklGatewayMqttDebugPublishReqVO reqVO) {
        String commandType = StrUtil.trim(reqVO.getCmdTypeHex());
        String commandSubType = StrUtil.trim(reqVO.getCmdSubTypeHex());
        String contentHex = reqVO.getContentHex();

        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(
                    LklHexUtils.fromHex(reqVO.getPayloadHex()));
            commandType = frame.getCommandTypeHex();
            commandSubType = frame.getCommandSubTypeHex();
            contentHex = frame.getContentHex();
        }

        String type = commandType == null ? "" : commandType.trim().replace("0x", "")
                .replace("0X", "").toUpperCase();
        String subType = commandSubType == null ? "" : commandSubType.trim().replace("0x", "")
                .replace("0X", "").toUpperCase();
        String normalizedContent = contentHex == null ? "" : LklHexUtils.toHex(LklHexUtils.fromHex(contentHex));

        byte[] content = LklHexUtils.fromHex(normalizedContent);

        if ("F0".equals(type) && "05".equals(subType)) {
            // F0/05 = 1B搜索槽位 + 6B从机MAC。目标可能是门锁、微波或后续其它BLE从机，
            // 也可能尚未入库；这里只做协议级校验，绝不能调用 requireLock。
            LklGatewayBleProtocol.validateF005SearchBroadcastContent(content);
            return;
        }

        if ("F3".equals(type) && "01".equals(subType)) {
            LklGatewayBleProtocol.validateBlePassthroughContent(content);
        }

        String childMac = null;
        if ("F0".equals(type) && "04".equals(subType) && normalizedContent.length() >= 14) {
            childMac = normalizeMac(normalizedContent.substring(2, 14));
        } else if ("F3".equals(type) && "01".equals(subType) && normalizedContent.length() >= 12) {
            childMac = normalizeMac(normalizedContent.substring(0, 12));
        }

        if (StrUtil.isNotBlank(childMac)) mqttDebugDeviceIdentityService.requireLock(childMac);
    }

    private static final class F004DebugContext {
        private String childMac;
        private Integer slotNo;
        private boolean unbind;
    }

    private static final class F005DebugContext {
        private String childMac;
        private Integer slotNo;
    }

    /**
     * F1/09 结构化请求的版本管理解析。
     *
     * <p>full payloadHex 模式继续作为底层协议调试逃生口。正常页面仍需要 firmwareId，
     * 用于校验目标网关、固件文件和下载 URL；但 wire contentHex 由测试人员手工输入。
     * 服务端只要求它是合法 1B HEX，不再强制与 version.version 计算值相同。
     * 这样测试阶段可以故意发送错误版本字节，观察网关的容错与回包。</p>
     */
    private GatewayOtaFirmwareDebugService.ResolvedFirmware resolveAndPrepareF109(
            LklGatewayMqttDebugPublishReqVO reqVO, String gatewayMac) {
        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            return null;
        }
        if (!"F1".equalsIgnoreCase(StrUtil.trim(reqVO.getCmdTypeHex()))
                || !"09".equalsIgnoreCase(StrUtil.trim(reqVO.getCmdSubTypeHex()))) {
            return null;
        }

        String requestedContentHex = normalizeF109ManualContentHex(reqVO.getContentHex());

        // firmwareId 仍然是固件文件/兼容性关联键：服务端必须重新读取 version 表并做 URL 可下载校验。
        // resolved.contentHex 初始值是 version.version 计算出的“正确参考值”。
        GatewayOtaFirmwareDebugService.ResolvedFirmware resolved =
                gatewayOtaFirmwareDebugService.resolveForPublishByFirmwareVersion(
                        gatewayMac, reqVO.getFirmwareId());
        String expectedContentHex = resolved.getContentHex();

        reqVO.setContentText(null);
        reqVO.setContentHex(requestedContentHex);
        // 下游命令审计/响应必须记录“实际发出去的值”，不能继续记录参考值。
        resolved.setContentHex(requestedContentHex);

        if (!requestedContentHex.equalsIgnoreCase(expectedContentHex)) {
            log.warn("[LKL网关MQTT业务][F1/09手工版本字节不一致][允许测试下发]"
                            + "[gatewayMac={}, firmwareId={}, firmwareVersion={}, expectedContentHex={}, actualContentHex={}]",
                    gatewayMac, resolved.getFirmware().getId(), resolved.getFirmware().getVersion(),
                    expectedContentHex, requestedContentHex);
        } else {
            log.info("[LKL网关MQTT业务][F1/09手工版本字节校验通过]"
                            + "[gatewayMac={}, firmwareId={}, firmwareVersion={}, contentHex={}, url={}]",
                    gatewayMac, resolved.getFirmware().getId(), resolved.getFirmware().getVersion(),
                    requestedContentHex, resolved.getFirmware().getUrl());
        }
        return resolved;
    }

    private String normalizeF109ManualContentHex(String contentHex) {
        if (StrUtil.isBlank(contentHex)) {
            throw new IllegalArgumentException("F1/09 请手工输入 1B HEX，例如 23");
        }
        String value = StrUtil.trim(contentHex)
                .replace("0x", "")
                .replace("0X", "")
                .replaceAll("\\s+", "")
                .toUpperCase();
        if (!value.matches("^[0-9A-F]{2}$")) {
            throw new IllegalArgumentException("F1/09 contentHex 必须为 1B HEX（2个十六进制字符），例如 23；当前=" + contentHex);
        }
        return value;
    }

    private void validateDebugTransport(LklGatewayMqttDebugPublishReqVO reqVO) {
        if (StrUtil.isNotBlank(reqVO.getCheckPasswordHex()) || StrUtil.isNotBlank(reqVO.getChecksumHex())) {
            throw new IllegalArgumentException("新版下行协议不再接受checkPasswordHex/checksumHex，请删除旧版尾部校验字段");
        }
        String configuredProductKey = configuredProductKey();
        if (!configuredProductKey.equals(reqVO.getProductKey().trim())) {
            throw new IllegalArgumentException("Debug下发必须与真实业务使用同一个productKey: configured="
                    + configuredProductKey + ", request=" + reqVO.getProductKey());
        }
        int configuredQos = configuredQos();
        if (reqVO.getQos() != null && reqVO.getQos() != configuredQos) {
            throw new IllegalArgumentException("Debug下发QoS必须与真实业务一致: configured="
                    + configuredQos + ", request=" + reqVO.getQos());
        }
        if (Boolean.TRUE.equals(reqVO.getRetained())) {
            throw new IllegalArgumentException("Debug下发必须与真实业务一致：retained=false");
        }
    }

    private String configuredProductKey() {
        return StrUtil.blankToDefault(gatewayDispatchProperties.getProductKey(), "GATEWAY_BASIC");
    }

    private int configuredQos() {
        Integer qos = gatewayDispatchProperties.getMqttQos();
        int value = qos == null ? DEFAULT_QOS : qos;
        if (value < 0 || value > 2) throw new IllegalStateException("MQTT QoS配置非法: " + value);
        return value;
    }

    private byte[] resolveUplinkPayload(LklGatewayMqttDebugPublishEventReqVO reqVO) {
        if (StrUtil.isNotBlank(reqVO.getPayloadHex())) {
            byte[] payload = LklHexUtils.fromHex(reqVO.getPayloadHex());
            LklGatewayMqttFrameCodec.parseUplink(payload);
            return payload;
        }
        if (StrUtil.isBlank(reqVO.getLogTypeHex()) || StrUtil.isBlank(reqVO.getLogSubTypeHex())) {
            throw new IllegalArgumentException("payloadHex为空时，logTypeHex和logSubTypeHex不能为空");
        }
        byte[] content;
        if (StrUtil.isNotBlank(reqVO.getContentHex())) {
            content = LklHexUtils.fromHex(reqVO.getContentHex());
        } else if (reqVO.getContentText() != null) {
            content = reqVO.getContentText().getBytes(StandardCharsets.UTF_8);
        } else {
            content = new byte[0];
        }
        long utcSeconds = reqVO.getUtcSeconds() == null
                ? Instant.now().getEpochSecond() : reqVO.getUtcSeconds();
        long logId = reqVO.getLogId() == null ? 1L : reqVO.getLogId();
        return LklGatewayMqttFrameCodec.buildUplinkHex(
                reqVO.getGatewayMac(), utcSeconds, logId,
                reqVO.getLogTypeHex(), reqVO.getLogSubTypeHex(), LklHexUtils.toHex(content));
    }

    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        int guard = 0;
        while (current != null && current.getCause() != null && current.getCause() != current && guard++ < 8) {
            current = current.getCause();
        }
        return current == null ? throwable : current;
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
