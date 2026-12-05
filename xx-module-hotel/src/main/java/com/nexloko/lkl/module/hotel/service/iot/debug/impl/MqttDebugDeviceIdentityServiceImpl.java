package com.nexloko.lkl.module.hotel.service.iot.debug.impl;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.LklGatewayMqttDebugDeviceIdentityRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.iot.debug.MqttDebugDeviceIdentityService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.Objects;

/**
 * h_device + h_device_model 设备身份识别实现。
 */
@Service
public class MqttDebugDeviceIdentityServiceImpl implements MqttDebugDeviceIdentityService {

    private static final String CODE_INVALID_MAC = "INVALID_MAC";
    private static final String CODE_DEVICE_NOT_FOUND = "DEVICE_NOT_FOUND";
    private static final String CODE_TYPE_MISMATCH = "TYPE_MISMATCH";
    private static final String CODE_MODEL_TYPE_MISMATCH = "MODEL_TYPE_MISMATCH";
    private static final String CODE_MODEL_NOT_FOUND = "MODEL_NOT_FOUND";
    private static final String CODE_ACCEPTED = "ACCEPTED";

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private DeviceModelMapper deviceModelMapper;

    @Override
    public LklGatewayMqttDebugDeviceIdentityRespVO identify(String mac, String expectedType) {
        String normalizedMac = normalizeMac(mac);
        String expected = normalizeExpectedType(expectedType);

        LklGatewayMqttDebugDeviceIdentityRespVO result = new LklGatewayMqttDebugDeviceIdentityRespVO();
        result.setInputMac(mac);
        result.setNormalizedMac(normalizedMac);
        result.setExpectedType(expected);
        result.setValidMac(isValidMac(normalizedMac));

        if (!result.isValidMac()) {
            return reject(result, CODE_INVALID_MAC, "MAC必须是12位十六进制字符，请重新输入正确的设备MAC");
        }

        DeviceDO device = deviceMapper.selectByDeviceMac(normalizedMac);
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            // 门锁是调试平台的“透传目标”：门锁可能尚未入库，但只要云端没有
            // 匹配到一个明确的非门锁设备，就不能因为缺少 h_device 记录而阻断
            // F0/04 绑定/解绑或其它带门锁 MAC 的调试命令。
            // 网关则必须先完成身份确认，后续还要继续做 EMQX 在线校验。
            if (EXPECTED_LOCK.equals(expected)) {
                result.setActualType("UNKNOWN");
                result.setAccepted(true);
                result.setCode(CODE_DEVICE_NOT_FOUND);
                result.setMessage("MAC " + normalizedMac
                        + " 尚未在设备库中入库，云端暂时无法确认设备类型；按门锁目标继续，绑定/解绑不强制要求入库");
                return result;
            }
            return reject(result, CODE_DEVICE_NOT_FOUND,
                    "MAC " + normalizedMac + " 未在设备库中入库，无法确认是网关，请先完成网关入库");
        }

        result.setDeviceFound(true);
        result.setDeviceId(device.getId());
        result.setDeviceType(device.getDeviceType());
        result.setDeviceTypeName(DeviceTypeEnum.ofType(device.getDeviceType()).getName());
        result.setActualType(actualTypeOf(device.getDeviceType()));
        result.setProductName(device.getProductName());
        result.setModelId(device.getModelId());
        result.setProtocolVersion(device.getProtocolVersion());
        result.setHardwareVersion(device.getHardwareVersion());
        result.setFirmwareVersion(device.getFirmwareVersion());
        result.setOnlineStatus(device.getOnlineStatus());
        result.setOnline(Integer.valueOf(1).equals(device.getOnlineStatus()));
        result.setActivationStatus(device.getActivationStatus());
        result.setBindStatus(device.getBindStatus());
        result.setDeviceStatus(device.getStatus());

        // 设备类型是第一优先级校验。即使型号主数据存在冲突，
        // 也必须先告诉调用方“当前设备不是网关/门锁”，不能被型号错误
        // 覆盖成普通在线或型号配置提示。
        if (isExpectedTypeMismatch(expected, result.getActualType())) {
            String expectedName = EXPECTED_GATEWAY.equals(expected) ? "网关" : "门锁";
            String actualName = "GATEWAY".equals(result.getActualType()) ? "网关"
                    : "LOCK".equals(result.getActualType()) ? "门锁" : result.getDeviceTypeName();
            return reject(result, CODE_TYPE_MISMATCH,
                    "当前设备不是" + expectedName + "：云端匹配为" + actualName
                            + "（" + result.getDisplayProductName() + "），请重新输入正确的" + expectedName + " MAC");
        }

