package com.nexloko.lkl.module.hotel.service.iot.status;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_MAC_INVALID;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_GATEWAY_NOT_IN_STOCK;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_GATEWAY_OFFLINE;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_PRODUCT_KEY_EMPTY;

/**
 * 网关 MQTT 在线状态守卫。
 *
 * <p>可用性判断分两层：先以 {@code h_device} 判断网关是否已入库/存在，
 * 再以 {@code iot_device_session} 的融合结果判断是否在线：EMQX connected/disconnected 提供
 * 传输层即时事件，C1/01 心跳提供应用层存活证据与连续 3 周期超时兜底。
 * 不使用 lkl-server 自身 MQTT 连接状态替代设备在线状态。</p>
 *
 * <p>使用原则：</p>
 * <ul>
 *     <li>Controller 在创建命令前做第一次校验：未入库或离线都不创建 h_self_iot_command；</li>
 *     <li>Dispatcher 在真正 publish 前再次校验，防止“前置校验通过后、publish 前掉线”的竞态窗口；</li>
 *     <li>查询不到会话时按“不在线”处理，采用 fail-close，避免把控制指令盲发给未知状态网关。</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayOnlineGuardService {

    private static final int ONLINE = 1;

    private final DeviceMapper deviceMapper;
    private final IotDeviceSessionMapper iotDeviceSessionMapper;

    /**
     * 查询当前网关“是否已入库 + 是否在线”的统一状态，不抛业务异常。
     */
    public GatewayOnlineSnapshot query(String productKey, String gatewayMac) {
        String normalizedProductKey = normalizeProductKey(productKey);
        String normalizedGatewayMac = normalizeMac(gatewayMac);

        // 第一道判断必须是“后台设备库是否存在”。测试台只要输入一个完整 MAC，
        // 就先以 h_device 为事实源确认已入库；不存在时不再把“查不到会话”误提示成普通离线。
        DeviceDO device = deviceMapper.selectByDeviceMac(normalizedGatewayMac);
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            return GatewayOnlineSnapshot.builder()
                    .productKey(normalizedProductKey)
                    .gatewayMac(normalizedGatewayMac)
                    .deviceFound(false)
                    .sessionFound(false)
                    .online(false)
                    .statusCode("GATEWAY_NOT_FOUND")
                    .statusMessage("后台设备库中不存在该网关，请先完成设备入库")
                    .build();
        }

        // 在线状态只能对网关有意义。这里必须先校验 device_type，
        // 否则把门锁 MAC 填入“当前网关”输入框时，后续查不到网关会话，
        // 页面就会错误地显示“当前网关不在线”。
        if (!DeviceTypeEnum.GATEWAY.getType().equals(device.getDeviceType())) {
            return GatewayOnlineSnapshot.builder()
                    .productKey(normalizedProductKey)
                    .gatewayMac(normalizedGatewayMac)
                    .deviceFound(true)
                    .deviceId(device.getId())
                    .sessionFound(false)
                    .online(false)
                    .statusCode("DEVICE_NOT_GATEWAY")
                    .statusMessage("当前设备不是网关（云端匹配为"
                            + DeviceTypeEnum.ofType(device.getDeviceType()).getName()
                            + "），请重新输入正确的网关 MAC")
                    .build();
        }

        IotDeviceSessionDO session =
                iotDeviceSessionMapper.selectByProductKeyAndDeviceMac(normalizedProductKey, normalizedGatewayMac);

        boolean sessionFound = session != null;
        boolean heartbeatExpired = sessionFound && session.getHeartbeatDeadlineAt() != null
                && !session.getHeartbeatDeadlineAt().isAfter(LocalDateTime.now());
        boolean online = sessionFound && Integer.valueOf(ONLINE).equals(session.getOnlineStatus())
                && !heartbeatExpired;

        String statusCode;
        String statusMessage;
        if (!sessionFound) {
            statusCode = "SESSION_NOT_FOUND";
            statusMessage = "网关已入库，但未找到 MQTT/心跳在线会话";
        } else if (heartbeatExpired) {
            statusCode = "HEARTBEAT_EXPIRED";
            statusMessage = "网关心跳截止时间已过，禁止下发开锁指令";
        } else if (online) {
            statusCode = "ONLINE";
            statusMessage = "当前网关已入库且在线";
        } else {
            statusCode = "OFFLINE";
            statusMessage = "网关已入库，但当前不在线";
        }

        return GatewayOnlineSnapshot.builder()
                .productKey(normalizedProductKey)
                .gatewayMac(normalizedGatewayMac)
                .deviceFound(true)
                .deviceId(device.getId())
                .sessionFound(sessionFound)
                .online(online)
                .onlineStatus(session == null ? null : session.getOnlineStatus())
                .clientId(session == null ? null : session.getClientId())
                .connectedAt(session == null ? null : session.getConnectedAt())
                .disconnectedAt(session == null ? null : session.getDisconnectedAt())
                .lastSeenAt(session == null ? null : session.getLastSeenAt())
                .heartbeatLastSeenAt(session == null ? null : session.getHeartbeatLastSeenAt())
                .heartbeatDeadlineAt(session == null ? null : session.getHeartbeatDeadlineAt())
                .onlineSource(session == null ? null : session.getOnlineSource())
                .statusCode(statusCode)
                .statusMessage(statusMessage)
                .build();
    }

    /**
     * 强制要求当前网关“已入库且在线”。
     *
     * <p>未入库时抛 IOT_GATEWAY_NOT_IN_STOCK；已入库但离线时抛 IOT_GATEWAY_OFFLINE。</p>
     */
    public GatewayOnlineSnapshot requireOnline(String productKey, String gatewayMac) {
        GatewayOnlineSnapshot snapshot = query(productKey, gatewayMac);
        if (!snapshot.isDeviceFound()) {
            log.warn(
                    "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!! "
                            + "【当前网关】【入库校验失败】【禁止下发】"
                            + "[productKey={}]"
                            + "[gatewayMac={}]"
                            + "[statusCode={}]"
                            + "[statusMessage={}] "
                            + "!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!!",
                    snapshot.getProductKey(),
                    snapshot.getGatewayMac(),
                    snapshot.getStatusCode(),
                    snapshot.getStatusMessage()
            );
            throw exception(IOT_GATEWAY_NOT_IN_STOCK, snapshot.getGatewayMac());
        }
        if ("DEVICE_NOT_GATEWAY".equals(snapshot.getStatusCode())) {
            log.warn("[网关在线校验][类型错误][禁止下发][gatewayMac={}, statusMessage={}]",
                    snapshot.getGatewayMac(), snapshot.getStatusMessage());
            throw exception(HOTEL_GATEWAY_ONLINE_GUARD_237, snapshot.getStatusMessage());
        }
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
        /** h_device 中是否存在该网关。 */
        private boolean deviceFound;
        /** h_device.id，未入库时为空。 */
        private Long deviceId;
        private boolean sessionFound;
        private boolean online;
        private Integer onlineStatus;
        private String clientId;
        private LocalDateTime connectedAt;
        private LocalDateTime disconnectedAt;
        private LocalDateTime lastSeenAt;
        private LocalDateTime heartbeatLastSeenAt;
        private LocalDateTime heartbeatDeadlineAt;
        private String onlineSource;
        private String statusCode;
        private String statusMessage;
    }
}
