package com.nexloko.lkl.module.hotel.enums.version;

import com.nexloko.lkl.framework.common.core.ArrayValuable;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Arrays;

/**
 * 版本管理 - 文件类型枚举。
 *
 * <p>直接写在代码里，不依赖数据字典：</p>
 * <ul>
 *     <li>1：智能门锁固件包（默认）</li>
 *     <li>2：发卡器驱动包</li>
 *     <li>3：固件升级包</li>
 * </ul>
 *
 * @author jack
 */
@Getter
@RequiredArgsConstructor
public enum VersionFileTypeEnum implements ArrayValuable<Integer> {

    SMART_LOCK_FIRMWARE(1, "智能门锁固件包"),
    CARD_READER_DRIVER(2, "发卡器驱动包"),
    FIRMWARE_UPGRADE_PACKAGE(3, "固件升级包");

    public static final Integer DEFAULT_TYPE = SMART_LOCK_FIRMWARE.type;

    public static final Integer[] ARRAYS = Arrays.stream(values())
            .map(VersionFileTypeEnum::getType)
            .toArray(Integer[]::new);

    /**
     * 文件类型值。
     */
    private final Integer type;

    /**
     * 文件类型名称。
     */
    private final String name;

    @Override
    public Integer[] array() {
        return ARRAYS;
    }

    public static String getNameByType(Integer type) {
        if (type == null) {
            return SMART_LOCK_FIRMWARE.name;
        }
        for (VersionFileTypeEnum item : values()) {
            if (item.type.equals(type)) {
                return item.name;
            }
        }
        return "未知类型";
    }
}
