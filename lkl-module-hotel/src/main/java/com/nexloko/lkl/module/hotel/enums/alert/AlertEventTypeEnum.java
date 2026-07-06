package com.nexloko.lkl.module.hotel.enums.alert;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * 酒店门锁飞房/异常事件类型。
 *
 * <p>
 * 说明：
 * 1. code：数据库、规则配置、通知模板、前端筛选统一使用的事件编码；
 * 2. name：后台页面、通知内容展示名称；
 * 3. category：事件大类，方便前端分组展示；
 * 4. defaultLevel：默认告警等级，1=低风险，2=中风险，3=高风险；
 * 5. description：事件说明，方便后台规则配置、通知文案生成。
 * </p>
 */
@Getter
@AllArgsConstructor
public enum AlertEventTypeEnum {

    // =========================================================
    // 一、飞房/无订单风险类
    // =========================================================

    SUSPECTED_FLY_ROOM(
            "SUSPECTED_FLY_ROOM",
            "疑似飞房",
            "FLY_ROOM",
            2,
            "非订单入住期间，反锁开启超过40分钟未取消，或外开成功后1小时收到开门信号/持续通电1小时以上。"
    ),

    NON_ORDER_UNLOCK(
            "NON_ORDER_UNLOCK",
            "非订单期开锁",
            "FLY_ROOM",
            3,
            "没有有效订单或入住单时，后台、系统、小程序、设备产生开锁相关记录。"
    ),

    NON_STAY_FEEDBACK_UNLOCK(
            "NON_STAY_FEEDBACK_UNLOCK",
            "非入住期反馈开锁",
            "FLY_ROOM",
            3,
            "设备在非入住时间段反馈了开锁成功、开门成功等结果。"
    ),

    NON_STAY_EXTERNAL_UNLOCK(
            "NON_STAY_EXTERNAL_UNLOCK",
            "非入住时段外开",
            "FLY_ROOM",
            1,
            "非入住时段通过小程序、RCU、楼层卡、楼栋卡、其他卡、密码或二维码产生外开成功。"
    ),

    BEFORE_CHECKIN_UNLOCK(
            "BEFORE_CHECKIN_UNLOCK",
            "入住前开锁",
            "FLY_ROOM",
            3,
            "当前时间早于订单入住时间，但房间产生了开锁或开门记录。"
    ),

    AFTER_CHECKOUT_UNLOCK(
            "AFTER_CHECKOUT_UNLOCK",
            "退房后开锁",
            "FLY_ROOM",
            3,
            "订单已退房、已过期或已离店后，房间仍然产生开锁或开门记录。"
    ),

    ORDER_EXPIRED_UNLOCK(
            "ORDER_EXPIRED_UNLOCK",
            "订单过期开锁",
            "FLY_ROOM",
            3,
            "入住单已经超过离店时间，但门锁仍产生开锁记录。"
    ),

    NO_ORDER_KEY_ISSUED(
            "NO_ORDER_KEY_ISSUED",
            "无订单发钥匙",
            "FLY_ROOM",
            3,
            "没有有效入住单时，产生了发钥匙、下发密码、写卡、制卡等操作。"
    ),

    NON_STAY_WRITE_CARD(
            "NON_STAY_WRITE_CARD",
            "非入住期制卡",
            "FLY_ROOM",
            3,
            "非入住时间段产生了制卡、写卡、发卡等记录。"
    ),

    NON_STAY_PASSWORD_ISSUED(
            "NON_STAY_PASSWORD_ISSUED",
            "非入住期下发密码",
            "FLY_ROOM",
            3,
            "非入住时间段产生了密码下发、临时密码生成、动态密码生成等记录。"
    ),

    NON_STAY_POWER_ON(
            "NON_STAY_POWER_ON",
            "非入住期通电",
            "FLY_ROOM",
            3,
            "房间无有效入住单，但产生了插卡取电、远程通电、设备通电等记录。"
    ),


    // =========================================================
    // 二、人员/后台操作风险类
    // =========================================================

    STAFF_OUTSIDE_STAY_UNLOCK(
            "STAFF_OUTSIDE_STAY_UNLOCK",
            "入住期员工外开",
            "STAFF_OPERATION",
            2,
            "入住期间出现员工、后台、管理端、RCU、手机蓝牙等非住客主动开门行为。"
    ),

    STAY_NON_GUEST_UNLOCK(
            "STAY_NON_GUEST_UNLOCK",
            "入住时段非客人开锁",
            "STAFF_OPERATION",
            1,
            "入住时段内，检测到不是该房间住客手机号、入住通小程序或本房房卡产生的外开成功。"
    ),

