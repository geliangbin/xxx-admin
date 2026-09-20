package com.nexloko.lkl.module.hotel.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;

/**
 * 自建 EMQX MQTT 平台错误码。
 *
 * <p>错误码段：1_002_025_xxx</p>
 */
public interface IotMqttErrorCodeConstants {

    ErrorCode IOT_DEVICE_MAC_EMPTY = new ErrorCode(1_002_025_001, "device_mac不能为空");
    ErrorCode IOT_DEVICE_MAC_INVALID = new ErrorCode(1_002_025_002, "device_mac格式错误，必须是12位HEX");
    ErrorCode IOT_DEVICE_NOT_IN_STOCK = new ErrorCode(1_002_025_003, "设备未入库或不存在，请先完成设备入库后再获取MQTT三元组");
    ErrorCode IOT_DEVICE_DELETED = new ErrorCode(1_002_025_004, "DEVICE_DELETED：设备已删除，禁止生成MQTT三元组");
    ErrorCode IOT_DEVICE_DISABLED = new ErrorCode(1_002_025_005, "DEVICE_DISABLED：设备已禁用，禁止生成MQTT三元组");
    ErrorCode IOT_DEVICE_MODEL_MISSING = new ErrorCode(1_002_025_006, "DEVICE_MODEL_MISSING：设备未绑定型号，禁止生成MQTT三元组");
    ErrorCode IOT_DEVICE_MODEL_NOT_FOUND = new ErrorCode(1_002_025_007, "DEVICE_MODEL_NOT_FOUND：设备型号不存在");
    ErrorCode IOT_DEVICE_MODEL_DISABLED = new ErrorCode(1_002_025_008, "DEVICE_MODEL_DISABLED：设备型号已禁用");
    ErrorCode IOT_PRODUCT_NOT_CONFIG = new ErrorCode(1_002_025_009, "IOT_PRODUCT_NOT_CONFIG：当前设备型号未配置MQTT产品");
    ErrorCode IOT_PRODUCT_DISABLED = new ErrorCode(1_002_025_010, "IOT_PRODUCT_DISABLED：MQTT产品未启用");
    ErrorCode IOT_PRODUCT_KEY_EMPTY = new ErrorCode(1_002_025_011, "PRODUCT_KEY_EMPTY：MQTT产品Key为空");
    ErrorCode IOT_AUTH_DISABLED = new ErrorCode(1_002_025_012, "DEVICE_AUTH_DISABLED：设备MQTT认证已禁用");
    ErrorCode IOT_DEVICE_SECRET_LOST = new ErrorCode(1_002_025_013, "DEVICE_SECRET_LOST：设备密钥丢失，请重置三元组");
    ErrorCode IOT_DEVICE_SECRET_DECRYPT_FAIL = new ErrorCode(1_002_025_014, "DEVICE_SECRET_DECRYPT_FAIL：设备密钥解密失败，请重置三元组");
    ErrorCode IOT_PRODUCT_CHANGED_NEED_RESET = new ErrorCode(1_002_025_015, "IOT_PRODUCT_CHANGED_NEED_RESET：设备产品已变化，请重置MQTT三元组");
    ErrorCode IOT_DEVICE_MAC_CHANGED_NEED_RESET = new ErrorCode(1_002_025_016, "DEVICE_MAC_CHANGED_NEED_RESET：设备MAC已变化，请重置MQTT三元组");
    ErrorCode IOT_CREDENTIAL_CREATE_FAIL = new ErrorCode(1_002_025_017, "IOT_CREDENTIAL_CREATE_FAIL：MQTT三元组生成失败，请稍后重试");
    ErrorCode IOT_MQTT_SECRET_KEY_INVALID = new ErrorCode(1_002_025_018, "IOT_MQTT_SECRET_KEY_INVALID：lkl.iot.mqtt.secret-key未配置或强度不足");

