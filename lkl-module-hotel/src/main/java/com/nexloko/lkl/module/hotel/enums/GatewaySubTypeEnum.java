package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * 网关子类型定义。
 * <p>硬件版本映射复用已有 DeviceTypeEnum 配置，避免在小程序查询 Service 再次写死版本号。</p>
 */
@Getter
@AllArgsConstructor
public enum GatewaySubTypeEnum {

    WIFI("WIFI", "WiFi网关"),
    BLE("BLE", "蓝牙网关");

    private final String code;
    private final String displayName;

    public List<String> getHardwareVersions() {
        List<String> values = DeviceTypeEnum.GATEWAY.getHardwareVersions(code);
        return values == null ? Collections.emptyList() : values;
    }

    public static GatewaySubTypeEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        for (GatewaySubTypeEnum type : values()) {
            if (type.code.equals(normalized)) {
                return type;
            }
        }
        return null;
    }

    /** 基于现有产品设备类型定义逆向识别子类型，避免 Service 中写死 hardware_version。 */
    public static GatewaySubTypeEnum fromHardwareVersion(String hardwareVersion) {
        if (hardwareVersion == null) {
            return null;
        }
        for (GatewaySubTypeEnum type : values()) {
            if (type.getHardwareVersions().contains(hardwareVersion)) {
                return type;
            }
        }
        return null;
    }
}
