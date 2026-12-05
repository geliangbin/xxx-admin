package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.annotation.Resource;
import org.springframework.core.env.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.Arrays;
import java.time.LocalDateTime;
import java.util.Map;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;

/** Factory-exclusive bootstrap: never bypass formal online checks for regular actions. */
@Component
public class FactoryGatewaySessionGuard {
    private static final Logger log = LoggerFactory.getLogger(FactoryGatewaySessionGuard.class);
    @Resource private Environment environment;
    @Resource
    private IotDeviceSessionMapper sessions;
    @Value("${lkl.factory-gateway.enabled:false}")
    private boolean enabled;
    @Value("${lkl.factory-gateway.bootstrap-enabled:false}")
    private boolean bootstrapEnabled;
    @Value("${lkl.factory-gateway.max-session-age-seconds:360}")
    private long maxSessionAge;

    public boolean allow(String productKey, String mac) {
        // Do not allow factory bootstrap through a production profile, even if accidentally enabled.
        if (Arrays.asList(environment.getActiveProfiles()).contains("prod")) {
            log.warn("[FactoryGatewaySession][DENY] reason=PRODUCTION_PROFILE mac={}", mac);
            return false;
        }
        if (!enabled || !bootstrapEnabled) {
            log.warn("[FactoryGatewaySession][DENY] reason=BOOTSTRAP_DISABLED enabled={} bootstrapEnabled={}",
                    enabled, bootstrapEnabled);
            return false;
        }
        if (productKey == null || productKey.trim().isEmpty() || mac == null || !mac.matches("[0-9A-F]{12}")) {
            log.warn("[FactoryGatewaySession][DENY] reason=INVALID_PRODUCT_OR_MAC mac={}", mac);
            return false;
        }
        IotDeviceSessionDO session = sessions.selectByProductKeyAndDeviceMac(productKey, mac);
        if (session == null) {
            log.warn("[FactoryGatewaySession][DENY] reason=SESSION_MISSING mac={}", mac);
            return false;
        }
        if (!Integer.valueOf(1).equals(session.getOnlineStatus()) || session.getAuthId() == null) {
            log.warn("[FactoryGatewaySession][DENY] reason=SESSION_NOT_AUTHENTICATED_OR_OFFLINE mac={} onlineStatus={} authenticated={}",
                    mac, session.getOnlineStatus(), session.getAuthId() != null);
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime seen = session.getLastSeenAt();
        if (seen == null || seen.isBefore(now.minusSeconds(Math.max(10, maxSessionAge)))) {
            log.warn("[FactoryGatewaySession][DENY] reason=SESSION_STALE mac={} lastSeenAt={}", mac, seen);
            return false;
        }
        if (session.getHeartbeatDeadlineAt() != null && !session.getHeartbeatDeadlineAt().isAfter(now)) {
            log.warn("[FactoryGatewaySession][DENY] reason=HEARTBEAT_EXPIRED mac={}", mac);
            return false;
        }
        return true;
    }

    /** Exactly this one factory command may go through no-stock dispatch. */
    @SuppressWarnings("unchecked")
    public boolean allowCommand(String productKey, SelfIotCommandDO cmd) {
        if (cmd == null || !"factory_gateway_time_sync".equals(cmd.getAction())
                || !"DEBUG".equalsIgnoreCase(cmd.getSourceType())) return false;
        try {
            Map<String,Object> map = JsonUtils.parseObject(cmd.getPayloadJson(), Map.class);
            if (map == null || !"F1".equalsIgnoreCase(String.valueOf(map.get("cmdType")))
                    || !"0A".equalsIgnoreCase(String.valueOf(map.get("cmdSubType")))) return false;
            Object meta = map.get("businessMetadata");
            if (!(meta instanceof Map) || !String.valueOf(((Map<?,?>)meta).get("requestId"))
                    .matches("[a-fA-F0-9-]{36}")) return false;
        } catch (RuntimeException e) {return false;}
        return allow(productKey, cmd.getGatewayMac());
    }
}
