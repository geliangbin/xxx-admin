package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import javax.annotation.Resource;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.RejectedExecutionException;

/**
 * 事务提交后的有界投递执行器：确保 MQTT 以及命令状态 SQL 均不复用 afterCommit 的事务连接。
 * 发布仍受 SelfIotCommandDeliveryService 的 DB CAS 领取保护，绝不自动重发未知结果的开锁。
 */
@Slf4j
@Component
public class SelfIotCommandAfterCommitExecutor {

    @Resource private SelfIotCommandDeliveryService deliveryService;
    @Resource private IotDeviceProjectionService projectionService;

    private final AtomicInteger threadSequence = new AtomicInteger();
    private final ThreadPoolExecutor executor = new ThreadPoolExecutor(
            4, 8, 30L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(256),
            r -> {
                Thread t = new Thread(r, "self-iot-outbox-" + threadSequence.incrementAndGet());
                t.setDaemon(true);
                return t;
            }, new ThreadPoolExecutor.AbortPolicy());

    public void submit(SelfIotCommandDO command) {
        if (command == null || command.getId() == null) return;
        final Long commandId = command.getId();
        final Long tenantId = TenantContextHolder.getTenantId();
        final boolean ignoreTenant = TenantContextHolder.isIgnore();
        try {
            executor.execute(() -> {
                try {
                    // 包括异步上下文/租户隔离；任务完成必须清理线程池线程的 ThreadLocal。
                    TenantContextHolder.setTenantId(tenantId);
                    TenantContextHolder.setIgnore(ignoreTenant);
                    try {
                        deliveryService.dispatchById(commandId);
                    } catch (Exception ex) {
                        log.error("[SelfIotOutbox][DELIVERY_FAILED][id={}, commandNo={}]，保留命令供补偿任务处理",
                                commandId, command.getCommandNo(), ex);
                    }
                    // 审计投影是从属数据，放在实际下发之后，且使用独立事务。
                    try {
                        projectionService.recordCommand(command);
                    } catch (Exception ex) {
                        log.error("[SelfIotOutbox][PROJECTION_FAILED][id={}, commandNo={}]，主指令不回滚",
                                commandId, command.getCommandNo(), ex);
                    }
                } finally {
                    TenantContextHolder.clear();
                }
            });
        } catch (RejectedExecutionException ex) {
            // 排队满绝对不要用 CallerRunsPolicy：它会回到 afterCommit 的旧事务线程。
            // status=0 的命令仍保留，必须启用 selfIotCommandDispatchJob 补偿扫描。
            log.error("[SelfIotOutbox][QUEUE_FULL][id={}, commandNo={}, active={}, queued={}]，等待补偿任务",
                    commandId, command.getCommandNo(), executor.getActiveCount(), executor.getQueue().size(), ex);
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(12, TimeUnit.SECONDS)) {
                log.warn("[SelfIotOutbox][SHUTDOWN_PENDING] 剩余任务交由重启后的补偿任务处理");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}
