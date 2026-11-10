package com.nexloko.lkl.module.hotel.service.iot.status;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.iot.core.LklMqttTemplate;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.UplinkEventContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * 网关 C1/01 应用层心跳处理。
 *
 * <p>在线态采用双证据融合：EMQX connected/disconnected 负责传输层即时事件，
 * C1/01 负责应用层存活确认和“连续 3 个周期未收到”兜底离线。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayHeartbeatService {

    public static final String SOURCE_EMQX_CONNECTED = "EMQX_CONNECTED";
    public static final String SOURCE_EMQX_DISCONNECTED = "EMQX_DISCONNECTED";
    public static final String SOURCE_HEARTBEAT = "HEARTBEAT";
    public static final String SOURCE_HEARTBEAT_TIMEOUT = "HEARTBEAT_TIMEOUT";

    private static final String SYSTEM_OPERATOR = "heartbeat-watchdog";
    private static final int ONLINE = 1;
    private static final int OFFLINE = 0;

    private final GatewayHeartbeatProperties properties;
    private final IotDeviceAuthMapper authMapper;
    private final IotDeviceSessionMapper sessionMapper;
    private final DeviceMapper deviceMapper;
    private final SelfIotDeviceStatusMapper statusMapper;
    private final IotDeviceProjectionService projectionService;
    private final LklMqttTemplate mqttTemplate;
    private final GatewayHeartbeatLeaseService leaseService;

    @Resource
    private GatewayLogCaptureService gatewayLogCaptureService;

    public boolean isHeartbeat(UplinkEventContext context) {
        return context != null
                && context.getLogType() != null
                && context.getLogSubType() != null
                && (context.getLogType() & 0xFF) == 0xC1
                && (context.getLogSubType() & 0xFF) == 0x01;
    }

    /**
     * 记录一次有效心跳。使用后台接收时间计算 deadline，不能依赖设备 UTC，避免设备时钟漂移误判离线。
     *
     * @return true 表示该帧已通过认证、网关类型和协议基本校验，可以回复 nexloko。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean recordHeartbeat(UplinkEventContext context) {
        if (!Boolean.TRUE.equals(properties.getEnabled()) || !isHeartbeat(context)) {
            return false;
        }
        String productKey = trim(context.getProductKey());
        String gatewayMac = normalizeMac(context.getGatewayMac());
        String payloadWifiMac = context.getPayload() == null
                ? null : normalizeMac(String.valueOf(context.getPayload().get("wifiMac")));
        if (productKey == null || gatewayMac == null || payloadWifiMac == null
                || !gatewayMac.equals(payloadWifiMac)) {
            log.warn("[网关心跳][忽略无效C1/01] productKey={}, topicGatewayMac={}, payloadWifiMac={}, payload={}",
                    productKey, gatewayMac, payloadWifiMac, context.getPayload());
            return false;
        }

        IotDeviceAuthDO auth = authMapper.selectByProductKeyAndDeviceMac(productKey, gatewayMac);
        if (auth == null || auth.getAuthStatus() == null
                || (auth.getAuthStatus() != 1 && auth.getAuthStatus() != 3)) {
            log.warn("[网关心跳][忽略未授权设备] productKey={}, gatewayMac={}", productKey, gatewayMac);
            return false;
        }

        DeviceDO device = auth.getDeviceDbId() == null ? null : deviceMapper.selectById(auth.getDeviceDbId());
        if (device == null) {
            device = deviceMapper.selectByDeviceMac(gatewayMac);
        }
        if (device == null || !DeviceTypeEnum.GATEWAY.getType().equals(device.getDeviceType())) {
            log.warn("[网关心跳][忽略非网关] productKey={}, gatewayMac={}, deviceId={}, deviceType={}",
                    productKey, gatewayMac, device == null ? null : device.getId(),
                    device == null ? null : device.getDeviceType());
            return false;
        }

        LocalDateTime receivedAt = LocalDateTime.now();
        LocalDateTime deadlineAt = properties.deadlineFrom(receivedAt);
        IotDeviceSessionDO session = sessionMapper.selectByProductKeyAndDeviceMac(productKey, gatewayMac);
        boolean wasOnline = session != null && Integer.valueOf(ONLINE).equals(session.getOnlineStatus());

        if (session == null) {
            IotDeviceSessionDO created = new IotDeviceSessionDO();
            created.setTenantId(auth.getTenantId());
            created.setAuthId(auth.getId());
            created.setProductKey(auth.getProductKey());
            created.setDeviceDbId(device.getId());
            created.setDeviceMac(gatewayMac);
            created.setClientId(auth.getClientId());
            created.setUsername(auth.getUsername());
            created.setOnlineStatus(ONLINE);
            // 不伪造 connectedAt：如果 EMQX connected 事件漏掉，C1/01 只作为应用层存活证据。
            created.setLastSeenAt(receivedAt);
            created.setHeartbeatLastSeenAt(receivedAt);
            created.setHeartbeatDeadlineAt(deadlineAt);
            created.setOnlineSource(SOURCE_HEARTBEAT);
            created.setRxBytes(0L);
            created.setTxBytes(0L);
            created.setRxMessages(0L);
            created.setTxMessages(0L);
            created.setCreator(SYSTEM_OPERATOR);
            created.setUpdater(SYSTEM_OPERATOR);
            try {
                sessionMapper.insert(created);
                session = created;
            } catch (DuplicateKeyException duplicateKeyException) {
                session = sessionMapper.selectByProductKeyAndDeviceMac(productKey, gatewayMac);
                if (session == null) {
                    throw duplicateKeyException;
                }
                sessionMapper.updateHeartbeatAlive(session.getId(), receivedAt, deadlineAt,
                        SOURCE_HEARTBEAT, SYSTEM_OPERATOR);
            }
        } else {
            int rows = sessionMapper.updateHeartbeatAlive(session.getId(), receivedAt, deadlineAt,
                    SOURCE_HEARTBEAT, SYSTEM_OPERATOR);
            if (rows == 0) {
                throw exception(HOTEL_GATEWAY_HEARTBEAT_238, session.getId());
            }
        }

        // C1/01 是应用层存活的强证据：同步 h_self_iot_device_status 在线态。
        // 只更新 online_status/last_seen，避免整行快照覆盖其它并发字段。
        statusMapper.updateOnlineStatusByDeviceId(device.getId(), ONLINE, receivedAt);

        boolean hDeviceWasOnline = Integer.valueOf(ONLINE).equals(device.getOnlineStatus());
        if (!wasOnline || !hDeviceWasOnline) {
            deviceMapper.markMqttConnectedById(device.getId(), SYSTEM_OPERATOR);
            authMapper.markProvisionActivated(auth.getId(), receivedAt, SYSTEM_OPERATOR);
            projectionService.reportOnline(device.getId(), true, receivedAt, SOURCE_HEARTBEAT);
            log.info("[网关心跳][恢复在线] productKey={}, gatewayMac={}, deviceId={}, deadlineAt={}",
                    productKey, gatewayMac, device.getId(), deadlineAt);
        } else {
            log.debug("[网关心跳][刷新] productKey={}, gatewayMac={}, deviceId={}, deadlineAt={}",
                    productKey, gatewayMac, device.getId(), deadlineAt);
        }

        // Redis 租约必须在数据库事务提交成功后再刷新，避免 DB 回滚但租约已经续期。
        refreshLeaseAfterCommit(productKey, gatewayMac);
        return true;
    }

    /**
     * 每收到一次有效 C1/01 都在既有 thing/service topic 回复 ASCII/UTF-8 固定数据 nexloko。
     */
    public void publishAck(UplinkEventContext context) {
        String productKey = trim(context == null ? null : context.getProductKey());
        String gatewayMac = normalizeMac(context == null ? null : context.getGatewayMac());
        if (productKey == null || gatewayMac == null) {
            throw exception(HOTEL_GATEWAY_HEARTBEAT_239);
        }
        Long sessionEpoch = context == null ? null : context.getMqttSessionEpoch();
        String logIdHex = context == null ? null : context.getLogIdHex();
        if (!leaseService.tryAcquireAckGuard(productKey, gatewayMac, sessionEpoch, logIdHex)) {
            log.info("[网关心跳][ACK已幂等跳过] productKey={}, gatewayMac={}, sessionEpoch={}, logId={}",
                    productKey, gatewayMac, sessionEpoch, logIdHex);
            return;
        }

        String payload = properties.getAckPayload() == null ? "nexloko" : properties.getAckPayload();
        String topic = LklMqttTopicBuilder.service(productKey, gatewayMac);
        String auditIngestId = gatewayLogCaptureService.heartbeatAck(context, topic, payload, properties.effectiveAckQos());
        try {
            mqttTemplate.publish(topic, payload, properties.effectiveAckQos())
                    .get(properties.effectivePublishTimeoutMillis(), TimeUnit.MILLISECONDS);
            gatewayLogCaptureService.downResult(auditIngestId, "BROKER_ACCEPTED", null);
            log.info("[网关心跳][ACK成功] productKey={}, gatewayMac={}, sessionEpoch={}, logId={}, topic={}, qos={}, payload={}",
                    productKey, gatewayMac, sessionEpoch, logIdHex, topic, properties.effectiveAckQos(), payload);
        } catch (Exception ex) {
            gatewayLogCaptureService.downResult(auditIngestId,
                    ex instanceof java.util.concurrent.TimeoutException ? "UNKNOWN" : "FAILED",
                    ex.getClass().getSimpleName());
            // 失败必须释放幂等锁，否则上层 dispatchWithTransientRetry 无法再次发送 ACK。
            leaseService.releaseAckGuard(productKey, gatewayMac, sessionEpoch, logIdHex);
            throw exceptionWithCause(HOTEL_GATEWAY_HEARTBEAT_240, ex, gatewayMac, topic);
        }
    }

    /**
     * Redis 租约过期后的最终时间二次校验。
     * expired 事件只是触发器；真正离线前必须重新读取数据库中的最新 heartbeat_deadline_at。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean handleLeaseExpired(String productKey, String gatewayMac) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime fallbackCutoff = now.minusSeconds(properties.timeoutSeconds());
        IotDeviceSessionDO current = sessionMapper.selectByProductKeyAndDeviceMac(productKey, gatewayMac);
        if (current == null) {
            log.debug("[网关心跳租约][忽略] session不存在 productKey={}, gatewayMac={}", productKey, gatewayMac);
            return false;
        }
        if (!Integer.valueOf(ONLINE).equals(current.getOnlineStatus())) {
            return false;
        }
        if (current.getHeartbeatDeadlineAt() != null && current.getHeartbeatDeadlineAt().isAfter(now)) {
            log.debug("[网关心跳租约][忽略旧过期事件] productKey={}, gatewayMac={}, deadlineAt={}, now={}",
                    productKey, gatewayMac, current.getHeartbeatDeadlineAt(), now);
            return false;
        }
        return markHeartbeatTimeoutIfDue(current, now, fallbackCutoff);
    }

    /**
     * 对单个候选会话执行最终 CAS 离线。可供 Redis expired 事件和启动补偿共用。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean markHeartbeatTimeoutIfDue(IotDeviceSessionDO session, LocalDateTime now, LocalDateTime fallbackCutoff) {
        if (session == null || session.getId() == null || session.getDeviceDbId() == null) {
            return false;
        }
        int rows = sessionMapper.markOfflineByHeartbeatTimeout(session.getId(), now, fallbackCutoff,
                "heartbeat_timeout_" + properties.effectiveMissThreshold() + "_periods",
                SOURCE_HEARTBEAT_TIMEOUT, SYSTEM_OPERATOR);
        if (rows == 0) {
            return false;
        }
        deviceMapper.updateOnlineStatusById(session.getDeviceDbId(), OFFLINE, SYSTEM_OPERATOR);
        statusMapper.updateOnlineStatusByDeviceId(session.getDeviceDbId(), OFFLINE, now);
        projectionService.reportOnline(session.getDeviceDbId(), false, now, SOURCE_HEARTBEAT_TIMEOUT);
        log.warn("[网关心跳][连续{}个周期未收到][判定离线] productKey={}, gatewayMac={}, deviceId={}, "
                        + "lastHeartbeatAt={}, oldDeadlineAt={}, offlineAt={}",
                properties.effectiveMissThreshold(), session.getProductKey(), session.getDeviceMac(),
                session.getDeviceDbId(), session.getHeartbeatLastSeenAt(), session.getHeartbeatDeadlineAt(), now);
        return true;
    }

    private void refreshLeaseAfterCommit(String productKey, String gatewayMac) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    leaseService.refreshLease(productKey, gatewayMac);
                }
            });
        } else {
            leaseService.refreshLease(productKey, gatewayMac);
        }
    }

    private String trim(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return value.trim();
    }

    private String normalizeMac(String value) {
        String text = trim(value);
        if (text == null) {
            return null;
        }
        String mac = text.replace(":", "").replace("-", "").replace(" ", "").toUpperCase(Locale.ROOT);
        return mac.matches("^[0-9A-F]{12}$") ? mac : null;
    }
}
