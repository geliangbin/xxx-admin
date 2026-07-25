package com.nexloko.lkl.module.hotel.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum LockExecuteResultEnum {

    SUCCESS("01", "执行成功"),
    SUCCESS_DELETE_ONE("02", "删除一个凭证成功"),
    SUCCESS_DELETE_ALL("03", "删除所有凭证成功"),
    FAIL_OPERATION("04", "操作凭证失败"),
    FAIL_NOT_FOUND("05", "没有找到凭证"),
    FAIL_OPERATION_CODE_NOT_FOUND("06", "指令操作码没有找到"),
    
    FAIL_NOT_ACTIVE("E0", "未激活状态"),
    FAIL_FORMAT("E1", "指令格式失败"),
    FAIL_CHECKSUM("E2", "校验位失败"),
    FAIL_PASSWORD_CHECK("E3", "校验密码失败"),
    FAIL_ANTI_LOCK("E4", "已反锁，不可开锁"),
    FAIL_TIME_EXPIRED("E5", "指令时间过期"),
    FAIL_BASE_ID_EXPIRED_NORMAL("E6", "普通开锁失败，基准ID过期"),
    FAIL_BASE_ID_EXPIRED_FLOOR("E7", "楼层开锁失败，通卡基准ID过期"),
    FAIL_BASE_ID_EXPIRED_BUILDING("E8", "楼栋开锁失败，通卡基准ID过期"),
    FAIL_FLOOR_FLAG("E9", "楼层标识错误"),
    FAIL_BUILDING_FLAG("EA", "楼栋标识错误"),
    FAIL_SUITE_OUT_FLAG("EB", "套房外门标识错误"),
    FAIL_SUITE_IN_FLAG("EC", "套房内门标识错误"),
    FAIL_CREDENTIAL_NOT_EXIST("ED", "凭证不存在"),
    FAIL_CPU_CARD_READ("EE", "CPU卡读卡失败"),
    FAIL_NO_HOST_MAC("EF", "未配置主机MAC"),
    FAIL_SECTOR_PASSWORD("F0", "扇区密码错误"),
    FAIL_ROOM_MISMATCH_OFFLINE("F1", "房号不匹配，离线制卡"),
    FAIL_ROOM_MAC_MISMATCH("F2", "房号对应MAC不匹配"),
    FAIL_OFFLINE_BASE_ID_EXPIRED("F3", "离线基准ID过期"),
    FAIL_NOT_ARRIVE_TIME("F4", "未到入住时间"),

    
    FAIL_MULTI_CARD_BASE_ID_EXPIRED("F5", "多门卡开锁失败，基准ID过期"),
    FAIL_MULTI_CARD_TIME_RANGE("F6", "多门卡开锁失败，不在时间段内"),
    FAIL_TEMP_CARD_BASE_ID_EXPIRED("F7", "临时卡开锁失败，基准ID过期"),
    UNKNOWN("XX", "未知结果");

    private final String code;
    private final String name;

    public static LockExecuteResultEnum getByCode(String code) {
        if (code == null) {
            return UNKNOWN;
        }
        for (LockExecuteResultEnum item : values()) {
            if (item.code.equalsIgnoreCase(code)) {
                return item;
            }
        }
        return UNKNOWN;
    }
}