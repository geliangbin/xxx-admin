package com.nexloko.lkl.module.hotel.controller.admin.iot;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.controller.admin.internal.LocalProfileApiBridgeAccess;
import com.nexloko.lkl.module.hotel.service.iot.command.FactoryGatewaySessionGuard;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotGatewayDispatchProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import javax.annotation.PostConstruct;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import java.util.*;

/** Local profileapi factory-only bridge: F1/0A only, no generic arbitrary MQTT commands. */
@RestController
@PermitAll
@TenantIgnore
@RequestMapping("/internal/factory-gateway/sync")
public class FactoryGatewaySyncInternalController {
    private static final Logger log = LoggerFactory.getLogger(FactoryGatewaySyncInternalController.class);
    @Resource private Environment environment;
    @Resource private GatewayCommandService commands;
    @Resource private SelfIotCommandMapper mapper;
    @Resource private FactoryGatewaySessionGuard sessionGuard;
    @Resource private SelfIotGatewayDispatchProperties dispatch;
    @Value("${lkl.factory-gateway.enabled:false}") private boolean enabled;
    @Value("${lkl.internal.loopback-port:48080}") private int localPort;

    @PostConstruct
    public void reportFactoryConfig() {
        log.info("[FactoryGatewayBridge][CONFIG] activeProfiles={} enabled={} localPort={} mqttEnabled={} mqttChannel={}",
                Arrays.toString(environment.getActiveProfiles()), enabled, localPort,
                dispatch.getEnabled(), dispatch.getChannel());
    }

