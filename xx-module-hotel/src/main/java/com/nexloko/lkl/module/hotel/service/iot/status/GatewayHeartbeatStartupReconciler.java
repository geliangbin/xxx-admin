package com.nexloko.lkl.module.hotel.service.iot.status;

import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 应用启动时一次性补偿 Redis Pub/Sub 不持久化导致的“服务停机期间 expired 事件丢失”。
 * 这里只在启动时执行一次，不是定时任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GatewayHeartbeatStartupReconciler implements ApplicationRunner {

    private final GatewayHeartbeatProperties properties;
    private final IotDeviceSessionMapper sessionMapper;
    private final GatewayHeartbeatService heartbeatService;

    @Override
    public void run(ApplicationArguments args) {
        if (!Boolean.TRUE.equals(properties.getEnabled()) || !Boolean.TRUE.equals(properties.getStartupRecoveryEnabled())) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime fallbackCutoff = now.minusSeconds(properties.timeoutSeconds());
        int total = 0;
        for (int batch = 0; batch < properties.effectiveStartupRecoveryMaxBatches(); batch++) {
            List<IotDeviceSessionDO> candidates = sessionMapper.selectHeartbeatTimeoutCandidates(
                    now, fallbackCutoff, properties.effectiveStartupRecoveryBatchSize());
            if (candidates == null || candidates.isEmpty()) break;
            int changed = 0;
            for (IotDeviceSessionDO session : candidates) {
                try {
                    if (heartbeatService.markHeartbeatTimeoutIfDue(session, now, fallbackCutoff)) changed++;
                } catch (RuntimeException ex) {
                    log.error("[网关心跳启动补偿][单设备失败] sessionId={}, gatewayMac={}",
                            session.getId(), session.getDeviceMac(), ex);
                }
            }
            total += changed;
            if (changed == 0 || candidates.size() < properties.effectiveStartupRecoveryBatchSize()) break;
        }
        log.info("[网关心跳启动补偿][完成] offlineCount={}, timeoutSeconds={}", total, properties.timeoutSeconds());
    }
}