        DeviceModelDO model = loadActiveModel(device.getModelId());
        if (model != null) {
            if (model.getDeviceType() != null
                    && !Objects.equals(model.getDeviceType(), device.getDeviceType())) {
                return reject(result, CODE_MODEL_TYPE_MISMATCH,
                        "设备类型与型号主数据不一致：设备是" + result.getDeviceTypeName()
                                + "，型号主数据是" + DeviceTypeEnum.ofType(model.getDeviceType()).getName()
                                + "，请先修正设备型号配置");
            }
            result.setModelId(model.getId());
            result.setModelName(model.getProductName());
            // 设备实际字段优先；历史设备字段为空时使用型号主数据补齐展示。
            if (!StringUtils.hasText(result.getProtocolVersion())) {
                result.setProtocolVersion(model.getProtocolVersion());
            }
            if (!StringUtils.hasText(result.getHardwareVersion())) {
                result.setHardwareVersion(model.getHardwareVersion());
            }
        }

        // 型号名称优先来自 h_device_model；旧数据至少有 h_device.product_name 时允许识别。
        if (!StringUtils.hasText(result.getModelName()) && !StringUtils.hasText(result.getProductName())) {
            // 已经由 h_device 明确识别为门锁时，型号主数据缺失只是展示告警，
            // 不是“不是门锁”。门锁调试目标不应因此被强制拦截。
            if (EXPECTED_LOCK.equals(expected) && EXPECTED_LOCK.equals(result.getActualType())) {
                result.setAccepted(true);
                result.setCode(CODE_MODEL_NOT_FOUND);
                result.setMessage("已识别为门锁，但尚未配置具体产品型号；允许继续进行门锁调试");
                return result;
            }
            return reject(result, CODE_MODEL_NOT_FOUND,
                    "MAC " + normalizedMac + " 已识别为" + result.getDeviceTypeName()
                            + "，但未配置具体产品型号，请先完善设备型号主数据");
        }

        result.setAccepted(true);
        result.setCode(CODE_ACCEPTED);
        result.setMessage(buildAcceptedMessage(result));
        return result;
    }

    @Override
    public LklGatewayMqttDebugDeviceIdentityRespVO requireGateway(String mac) {
        return require(mac, EXPECTED_GATEWAY);
    }

    @Override
    public LklGatewayMqttDebugDeviceIdentityRespVO requireLock(String mac) {
        return require(mac, EXPECTED_LOCK);
    }

    private LklGatewayMqttDebugDeviceIdentityRespVO require(String mac, String expectedType) {
        LklGatewayMqttDebugDeviceIdentityRespVO result = identify(mac, expectedType);
        if (!result.isAccepted()) {
            throw exception(HOTEL_MQTT_DEBUG_DEVICE_IDENTITY_408, result.getMessage());
        }
        return result;
    }

    private DeviceModelDO loadActiveModel(Long modelId) {
        if (modelId == null) {
            return null;
        }
        return deviceModelMapper.selectOne(new LambdaQueryWrapper<DeviceModelDO>()
                .eq(DeviceModelDO::getId, modelId)
                .eq(DeviceModelDO::getDeleted, false)
                .eq(DeviceModelDO::getStatus, 1)
                .last("LIMIT 1"));
    }

    private String buildAcceptedMessage(LklGatewayMqttDebugDeviceIdentityRespVO result) {
        StringBuilder message = new StringBuilder("已识别为")
                .append(result.getDeviceTypeName())
                .append("：")
                .append(result.getDisplayProductName());
        if (StringUtils.hasText(result.getHardwareVersion())) {
            message.append("，硬件型号").append(result.getHardwareVersion());
        }
        if (StringUtils.hasText(result.getProtocolVersion())) {
            message.append("，协议").append(result.getProtocolVersion());
        }
        return message.toString();
    }

    private LklGatewayMqttDebugDeviceIdentityRespVO reject(
            LklGatewayMqttDebugDeviceIdentityRespVO result, String code, String message) {
        result.setAccepted(false);
        result.setCode(code);
        result.setMessage(message);
        return result;
    }

    private boolean isExpectedTypeMismatch(String expectedType, String actualType) {
        if (expectedType == null || expectedType.isEmpty()) {
            return false;
        }
        return !expectedType.equals(actualType);
    }

    private String actualTypeOf(Integer deviceType) {
        if (Integer.valueOf(7).equals(deviceType)) {
            return EXPECTED_GATEWAY;
        }
        if (Integer.valueOf(1).equals(deviceType)) {
            return EXPECTED_LOCK;
        }
        if (deviceType == null || Integer.valueOf(99).equals(deviceType)) {
            return "UNKNOWN";
        }
        return "OTHER";
    }

    private String normalizeExpectedType(String expectedType) {
        if (expectedType == null) {
            return "";
        }
        String value = expectedType.trim().toUpperCase();
        if ("GATEWAY".equals(value) || "7".equals(value)) {
            return EXPECTED_GATEWAY;
        }
        if ("LOCK".equals(value) || "DOOR_LOCK".equals(value) || "1".equals(value)) {
            return EXPECTED_LOCK;
        }
        return "";
    }

    private boolean isValidMac(String mac) {
        return mac != null && mac.matches("^[0-9A-F]{12}$");
    }

    private String normalizeMac(String mac) {
        return mac == null ? "" : mac.trim()
                .replace(":", "")
                .replace("-", "")
                .replace(" ", "")
                .toUpperCase();
    }
}
