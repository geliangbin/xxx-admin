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
    ErrorCode IOT_DEVICE_NOT_IN_STOCK = new ErrorCode(1_002_025_003, "DEVICE_NOT_IN_STOCK：设备未入库，禁止生成MQTT三元组");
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

}
