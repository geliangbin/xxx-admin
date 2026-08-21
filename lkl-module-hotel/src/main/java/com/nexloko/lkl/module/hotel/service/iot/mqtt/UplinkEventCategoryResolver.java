package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.springframework.stereotype.Component;

@Component
public class UplinkEventCategoryResolver {

    public String resolve(Integer logType, Integer logSubType) {

        if (logType == null) {
            return "UNKNOWN";
        }

        // C2 系统控制响应
        if (logType == 0xC2) {
            return "SYSTEM";
        }

        // BLE / 门锁相关
        if (logType == 0xF0
                || logType == 0xF1
                || logType == 0xF4) {
            return "BLE_LOCK";
        }

        // OTA
        if (logType == 0xE0) {
            return "OTA";
        }

        // 其他网络类事件
        return "NETWORK";
    }
}