    BACKEND_REMOTE_UNLOCK(
            "BACKEND_REMOTE_UNLOCK",
            "后台远程开锁",
            "STAFF_OPERATION",
            2,
            "后台管理端、系统接口或管理人员主动下发远程开锁指令。"
    ),

    MOBILE_BLUETOOTH_UNLOCK(
            "MOBILE_BLUETOOTH_UNLOCK",
            "手机蓝牙开锁",
            "STAFF_OPERATION",
            2,
            "检测到手机蓝牙、管理端蓝牙、小程序蓝牙等方式开锁。"
    ),

    RCU_UNLOCK(
            "RCU_UNLOCK",
            "RCU开锁",
            "STAFF_OPERATION",
            2,
            "检测到 RCU、网关、客控设备产生开锁相关记录。"
    ),

    MANUAL_KEY_ISSUED(
            "MANUAL_KEY_ISSUED",
            "手工发钥匙",
            "STAFF_OPERATION",
            2,
            "检测到手工发钥匙、手动发钥匙、人工发钥匙、机械钥匙等记录。"
    ),

    MANUAL_PASSWORD_ISSUED(
            "MANUAL_PASSWORD_ISSUED",
            "手工下发密码",
            "STAFF_OPERATION",
            2,
            "检测到人工下发密码、后台生成密码、临时密码手动发放等记录。"
    ),

    MECHANICAL_KEY_UNLOCK(
            "MECHANICAL_KEY_UNLOCK",
            "机械钥匙开门",
            "STAFF_OPERATION",
            2,
            "检测到机械钥匙、备用钥匙、应急钥匙等方式开门。"
    ),


    // =========================================================
    // 三、房态异常类
    // =========================================================

    STOPPED_ROOM_CUSTOMER_OPEN(
            "STOPPED_ROOM_CUSTOMER_OPEN",
            "停用期客户外开",
            "ROOM_STATUS",
            3,
            "房间处于停用、禁用、不可售等状态，但产生客户开门、住客开锁等记录。"
    ),

    STOPPED_ROOM_UNLOCK(
            "STOPPED_ROOM_UNLOCK",
            "停用房开锁",
            "ROOM_STATUS",
            3,
            "房间状态为停用，但门锁产生开锁或开门记录。"
    ),

    DIRTY_ROOM_UNLOCK(
            "DIRTY_ROOM_UNLOCK",
            "脏房开锁",
            "ROOM_STATUS",
            2,
            "房间处于脏房状态，但产生了开锁、开门、制卡或发钥匙记录。"
    ),

    MAINTENANCE_ROOM_UNLOCK(
            "MAINTENANCE_ROOM_UNLOCK",
            "维修房开锁",
            "ROOM_STATUS",
            2,
            "房间处于维修、检修、维护状态，但产生了开锁或开门记录。"
    ),

    EMPTY_ROOM_UNLOCK(
            "EMPTY_ROOM_UNLOCK",
            "空房开锁",
            "ROOM_STATUS",
            3,
            "房间处于空房状态，且没有有效入住单，但产生了开锁记录。"
    ),

    UNKNOWN_ROOM_LOG(
            "UNKNOWN_ROOM_LOG",
            "未知房间产生日志",
            "ROOM_STATUS",
            2,
            "日志中存在房号信息，但系统未能匹配到有效房间。"
    ),


    // =========================================================
    // 四、卡/密码/钥匙异常类
    // =========================================================

    TEMP_CARD_OPEN(
            "TEMP_CARD_OPEN",
            "制作临时卡与开门",
            "KEY_CARD",
            2,
            "检测到临时卡、临时开门、临时制卡、CD 卡等相关记录。"
    ),

    TEMP_PASSWORD_OPEN(
            "TEMP_PASSWORD_OPEN",
            "临时密码开门",
            "KEY_CARD",
            2,
            "检测到临时密码、动态密码、一次性密码产生开门记录。"
    ),

    CARD_UNLOCK(
            "CARD_UNLOCK",
            "房卡开门",
            "KEY_CARD",
            1,
            "检测到普通房卡、客人卡、入住卡产生开门记录。"
    ),

    MASTER_CARD_UNLOCK(
            "MASTER_CARD_UNLOCK",
            "总卡开门",
            "KEY_CARD",
            2,
            "检测到总卡、管理卡、楼层卡、服务卡等特殊卡开门。"
    ),

    EXPIRED_CARD_UNLOCK(
            "EXPIRED_CARD_UNLOCK",
            "过期卡开门",
            "KEY_CARD",
            3,
            "房卡已经超过有效期，但仍产生开门记录。"
    ),

