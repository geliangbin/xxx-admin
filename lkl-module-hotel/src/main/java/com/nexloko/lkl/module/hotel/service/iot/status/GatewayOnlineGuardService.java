package com.nexloko.lkl.module.hotel.service.iot.status;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_MAC_INVALID;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_GATEWAY_OFFLINE;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_PRODUCT_KEY_EMPTY;

/**
 * 网关 MQTT 在线状态守卫。
 *
 * <p>在线状态以 EMQX 上下线事件同步到 {@code iot_device_session} 的结果为准，
 * 不使用 lkl-server 自身 MQTT 连接状态替代设备在线状态。</p>
 *
 * <p>使用原则：</p>
 * <ul>
 *     <li>Controller 在创建命令前做第一次校验，离线时不创建 h_self_iot_command；</li>
 *     <li>Dispatcher 在真正 publish 前再次校验，防止“前置校验通过后、publish 前掉线”的竞态窗口；</li>
 *     <li>查询不到会话时按“不在线”处理，采用 fail-close，避免把控制指令盲发给未知状态网关。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayOnlineGuardService {

    private static final int ONLINE = 1;

    private final IotDeviceSessionMapper iotDeviceSessionMapper;

    /**
     * 查询当前网关在线状态，不抛“离线”异常。
     */
    public GatewayOnlineSnapshot query(String productKey, String gatewayMac) {
        String normalizedProductKey = normalizeProductKey(productKey);
        String normalizedGatewayMac = normalizeMac(gatewayMac);

        IotDeviceSessionDO session =
                iotDeviceSessionMapper.selectByProductKeyAndDeviceMac(normalizedProductKey, normalizedGatewayMac);

        boolean sessionFound = session != null;
        boolean online = sessionFound && Integer.valueOf(ONLINE).equals(session.getOnlineStatus());

        String statusCode;
        String statusMessage;
        if (!sessionFound) {
            statusCode = "SESSION_NOT_FOUND";
            statusMessage = "未找到 EMQX 设备在线会话";
        } else if (online) {
            statusCode = "ONLINE";
            statusMessage = "当前网关在线";
        } else {
            statusCode = "OFFLINE";
            statusMessage = "EMQX 设备会话状态为离线";
        }

        return GatewayOnlineSnapshot.builder()
                .productKey(normalizedProductKey)
                .gatewayMac(normalizedGatewayMac)
                .sessionFound(sessionFound)
                .online(online)
                .onlineStatus(session == null ? null : session.getOnlineStatus())
                .clientId(session == null ? null : session.getClientId())
                .connectedAt(session == null ? null : session.getConnectedAt())
                .disconnectedAt(session == null ? null : session.getDisconnectedAt())
                .lastSeenAt(session == null ? null : session.getLastSeenAt())
                .statusCode(statusCode)
                .statusMessage(statusMessage)
                .build();
    }

    /**
     * 强制要求当前网关在线。
     *
     * <p>离线时抛出系统业务异常码 IOT_GATEWAY_OFFLINE，供统一异常处理器返回给前端。</p>
     */
    public GatewayOnlineSnapshot requireOnline(String productKey, String gatewayMac) {
        GatewayOnlineSnapshot snapshot = query(productKey, gatewayMac);
        if (snapshot.isOnline()) {
            return snapshot;
        }

        log.warn(
                "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                        + "【当前网关】【离线阻断】【禁止下发】"
                        + "[productKey={}]"
                        + "[gatewayMac={}]"
                        + "[sessionFound={}]"
                        + "[onlineStatus={}]"
                        + "[clientId={}]"
                        + "[lastSeenAt={}]"
                        + "[statusCode={}]"
                        + "[statusMessage={}] "
                        + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                snapshot.getProductKey(),
                snapshot.getGatewayMac(),
                snapshot.isSessionFound(),
                snapshot.getOnlineStatus(),
                snapshot.getClientId(),
                snapshot.getLastSeenAt(),
                snapshot.getStatusCode(),
                snapshot.getStatusMessage()
        );

        throw exception(IOT_GATEWAY_OFFLINE, snapshot.getGatewayMac(), snapshot.getStatusMessage());
    }

    private String normalizeProductKey(String productKey) {
        String value = StrUtil.trim(productKey);
        if (StrUtil.isBlank(value)) {
            throw exception(IOT_PRODUCT_KEY_EMPTY);
        }
        return value;
    }

    private String normalizeMac(String mac) {
        String value = mac == null
                ? null
                : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        if (StrUtil.isBlank(value) || !value.matches("^[0-9A-F]{12}$")) {
            throw exception(IOT_DEVICE_MAC_INVALID);
        }
        return value;
    }

    @Data
    @Builder
    public static class GatewayOnlineSnapshot {
        private String productKey;
        private String gatewayMac;
        private boolean sessionFound;
        private boolean online;
        private Integer onlineStatus;
        private String clientId;
        private LocalDateTime connectedAt;
        private LocalDateTime disconnectedAt;
        private LocalDateTime lastSeenAt;
        private String statusCode;
        private String statusMessage;
    }
}