    ErrorCode IOT_PRODUCT_REGISTER_DISABLED = new ErrorCode(1_002_025_019, "PRODUCT_REGISTER_DISABLED：产品已关闭新设备动态注册");
    ErrorCode IOT_MANAGE_PRODUCT_NOT_FOUND = new ErrorCode(1_002_025_020, "IoT产品不存在");
    ErrorCode IOT_MANAGE_PRODUCT_MODEL_USED = new ErrorCode(1_002_025_021, "该硬件型号已绑定IoT产品");
    ErrorCode IOT_MANAGE_PRODUCT_KEY_USED = new ErrorCode(1_002_025_022, "ProductKey已存在");
    ErrorCode IOT_MANAGE_DEVICE_MAC_USED = new ErrorCode(1_002_025_023, "设备MAC已存在");
    ErrorCode IOT_MANAGE_DEVICE_BOUND = new ErrorCode(1_002_025_024, "设备已绑定房间，禁止删除");
    ErrorCode IOT_MANAGE_GATEWAY_INVALID = new ErrorCode(1_002_025_025, "目标设备不是网关设备");
    ErrorCode IOT_MANAGE_SUBDEVICE_INVALID = new ErrorCode(1_002_025_026, "目标设备不是网关子设备");
    ErrorCode IOT_MANAGE_TOPOLOGY_ROOM_REQUIRED = new ErrorCode(1_002_025_027, "子设备已绑定房间时，网关必须先建立门店/房间绑定，才能校验同门店拓扑");
    ErrorCode IOT_MANAGE_GROUP_IN_USE = new ErrorCode(1_002_025_028, "设备分组仍被设备使用，禁止删除");
    ErrorCode IOT_MANAGE_THING_MODEL_DUPLICATE = new ErrorCode(1_002_025_029, "同一产品下物模型标识符和类型已存在");
    ErrorCode IOT_MANAGE_TOPOLOGY_STORE_MISMATCH = new ErrorCode(1_002_025_030, "网关与子设备不属于同一门店，禁止建立拓扑");
    ErrorCode IOT_MANAGE_TOPOLOGY_CHILD_BOUND = new ErrorCode(1_002_025_031, "子设备已经绑定到其它网关，请先解绑后再绑定");
    ErrorCode IOT_MANAGE_TOPOLOGY_PARENT_MISMATCH = new ErrorCode(1_002_025_032, "子设备型号要求的父设备类型与当前网关不匹配");
    ErrorCode IOT_MANAGE_DEVICE_TOPOLOGY_BOUND = new ErrorCode(1_002_025_033, "设备仍存在有效网关拓扑关系，请先解除网关/子设备关系再删除");
    ErrorCode IOT_MANAGE_GATEWAY_LOCATION_REQUIRED = new ErrorCode(1_002_025_034, "网关尚未绑定安装房间，请先设置网关安装位置");
    ErrorCode IOT_MANAGE_SUBDEVICE_ROOM_REQUIRED = new ErrorCode(1_002_025_035, "子设备尚未绑定房间，请先完成房间设备绑定后再关联网关");
    ErrorCode IOT_MANAGE_STORE_PERMISSION_DENIED = new ErrorCode(1_002_025_036, "当前账号无此门店的设备操作权限");
    ErrorCode IOT_MANAGE_PRODUCT_CATEGORY_NOT_FOUND = new ErrorCode(1_002_025_037, "产品分类不存在");
    ErrorCode IOT_MANAGE_PRODUCT_CATEGORY_USED = new ErrorCode(1_002_025_038, "该产品分类已被产品使用，禁止删除");
    ErrorCode IOT_MANAGE_PRODUCT_MODEL_CHANGE_FORBIDDEN = new ErrorCode(1_002_025_039, "产品创建后不允许更换硬件型号，请新建产品");
    ErrorCode IOT_MANAGE_PRODUCT_KEY_CHANGE_FORBIDDEN = new ErrorCode(1_002_025_040, "产品创建后不允许修改ProductKey");
    ErrorCode IOT_MANAGE_PRODUCT_DEVICE_USED = new ErrorCode(1_002_025_041, "该产品型号下已有{}台设备，禁止删除产品");
    ErrorCode IOT_MANAGE_PRODUCT_BIND_USED = new ErrorCode(1_002_025_042, "该产品型号仍有{}条有效房间绑定，禁止删除产品");
    ErrorCode IOT_MANAGE_PRODUCT_VERSION_USED = new ErrorCode(1_002_025_043, "该产品已有{}条固件/版本记录，禁止删除产品");
    ErrorCode IOT_MANAGE_PRODUCT_AUTH_USED = new ErrorCode(1_002_025_044, "该产品已有{}条MQTT设备三元组，禁止删除产品");
    ErrorCode IOT_MANAGE_PRODUCT_IDENTITY_IN_USE = new ErrorCode(1_002_025_045, "产品硬件身份已被业务数据引用，禁止修改");
    ErrorCode IOT_MANAGE_PRODUCT_DEVICE_TYPE_INVALID = new ErrorCode(1_002_025_046, "设备类型不能为空、不存在或已停用");
    ErrorCode IOT_MANAGE_PRODUCT_NAME_EMPTY = new ErrorCode(1_002_025_047, "产品名称不能为空");
    ErrorCode IOT_MANAGE_PRODUCT_DEVICE_LEVEL_INVALID = new ErrorCode(1_002_025_048, "新增设备类型时必须选择设备层级：1主设备、2子设备、3独立设备");
    ErrorCode IOT_GATEWAY_OFFLINE = new ErrorCode(1_002_025_049, "GATEWAY_OFFLINE：当前网关 {} 不在线（{}），禁止下发指令");
    ErrorCode IOT_GATEWAY_NOT_IN_STOCK = new ErrorCode(1_002_025_050, "当前网关 {} 未入库或不存在，请先在设备管理中完成入库后再操作");

}

