package com.nexloko.lkl.module.hotel.controller.admin.iot;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttCommandHistoryRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttEventRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayChinaTimeSync;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewaySimulatedUplinkPublishService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugF004RelationService;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugDeviceIdentityService;
import com.nexloko.lkl.module.hotel.service.iot.debug.GatewayOtaFirmwareDebugService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.DownlinkCommandContext;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockAvailability;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockStatus;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockSubmitResp;
import com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockView;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotOtaManager;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.GatewayUplinkTimeResolver;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayOnlineGuardService;
import com.nexloko.lkl.module.hotel.service.iot.status.GatewayHeartbeatProperties;
import com.nexloko.lkl.module.hotel.service.iot.business.GatewayPhysicalBindingService;
import org.springframework.security.access.prepost.PreAuthorize;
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
import java.util.function.Supplier;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.SelfRemoteUnlockErrorCodeConstants.*;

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
 * 复制自调试控制器的通用指令暂保持兼容；但是 /physical-bind、/physical-unbind
 * 已走 GatewayPhysicalBindingService 的 BUSINESS 命令和正式拓扑回执投影，而不是调试关系。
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
    @Resource private GatewaySimulatedUplinkPublishService gatewaySimulatedUplinkPublishService;
    @Resource private com.nexloko.lkl.framework.security.core.service.SecurityFrameworkService securityFrameworkService;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private GatewayPhysicalBindingService physicalBindingService;
    @Resource private com.nexloko.lkl.module.hotel.service.iot.remote.SelfRemoteLockService selfRemoteLockService;

    @Resource private DeviceMapper deviceMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private SelfIotGatewayDispatchProperties gatewayDispatchProperties;
    @Resource private SelfIotDeviceService selfIotDeviceService;
    @Resource private MqttDebugF004RelationService f004DebugRelationService;
    @Resource private MqttDebugDeviceIdentityService mqttDebugDeviceIdentityService;
    @Resource private GatewayOnlineGuardService gatewayOnlineGuardService;
    @Resource private GatewayOtaFirmwareDebugService gatewayOtaFirmwareDebugService;
    @Resource private SelfIotOtaManager selfIotOtaManager;

    /** 房态页批量查询自有/翼数可用设备入口；只返回拥有门店权限的房间。 */
    @GetMapping("/remote-lock/room-availability")
    // 此查询只要求已登录，细粒度门店权限由 Service.requireStore 强制执行。
    // 不能使用 @PermitAll，以免暴露匿名查询入口。
    @PreAuthorize("isAuthenticated()")
    @Operation(summary = "房态查询：远程控制入口可用性")
    public CommonResult<Map<Long, SelfRemoteLockAvailability>> roomRemoteLockAvailability(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "roomIds", required = false) List<Long> roomIds) {
        return remoteUnlockApi("room-availability", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.listRoomAvailability(storeId, roomIds)));
    }

    /** 当前房间仅查询自有网关与已确认且在线的BLE门锁。 */
    @GetMapping("/remote-lock/room-devices")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query') || @ss.hasAnyRoles('store_admin','store_manager')")
    @Operation(summary = "房态查询：自有Wi-Fi网关与门锁")
    public CommonResult<List<SelfRemoteLockView>> roomRemoteLockDevices(
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "roomId", required = false) Long roomId) {
        return remoteUnlockApi("room-devices", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.listRoomDevices(storeId, roomId)));
    }

    /** 正式普通开门：仅后台合法操作者可调用，Service重查实时拓扑和网关连接。 */
    @PostMapping("/remote-lock/open")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    @Operation(summary = "正式业务：F3/01门锁普通开门")
    public CommonResult<SelfRemoteLockSubmitResp> remoteLockOpen(
            @Valid @RequestBody SelfRemoteUnlockReqVO req) {
        return remoteUnlockApi("open", REMOTE_UNLOCK_INTERNAL_ERROR,
                () -> success(selfRemoteLockService.unlock(req.getStoreId(), req.getRoomId(), req.getLockDeviceId(), false)));
    }

    /** 应急权限需单独授权，不得复用普通设备修改权限。 */
    @PostMapping("/remote-lock/emergency-open")
    @PreAuthorize("@ss.hasPermission('iot:device:emergency-open')")
    @Operation(summary = "正式业务：F3/01门锁应急开门（特殊权限）")
    public CommonResult<SelfRemoteLockSubmitResp> remoteLockEmergencyOpen(
            @Valid @RequestBody SelfRemoteUnlockReqVO req) {
        return remoteUnlockApi("emergency-open", REMOTE_UNLOCK_INTERNAL_ERROR,
                () -> success(selfRemoteLockService.unlock(req.getStoreId(), req.getRoomId(), req.getLockDeviceId(), true)));
    }

    /** B0可靠性优先：按业务命令 + 门锁MAC + BLE序号 + 时间窗查询，不用B1伪造成功。 */
    @GetMapping("/remote-lock/status")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    @Operation(summary = "正式业务：查询远程开锁本轮门锁B0执行反馈")
    public CommonResult<SelfRemoteLockStatus> remoteLockStatus(
            @RequestParam(value = "commandNo", required = false) String commandNo) {
        return remoteUnlockApi("status", REMOTE_UNLOCK_QUERY_FAILED,
                () -> success(selfRemoteLockService.status(commandNo)));
    }

    /**
     * 远程开锁API局部兜底：业务异常照原code返回；不可预期异常只记录到后端日志。
     * 不影响其它MQTT调试/绑定/OTA接口的异常处理，也不更改统一 CommonResult 契约。
     */
    private <T> T remoteUnlockApi(String action, ErrorCode fallback, Supplier<T> operation) {
        try {
            return operation.get();
        } catch (ServiceException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            log.error("[remoteUnlockApi][unexpected exception][action={}]", action, ex);
            throw exception(fallback);
        }
    }

    /** 正式业务：绑定操作仅返回待设备回执命令；不触碰调试关系表。 */
    @PostMapping("/physical-bind")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    @Operation(summary = "正式MQTT：网关绑定门锁F0/04（异步确认）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> physicalBind(
            @Valid @RequestBody GatewayPhysicalBindReqVO req) {
        return success(physicalBindingService.bind(req.getGatewayDeviceId(), req.getChildDeviceIds()));
    }

    /** 正式业务：解绑必须收到本轮设备确认才清理已确认拓扑。 */
    @PostMapping("/physical-unbind")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:update','hotel:device:update')")
    @Operation(summary = "正式MQTT：网关解绑门锁F0/04（异步确认）")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> physicalUnbind(
            @Valid @RequestBody GatewayPhysicalBindReqVO req) {
        return success(physicalBindingService.unbind(req.getGatewayDeviceId(), req.getChildDeviceIds()));
    }

    /** 命令回执结果；status=2才是设备确认成功（不能用HTTP 200或MQTT PUBACK替代）。 */
    @GetMapping("/physical-command-status")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    @Operation(summary = "正式MQTT：查询门锁绑定/解绑命令状态")
    public CommonResult<GatewayPhysicalBindingService.CommandStatus> physicalCommandStatus(
            @RequestParam("commandNo") String commandNo) {
        return success(physicalBindingService.status(commandNo));
    }

    /** 正式F004待确认命令（仅展示，不改变任何拓扑）。 */
    @GetMapping("/physical-pending")
    @PreAuthorize("@ss.hasAnyPermissions('iot:device:query','hotel:device:query')")
    @Operation(summary = "正式MQTT：网关未完成绑定/解绑命令")
    public CommonResult<List<GatewayPhysicalBindingService.Submission>> physicalPending(
            @RequestParam("gatewayDeviceId") Long gatewayDeviceId) {
        return success(physicalBindingService.pending(gatewayDeviceId));
    }



    /**
     * 获取服务器权威时间，供页面预览及 F1/0A 北京时间编码对时准备使用。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/server-time}。</p>
     *
     * <ul>
     * <li>返回标准 Unix 毫秒/秒时间戳、UTC ISO、时区信息；只有 F1/0A 设备指令 content 由公共命令服务额外+28800。</li>
     * <li>本方法不下发 F1/0A；真正的对时命令仍从 publishService 进入公共命令服务，由服务端最终生成时间字段。</li>
     * </ul>
     *
     * @return 包含服务器当前时间与时区信息的统一响应
     */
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


    /**
     * 查询后台 lkl-server 自身的 MQTT 客户端连接诊断信息。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/connection-status}。</p>
     *
     * <ul>
     * <li>直接读取 LklMqttTemplate.diagnostics，不发布 MQTT 协议帧。</li>
     * <li>后台客户端连接正常不代表目标网关在线；设备在线状态应使用 gatewayOnlineStatus 单独查询。</li>
     * </ul>
     *
     * @return 后台 MQTT 客户端的诊断字段
     */
    @PermitAll
    @GetMapping("/connection-status")
    @Operation(summary = "业务：查看lkl-server自身MQTT连接状态（不是网关设备在线状态）")
    public CommonResult<Map<String, Object>> connectionStatus() {
        return success(lklMqttTemplate.diagnostics());
    }

    /**
     * 查询指定产品下目标网关的真实 MQTT 在线快照。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/gateway-online-status}。</p>
     *
     * <ul>
     * <li>调用 GatewayOnlineGuardService.query 获取当前网关的连接、最近活动等信息，不执行指令下发。</li>
     * <li>publishService 在真正下发前还会调用 requireOnline，不能用页面先前查询的结果替代即时校验。</li>
     * </ul>
     *
     * @param productKey 目标产品标识，用于定位该产品下的 MQTT 网关
     * @param gatewayMac 目标网关 MAC
     * @return 目标网关在线快照
     */
    @PermitAll
    @GetMapping("/gateway-online-status")
    @Operation(summary = "业务：查询当前目标网关的真实 MQTT 在线状态")
    public CommonResult<GatewayOnlineGuardService.GatewayOnlineSnapshot> gatewayOnlineStatus(
            @RequestParam("productKey") String productKey,
            @RequestParam("gatewayMac") String gatewayMac) {
        return success(gatewayOnlineGuardService.query(productKey, gatewayMac));
    }

    /**
     * 按 MAC 识别网关或门锁身份，为 F0/04、F3/01 等携带设备 MAC 的指令提供输入提示。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/device-identity}。</p>
     *
     * <ul>
     * <li>返回设备类型、产品型号及识别结果；输入阶段的类型不匹配通过结构化结果提示，不把它直接转换成 HTTP 异常。</li>
     * <li>本方法不下发命令；提交命令时仍由 requireGateway、requireLock 等校验再次确认目标类型。</li>
     * </ul>
     *
     * @param mac 待识别的设备 MAC
     * @param expectedType 期望类型，可选；网关/门锁类型约定由身份识别服务解释
     * @return 设备身份、型号及是否接受该输入的识别结果
     */
    @PermitAll
    @GetMapping("/device-identity")
    @Operation(summary = "业务：按 MAC 动态识别网关/门锁及具体产品型号")
    public CommonResult<LklGatewayMqttDebugDeviceIdentityRespVO> deviceIdentity(
            @RequestParam("mac") String mac,
            @RequestParam(value = "expectedType", required = false) String expectedType) {
        // 输入阶段返回结构化识别结果，不把“门锁误填网关”当成 HTTP 异常，方便页面实时渲染明确提示。
        return success(mqttDebugDeviceIdentityService.identify(mac, expectedType));
    }

    /**
     * 为 F1/09 OTA 查询指定硬件型号的参考固件，保留旧版手工型号调用方式。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/ota/firmware-options}。</p>
     *
     * <ul>
     * <li>传入 deviceModel 后由固件服务查询候选版本及兼容信息；仅查询参考记录，不下发 F1/09。</li>
     * <li>当前主查询入口为 listGatewayOtaFirmwareOptionsByGateway，由网关 MAC 自动推导硬件型号。</li>
     * </ul>
     *
     * @param gatewayMac 用于兼容性识别的网关 MAC
     * @param deviceModel 旧版调用方手工传入的硬件型号
     * @return 固件服务返回的参考固件选项
     */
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
     *
     * F1/09 OTA 的当前参考固件主查询入口：按网关 MAC 自动匹配硬件型号。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/ota/firmware-options-by-gateway}。</p>
     *
     * <ul>
     * <li>由当前网关硬件型号查找版本管理候选；选项中的 contentHex 取 version.version 的固件版本编码，通常为 1B HEX。</li>
     * <li>选项只提供参考版本、文件等信息；实际 F1/09 contentHex 仍由下发请求提供并在 resolveAndPrepareF109 中处理。</li>
     * </ul>
     *
     * @param gatewayMac 目标网关 MAC，服务据此读取当前硬件型号
     * @return 该网关对应的固件选项列表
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
     *
     * 保留旧浏览器按 protocol 过滤 F1/09 固件的兼容入口。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/ota/firmware-options-by-protocol}。</p>
     *
     * <ul>
     * <li>protocol 用于候选固件筛选，不等同于当前 F1/09 真正下发的固件版本字节。</li>
     * <li>方法已标记 Deprecated；新调用方使用 listGatewayOtaFirmwareOptionsByGateway，不在此新增另一套下发流程。</li>
     * </ul>
     *
     * @param gatewayMac 当前网关 MAC，用于推导硬件型号
     * @param protocol 旧版调用方提供的协议版本过滤条件
     * @return 按旧协议版本条件筛选后的固件选项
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

    /**
     * F1/09 下发前显式检测选定固件的下载 URL。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/ota/firmware-probe}。</p>
     *
     * <ul>
     * <li>使用 firmwareId 读取版本管理记录，核对网关兼容性并由固件服务发起 HTTP 可下载性探测。</li>
     * <li>这里返回下载预检结果，不发送 OTA 指令，也不把 HTTP 可达等同于设备升级完成。</li>
     * </ul>
     *
     * @param gatewayMac 准备升级的网关 MAC
     * @param firmwareId 版本管理中的目标固件记录 ID
     * @return 固件 URL 可达性、HTTP 状态和探测说明
     */
    @PermitAll
    @GetMapping("/ota/firmware-probe")
    @Operation(summary = "业务：F1/09 下发前检测版本管理固件URL是否真实可下载")
    public CommonResult<LklGatewayOtaFirmwareProbeRespVO> probeGatewayOtaFirmware(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("firmwareId") Long firmwareId) {
        return success(gatewayOtaFirmwareDebugService.probeForDebug(gatewayMac, firmwareId));
    }

    /**
     * 为收到 F1/09 版本字节的网关提供实际固件下载信息。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/ota/manifest}。</p>
     *
     * <ul>
     * <li>F1/09 协议 content 只携带 1B 固件版本，不携带下载 URL；服务按网关 MAC 与 versionHex 查找匹配固件并探测下载地址。</li>
     * <li>返回 URL、MD5、文件大小等清单信息；本接口不再次发布 F1/09，也不确认升级成功。</li>
     * </ul>
     *
     * @param gatewayMac 请求固件清单的网关 MAC
     * @param versionHex F1/09 所携带的目标版本 HEX 字节
     * @return 匹配且可下载的固件清单
     */
    @PermitAll
    @GetMapping("/ota/manifest")
    @Operation(summary = "业务：网关收到F1/09版本字节后获取真实固件URL")
    public CommonResult<LklGatewayOtaManifestRespVO> getGatewayOtaManifest(
            @RequestParam("gatewayMac") String gatewayMac,
            @RequestParam("versionHex") String versionHex) {
        return success(gatewayOtaFirmwareDebugService.manifestForDevice(gatewayMac, versionHex));
    }

    /**
     * 查询当前网关已确认的 F0/04 BLE 直连门锁关系。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/f004/bindings}。</p>
     *
     * <ul>
     * <li>复用 MqttDebugF004RelationService，默认展示独立调试关系；是否合并正式拓扑由该服务配置决定。</li>
     * <li>服务可能规整历史关系记录后再查询；本方法不下发绑定指令，不把待绑定意图当作已确认绑定。</li>
     * </ul>
     *
     * @param gatewayMac 要查看直连门锁关系的网关 MAC
     * @return 当前已确认绑定的门锁、槽位及关系信息
     */
    @PermitAll
    @GetMapping("/f004/bindings")
    @Operation(summary = "业务：查询当前网关 F0/04 门锁测试关系（默认仅独立调试关系）")
    public CommonResult<List<MqttDebugF004RelationService.BindingView>> listF004Bindings(
            @RequestParam("gatewayMac") String gatewayMac) {
        return success(f004DebugRelationService.listCurrentBindings(gatewayMac));
    }

    /**
     * 清空当前网关的 F0/04 调试关系及收敛尚未结束的相关调试命令。
     *
     * <p>接口：{@code POST /admin-api/iot/mqtt-gateway/f004/reset-history}。</p>
     *
     * <ul>
     * <li>必须明确传 confirm=RESET_F004，随后由关系服务执行清理；命令和事件历史流水保留。</li>
     * <li>这里不下发 F0/04 解绑报文，也不等同于硬件端解绑；正式设备、房间绑定及拓扑数据保持原服务语义。</li>
     * </ul>
     *
     * @param gatewayMac 需要清理调试关系的网关 MAC
     * @param confirm 固定确认值 RESET_F004
     * @return 删除关系数、收敛命令数及历史保留说明
     * @throws IllegalArgumentException 未提供指定的确认值时
     */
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

    /**
     * 为 F0/04 绑定或按 MAC 解绑执行提交前的关系预校验。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/f004/precheck}。</p>
     *
     * <ul>
     * <li>operation 为 UNBIND（忽略大小写）时按解绑校验，其余值按绑定处理；不会发送 MQTT 报文。</li>
     * <li>关系、设备入库及其它网关归属等具体检查沿用关系服务及配置；页面预校验不能替代真正下发前的准备检查。</li>
     * </ul>
     *
     * @param gatewayMac 目标网关 MAC
     * @param childMac 目标门锁的真实 MAC
     * @param slotNo 绑定槽位，解绑时可不传，实际槽位由当前关系定位
     * @param operation 操作意图，默认 BIND；UNBIND 表示解绑
     * @return 可用性、原因和建议槽位等预校验信息
     */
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

    /**
     * 执行前端的 F0/01 + F0/02 WiFi 名称与密码组合操作。
     *
     * <p>接口：{@code POST /admin-api/iot/mqtt-gateway/publish-wifi-config}。</p>
     *
     * <ul>
     * <li>先校验网关 MAC、产品、QoS、retained 与文本长度，再生成公共 batchId，按 F0/01 名称、F0/02 密码顺序调用 publishService。</li>
     * <li>组合操作仍是两条独立 0x50 协议帧，各自使用独立 commandId；batchId 仅用于批次审计，不增加固件协议子类型。</li>
     * <li>第一条下发后若第二条失败，返回可识别的部分成功结果；MQTT 已投递帧不能随 HTTP 异常回滚。</li>
     * <li>返回的成功数表示命令提交成功数，不能据此认定设备已经应用 WiFi 配置；应用密码后设备可能切换连接。</li>
     * </ul>
     *
     * @param reqVO 网关与产品参数、wifiName、wifiPassword、QoS 及等待时长
     * @return 两条命令结果、批次号、回复关联 ID 和可能的部分失败信息
     */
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

    /**
     * F0/F1/F2/F3 单条指令的统一下发入口，沿用公共命令持久化与 Dispatcher 链路。
     *
     * <p>对应当前前端指令库的46个单条操作、43个指令号；以下名称来自当前目录，不新增协议约束：</p>
     * <ul>
     * <li>F0/01：配置 WIFI 名称。</li>
     * <li>F0/02：配置 WIFI 密码。</li>
     * <li>F0/03：配置内网服务器 IP:端口。</li>
     * <li>F0/04：配置 1 把或多把 BLE 直连门锁 / 解绑 BLE 直连门锁（00 + MAC）。</li>
     * <li>F0/05：配置搜索第 1...N 个从机广播。</li>
     * <li>F0/06：配置 L2 工作模式。</li>
     * <li>F0/07：配置取电模式。</li>
     * <li>F0/08：配置读卡扇区。</li>
     * <li>F0/09：配置读卡 A 密钥。</li>
     * <li>F0/0A：M1 卡取电标识归零阈值。</li>
     * <li>F0/0B：身份证取电标识归零阈值。</li>
     * <li>F0/0C：门锁取电标识归零阈值。</li>
     * <li>F0/0D：人体存在取电标识归零阈值。</li>
     * <li>F0/0E：欢迎模式廊灯亮阈值。</li>
     * <li>F0/0F：即将断电语音延时。</li>
     * <li>F0/10：L1 真正断电延时。</li>
     * <li>F0/11：配置指示灯模式。</li>
     * <li>F0/12：配置本地取电模式。</li>
     * <li>F0/13：配置累计用电量。</li>
     * <li>F0/14：配置功率阈值。</li>
     * <li>F0/15：配置店标识。</li>
     * <li>F0/16：透传 MESH 配置指令。</li>
     * <li>F0/17：插卡取电场景。</li>
     * <li>F0/18：拔卡断电场景。</li>
     * <li>F0/19：卫浴场景开。</li>
     * <li>F0/1A：卫浴场景关。</li>
     * <li>F1/01：立即取电 / 立即断电 / 立即取电并在 5 分钟后断电。</li>
     * <li>F1/02：当前开始，1 小时后断电。</li>
     * <li>F1/03：立即断电并清空标识。</li>
     * <li>F1/04：立即执行欢迎模式。</li>
     * <li>F1/05：控制 L1 继电器。</li>
     * <li>F1/06：控制 L2 继电器。</li>
     * <li>F1/07：闪烁联网指示灯 3 秒。</li>
     * <li>F1/08：播报语音内容。</li>
     * <li>F1/09：WIFI 固件升级到指定版本。</li>
     * <li>F1/0A：中国区固件对时，4B内容=标准UTC秒+28800。</li>
     * <li>F2/01：请求上传全部 F0 配置。</li>
     * <li>F2/02：请求上传指定配置。</li>
     * <li>F2/03：请求立即上报 5 分钟事件包。</li>
     * <li>F2/10：执行设备重启。</li>
     * <li>F2/11：WIFI 主控恢复出厂设置。</li>
     * <li>F3/01：BLE 透传到门锁。</li>
     * <li>F3/02：串口透传到 MESH。</li>
     * </ul>
     *
     * <p>接口：{@code POST /admin-api/iot/mqtt-gateway/publish-service}。</p>
     *
     * <ul>
     * <li>标准化网关 MAC 后校验传输参数与网关身份；F1/09 固件预检在在线检查前执行，F0/04/F0/05 关系及目标处理在在线检查后执行。</li>
     * <li>F0/04：结构化请求登记绑定/解绑意图；绑定 content=槽位(01~14)+6B门锁MAC，解绑 content=00+真实MAC；此阶段不提前确认关系。</li>
     * <li>F0/04 的 C3/02 是配置接受/回显过程；绑定由 C3/05、C3/06、C5/01 等匹配事件推进，解绑终态沿用真实 MAC 匹配的 C5/02。</li>
     * <li>F0/05：每条命令仅携带一个 01~2A 槽位和一个从机 MAC；多从机由调用方拆成多次提交，不能把多个 MAC 拼入一个 content。</li>
     * <li>F1/09：结构化请求按 firmwareId 做兼容及下载检查，保留合法的手工 1B contentHex，建立 OTA 跟踪；普通等待至少120秒，OTA至少30分钟。</li>
     * <li>OTA 下发不等于升级完成；C2/05 为准备升级，C2/04 为升级成功，C2/06 为无需升级，C2/07 为失败。</li>
     * <li>F1/0A：真正下发的 4B 中国时间编码（UTC秒+28800）由 GatewayCommandService 最终生成/校验；本控制类不以页面旧时间为权威。</li>
     * <li>F2/03 请求立即上报 C1/01 事件包，不是 UTC 对时；F3/01 content 为门锁MAC+内部指令，C4/01 在当前 DEBUG 模式下是独立门锁日志。</li>
     * <li>构造 GatewayDynamicCommandRequest 后调用 submitDynamic，使用其返回的真实帧、持久化命令及最终数据库状态构造响应；HTTP 成功不统一等于设备执行成功。</li>
     * <li>当前业务控制类与测试控制类均保留 SOURCE_DEBUG、现有 VO、调试关系和回执策略；本方法尚未额外引入新的酒店/房间业务关联。</li>
     * <li>完整 payloadHex 模式使用原下游解析链路；不要把列出的指令目录理解为本控制类已为每条指令增加专用业务实现。</li>
     * </ul>
     *
     * @param reqVO 完整 payloadHex，或指令类型/子类型与 contentHex/contentText；同时包含网关、产品及可选固件/批次参数
     * @return 实际下发帧、Topic、commandNo、commandId、状态、ACK 模式和可选 OTA 信息
     * @throws RuntimeException 在线、协议、关系、固件校验或命令提交失败时，保留原异常上抛
     */
    @PreAuthorize("@ss.hasPermission('iot:gateway-command:publish')")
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
                    CommandAckPolicyResolver.SOURCE_BUSINESS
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
                // C2/05 只推进过程；C2/04 是协议定义的升级成功终态，C2/07 为失败，版本上报可补偿确认。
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

    /**
     * 校验 F0/01 + F0/02 组合下发请求的公共参数与文本约束。
     *
     * <ul>
     * <li>标准化后的 gatewayMac 必须为12位 HEX；productKey 和可选 QoS 必须匹配当前下发配置，retained=true 被拒绝。</li>
     * <li>WiFi 名称至少1个 Java 字符、密码至少8个 Java 字符；两者 UTF-8 编码分别不得超过32B，不是仅看字符串长度。</li>
     * </ul>
     *
     * @param reqVO WiFi 组合配置的原始请求
     * @param gatewayMac 调用方已完成格式标准化的网关 MAC
     * @throws IllegalArgumentException MAC、传输参数或 WiFi 文本不满足当前约束时
     */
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

    /**
     * 按 Java 字符串长度及 UTF-8 字节数校验 F0 文本内容。
     *
     * <ul>
     * <li>先拒绝空白文本并检查最小字符串长度，再计算 UTF-8 实际字节数与协议上限比较；中文会占用多个字节。</li>
     * <li>只负责校验，不截断、不修改原文本，异常说明包含字段名及长度，不拼接密码等完整内容。</li>
     * </ul>
     *
     * @param fieldName 用于异常说明的字段名称
     * @param value 待校验文本
     * @param minChars Java 字符串长度的下限
     * @param maxBytes UTF-8 编码后的最大字节数
     * @throws IllegalArgumentException 文本为空、过短或编码后过长时
     */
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

    /**
     * 从 WiFi 组合请求创建 F0/01 或 F0/02 的单条下发请求。
     *
     * <ul>
     * <li>复用产品、网关、QoS 和等待时长，设置 F0 类型、步骤子类型、文本内容以及批次元数据，固定 retained=false。</li>
     * <li>刻意将 commandId 置空，交由公共命令服务分别生成关联 ID，避免名称和密码两帧复用同一 ID。</li>
     * </ul>
     *
     * @param source WiFi 组合请求
     * @param gatewayMac 标准化后的网关 MAC
     * @param batchId 两条命令共同的审计批次号
     * @param batchStep 步骤标识，如 WIFI_NAME 或 WIFI_PASSWORD
     * @param cmdSubTypeHex 01 表示名称，02 表示密码
     * @param contentText 当前步骤的 WiFi 名称或密码文本
     * @return 可交给 publishService 的独立 F0 命令请求
     */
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

    /**
     * 为组合 WiFi 操作的部分失败响应提取有限长度的异常说明。
     *
     * <ul>
     * <li>异常或异常消息为空时返回“未知异常”，其它消息最长保留300个 Java 字符。</li>
     * <li>这里只提取现有异常文本，不主动拼接请求内容；本方法不是通用敏感信息脱敏器。</li>
     * </ul>
     *
     * @param ex 当前步骤的异常，可为空
     * @return 长度受限的异常说明
     */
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
     *
     * 获取文本长度，供指令元数据日志使用而不直接打印配置内容。
     *
     * <ul>
     * <li>null 返回0，其余返回 Java 字符串长度；这里的数值不代表协议内容的 UTF-8 字节数。</li>
     * </ul>
     *
     * @param value 需要记录长度的文本，可为空
     * @return Java 字符串长度或0
     */
    private int lengthOf(String value) {
        return value == null ? 0 : value.length();
    }

    /**
     * 按网关及可选 F0/F1/F2/F3 指令签名查询现有下行历史。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/commands}。</p>
     *
     * <ul>
     * <li>委托 listRecentMqttCommandsForDebug，沿用调试查询范围、底层命令类型筛选和 limit 限制。</li>
     * <li>查询已保存的命令，不重新下发；返回的协议 commandId 与数据库主键、commandNo 不是同一字段。</li>
     * </ul>
     *
     * @param gatewayMac 目标网关 MAC
     * @param cmdType 可选指令类型，如 F0
     * @param cmdSubType 可选指令子类型，如 05
     * @param limit 请求记录数，默认50，实际范围由查询服务限制
     * @return 该查询服务筛选后的近期下行历史
     */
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

    /**
     * 查询后台真实消费并落库的 0x51 上行事件。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/events}。</p>
     *
     * <ul>
     * <li>可查看 C1 心跳、C2 系统响应、C3 配置/搜索结果、C4 门锁日志、C5 BLE 关系事件等已经保存的上行记录。</li>
     * <li>logId 是设备上行协议日志 ID；afterId 是数据库事件主键游标。这里查询历史，不创建 MQTT 订阅或模拟设备上报。</li>
     * </ul>
     *
     * @param gatewayMac 要查询的网关 MAC
     * @param logId 可选上行协议日志 ID 过滤条件
     * @param afterId 可选数据库事件 ID，获取 ID 大于它的增量记录
     * @param limit 请求记录数，默认50，沿用 Service 的范围限制
     * @return 符合网关、日志 ID 及游标条件的上行事件
     */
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

    /**
     * 查询网关主动上报与当前独立门锁日志流，供页面增量展示。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/events/reports}。</p>
     *
     * <ul>
     * <li>显式设置禁止缓存响应头，再从数据库按 afterId 读取较新的事件，避免浏览器/代理复用旧 GET 结果。</li>
     * <li>普通事件排除已匹配下行的命令回复；当前 Service 对 C4/01 门锁日志按 MAC 独立展示，兼容历史匹配字段。</li>
     * <li>F2/03 触发的 C1/01 与周期心跳是否归入主动上报，沿用现有命令匹配和事件分类结果，不在此补发心跳 ACK。</li>
     * </ul>
     *
     * @param gatewayMac 目标网关 MAC
     * @param afterId 数据库事件主键增量游标，可为空
     * @param limit 请求记录数，默认50
     * @param response 用于写入 Cache-Control、Pragma 和 Expires 响应头
     * @return 查询服务最终分类为 DEVICE_REPORT 的事件
     */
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

    /**
     * 按当前 commandIds 精确查询对应指令回复，补偿页面未及时看到的异步回包。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/events/replies}。</p>
     *
     * <ul>
     * <li>解析逗号分隔 ID，去空、去重并最多保留100个；这里使用 parseUnsignedLong，未单独增加协议 uint32 上限校验。</li>
     * <li>服务同时利用协议 ID 和 matchedCommandNo 关联 F0/04、F0/05 等异步结果，不要求所有上行 logId 都回显下发 commandId。</li>
     * <li>只返回与请求 ID 相关且分类为 COMMAND_RESPONSE 的记录；同网关其它历史回复、主动上报及独立 C4/01 日志不能据此混入本轮回复。</li>
     * </ul>
     *
     * @param gatewayMac 命令所属网关 MAC
     * @param commandIds 当前操作的协议关联 ID，以逗号分隔；不是数据库主键列表
     * @param limit 请求回复数，默认200，实际上限沿用 Service
     * @return 当前 commandIds 对应的真实命令回复
     * @throws IllegalArgumentException commandIds 中存在无法按无符号 long 解析的值时
     */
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

    /**
     * 将每个当前 commandId 组织成一条下发及其0到多条回复的追踪结果。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/command-traces}。</p>
     *
     * <ul>
     * <li>解析、去重并限制最多100个 ID；回复查询最多500条，命令明细从当前最近最多200条历史候选中补齐。</li>
     * <li>优先使用 matchedProtocolCommandId 归属，必要时回退到请求中已有的 logId；按事件数据库 ID 排序，保留过程与终态等多条回复。</li>
     * <li>找不到历史命令明细时仍返回该 ID 的追踪占位；命令历史覆盖范围沿用 Service 筛选规则，不保证任意久远命令都能补齐。</li>
     * <li>replyCount 和兼容旧前端的 reportCount 都记录该追踪包含的回复数，不把它们解释成独立主动上报数量。</li>
     * </ul>
     *
     * @param gatewayMac 目标网关 MAC
     * @param commandIds 待追踪的协议关联 ID，以逗号分隔
     * @param limit 回复候选条数，默认500，本方法限制到1~500
     * @return 按请求 ID 顺序组织的下发与多条回复追踪结果
     * @throws IllegalArgumentException commandIds 包含非法无符号 long 文本时
     */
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

    /**
     * 模拟设备向 thing/event 发布 0x51 上行帧，用于核对解析和既有消费链路。
     *
     * <p>接口：{@code POST /admin-api/iot/mqtt-gateway/publish-event}。</p>
     *
     * <ul>
     * <li>先构造或解析上行帧，核对请求网关 MAC 与帧内 MAC，再选择原始二进制或兼容 ASCII HEX 文本发布。</li>
     * <li>后台 MQTT 客户端未 READY 或发布异常时返回原错误结果；发布成功后返回协议解析字段，不代表订阅端已完成全部业务落库。</li>
     * <li>这是实际向 Broker 发布 event 的模拟入口；被当前消费链路接收后可能触发事件保存、状态或回执处理，不能当作纯本地解析。</li>
     * </ul>
     *
     * @param reqVO 完整上行 HEX，或 UTC/logId/日志类型/子类型/内容，以及可选 ASCII HEX 模拟发布参数
     * @return MQTT 发布结果和已解析的上行协议字段
     * @throws Exception 签名保留原有异常声明，解析与参数错误按原实现传播
     */
    @PreAuthorize("@ss.hasPermission('iot:gateway-debug:simulate')")
    @PostMapping("/publish-event")
    @Operation(summary = "业务：模拟网关发布上行event并返回协议解析结果")
    public CommonResult<LklGatewayMqttDebugPublishEventRespVO> publishEvent(
            @Valid @RequestBody LklGatewayMqttDebugPublishEventReqVO reqVO) throws Exception {
        String simulationMode = "BUSINESS_FLOW".equalsIgnoreCase(reqVO.getSimulationMode())
                ? "BUSINESS_FLOW" : "OBSERVE_ONLY";
        if ("BUSINESS_FLOW".equals(simulationMode)) {
            if (!securityFrameworkService.hasPermission("iot:gateway-debug:simulate-business")) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "当前账号没有进入真实业务链路的模拟调试权限");
            }
            if (Boolean.TRUE.equals(reqVO.getRetained()) || (reqVO.getQos() != null && reqVO.getQos() == 0)) {
                throw new IllegalArgumentException("BUSINESS_FLOW模式禁止Retained且要求QoS 1或2，避免重复模拟消息污染真实业务");
            }
        }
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
        String simulationIngestId;
        try {
            simulationIngestId = gatewaySimulatedUplinkPublishService.publish(
                    topic, mqttPayload, frame, qos, retained, PUBLISH_TIMEOUT_SECONDS, simulationMode);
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
        GatewayUplinkTimeResolver.ResolvedTime resolvedTime = GatewayUplinkTimeResolver.resolve(
                frame.getUtcSeconds(), frame.getCommandType(), frame.getCommandSubType(), decoded.getFields());
        resp.setWireSeconds(resolvedTime.getWireSeconds());
        resp.setTimeEncoding(resolvedTime.getTimeEncoding());
        resp.setUtcSeconds(resolvedTime.getUtcSeconds());
        resp.setUtcTime(resolvedTime.getUtcTime());
        resp.setChinaTime(resolvedTime.getChinaTime());
        resp.setLogId(frame.getLogId());
        resp.setLogIdHex(frame.getLogIdHex());
        resp.setLogTypeHex(frame.getCommandTypeHex());
        resp.setLogSubTypeHex(frame.getCommandSubTypeHex());
        resp.setEventName(decoded.getEventName());
        resp.setContentLength(frame.getContentLength());
        resp.setContentHex(frame.getContentHex());
        resp.setDecoded(decoded.getFields());
        resp.setWarnings(decoded.getWarnings());
        resp.setSimulationMode(simulationMode);
        resp.setSimulationIngestId(simulationIngestId);
        if (publishAsHexText) {
            resp.getWarnings().add("本次故意以ASCII HEX文本发布，仅用于验证兼容解析；正式设备应发送原始二进制");
        }

        log.info("[LKL网关MQTT业务][上行发布完成] topic={}, encoding={}, mqttPayloadBytes={}, protocolPayloadHex={}",
                topic, resp.getPayloadEncoding(), mqttPayload.length,
                LklHexUtils.abbreviateHex(protocolPayload, 160));
        return success(resp);
    }

    /**
     * 返回网关 service/event Topic、后台订阅信息及 F0/01、C1/01 示例帧。
     *
     * <p>接口：{@code GET /admin-api/iot/mqtt-gateway/subscribe-info}。</p>
     *
     * <ul>
     * <li>设备订阅 thing/service、发布 thing/event；后台优先展示配置中首个事件订阅，否则回退默认共享事件主题。</li>
     * <li>返回的 C1/01 示例是18B事件快照内容；同时返回有效心跳周期与丢失周期数，便于核对当前运行配置。</li>
     * <li>方法只生成查看信息和示例 payload，不实际订阅、发布，也不修改心跳配置。</li>
     * </ul>
     *
     * @param productKey 用于构建设备 Topic 的产品标识
     * @param gatewayMac 用于构建 Topic 和示例帧的网关 MAC
     * @return Topic、共享组、心跳参数和协议示例
     */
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
                mac, GatewayChinaTimeSync.toWireSeconds(0x65D46A20L), 1, 0xC1, 0x01,
                LklHexUtils.fromHex(gatewaySnapshot)));
        return success(resp);
    }

    /**
     * 查找当前 MQTT5 配置中的首个事件订阅过滤器。
     *
     * <ul>
     * <li>按 subscriptions[0] 到 subscriptions[15] 顺序读取环境配置，返回第一个非空且包含 /thing/event 的值。</li>
     * <li>本方法不创建订阅，也不检验完整 MQTT 过滤器语法；找不到时返回 null，供 subscribeInfo 使用默认主题。</li>
     * </ul>
     *
     * @return 首个匹配的事件订阅过滤器，未找到则为 null
     */
    private String resolveConfiguredEventSubscription() {
        for (int i = 0; i < 16; i++) {
            String value = environment.getProperty("lkl.iot.mqtt5.subscriptions[" + i + "].topic-filter");
            if (StrUtil.isNotBlank(value) && value.contains("/thing/event")) {
                return value.trim();
            }
        }
        return null;
    }

    /**
     * 从事件订阅过滤器中提取 MQTT 共享订阅组名称。
     *
     * <ul>
     * <li>仅处理以 $share/ 开头并含后续主题分隔符的字符串；如 $share/lkl-prod/sys/+/+/thing/event 提取 lkl-prod。</li>
     * <li>普通订阅或不完整字符串返回 null；不改变订阅组，也不建立新的 MQTT 会话。</li>
     * </ul>
     *
     * @param topicFilter 待解析的订阅过滤器
     * @return 共享组名称，普通订阅或不完整结构返回 null
     */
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
     *
     * 识别结构化 F0/04 请求，并登记当前网关与门锁的绑定/解绑操作意图。
     *
     * <ul>
     * <li>本方法只检查请求中的 cmdTypeHex/cmdSubTypeHex，不从完整 payloadHex 推导 F0/04 关系上下文；非结构化 F0/04 返回 null。</li>
     * <li>content 必须为7B，第一字节00表示按真实 MAC 解绑，01~14表示绑定槽位；后6B是目标门锁 MAC。</li>
     * <li>prepareBind/prepareUnbind 只准备意图；成功关系由后续匹配的设备业务回执确认。解绑上下文槽位来自当前关系，不写回下行 payload。</li>
     * </ul>
     *
     * @param reqVO 包含 F0/04 指令字段、7B contentHex 及可选 commandId 的请求
     * @param gatewayMac 标准化后的目标网关 MAC
     * @return 门锁 MAC、槽位和解绑标记；不匹配该结构化指令时为 null
     * @throws IllegalArgumentException 内容长度、槽位或关系准备校验失败时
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
     *
     * 从结构化请求或完整下行帧识别 F0/05 的单个从机搜索目标。
     *
     * <ul>
     * <li>完整 payloadHex 优先，由协议解析器读取类型、子类型和内容；随后统一校验 content=1B槽位+6B从机MAC。</li>
     * <li>槽位仅允许01~2A，不要求从机必须是门锁；多个搜索目标需调用方逐条下发，返回值只描述当前一条命令。</li>
     * </ul>
     *
     * @param reqVO F0/05 的结构化参数或完整 payloadHex
     * @return 搜索槽位和从机 MAC；不是 F0/05 时为 null
     * @throws IllegalArgumentException 下行帧或 F0/05 内容、槽位不合法时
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
     *
     * 校验带目标 MAC 的 F0/04、F0/05、F3/01 请求，完整帧模式也执行类型识别。
     *
     * <ul>
     * <li>F0/05 校验7B搜索内容和01~2A槽位后直接返回，不把从机类型强制限定为门锁。</li>
     * <li>F3/01 校验6B门锁MAC加完整内部指令的透传结构；F0/04 和 F3/01 提取到目标 MAC 后调用 requireLock。</li>
     * <li>完整 payloadHex 优先解析，以免 Raw 模式绕过类型检查；具体设备是否入库及可识别行为沿用身份识别服务。</li>
     * </ul>
     *
     * @param reqVO 含设备 MAC 的配置、搜索或透传请求
     * @throws IllegalArgumentException 协议结构或目标设备身份不满足原有校验时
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
     *
     * 处理结构化 F1/09 OTA 的参考固件与实际下发版本字节。
     *
     * <ul>
     * <li>完整 payloadHex 模式及非 F1/09 指令直接返回 null，不进入此固件 ID 预检分支。</li>
     * <li>先校验手工 contentHex 是合法1B HEX，再按 firmwareId 重新读取固件、校验当前网关兼容性和下载 URL。</li>
     * <li>将 reqVO.contentText 清空，把规范化的实际版本字节写回请求与 ResolvedFirmware；与参考版本不一致时只告警，保留当前异常值测试语义。</li>
     * <li>返回值用于后续命令审计、响应和 OTA 跟踪；此方法本身不发布 F1/09，也不确认设备升级完成。</li>
     * </ul>
     *
     * @param reqVO 包含 F1/09、firmwareId 和手工 contentHex 的请求，会规范化其内容字段
     * @param gatewayMac 标准化后的目标网关 MAC
     * @return 参考固件和实际1B下发字节；不进入该结构化流程时为 null
     * @throws IllegalArgumentException 版本字节、固件记录、兼容性或下载检查失败时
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

    /**
     * 将 F1/09 手工固件版本内容规范化为单字节 HEX。
     *
     * <ul>
     * <li>移除0x/0X前缀与空白，转为大写，再要求恰好两个十六进制字符，例如23。</li>
     * <li>这里只检查字节格式，不计算固件版本，也不强制与版本管理的参考字节相同。</li>
     * </ul>
     *
     * @param contentHex 用户提供的 F1/09 版本字节文本
     * @return 规范化后的两位大写 HEX
     * @throws IllegalArgumentException 内容为空或不是合法1B HEX时
     */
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

    /**
     * 校验所有单条下发请求的共享传输约束。
     *
     * <ul>
     * <li>新版0x50帧不接受旧 checkPasswordHex/checksumHex 尾部字段；productKey、可选 QoS 必须匹配当前下发配置。</li>
     * <li>retained=true 被拒绝，避免历史控制命令在设备重连时重放；这里保留原命名，并未为业务入口另建传输配置。</li>
     * </ul>
     *
     * @param reqVO 单条协议下发请求
     * @throws IllegalArgumentException 旧尾部字段、产品、QoS 或 retained 与原配置要求不符时
     */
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

    /**
     * 取得统一下行 service Topic 使用的产品标识。
     *
     * <ul>
     * <li>优先使用 SelfIotGatewayDispatchProperties.productKey，为空时回退 GATEWAY_BASIC；供请求校验及实际 Topic 构造共同使用。</li>
     * </ul>
     *
     * @return 当前配置或默认的产品标识
     */
    private String configuredProductKey() {
        return StrUtil.blankToDefault(gatewayDispatchProperties.getProductKey(), "GATEWAY_BASIC");
    }

    /**
     * 取得统一下行发布使用的 QoS 并校验 MQTT 合法范围。
     *
     * <ul>
     * <li>未配置时回退 DEFAULT_QOS=1；允许配置0、1或2，这里只检查范围，不额外强制业务 QoS1。</li>
     * </ul>
     *
     * @return 0~2范围内的当前下发 QoS
     * @throws IllegalStateException 配置 QoS 不在0~2范围时
     */
    private int configuredQos() {
        Integer qos = gatewayDispatchProperties.getMqttQos();
        int value = qos == null ? DEFAULT_QOS : qos;
        if (value < 0 || value > 2) throw new IllegalStateException("MQTT QoS配置非法: " + value);
        return value;
    }

    /**
     * 为 publishEvent 模拟入口取得合法的0x51上行协议内容。
     *
     * <ul>
     * <li>完整 payloadHex 非空时优先解析并返回原始二进制；否则要求 logTypeHex/logSubTypeHex，并按 HEX内容、UTF-8文本、空内容顺序构造。</li>
     * <li>未传 UTC 时使用当前服务器 UTC 秒，未传 logId 时使用模拟默认值1；该 logId 不自动代表某条下发 commandId。</li>
     * <li>只生成/校验字节数组，尚未向 MQTT 发布；ASCII HEX 兼容发布的外层编码由 publishEvent 决定。</li>
     * </ul>
     *
     * @param reqVO 完整上行帧或上行时间、日志 ID、类型、子类型和内容字段
     * @return 经解析校验或构造得到的0x51协议字节数组
     * @throws IllegalArgumentException 上行帧或日志类型等必要字段不合法时
     */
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
        // 调试接口的utcSeconds仍表示真实Unix UTC；组装0x51帧头前按中国协议+8编码。
        long wireSeconds = GatewayChinaTimeSync.toWireSeconds(utcSeconds);
        return LklGatewayMqttFrameCodec.buildUplinkHex(
                reqVO.getGatewayMac(), wireSeconds, logId,
                reqVO.getLogTypeHex(), reqVO.getLogSubTypeHex(), LklHexUtils.toHex(content));
    }

    /**
     * 从 MQTT 模拟发布异常中提取更接近底层的原因。
     *
     * <ul>
     * <li>最多沿 cause 链前进8层，并避免直接自引用循环；用于发布错误提示和诊断日志，不改变异常处理结果。</li>
     * </ul>
     *
     * @param throwable 可能包裹 MQTT 发布失败原因的异常，可为空
     * @return 有限层级内最深原因，输入为空时为 null
     */
    private Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        int guard = 0;
        while (current != null && current.getCause() != null && current.getCause() != current && guard++ < 8) {
            current = current.getCause();
        }
        return current == null ? throwable : current;
    }

    /**
     * 统一网关、门锁或从机 MAC 的文本表现形式。
     *
     * <ul>
     * <li>去掉首尾空白、冒号、连字符及普通空格，并转为大写；例如带分隔符 MAC 变为12位紧凑文本。</li>
     * <li>null 保持 null；本方法仅做格式标准化，不检查长度和 HEX 合法性，后续校验仍由调用路径执行。</li>
     * </ul>
     *
     * @param mac 待标准化的 MAC 文本，可为空
     * @return 无常用分隔符的大写 MAC 文本，或 null
     */
    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
