package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.ContentType;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 自有 IoT HTTP 命令下发实现。
 *
 * <p>调用链路：</p>
 * <pre>
 * lkl-admin
 *   -> 内部蓝牙网关控制服务
 *   -> 真实蓝牙网关
 *   -> 门锁/取电开关/门禁等设备
 * </pre>
 *
 * <p>注意：这个类不要加 @Component，也不要加 @ConditionalOnProperty。</p>
 * <p>Bean 由 SelfIotCommandDispatcherConfiguration 统一创建。</p>
 */
@Slf4j
public class HttpSelfIotCommandDispatcher implements SelfIotCommandDispatcher {

    private final SelfIotGatewayDispatchProperties properties;

    public HttpSelfIotCommandDispatcher(SelfIotGatewayDispatchProperties properties) {
        this.properties = properties;
    }

    @Override
    public boolean dispatch(SelfIotCommandDO command) {
        if (command == null) {
            log.warn("[SelfIotHttpDispatcher][dispatch][command为空]");
            return false;
        }

        if (properties == null) {
            log.error("[SelfIotHttpDispatcher][dispatch][properties为空][commandNo={}]", command.getCommandNo());
            return false;
        }

        if (StrUtil.isBlank(properties.getBaseUrl())) {
            log.error("[SelfIotHttpDispatcher][dispatch][baseUrl未配置][commandNo={}]", command.getCommandNo());
            return false;
        }

        if (StrUtil.isBlank(command.getGatewayMac())) {
            log.error("[SelfIotHttpDispatcher][dispatch][gatewayMac为空，不能下发][commandNo={}, deviceMac={}]",
                    command.getCommandNo(), command.getDeviceMac());
            return false;
        }

        String commandPath = StrUtil.blankToDefault(properties.getCommandPath(), "/gateway/command/send");
        if (!commandPath.startsWith("/")) {
            commandPath = "/" + commandPath;
        }

        String url = properties.getBaseUrl().replaceAll("/+$", "") + commandPath;

        Map<String, Object> body = buildRequestBody(command);
        String json = JsonUtils.toJsonString(body);

        if (Boolean.TRUE.equals(properties.getLogBody())) {
            log.info("[SelfIotHttpDispatcher][dispatch][url={}, body={}]", url, json);
        } else {
            log.info("[SelfIotHttpDispatcher][dispatch][url={}, commandNo={}, gatewayMac={}, targetMac={}, action={}]",
                    url,
                    command.getCommandNo(),
                    command.getGatewayMac(),
                    command.getDeviceMac(),
                    command.getAction());
        }

        try (HttpResponse response = HttpRequest.post(url)
                .contentType(ContentType.JSON.getValue())
                .body(json)
                .timeout(resolveTimeout())
                .execute()) {

            boolean ok = response.isOk();

            if (!ok) {
                log.error("[SelfIotHttpDispatcher][dispatch][失败][commandNo={}, status={}, body={}]",
                        command.getCommandNo(),
                        response.getStatus(),
                        response.body());
            }

            return ok;
        } catch (Exception ex) {
            log.error("[SelfIotHttpDispatcher][dispatch][异常][commandNo={}, gatewayMac={}, targetMac={}]",
                    command.getCommandNo(),
                    command.getGatewayMac(),
                    command.getDeviceMac(),
                    ex);
            return false;
        }
    }

    private Map<String, Object> buildRequestBody(SelfIotCommandDO command) {
        Map<String, Object> body = new LinkedHashMap<>();

        body.put("commandNo", command.getCommandNo());
        body.put("storeId", command.getStoreId());
        body.put("roomId", command.getRoomId());
        body.put("bindId", command.getBindId());

        body.put("gatewayDeviceId", command.getGatewayDeviceId());
        body.put("gatewayMac", command.getGatewayMac());

        body.put("targetDeviceId", command.getDeviceId());
        body.put("targetMac", command.getDeviceMac());

        body.put("commandType", command.getCommandType());
        body.put("commandName", command.getCommandName());
        body.put("action", command.getAction());

        body.put("payload", parsePayload(command.getPayloadJson()));
        body.put("expireTime", command.getExpireTime());

        return body;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parsePayload(String payloadJson) {
        if (StrUtil.isBlank(payloadJson)) {
            return Collections.emptyMap();
        }

        try {
            Map<String, Object> payload = JsonUtils.parseObject(payloadJson, Map.class);
            return payload == null ? Collections.emptyMap() : payload;
        } catch (Exception ex) {
            log.warn("[SelfIotHttpDispatcher][parsePayload][payloadJson解析失败，按空对象处理][payloadJson={}]",
                    payloadJson,
                    ex);
            return Collections.emptyMap();
        }
    }

    private int resolveTimeout() {
        Integer readTimeoutMillis = properties.getReadTimeoutMillis();
        if (readTimeoutMillis == null || readTimeoutMillis <= 0) {
            return 10000;
        }
        return readTimeoutMillis;
    }

}