    LOST_CARD_UNLOCK(
            "LOST_CARD_UNLOCK",
            "挂失卡开门",
            "KEY_CARD",
            3,
            "已挂失、已作废、已删除的房卡仍产生开门记录。"
    ),

    CARD_ROOM_MISMATCH_UNLOCK(
            "CARD_ROOM_MISMATCH_UNLOCK",
            "跨房卡开门",
            "KEY_CARD",
            3,
            "房卡所属房间与实际开门房间不一致。"
    ),

    WRITE_CARD_FAILED(
            "WRITE_CARD_FAILED",
            "制卡失败",
            "KEY_CARD",
            2,
            "写卡、制卡、发卡过程中出现失败、异常或设备返回错误。"
    ),

    DELETE_CARD_FAILED(
            "DELETE_CARD_FAILED",
            "清卡失败",
            "KEY_CARD",
            2,
            "清卡、删卡、退卡、作废卡过程中出现失败、异常或设备返回错误。"
    ),


    // =========================================================
    // 五、门锁设备异常类
    // =========================================================

    LOCK_DISCONNECTED_LONG(
            "LOCK_DISCONNECTED_LONG",
            "门锁长期未连接",
            "DEVICE",
            2,
            "门锁超过配置时间没有日志、心跳、状态上报，可能存在离线、断电、网关异常等问题。"
    ),

    LOCK_OFFLINE(
            "LOCK_OFFLINE",
            "门锁离线",
            "DEVICE",
            2,
            "门锁设备处于离线状态，或一段时间内没有有效连接。"
    ),

    GATEWAY_OFFLINE(
            "GATEWAY_OFFLINE",
            "网关离线",
            "DEVICE",
            2,
            "门锁关联的网关离线，可能影响远程开锁、状态上报、日志同步。"
    ),

    LOW_POWER(
            "LOW_POWER",
            "低电量预警",
            "DEVICE",
            1,
            "收到门锁 B1/B5 物理模式 0x09/0x0A，显示当前门锁剩余电量。"
    ),

    BATTERY_REMOVED(
            "BATTERY_REMOVED",
            "电池拆卸",
            "DEVICE",
            3,
            "检测到门锁电池被拆卸、电池异常断开或电池仓异常。"
    ),

    POWER_ABNORMAL(
            "POWER_ABNORMAL",
            "门锁供电异常",
            "DEVICE",
            2,
            "门锁出现供电异常、电压异常、电池异常、电源断开等问题。"
    ),

    LOCK_TIME_ABNORMAL(
            "LOCK_TIME_ABNORMAL",
            "门锁时间异常",
            "DEVICE",
            2,
            "门锁时间、时钟、RTC 与服务器时间偏差过大。"
    ),

    LOCK_RESET(
            "LOCK_RESET",
            "门锁复位",
            "DEVICE",
            3,
            "检测到门锁恢复出厂、重置、初始化、清空数据等高风险操作。"
    ),

    LOCK_TAMPER_ALARM(
            "LOCK_TAMPER_ALARM",
            "门锁防撬报警",
            "DEVICE",
            3,
            "检测到门锁防撬、拆机、撬锁、外壳拆开等报警。"
    ),

    DOOR_NOT_CLOSED(
            "DOOR_NOT_CLOSED",
            "门未关",
            "DEVICE",
            2,
            "检测到房门长时间未关、门磁未闭合、门状态异常等情况。"
    ),

    FAKE_LOCK_ALARM(
            "FAKE_LOCK_ALARM",
            "假锁预警",
            "DEVICE",
            1,
            "收到门锁 B1/B5 物理模式 0x0B，表示门没有关紧。"
    ),

    DOOR_FORCED_OPEN(
            "DOOR_FORCED_OPEN",
            "异常强开",
            "DEVICE",
            3,
            "检测到门锁被强行打开、非法开门、异常开门等高风险记录。"
    ),


    // =========================================================
    // 六、指令/通信异常类
    // =========================================================

    LOCK_OPERATION_FAILED(
            "LOCK_OPERATION_FAILED",
            "操作门锁失败",
            "COMMAND",
            1,
            "收到门锁 B1/B5 物理模式 0xE0~0xE3，表示未激活、指令格式、校验位或校验密码异常。"
    ),

    UNLOCK_FAILED(
            "UNLOCK_FAILED",
            "开锁失败",
            "COMMAND",
            1,
            "收到门锁 B1/B5 物理模式 0xE4~0xF0，按门锁回包内容展示开锁失败原因。"
    ),

    COMMAND_TIMEOUT(
            "COMMAND_TIMEOUT",
            "指令超时",
            "COMMAND",
            2,
            "后台下发指令后，设备长时间没有响应或没有收到回包。"
    ),

