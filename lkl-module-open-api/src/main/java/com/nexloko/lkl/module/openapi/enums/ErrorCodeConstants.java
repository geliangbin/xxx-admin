package com.nexloko.lkl.module.openapi.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

public interface ErrorCodeConstants {

    // ========== 应用管理 1-001-000-000 ==========
    ErrorCode OPEN_API_APP_NOT_EXISTS = new ErrorCode(1_001_000_000, "应用不存在");
    ErrorCode OPEN_API_APP_APP_ID_EXISTS = new ErrorCode(1_001_000_001, "应用ID已存在");
    ErrorCode OPEN_API_APP_NAME_EXISTS = new ErrorCode(1_001_000_002, "应用名称已存在");
    ErrorCode OPEN_API_APP_STORE_EXISTS = new ErrorCode(1_001_000_006, "该门店已存在应用，一个门店只能有一个应用");
    ErrorCode OPEN_API_APP_DISABLED = new ErrorCode(1_001_000_003, "应用已禁用");
    ErrorCode OPEN_API_APP_EXPIRED = new ErrorCode(1_001_000_004, "应用已过期");
    ErrorCode OPEN_API_APP_IP_NOT_ALLOWED = new ErrorCode(1_001_000_005, "IP不在白名单中");

    // ========== 签名验证 1-001-001-000 ==========
    ErrorCode OPEN_API_SIGNATURE_APP_ID_MISSING = new ErrorCode(1_001_001_000, "缺少appId参数");
    ErrorCode OPEN_API_SIGNATURE_TIMESTAMP_MISSING = new ErrorCode(1_001_001_001, "缺少timestamp参数");
    ErrorCode OPEN_API_SIGNATURE_NONCE_MISSING = new ErrorCode(1_001_001_002, "缺少nonce参数");
    ErrorCode OPEN_API_SIGNATURE_SIGN_MISSING = new ErrorCode(1_001_001_003, "缺少sign参数");
    ErrorCode OPEN_API_SIGNATURE_TIMESTAMP_EXPIRED = new ErrorCode(1_001_001_004, "请求已超时");
    ErrorCode OPEN_API_SIGNATURE_NONCE_REUSED = new ErrorCode(1_001_001_005, "nonce重复使用");
    ErrorCode OPEN_API_SIGNATURE_INVALID = new ErrorCode(1_001_001_006, "签名不正确");

    // ========== 权限控制 1-001-002-000 ==========
    ErrorCode OPEN_API_PERMISSION_DENIED = new ErrorCode(1_001_002_000, "无权限访问该接口");

    // ========== 限流控制 1-001-003-000 ==========
    ErrorCode OPEN_API_RATE_LIMIT_EXCEEDED = new ErrorCode(1_001_003_000, "调用频率超限，请稍后重试");

