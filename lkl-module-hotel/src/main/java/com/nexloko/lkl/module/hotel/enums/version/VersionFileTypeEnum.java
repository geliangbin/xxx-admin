package com.nexloko.lkl.module.hotel.enums.version;

import com.nexloko.lkl.framework.common.core.ArrayValuable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

/**
 * 版本管理 - 文件类型枚举。
 *
 * <p>版本管理已经升级为“产品统一固件仓库”，不再把 1 限定为门锁：</p>
 * <ul>
 *     <li>1：产品固件包（网关、门锁、取电、门禁等设备 OTA 主包）</li>
 *     <li>2：设备驱动/配套包（例如 USB 发卡器驱动）</li>
 *     <li>3：升级工具/APP（辅助升级工具，不直接作为设备 OTA 主包）</li>
 * </ul>
 */
@Getter
@RequiredArgsConstructor
public enum VersionFileTypeEnum implements ArrayValuable<Integer> {

    PRODUCT_FIRMWARE(1, "产品固件包"),
    DEVICE_DRIVER(2, "设备驱动/配套包"),
    UPGRADE_TOOL(3, "升级工具/APP");

    /** 兼容旧代码常量。历史 1 原来叫 SMART_LOCK_FIRMWARE，现在语义扩展为所有产品固件。 */
    public static final VersionFileTypeEnum SMART_LOCK_FIRMWARE = PRODUCT_FIRMWARE;
    /** 兼容旧代码常量。 */
    public static final VersionFileTypeEnum CARD_READER_DRIVER = DEVICE_DRIVER;
    /** 兼容旧代码常量。 */
    public static final VersionFileTypeEnum FIRMWARE_UPGRADE_PACKAGE = UPGRADE_TOOL;

    public static final Integer DEFAULT_TYPE = PRODUCT_FIRMWARE.type;

    public static final Integer[] ARRAYS = Arrays.stream(values())
            .map(VersionFileTypeEnum::getType)
            .toArray(Integer[]::new);

    private final Integer type;
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static String getNameByType(Integer type) {
        if (type == null) {
            return PRODUCT_FIRMWARE.name;
        }
        for (VersionFileTypeEnum item : values()) {
            if (item.type.equals(type)) {
                return item.name;
            }
        }
        return "未知类型";
    }
}