    COMMAND_FAILED(
            "COMMAND_FAILED",
            "指令执行失败",
            "COMMAND",
            2,
            "设备返回指令执行失败，或业务判断指令执行结果异常。"
    ),

    COMMAND_ACK_MISMATCH(
            "COMMAND_ACK_MISMATCH",
            "指令回包不匹配",
            "COMMAND",
            2,
            "设备回包 messageId、cmd、业务类型与下发指令不一致。"
    ),

    COMMAND_REPEAT(
            "COMMAND_REPEAT",
            "指令重复下发",
            "COMMAND",
            1,
            "短时间内同一房间、同一设备、同一业务指令被重复下发。"
    ),

    COMMAND_RETRY_FREQUENT(
            "COMMAND_RETRY_FREQUENT",
            "指令频繁重试",
            "COMMAND",
            2,
            "同一设备或房间短时间内出现多次指令重试。"
    ),

    UNSUPPORTED_COMMAND(
            "UNSUPPORTED_COMMAND",
            "不支持的指令",
            "COMMAND",
            2,
            "设备返回不支持当前指令、协议版本不匹配或硬件版本不支持。"
    ),

    NETWORK_ABNORMAL(
            "NETWORK_ABNORMAL",
            "网络通信异常",
            "COMMAND",
            2,
            "设备、网关、MQTT、HTTP、TCP 等链路出现通信异常。"
    ),


    // =========================================================
    // 七、绑定/数据异常类
    // =========================================================

    DEVICE_UNBIND_LOG(
            "DEVICE_UNBIND_LOG",
            "未绑定设备产生日志",
            "BIND",
            2,
            "当前设备 MAC 未查询到有效房间绑定关系，但产生了门锁日志。"
    ),

    DEVICE_BIND_ABNORMAL(
            "DEVICE_BIND_ABNORMAL",
            "设备绑定异常",
            "BIND",
            2,
            "设备绑定关系异常，例如设备没有房间、房间没有设备、绑定状态不正确。"
    ),

    DEVICE_REBIND(
            "DEVICE_REBIND",
            "设备换绑",
            "BIND",
            2,
            "门锁设备发生换绑、解绑后重新绑定、跨房间绑定等操作。"
    ),

    ROOM_DEVICE_MISMATCH_LOG(
            "ROOM_DEVICE_MISMATCH_LOG",
            "房间设备不匹配日志",
            "BIND",
            3,
            "日志中的房号、设备 MAC、设备 ID 与系统当前绑定关系不一致。"
    ),

    DUPLICATE_DEVICE_BIND(
            "DUPLICATE_DEVICE_BIND",
            "设备重复绑定",
            "BIND",
            3,
            "同一设备 MAC 或设备 ID 同时绑定到多个房间或多个门店。"
    ),

    DEVICE_ACTIVATION_ABNORMAL(
            "DEVICE_ACTIVATION_ABNORMAL",
            "设备激活异常",
            "BIND",
            2,
            "设备激活、初始化、注册、三元组校验等过程出现异常。"
    ),


    // =========================================================
    // 八、频率/行为异常类
    // =========================================================

    FREQUENT_UNLOCK(
            "FREQUENT_UNLOCK",
            "频繁开锁",
            "BEHAVIOR",
            2,
            "同一房间、同一设备或同一人员短时间内产生多次开锁记录。"
    ),

    FREQUENT_UNLOCK_FAILED(
            "FREQUENT_UNLOCK_FAILED",
            "连续开锁失败",
            "BEHAVIOR",
            2,
            "同一房间、同一设备短时间内连续多次开锁失败。"
    ),

    FREQUENT_CARD_ISSUED(
            "FREQUENT_CARD_ISSUED",
            "频繁发卡",
            "BEHAVIOR",
            2,
            "同一房间或同一订单短时间内产生多次发卡、制卡、写卡。"
    ),

    FREQUENT_PASSWORD_ISSUED(
            "FREQUENT_PASSWORD_ISSUED",
            "频繁下发密码",
            "BEHAVIOR",
            2,
            "同一房间或同一订单短时间内多次下发密码。"
    ),

    FREQUENT_POWER_ON_OFF(
            "FREQUENT_POWER_ON_OFF",
            "频繁通断电",
            "BEHAVIOR",
            2,
            "同一房间短时间内频繁产生通电、断电、取电开关状态变化。"
    ),


    // =========================================================
    // 九、取电/客控异常类
    // =========================================================

    ILLEGAL_POWER_ON(
            "ILLEGAL_POWER_ON",
            "非法通电",
            "POWER_CONTROL",
            3,
            "房间无有效入住单、房态异常或非入住期产生通电、插卡取电记录。"
    ),

