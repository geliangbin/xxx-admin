package com.nexloko.lkl.module.openapi.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PermissionEnum {

    NORMAL(0, "普通权限", "普通卡"),
    EMERGENCY(1, "应急权限", "应急卡");

    private final Integer code;
    private final String name;
    private final String writeCardPermission;

    public static PermissionEnum fromCode(Integer code) {
        for (PermissionEnum permission : values()) {
            if (permission.getCode().equals(code)) {
                return permission;
            }
        }
        throw new IllegalArgumentException("未知的权限类型: " + code);
    }

    public static String getWriteCardPermission(Integer code) {
        return fromCode(code).getWriteCardPermission();
    }
}