    // ========== 房态管理 1-001-004-000 ==========
    ErrorCode OPEN_API_ROOM_STORE_NOT_EXISTS = new ErrorCode(1_001_004_008, "门店不存在");
    ErrorCode OPEN_API_ROOM_STORE_ID_EMPTY = new ErrorCode(1_001_004_000, "门店ID为空");
    ErrorCode OPEN_API_ROOM_ROOM_ID_EMPTY = new ErrorCode(1_001_004_001, "房间ID为空");
    ErrorCode OPEN_API_ROOM_GUEST_NAME_EMPTY = new ErrorCode(1_001_004_002, "入住人姓名为空");
    ErrorCode OPEN_API_ROOM_PHONE_INVALID = new ErrorCode(1_001_004_003, "手机号格式错误");
    ErrorCode OPEN_API_ROOM_TIME_LOGIC_ERROR = new ErrorCode(1_001_004_004, "入住时间晚于退房时间");
    ErrorCode OPEN_API_ROOM_OCCUPIED = new ErrorCode(1_001_004_005, "房间已被占用");
    ErrorCode OPEN_API_ROOM_ORDER_NOT_EXISTS = new ErrorCode(1_001_004_006, "入住单不存在");
    ErrorCode OPEN_API_ROOM_GUEST_CHECKED_OUT = new ErrorCode(1_001_004_007, "客人已退房");
    ErrorCode OPEN_API_ROOM_NOT_EXISTS = new ErrorCode(1_001_004_009, "房间不存在");
    ErrorCode OPEN_API_ROOM_DUPLICATE_CHECKIN = new ErrorCode(1_001_004_010, "该手机号在同一房间已有入住中的订单，请勿重复办理入住");
    ErrorCode OPEN_API_ROOM_DEVICE_ALREADY_BOUND = new ErrorCode(1_001_004_011, "门锁已添加过，请勿重复绑定");
    ErrorCode OPEN_API_ROOM_HAS_ACTIVE_ORDER = new ErrorCode(1_001_004_012, "该房间存在入住中的订单，无法解绑门锁");
    ErrorCode OPEN_API_DEVICE_NOT_EXISTS = new ErrorCode(1_001_004_013, "设备不存在");
    ErrorCode OPEN_API_BUILDING_NAME_EXISTS = new ErrorCode(1_001_004_014, "楼栋名称已存在");
    ErrorCode OPEN_API_FLOOR_NUMBER_EXISTS = new ErrorCode(1_001_004_015, "该楼层号已存在");
    ErrorCode OPEN_API_ROOM_NUMBER_EXISTS = new ErrorCode(1_001_004_016, "房间号已存在");
    ErrorCode OPEN_API_BUILDING_NOT_EXISTS = new ErrorCode(1_001_004_017, "楼栋不存在");
    ErrorCode OPEN_API_FLOOR_NOT_EXISTS = new ErrorCode(1_001_004_018, "楼层不存在");
    ErrorCode OPEN_API_ROOM_TYPE_NAME_EXISTS = new ErrorCode(1_001_004_019, "房型名称已存在");
    ErrorCode OPEN_API_ROOM_TYPE_CODE_EXISTS = new ErrorCode(1_001_004_020, "房型编码已存在");

    // ========== 制卡功能 1-001-005-000 ==========
    ErrorCode OPEN_API_CARD_NUMBER_EMPTY = new ErrorCode(1_001_005_000, "卡号为空");
    ErrorCode OPEN_API_CARD_TYPE_INVALID = new ErrorCode(1_001_005_001, "卡类型错误");
    ErrorCode OPEN_API_CARD_PERMISSION_INVALID = new ErrorCode(1_001_005_002, "权限类型错误");
    ErrorCode OPEN_API_CARD_ORDER_NOT_EXISTS = new ErrorCode(1_001_005_003, "入住单不存在");
    ErrorCode OPEN_API_CARD_ROOM_NOT_EXISTS = new ErrorCode(1_001_005_004, "房间不存在");
    ErrorCode OPEN_API_CARD_MAKE_FAILED = new ErrorCode(1_001_005_005, "制卡失败");
    ErrorCode OPEN_API_CARD_RECORD_NOT_EXISTS = new ErrorCode(1_001_005_006, "制卡记录不存在");

    // ========== 门锁功能 1-001-006-000 ==========
    ErrorCode OPEN_API_LOCK_MAC_EMPTY = new ErrorCode(1_001_006_000, "房间ID为空");
    ErrorCode OPEN_API_LOCK_MAC_FORMAT_ERROR = new ErrorCode(1_001_006_001, "设备MAC地址格式错误");
    ErrorCode OPEN_API_LOCK_CMD_BUILD_ERROR = new ErrorCode(1_001_006_002, "门锁指令生成失败");
    ErrorCode OPEN_API_LOCK_NOT_ACTIVATED = new ErrorCode(1_001_006_003, "门锁未激活");
    ErrorCode OPEN_API_LOCK_NOT_BOUND = new ErrorCode(1_001_006_004, "门锁未绑定房间");
    ErrorCode OPEN_API_LOCK_FUNCTION_MODE_ERROR = new ErrorCode(1_001_006_005, "功能模式参数错误");
    ErrorCode OPEN_API_LOCK_ROOM_NOT_EXISTS = new ErrorCode(1_001_006_006, "房间不存在或未绑定门锁");

    ErrorCode OPEN_API_APP_STORE_NOT_MATCH = new ErrorCode(1_001_000_007, "appId与storeId不匹配");
}