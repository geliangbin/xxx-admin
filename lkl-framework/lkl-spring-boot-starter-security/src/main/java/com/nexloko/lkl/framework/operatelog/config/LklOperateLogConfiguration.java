package com.nexloko.lkl.framework.operatelog.config;

import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogCommonApi;
import com.nexloko.lkl.framework.operatelog.core.aop.ControllerOperateLogAspect;
import com.nexloko.lkl.framework.operatelog.core.service.LogRecordServiceImpl;
import com.mzt.logapi.service.ILogRecordService;
import com.mzt.logapi.starter.annotation.EnableLogRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 操作日志配置类
 *
 * @author HUIHUI
 */
@EnableLogRecord(tenant = "")
@Slf4j
public class LklOperateLogConfiguration {

    @Bean
    @Primary
    public ILogRecordService iLogRecordServiceImpl() {
        return new LogRecordServiceImpl();
    }

    @Bean
    public ControllerOperateLogAspect controllerOperateLogAspect(OperateLogCommonApi operateLogApi) {
        return new ControllerOperateLogAspect(operateLogApi);
    }

}
