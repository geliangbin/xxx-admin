package com.nexloko.lkl.module.hotel.service.iot.command;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * h_self_iot_command 统一正式命令记录入口。
 *
 * <p>真实业务、Debug联调都必须先调用本服务持久化，然后事务提交后进入同一个 DeliveryService。</p>
 */
@Slf4j
@Component
public class SelfIotCommandRecordService {

    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotCommandDeliveryService deliveryService;
    @Resource private CommandAckPolicyResolver ackPolicyResolver;
    @Resource private IotDeviceProjectionService projectionService;
    @Resource private GatewayLogCaptureService gatewayLogCaptureService;

    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandDO createAndDispatch(SelfIotCommandDO command) {
        if (command == null) throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_242);
        if (command.getProtocolCommandId() == null) throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_243);
        if (StrUtil.isBlank(command.getGatewayMac())) throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_244);
        if (StrUtil.isBlank(command.getCommandType())) throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_245);

        // 业务命令仍保持原来的“必须关联正式设备”约束；MQTT 调试命令只验证协议和 MQTT 通道，
        // 不要求房间绑定，也不要求 h_device 主数据一定已经建立。这样调试台可以直接用真实网关/MQTT.fx 联调。
        if (StrUtil.isBlank(command.getSourceType())) command.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        boolean debugCommand = CommandAckPolicyResolver.SOURCE_DEBUG.equalsIgnoreCase(command.getSourceType());
        if (!debugCommand && command.getDeviceId() == null) {
            throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_246);
        }
        if (StrUtil.isBlank(command.getDeviceMac())) {
            if (debugCommand) {
                command.setDeviceMac(command.getGatewayMac());
            } else {
                throw exception(HOTEL_SELF_IOT_COMMAND_RECORD_247);
            }
        }

        if (StrUtil.isBlank(command.getCommandNo())) command.setCommandNo("CMD" + IdUtil.getSnowflakeNextIdStr());
        command.setGatewayMac(normalizeMac(command.getGatewayMac()));
        command.setDeviceMac(normalizeMac(command.getDeviceMac()));
        if (StrUtil.isBlank(command.getAckMode())) command.setAckMode(ackPolicyResolver.resolveAckMode(command));
        if (command.getStatus() == null) command.setStatus(0);
        if (command.getRetryCount() == null) command.setRetryCount(0);
        if (command.getMaxRetry() == null) command.setMaxRetry(0);
        if (command.getExpireTime() == null) command.setExpireTime(LocalDateTime.now().plusSeconds(30));
        if (command.getDeleted() == null) command.setDeleted(false);
        if (StrUtil.isBlank(command.getResultCode())) command.setResultCode("CREATED");
        if (StrUtil.isBlank(command.getResultMsg())) command.setResultMsg("命令已持久化，事务提交后投递到消息通道");

        commandMapper.insert(command);
        projectionService.recordCommand(command);
        dispatchAfterCommit(command);
        return command;
    }

    private void dispatchAfterCommit(SelfIotCommandDO committedCommand) {
        if (committedCommand == null || committedCommand.getId() == null) return;
        final Long commandId = committedCommand.getId();
        Runnable task = () -> {
            final long started = System.nanoTime();
            try {
                // 保存、投影均已提交，无须再次 SELECT ById；Mongo审计仍必须先于投递。
                // 失败依旧由 status=0 命令补偿任务处理，严格不采用异步盲目重投。
                gatewayLogCaptureService.commandRequested(committedCommand);
                final long auditMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
                boolean delivered = deliveryService.dispatchCommitted(committedCommand);
                final long totalMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
                if ("remote_unlock_sync_clock".equals(committedCommand.getAction())
                        || "remote_normal_unlock".equals(committedCommand.getAction())
                        || "remote_emergency_unlock".equals(committedCommand.getAction())) {
                    log.info("[remoteUnlock][OUTBOX_AFTER_COMMIT_LATENCY][commandNo={}, action={}, "
                                    + "commandReadMs=0, mandatoryAuditMs={}, deliveryMs={}, totalMs={}, delivered={}, "
                                    + "source=COMMITTED_SNAPSHOT_CAS_GUARDED]",
                            committedCommand.getCommandNo(), committedCommand.getAction(), auditMs,
                            totalMs - auditMs, totalMs, delivered);
                }
            } catch (Exception ex) {
                log.error("[SelfIotCommandRecord][事务后投递异常][commandId={}]，保留状态由补偿Job处理", commandId, ex);
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { task.run(); }
            });
        } else {
            task.run();
        }
    }

    private String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
