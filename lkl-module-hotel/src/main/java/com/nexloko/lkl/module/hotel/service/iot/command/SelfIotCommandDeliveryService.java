package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * h_self_iot_command 轻量 Outbox 投递器。
 *
 * <p>网络 I/O 不放在创建命令的数据库事务中。status=0 的命令已经提交数据库，
 * 本服务在事务提交后或补偿 Job 中进行真实发布。</p>
 */
@Slf4j
@Component
public class SelfIotCommandDeliveryService {

    @Resource
    private SelfIotCommandMapper commandMapper;
    @Resource
    private SelfIotCommandDispatcher commandDispatcher;
    @Resource
    private CommandAckPolicyResolver ackPolicyResolver;

    public boolean dispatchById(Long commandId) {
        if (commandId == null) return false;
        SelfIotCommandDO command = commandMapper.selectById(commandId);
        if (command == null || Boolean.TRUE.equals(command.getDeleted()) || !Integer.valueOf(0).equals(command.getStatus())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (command.getExpireTime() != null && !command.getExpireTime().isAfter(now)) {
            commandMapper.markTimeout(command.getId(), "命令在投递前已过期：commandNo=" + command.getCommandNo());
            return false;
        }
        if (commandMapper.claimForDelivery(command.getId()) == 0) {
            // afterCommit、定时补偿、多实例可能同时扫描同一条命令；CAS领取失败者绝不能重复发布。
            return false;
        }
        command.setResultCode("DISPATCHING");
        command.setResultMsg("命令已被投递器领取，正在发布");

        boolean accepted;
        try {
            accepted = commandDispatcher.dispatch(command);
        } catch (Exception ex) {
            command.setResultCode("PUBLISH_FAILED");
            command.setResultMsg(ex.getMessage());
            accepted = false;
            log.error("[SelfIotCommandDelivery][投递异常][commandNo={}]", command.getCommandNo(), ex);
        }
        if (accepted) {
            String ackMode = command.getAckMode();
            if (ackMode == null) ackMode = ackPolicyResolver.resolveAckMode(command);
            if (ackPolicyResolver.waitsForTerminalAck(ackMode)) {
                return commandMapper.markBrokerAccepted(command.getId(), now) > 0;
            }
            return commandMapper.markBrokerAcceptedNoDirectAck(command.getId(), now, ackMode) > 0;
        }

        String resultCode = command.getResultCode();
        String resultMsg = command.getResultMsg();
        if ("MQTT_NOT_READY".equals(resultCode)) {
            // 未触达 Broker，可安全等待下一次补偿；expireTime 是最终上限。
            commandMapper.keepPendingForRetry(command.getId(), resultCode,
                    resultMsg == null ? "MQTT尚未READY，等待补偿投递" : resultMsg);
            return false;
        }
        // PUBLISH_RESULT_UNKNOWN 不自动重发，避免非幂等的开门/控制指令被重复执行。
        commandMapper.markPublishFailed(command.getId(), resultCode,
                resultMsg == null ? "命令投递失败" : resultMsg);
        return false;
    }
}