    POWER_SWITCH_ABNORMAL(
            "POWER_SWITCH_ABNORMAL",
            "取电开关异常",
            "POWER_CONTROL",
            2,
            "取电开关、插卡取电、客控通断电状态异常。"
    ),

    POWER_ON_WITHOUT_UNLOCK(
            "POWER_ON_WITHOUT_UNLOCK",
            "未开门先通电",
            "POWER_CONTROL",
            2,
            "房间未产生正常开门记录，但出现通电、取电或客控启用。"
    ),

    POWER_ON_AFTER_CHECKOUT(
            "POWER_ON_AFTER_CHECKOUT",
            "退房后通电",
            "POWER_CONTROL",
            3,
            "订单退房、过期或离店后，房间仍产生通电、取电记录。"
    ),


    // =========================================================
    // 十、其它未知异常
    // =========================================================

    UNKNOWN_ABNORMAL_LOG(
            "UNKNOWN_ABNORMAL_LOG",
            "未知异常日志",
            "OTHER",
            1,
            "日志内容包含异常、错误、失败等关键词，但暂未匹配到明确业务类型。"
    );

    /**
     * 事件编码。
     */
    private final String code;

    /**
     * 事件名称。
     */
    private final String name;

    /**
     * 事件分类。
     */
    private final String category;

    /**
     * 默认等级：1=低风险，2=中风险，3=高风险。
     */
    private final Integer defaultLevel;

    /**
     * 事件说明。
     */
    private final String description;

    public static AlertEventTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (AlertEventTypeEnum item : values()) {
            if (item.code.equals(code)) {
                return item;
            }
        }
        return null;
    }

    public static String getName(String code) {
        AlertEventTypeEnum item = getByCode(code);
        return item == null ? code : item.getName();
    }

    public static String getCategory(String code) {
        AlertEventTypeEnum item = getByCode(code);
        return item == null ? null : item.getCategory();
    }

    public static Integer getDefaultLevel(String code) {
        AlertEventTypeEnum item = getByCode(code);
        return item == null ? null : item.getDefaultLevel();
    }

    public static String getDescription(String code) {
        AlertEventTypeEnum item = getByCode(code);
        return item == null ? null : item.getDescription();
    }


    /**
     * PDF《服务号推送内容以及飞防逻辑设计》当前允许生成/推送的事件类型。
     * 非名单内的历史扩展事件只保留枚举兼容，不再作为服务号推送条件。
     */
    public static boolean isPdfEnabled(String code) {
        if (code == null) {
            return false;
        }
        return SUSPECTED_FLY_ROOM.code.equals(code)
                || NON_STAY_EXTERNAL_UNLOCK.code.equals(code)
                || STAY_NON_GUEST_UNLOCK.code.equals(code)
                || LOW_POWER.code.equals(code)
                || FAKE_LOCK_ALARM.code.equals(code)
                || LOCK_OPERATION_FAILED.code.equals(code)
                || UNLOCK_FAILED.code.equals(code);
    }

    public static List<AlertEventTypeEnum> getPdfEnabledTypes() {
        List<AlertEventTypeEnum> list = new ArrayList<AlertEventTypeEnum>();
        list.add(SUSPECTED_FLY_ROOM);
        list.add(NON_STAY_EXTERNAL_UNLOCK);
        list.add(STAY_NON_GUEST_UNLOCK);
        list.add(LOW_POWER);
        list.add(FAKE_LOCK_ALARM);
        list.add(LOCK_OPERATION_FAILED);
        list.add(UNLOCK_FAILED);
        return list;
    }

    public static List<String> getPdfEnabledCodes() {
        List<String> list = new ArrayList<String>();
        for (AlertEventTypeEnum item : getPdfEnabledTypes()) {
            list.add(item.getCode());
        }
        return list;
    }

    public static boolean exists(String code) {
        return getByCode(code) != null;
    }

    public static boolean isHighRisk(String code) {
        Integer level = getDefaultLevel(code);
        return level != null && level >= 3;
    }

    public static List<String> getCodes() {
        List<String> list = new ArrayList<String>();
        for (AlertEventTypeEnum item : values()) {
            list.add(item.getCode());
        }
        return list;
    }

    public static List<AlertEventTypeEnum> getByCategory(String category) {
        List<AlertEventTypeEnum> list = new ArrayList<AlertEventTypeEnum>();
        if (category == null) {
            return list;
        }
        for (AlertEventTypeEnum item : values()) {
            if (category.equals(item.getCategory())) {
                list.add(item);
            }
        }
        return list;
    }
}