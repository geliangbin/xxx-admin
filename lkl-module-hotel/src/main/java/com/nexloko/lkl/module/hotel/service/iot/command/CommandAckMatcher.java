package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 使用0x51帧的4字节logId匹配0x50下行commandId。
 */
@Slf4j
@Component
public class CommandAckMatcher {

    @Resource
    private SelfIotCommandMapper mapper;

    /**
     * @return 唯一匹配并更新成功时返回commandNo；主动上报、无匹配或匹配歧义时返回null。
     */
    @Transactional(rollbackFor = Exception.class)
    public String match(String gatewayMac,
                        Long protocolCommandId,
                        String resultCode,
                        String resultMsg,
                        String resultJson) {
        List<SelfIotCommandDO> candidates =
                mapper.selectPendingByGatewayMacAndProtocolCommandId(gatewayMac, protocolCommandId);
        if (candidates.isEmpty()) {
            return null;
        }
        if (candidates.size() > 1) {
            log.warn("[LKL网关MQTT回执][匹配歧义，拒绝误更新][gatewayMac={}, protocolCommandId={}, commandNos={}]",
                    gatewayMac, protocolCommandId,
                    candidates.stream().map(SelfIotCommandDO::getCommandNo)
                            .collect(Collectors.toList()));
            return null;
        }

        SelfIotCommandDO command = candidates.get(0);
        command.setStatus(2);
        command.setAckTime(LocalDateTime.now());
        command.setResultCode(resultCode);
        command.setResultMsg(resultMsg);
        command.setResultJson(resultJson);
        mapper.updateById(command);
        log.info("[LKL网关MQTT回执][匹配成功][commandNo={}, gatewayMac={}, protocolCommandId={}]",
                command.getCommandNo(), gatewayMac, protocolCommandId);
        return command.getCommandNo();
    }
}
