package com.nexloko.lkl.module.hotel.job.selfiot;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.SelfIotCommandDeliveryService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 自有IoT命令 Outbox 补偿投递 Job。
 *
 * <p>建议后台定时任务配置：Bean=selfIotCommandDispatchJob，Cron=0/5 * * * * ?。</p>
 */
@Slf4j
@Component("selfIotCommandDispatchJob")
public class SelfIotCommandDispatchJob implements JobHandler {

    @Resource
    private SelfIotCommandMapper commandMapper;
    @Resource
    private SelfIotCommandDeliveryService deliveryService;

    @Override
    @TenantIgnore
    public String execute(String param) {
        int limit = parseLimit(param);
        List<SelfIotCommandDO> commands = commandMapper.selectPendingDelivery(LocalDateTime.now(), limit);
        if (commands == null || commands.isEmpty()) {
            return "没有待补偿投递的自有IoT命令";
        }
        int accepted = 0;
        for (SelfIotCommandDO command : commands) {
            if (command != null && deliveryService.dispatchById(command.getId())) {
                accepted++;
            }
        }
        String result = "自有IoT命令补偿投递完成：扫描" + commands.size() + "条，通道接受" + accepted + "条";
        log.info("[SelfIotCommandDispatchJob]{}", result);
        return result;
    }

    private int parseLimit(String param) {
        if (param == null || param.trim().isEmpty()) return 100;
        try {
            return Math.max(1, Math.min(Integer.parseInt(param.trim()), 500));
        } catch (Exception ignored) {
            return 100;
        }
    }
}
