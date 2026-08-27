package com.nexloko.lkl.module.hotel.job.selfiot;

import com.nexloko.lkl.framework.quartz.core.handler.JobHandler;
import com.nexloko.lkl.framework.tenant.core.aop.TenantIgnore;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 自有IoT MQTT命令超时扫描。
 *
 * <p>使用方式：后台【基础设施 -> 定时任务】新增 Job：</p>
 * <ul>
 *     <li>处理器 Bean：selfIotCommandTimeoutJob</li>
 *     <li>Cron：0/10 * * * * ?（每10秒）或 0/30 * * * * ?</li>
 *     <li>参数：单次处理数量，例如 200；为空默认 200。</li>
 * </ul>
 */
@Slf4j
@Component("selfIotCommandTimeoutJob")
public class SelfIotCommandTimeoutJob implements JobHandler {

    private static final int DEFAULT_LIMIT = 200;
    private static final int MAX_LIMIT = 1000;

    @Resource
    private SelfIotCommandMapper commandMapper;

    @Override
    @TenantIgnore
    public String execute(String param) {
        int limit = parseLimit(param);
        LocalDateTime now = LocalDateTime.now();
        List<SelfIotCommandDO> commands = commandMapper.selectExpiredPending(now, limit);
        if (commands == null || commands.isEmpty()) {
            return "没有需要处理的自有IoT MQTT超时命令";
        }
        int success = 0;
        for (SelfIotCommandDO command : commands) {
            if (command == null || command.getId() == null) {
                continue;
            }
            int rows = commandMapper.markTimeout(command.getId(), "MQTT命令等待设备回执超时：commandNo=" + command.getCommandNo());
            if (rows > 0) {
                success++;
            }
        }
        String result = String.format("自有IoT MQTT命令超时扫描完成：扫描%s条，标记超时%s条", commands.size(), success);
        log.info("[SelfIotCommandTimeoutJob]{}", result);
        return result;
    }

    private int parseLimit(String param) {
        if (param == null || param.trim().isEmpty()) {
            return DEFAULT_LIMIT;
        }
        try {
            int value = Integer.parseInt(param.trim());
            if (value <= 0) {
                return DEFAULT_LIMIT;
            }
            return Math.min(value, MAX_LIMIT);
        } catch (Exception ignored) {
            return DEFAULT_LIMIT;
        }
    }
}
