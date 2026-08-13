package com.nexloko.lkl.module.hotel.util.iot;

import cn.hutool.core.util.StrUtil;

import java.util.Locale;
import java.util.regex.Pattern;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_MAC_EMPTY;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_DEVICE_MAC_INVALID;

/**
 * MQTT 设备 MAC 工具类。
 */
public final class IotMacUtils {

    private static final Pattern MAC_HEX_12 = Pattern.compile("^[0-9A-F]{12}$");

    private IotMacUtils() {
    }

    /**
     * 统一设备 MAC：去掉冒号、横杠、空格，并转成大写 12 位 HEX。
     */
    public static String normalize(String rawMac) {
        if (StrUtil.isBlank(rawMac)) {
            throw exception(IOT_DEVICE_MAC_EMPTY);
        }
        String deviceMac = rawMac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase(Locale.ROOT);
        if (!MAC_HEX_12.matcher(deviceMac).matches()) {
            throw exception(IOT_DEVICE_MAC_INVALID);
        }
        return deviceMac;
    }

}
