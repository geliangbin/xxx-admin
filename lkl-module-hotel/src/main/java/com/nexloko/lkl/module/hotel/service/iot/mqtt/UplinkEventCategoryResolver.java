package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import org.springframework.stereotype.Component;

@Component
public class UplinkEventCategoryResolver {

    public String resolve(Integer logType, Integer logSubType) {

        if (logType == null) {
            return "NETWORK";
        }

        int type = logType & 0xFF;
        int subType = logSubType == null ? -1 : logSubType & 0xFF;

        if (type == 0xC2 && subType >= 0x04 && subType <= 0x07) {
            return "OTA";
        }
        if (type == 0xC2 && subType == 0x08) {
            return "POWER";
        }
        if (type == 0xC2) {
            return "SYSTEM";
        }

        if ((type == 0xC3 && subType >= 0x03 && subType <= 0x06)
                || type == 0xC4 || type == 0xC5) {
            return "BLE_LOCK";
        }

        return "NETWORK";
    }
}