    // Fail closed: production is never allowed to use this pre-stock factory channel.
    // The source check is independent of the feature flag. Never trust proxy headers.
    private CommonResult<Map<String, Object>> preflight(HttpServletRequest http) {
        if (!LocalProfileApiBridgeAccess.isLocal(http, localPort)) {
            log.warn("[FactoryGatewayBridge][REJECT] code=FACTORY_BRIDGE_FORBIDDEN remote={} local={} localPort={} expectedPort={}",
                    http == null ? "null" : http.getRemoteAddr(),
                    http == null ? "null" : http.getLocalAddr(),
                    http == null ? -1 : http.getLocalPort(), localPort);
            return CommonResult.error(403, "FACTORY_BRIDGE_FORBIDDEN: 仅允许同机 127.0.0.1 的内部调用");
        }
        if (Arrays.asList(environment.getActiveProfiles()).contains("prod")) {
            log.error("[FactoryGatewayBridge][REJECT] code=FACTORY_BRIDGE_PRODUCTION_FORBIDDEN");
            return CommonResult.error(403, "FACTORY_BRIDGE_PRODUCTION_FORBIDDEN: 生产环境不允许预入库工厂通道");
        }
        if (!enabled) {
            log.warn("[FactoryGatewayBridge][REJECT] code=FACTORY_BRIDGE_DISABLED activeProfiles={}",
                    Arrays.toString(environment.getActiveProfiles()));
            return CommonResult.error(403, "FACTORY_BRIDGE_DISABLED: lkl.factory-gateway.enabled=false，请启动 test,factory-local 并重启 lkl-server");
        }
        if (!Boolean.TRUE.equals(dispatch.getEnabled()) || !"mqtt".equalsIgnoreCase(dispatch.getChannel())) {
            log.warn("[FactoryGatewayBridge][REJECT] code=FACTORY_MQTT_DISPATCH_NOT_READY mqttEnabled={} channel={}",
                    dispatch.getEnabled(), dispatch.getChannel());
            return CommonResult.error(503, "FACTORY_MQTT_DISPATCH_NOT_READY: 后台 MQTT 命令分发未启用");
        }
        return null;
    }
    private String mac(String s){
        String m = s==null?"":s.replace(":","").replace("-","").trim().toUpperCase(Locale.ROOT);
        if (!m.matches("[0-9A-F]{12}"))throw exception(HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_059);
        return m;
    }
    @PostMapping("/start")
    public CommonResult<Map<String,Object>> start(@RequestBody Map<String,Object> body, HttpServletRequest http) {
        CommonResult<Map<String,Object>> denied = preflight(http);
        if (denied != null) return denied;
        String deviceMac=mac(String.valueOf(body.get("gatewayMac")));
        String requestId=String.valueOf(body.get("requestId"));
        if(!requestId.matches("[0-9a-fA-F-]{36}"))throw exception(HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_060);
        if (!sessionGuard.allow(dispatch.getProductKey(), deviceMac)) {
            return CommonResult.error(409, "FACTORY_GATEWAY_SESSION_NOT_READY: 网关未建立有效的认证 MQTT 会话，请检查 iot_device_session");
        }
        GatewayDynamicCommandRequest req=new GatewayDynamicCommandRequest();
        req.setGatewayMac(deviceMac);req.setDeviceMac(deviceMac);
        req.setCommandType("MQTT");req.setCommandName("工厂WiFi网关对时");
        req.setAction("factory_gateway_time_sync");req.setSourceType("DEBUG");
        req.setCmdTypeHex("F1");req.setCmdSubTypeHex("0A");
        req.setExpireSeconds(60);
        req.setBusinessMetadata(Collections.<String,Object>singletonMap("requestId",requestId));
        // GatewayCommandService derives server-validated Beijing wire-time, never trust phone clock.
        GatewayDynamicCommandResult result = commands.submitDynamic(req);
        SelfIotCommandDO c = result == null ? null : result.getPersistedCommand();
        if (c == null || c.getCommandNo() == null || c.getProtocolCommandId() == null) {
            throw exception(HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_061);
        }
        Map<String,Object> r=new LinkedHashMap<>();
        r.put("commandNo",c.getCommandNo());r.put("status","PENDING");
        r.put("protocolCommandId",c.getProtocolCommandId());return CommonResult.success(r);
    }
    @PostMapping("/status")
    public CommonResult<Map<String,Object>> status(@RequestBody Map<String,Object> body,HttpServletRequest http) {
        CommonResult<Map<String,Object>> denied = preflight(http);
        if (denied != null) return denied;
        String requestId = String.valueOf(body.get("requestId"));
        String gatewayMac = mac(String.valueOf(body.get("gatewayMac")));
        String commandNo = String.valueOf(body.get("commandNo"));
        if (!requestId.matches("[0-9a-fA-F-]{36}") || !commandNo.matches("CMD[0-9]{10,30}")) {
            throw exception(HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_062);
        }
        SelfIotCommandDO c=mapper.selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotCommandDO>()
            .eq(SelfIotCommandDO::getCommandNo,commandNo)
            .eq(SelfIotCommandDO::getGatewayMac,gatewayMac)
            .eq(SelfIotCommandDO::getAction,"factory_gateway_time_sync")
            .eq(SelfIotCommandDO::getDeleted,false).last("LIMIT 1"));
        if (c == null || !"DEBUG".equalsIgnoreCase(c.getSourceType())
                || !"STRICT".equalsIgnoreCase(c.getAckMode())
                || c.getPayloadJson() == null || !c.getPayloadJson().contains(requestId)
                || !c.getPayloadJson().contains("\"cmdType\":\"F1\"")
                || !c.getPayloadJson().contains("\"cmdSubType\":\"0A\"")) {
            throw exception(HOTEL_FACTORY_GATEWAY_SYNC_INTERNAL_063);
        }
        String state=Integer.valueOf(2).equals(c.getStatus()) ? "ACK_OK"
                 : Integer.valueOf(3).equals(c.getStatus()) ? "FAILED"
                 : Integer.valueOf(4).equals(c.getStatus()) ? "TIMEOUT" : "PENDING";
        // Even status=2 is never accepted without the expected C2/03 ACK signature.
        if("ACK_OK".equals(state) && !"C2/03".equalsIgnoreCase(c.getResultCode()))state="FAILED";
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("status",state);result.put("commandNo",c.getCommandNo());
        result.put("ackTime",c.getAckTime());result.put("resultCode",c.getResultCode());
        return CommonResult.success(result);
    }
}
