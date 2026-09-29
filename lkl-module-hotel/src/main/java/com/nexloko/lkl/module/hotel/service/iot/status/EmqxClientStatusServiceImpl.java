package com.nexloko.lkl.module.hotel.service.iot.status;

import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * EMQX 客户端上下线事件落库服务。
 *
 * <p>核心原则：</p>
 * <ol>
 *     <li>先用 clientid 反查 iot_device_auth，找不到则认为是 lkl-server/MQTTX/运维客户端，直接忽略。</li>
 *     <li>状态详情写入 iot_device_session。</li>
 *     <li>业务主表 h_device 只同步 online_status。</li>
 *     <li>使用 connected_at + last_seen_at 防止旧离线事件覆盖新上线状态。</li>
 * </ol>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EmqxClientStatusServiceImpl implements EmqxClientStatusService {

    private static final int ONLINE = 1;
    private static final int OFFLINE = 0;
    private static final String SYSTEM_OPERATOR = "emqx-rule";

    private final IotDeviceAuthMapper iotDeviceAuthMapper;
    private final IotDeviceSessionMapper iotDeviceSessionMapper;
    private final DeviceMapper deviceMapper;
    private final SelfIotDeviceStatusMapper statusMapper;
    private final IotDeviceProjectionService projectionService;
    private final GatewayHeartbeatProperties heartbeatProperties;
    private final GatewayHeartbeatLeaseService heartbeatLeaseService;

    /**
     * 平台自身 MQTT Client 白名单：这些 clientId 只用于 lkl-server 订阅平台管理 Topic，不能当成设备上下线。
     */
    @Value("${lkl.iot.mqtt.status.ignore-client-ids:}")
    private String ignoreClientIds;

    /**
     * 平台自身 MQTT Client 前缀。正式建议 lkl-server clientId 使用 lkl-server-xxx，不要复用设备三元组 clientId。
     */
    @Value("${lkl.iot.mqtt.status.ignore-client-id-prefixes:lkl-server,lkl-admin,lkl-platform}")
    private String ignoreClientIdPrefixes;

    /**
     * 读取当前 Java 后台实际使用的 MQTT ClientId，仅用于过滤 EMQX 上下线事件。
     * 不改变用户名、密码、ClientId 或默认连接方式，避免平台自身连接被误记为设备上下线。
     */
    @Value("${lkl.iot.mqtt5.client-id:}")
    private String platformMqttClientId;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleConnected(EmqxClientStatusEvent event) {
        String clientId = trim(event.getClientid());
        if (isIgnoredPlatformClient(clientId)) {
            log.debug("[设备MQTT上线][忽略] 平台自身客户端 clientId={}", clientId);
            return;
        }
        IotDeviceAuthDO auth = resolveAuth(clientId, event);
        if (auth == null) {
            log.info("[设备MQTT上线][忽略] 非IoT设备客户端 clientId={}, username={}", clientId, event.getUsername());
            return;
        }

        LocalDateTime connectedAt = resolveTime(event.getConnectedAt(), event.getTimestamp(), LocalDateTime.now());
        LocalDateTime eventTime = resolveTime(event.getTimestamp(), event.getConnectedAt(), connectedAt);

        IotDeviceSessionDO session = buildBaseSession(auth, event);
        session.setOnlineStatus(ONLINE);
        session.setConnectedAt(connectedAt);
        session.setDisconnectedAt(null);
        session.setLastSeenAt(eventTime);
        session.setHeartbeatDeadlineAt(isGateway(auth) ? heartbeatProperties.deadlineFrom(eventTime) : null);
        session.setOnlineSource(GatewayHeartbeatService.SOURCE_EMQX_CONNECTED);
        session.setDisconnectReason(null);

        int updated = iotDeviceSessionMapper.updateConnectedGuarded(session, eventTime);
        if (updated == 0 && iotDeviceSessionMapper.selectByClientId(clientId) == null) {
            try {
                session.setRxBytes(0L);
                session.setTxBytes(0L);
                session.setRxMessages(0L);
                session.setTxMessages(0L);
                session.setCreator(SYSTEM_OPERATOR);
                session.setUpdater(SYSTEM_OPERATOR);
                iotDeviceSessionMapper.insert(session);
                updated = 1;
            } catch (DuplicateKeyException duplicateKeyException) {
                updated = iotDeviceSessionMapper.updateConnectedGuarded(session, eventTime);
            }
        }

        if (updated > 0) {
            markDeviceConnectedAndActivated(auth, eventTime);
            statusMapper.updateOnlineStatusByDeviceId(auth.getDeviceDbId(), ONLINE, eventTime);
            projectionService.reportOnline(auth.getDeviceDbId(), true, eventTime, "EMQX");
            if (isGateway(auth)) {
                afterCommit(() -> heartbeatLeaseService.refreshLease(auth.getProductKey(), auth.getDeviceMac()));
            }
            log.info("[设备MQTT上线][完成] clientId={}, productKey={}, deviceMac={}, deviceDbId={}, connectedAt={}, eventTime={}",
                    clientId, auth.getProductKey(), auth.getDeviceMac(), auth.getDeviceDbId(), connectedAt, eventTime);
        } else {
            log.warn("[设备MQTT上线][忽略旧事件] clientId={}, productKey={}, deviceMac={}, connectedAt={}, eventTime={}",
                    clientId, auth.getProductKey(), auth.getDeviceMac(), connectedAt, eventTime);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleDisconnected(EmqxClientStatusEvent event) {
        String clientId = trim(event.getClientid());
        if (isIgnoredPlatformClient(clientId)) {
            log.debug("[设备MQTT离线][忽略] 平台自身客户端 clientId={}, reason={}", clientId, event.getReason());
            return;
        }
        IotDeviceAuthDO auth = resolveAuth(clientId, event);
        if (auth == null) {
            log.info("[设备MQTT离线][忽略] 非IoT设备客户端 clientId={}, username={}, reason={}", clientId, event.getUsername(), event.getReason());
            return;
        }

        LocalDateTime connectedAt = resolveTime(event.getConnectedAt(), null, null);
        LocalDateTime disconnectedAt = resolveTime(event.getDisconnectedAt(), event.getTimestamp(), LocalDateTime.now());
        LocalDateTime eventTime = resolveTime(event.getTimestamp(), event.getDisconnectedAt(), disconnectedAt);

        IotDeviceSessionDO session = buildBaseSession(auth, event);
        session.setOnlineStatus(OFFLINE);
        session.setConnectedAt(connectedAt);
        session.setDisconnectedAt(disconnectedAt);
        session.setLastSeenAt(eventTime);
        session.setHeartbeatDeadlineAt(null);
        session.setOnlineSource(GatewayHeartbeatService.SOURCE_EMQX_DISCONNECTED);
        session.setDisconnectReason(limit(trim(event.getReason()), 255));

        int updated;
        if (connectedAt == null) {
            // 极端情况下 EMQX 未带 connected_at，只允许在当前已离线或没有连接版本时兜底更新，避免误杀新连接。
            updated = iotDeviceSessionMapper.updateDisconnectedWithoutConnectedAtGuard(session, eventTime);
        } else {
            updated = iotDeviceSessionMapper.updateDisconnectedGuarded(session, eventTime);
        }

        if (updated == 0 && iotDeviceSessionMapper.selectByClientId(clientId) == null) {
            try {
                session.setRxBytes(0L);
                session.setTxBytes(0L);
                session.setRxMessages(0L);
                session.setTxMessages(0L);
                session.setCreator(SYSTEM_OPERATOR);
                session.setUpdater(SYSTEM_OPERATOR);
                iotDeviceSessionMapper.insert(session);
                updated = 1;
            } catch (DuplicateKeyException duplicateKeyException) {
                updated = connectedAt == null
                        ? iotDeviceSessionMapper.updateDisconnectedWithoutConnectedAtGuard(session, eventTime)
                        : iotDeviceSessionMapper.updateDisconnectedGuarded(session, eventTime);
            }
        }

        if (updated > 0) {
            updateDeviceOnlineStatus(auth, OFFLINE);
            statusMapper.updateOnlineStatusByDeviceId(auth.getDeviceDbId(), OFFLINE, eventTime);
            projectionService.reportOnline(auth.getDeviceDbId(), false, eventTime, "EMQX");
            if (isGateway(auth)) {
                afterCommit(() -> heartbeatLeaseService.cancelLease(auth.getProductKey(), auth.getDeviceMac()));
            }
            log.info("[设备MQTT离线][完成] clientId={}, productKey={}, deviceMac={}, deviceDbId={}, reason={}, connectedAt={}, disconnectedAt={}, eventTime={}",
                    clientId, auth.getProductKey(), auth.getDeviceMac(), auth.getDeviceDbId(), event.getReason(), connectedAt, disconnectedAt, eventTime);
        } else {
            log.warn("[设备MQTT离线][忽略旧事件] clientId={}, productKey={}, deviceMac={}, reason={}, connectedAt={}, disconnectedAt={}, eventTime={}",
                    clientId, auth.getProductKey(), auth.getDeviceMac(), event.getReason(), connectedAt, disconnectedAt, eventTime);
        }
    }


    private void afterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }

    /**
     * 根据 EMQX 事件反查设备认证记录。
     *
     * <p>正常情况直接按 clientId 查询；为了兼容历史数据、大小写差异或手工创建客户端，
     * 再根据 clientId=productKey.deviceMac、username=deviceMac&productKey 做一次兜底查询。</p>
     */
    private IotDeviceAuthDO resolveAuth(String clientId, EmqxClientStatusEvent event) {
        IotDeviceAuthDO auth = iotDeviceAuthMapper.selectByClientId(clientId);
        if (auth != null) {
            return auth;
        }

        ProductDeviceKey fromClientId = parseClientId(clientId);
        auth = selectByProductDeviceKey(fromClientId);
        if (auth != null) {
            log.warn("[设备MQTT状态][按clientId兜底匹配] clientId={}, productKey={}, deviceMac={}",
                    clientId, fromClientId.productKey, fromClientId.deviceMac);
            return auth;
        }

        ProductDeviceKey fromUsername = parseUsername(event == null ? null : event.getUsername());
        auth = selectByProductDeviceKey(fromUsername);
        if (auth != null) {
            log.warn("[设备MQTT状态][按username兜底匹配] clientId={}, username={}, productKey={}, deviceMac={}",
                    clientId, event == null ? null : event.getUsername(), fromUsername.productKey, fromUsername.deviceMac);
        }
        return auth;
    }

    private IotDeviceAuthDO selectByProductDeviceKey(ProductDeviceKey key) {
        if (key == null || key.productKey == null || key.deviceMac == null) {
            return null;
        }
        IotDeviceAuthDO auth = iotDeviceAuthMapper.selectByProductKeyAndDeviceMac(key.productKey, key.deviceMac);
        if (auth != null) {
            return auth;
        }
        return iotDeviceAuthMapper.selectByProductKeyAndDeviceMac(key.productKey.toLowerCase(), key.deviceMac.toUpperCase());
    }

    private ProductDeviceKey parseClientId(String clientId) {
        String value = trim(clientId);
        if (value == null) {
            return null;
        }
        int index = value.indexOf('.');
        if (index <= 0 || index >= value.length() - 1) {
            return null;
        }
        return new ProductDeviceKey(value.substring(0, index), normalizeMac(value.substring(index + 1)));
    }

    private ProductDeviceKey parseUsername(String username) {
        String value = trim(username);
        if (value == null) {
            return null;
        }
        int index = value.indexOf('&');
        if (index <= 0 || index >= value.length() - 1) {
            return null;
        }
        return new ProductDeviceKey(value.substring(index + 1), normalizeMac(value.substring(0, index)));
    }

    private String normalizeMac(String value) {
        String trimmed = trim(value);
        return trimmed == null ? null : trimmed.replace(":", "").replace("-", "").toUpperCase();
    }

    private static final class ProductDeviceKey {
        private final String productKey;
        private final String deviceMac;

        private ProductDeviceKey(String productKey, String deviceMac) {
            this.productKey = productKey;
            this.deviceMac = deviceMac;
        }
    }

    private IotDeviceSessionDO buildBaseSession(IotDeviceAuthDO auth, EmqxClientStatusEvent event) {
        IotDeviceSessionDO session = new IotDeviceSessionDO();
        session.setTenantId(auth.getTenantId());
        session.setAuthId(auth.getId());
        session.setProductKey(auth.getProductKey());
        session.setDeviceDbId(auth.getDeviceDbId());
        session.setDeviceMac(auth.getDeviceMac());
        session.setClientId(auth.getClientId());
        session.setUsername(event.getUsername());
        session.setNodeName(limit(event.getNode(), 128));
        session.setPeerHost(limit(event.getPeername(), 64));
        session.setSockHost(limit(event.getSockname(), 64));
        session.setProtoName(limit(event.getProtoName(), 32));
        session.setProtoVer(event.getProtoVer());
        session.setKeepalive(event.getKeepalive());
        session.setCleanStart(toTinyInt(event.getCleanStart()));
        session.setUpdater(SYSTEM_OPERATOR);
        return session;
    }

    /**
     * 成功建立 MQTT 会话即视为设备已完成平台激活。
     * 这里同时推进 h_device.activation_status 与 iot_device_auth.provision_status，
     * 从源头避免“已经连过平台，离线后又显示未激活”的生命周期倒退。
     */
    private void markDeviceConnectedAndActivated(IotDeviceAuthDO auth, LocalDateTime eventTime) {
        if (auth.getDeviceDbId() == null) {
            log.warn("[设备MQTT状态][h_device跳过] deviceDbId为空 clientId={}, deviceMac={}",
                    auth.getClientId(), auth.getDeviceMac());
        } else {
            int rows = deviceMapper.markMqttConnectedById(auth.getDeviceDbId(), SYSTEM_OPERATOR);
            if (rows == 0) {
                log.warn("[设备MQTT上线][h_device未更新] deviceDbId={}, deviceMac={}",
                        auth.getDeviceDbId(), auth.getDeviceMac());
            }
        }

        if (auth.getId() != null) {
            int rows = iotDeviceAuthMapper.markProvisionActivated(auth.getId(), eventTime, SYSTEM_OPERATOR);
            if (rows == 0) {
                log.warn("[设备MQTT上线][认证激活状态未更新] authId={}, clientId={}", auth.getId(), auth.getClientId());
            }
        }
    }

    private boolean isGateway(IotDeviceAuthDO auth) {
        if (auth == null || auth.getDeviceDbId() == null) {
            return false;
        }
        com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO device = deviceMapper.selectById(auth.getDeviceDbId());
        return device != null && com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum.GATEWAY.getType().equals(device.getDeviceType());
    }

    private void updateDeviceOnlineStatus(IotDeviceAuthDO auth, int onlineStatus) {
        if (auth.getDeviceDbId() == null) {
            log.warn("[设备MQTT状态][h_device跳过] deviceDbId为空 clientId={}, deviceMac={}",
                    auth.getClientId(), auth.getDeviceMac());
            return;
        }
        int rows = deviceMapper.updateOnlineStatusById(auth.getDeviceDbId(), onlineStatus, SYSTEM_OPERATOR);
        if (rows == 0) {
            log.warn("[设备MQTT状态][h_device未更新] deviceDbId={}, deviceMac={}, onlineStatus={}",
                    auth.getDeviceDbId(), auth.getDeviceMac(), onlineStatus);
        }
    }

    private LocalDateTime resolveTime(Object first, Object second, LocalDateTime fallback) {
        LocalDateTime value = toLocalDateTime(first);
        if (value != null) {
            return value;
        }
        value = toLocalDateTime(second);
        return value == null ? fallback : value;
    }

    private LocalDateTime toLocalDateTime(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof Number) {
            return epochToLocalDateTime(((Number) raw).longValue());
        }
        String value = String.valueOf(raw).trim();
        if (value.isEmpty() || "null".equalsIgnoreCase(value)) {
            return null;
        }
        if (value.matches("^-?\\d+$")) {
            return epochToLocalDateTime(Long.parseLong(value));
        }
        try {
            return OffsetDateTime.parse(value).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
        } catch (DateTimeParseException ignored) {
            // 继续尝试 LocalDateTime。
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException ex) {
            log.warn("[EMQX时间解析失败] raw={}", value);
            return null;
        }
    }

    /**
     * 兼容秒、毫秒、微秒、纳秒时间戳。EMQX Rule 输出通常为毫秒。
     */
    private LocalDateTime epochToLocalDateTime(long value) {
        long millis;
        long abs = Math.abs(value);
        if (abs >= 1_000_000_000_000_000_000L) {
            millis = value / 1_000_000L;
        } else if (abs >= 1_000_000_000_000_000L) {
            millis = value / 1_000L;
        } else if (abs >= 1_000_000_000_000L) {
            millis = value;
        } else {
            millis = value * 1000L;
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneId.systemDefault());
    }

    private Integer toTinyInt(Boolean value) {
        if (value == null) {
            return null;
        }
        return value ? 1 : 0;
    }

    private boolean isIgnoredPlatformClient(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return true;
        }
        String value = clientId.trim();
        if (value.equals(trim(platformMqttClientId))) {
            return true;
        }
        if (matchesCsvValue(ignoreClientIds, value)) {
            return true;
        }
        if (ignoreClientIdPrefixes != null) {
            for (String prefix : ignoreClientIdPrefixes.split(",")) {
                String item = prefix == null ? null : prefix.trim();
                if (item != null && !item.isEmpty() && value.startsWith(item)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean matchesCsvValue(String csv, String value) {
        if (csv == null || csv.trim().isEmpty() || value == null) {
            return false;
        }
        for (String item : csv.split(",")) {
            if (value.equals(item == null ? null : item.trim())) {
                return true;
            }
        }
        return false;
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private String limit(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength);
    }
}
