package com.nexloko.lkl.module.hotel.service.iot.impl;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.controller.admin.iot.vo.AppIotProvisionRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.service.iot.IotProvisionService;
import com.nexloko.lkl.module.hotel.util.iot.IotMacUtils;
import com.nexloko.lkl.module.hotel.util.iot.IotSecretUtils;
import com.nexloko.lkl.module.hotel.util.iot.IotMqttSecretKeyValidator;
import com.nexloko.lkl.module.hotel.util.iot.IotTopicUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.*;

/**
 * ESP32 免烧录 MQTT 三元组下发 Service 实现。
 */
@Slf4j
@Service
public class IotProvisionServiceImpl implements IotProvisionService {

    /**
     * device_secret 数据库存储加密主密钥。
     *
     * <p>开发、测试、生产环境都必须显式配置强随机密钥。</p>
     * <p>推荐生成方式：</p>
     * <pre>openssl rand -hex 32</pre>
     * <p>配置示例：</p>
     * <pre>lkl.iot.mqtt.secret-key: 64位HEX强随机密钥</pre>
     */
    @Value("${lkl.iot.mqtt.secret-key:}")
    private String mqttSecretKey;

    @Resource
    private DeviceMapper deviceMapper;
    @Resource
    private DeviceModelMapper deviceModelMapper;
    @Resource
    private IotProductMapper iotProductMapper;
    @Resource
    private IotDeviceAuthMapper iotDeviceAuthMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppIotProvisionRespVO provisionByDeviceMac(String rawDeviceMac, String requestIp) {
        String deviceMac = IotMacUtils.normalize(rawDeviceMac);

        log.info("[MQTT三元组][取证请求][deviceMac={}, requestIp={}]", deviceMac, requestIp);

        DeviceDO device = checkAndGetDevice(deviceMac);
        DeviceModelDO model = checkAndGetDeviceModel(device);
        IotProductDO product = checkAndGetIotProduct(model);

        IotDeviceAuthDO auth = iotDeviceAuthMapper.selectByDeviceDbId(device.getId());
        // registerEnabled 只控制“首次取证”。已经生成过三元组的设备必须仍可重取已有凭证，
        // 否则关闭动态注册会把存量设备一起误伤，和阿里云设备生命周期语义不一致。
        if (auth == null && Integer.valueOf(0).equals(product.getRegisterEnabled())) {
            throw exception(IOT_PRODUCT_REGISTER_DISABLED);
        }
        if (auth == null) {
            auth = createNewAuth(device, product, deviceMac, requestIp);
            try {
                iotDeviceAuthMapper.insert(auth);
            } catch (Exception ex) {
                log.error("[MQTT三元组][创建失败][deviceDbId={}, productKey={}, deviceMac={}]",
                        device.getId(), product.getProductKey(), deviceMac, ex);
                throw exception(IOT_CREDENTIAL_CREATE_FAIL);
            }
            log.info("[MQTT三元组][首次生成][deviceDbId={}, productKey={}, deviceMac={}, clientId={}]",
                    device.getId(), auth.getProductKey(), auth.getDeviceMac(), auth.getClientId());
        } else {
            validateExistingAuth(auth, product, deviceMac);
            syncAuthComputedFields(auth, product, requestIp);
            log.info("[MQTT三元组][返回已有][deviceDbId={}, productKey={}, deviceMac={}, clientId={}]",
                    device.getId(), auth.getProductKey(), auth.getDeviceMac(), auth.getClientId());
        }

        String deviceSecret = IotSecretUtils.decryptDeviceSecret(auth.getDeviceSecretCipher(), getCheckedMqttSecretKey());

        AppIotProvisionRespVO respVO = new AppIotProvisionRespVO();
        respVO.setDeviceMac(auth.getDeviceMac());
        respVO.setDeviceSecret(deviceSecret);
        respVO.setProductKey(auth.getProductKey());
        return respVO;
    }

    private DeviceDO checkAndGetDevice(String deviceMac) {
        DeviceDO device = deviceMapper.selectByDeviceMac(deviceMac);
        if (device == null) {
            log.warn("[MQTT三元组][拒绝取证][deviceMac={}][reason=设备未入库或不存在]", deviceMac);
            throw exception(IOT_DEVICE_NOT_IN_STOCK);
        }
        if (Boolean.TRUE.equals(device.getDeleted())) {
            throw exception(IOT_DEVICE_DELETED);
        }
        if (device.getStatus() != null && device.getStatus() == 0) {
            throw exception(IOT_DEVICE_DISABLED);
        }
        if (device.getModelId() == null) {
            throw exception(IOT_DEVICE_MODEL_MISSING);
        }
        return device;
    }

    private DeviceModelDO checkAndGetDeviceModel(DeviceDO device) {
        DeviceModelDO model = deviceModelMapper.selectById(device.getModelId());
        if (model == null) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }
        if (Boolean.TRUE.equals(model.getDeleted())) {
            throw exception(IOT_DEVICE_MODEL_NOT_FOUND);
        }
        if (model.getStatus() != null && model.getStatus() == 0) {
            throw exception(IOT_DEVICE_MODEL_DISABLED);
        }
        return model;
    }

    private IotProductDO checkAndGetIotProduct(DeviceModelDO model) {
        IotProductDO product = iotProductMapper.selectByModelId(model.getId());
        if (product == null) {
            throw exception(IOT_PRODUCT_NOT_CONFIG);
        }
        if (Boolean.TRUE.equals(product.getDeleted())) {
            throw exception(IOT_PRODUCT_NOT_CONFIG);
        }
        if (product.getStatus() == null || product.getStatus() != 1) {
            throw exception(IOT_PRODUCT_DISABLED);
        }
        if (product.getMqttEnabled() == null || product.getMqttEnabled() != 1) {
            throw exception(IOT_PRODUCT_DISABLED);
        }
        if (StrUtil.isBlank(product.getProductKey())) {
            throw exception(IOT_PRODUCT_KEY_EMPTY);
        }
        return product;
    }

    private IotDeviceAuthDO createNewAuth(DeviceDO device, IotProductDO product, String deviceMac, String requestIp) {
        String productKey = product.getProductKey();
        String deviceSecret = IotSecretUtils.randomDeviceSecret();
        String salt = IotSecretUtils.randomSalt();

        String clientId = IotTopicUtils.clientId(productKey, deviceMac);
        String username = IotTopicUtils.username(productKey, deviceMac);
        String passwordHash = IotSecretUtils.buildPasswordHash(deviceSecret, salt);
        String topicPrefix = IotTopicUtils.thingPrefix(productKey, deviceMac);
        String topicFilter = IotTopicUtils.topicFilter(productKey, deviceMac);
        int secretVersion = 1;
        String credentialHash = IotSecretUtils.buildCredentialHash(productKey, deviceMac, deviceSecret,
                clientId, username, secretVersion);
        String deviceSecretCipher = IotSecretUtils.encryptDeviceSecret(deviceSecret, getCheckedMqttSecretKey());

        LocalDateTime now = LocalDateTime.now();
        IotDeviceAuthDO auth = new IotDeviceAuthDO();
        auth.setTenantId(null);
        auth.setProductRefId(product.getId());
        auth.setProductKey(productKey);
        auth.setDeviceDbId(device.getId());
        auth.setDeviceMac(deviceMac);
        auth.setClientId(clientId);
        auth.setUsername(username);
        auth.setPasswordHash(passwordHash);
        auth.setSalt(salt);
        auth.setDeviceSecretCipher(deviceSecretCipher);
        auth.setDeviceSecretMask(IotSecretUtils.mask(deviceSecret));
        auth.setCredentialHash(credentialHash);
        auth.setSecretVersion(secretVersion);
        auth.setAuthStatus(1);
        auth.setProvisionStatus(1);
        auth.setProvisionCount(1);
        auth.setFirstProvisionTime(now);
        auth.setLastProvisionTime(now);
        auth.setLastProvisionIp(requestIp);
        auth.setMqttVersion(product.getMqttVersion() == null ? 4 : product.getMqttVersion());
        auth.setKeepalive(product.getDefaultKeepalive() == null ? 120 : product.getDefaultKeepalive());
        auth.setCleanSession(product.getCleanSession() == null ? 0 : product.getCleanSession());
        auth.setTopicPrefix(topicPrefix);
        auth.setTopicFilter(topicFilter);
        auth.setRemark("ESP32 HTTP免烧录三元组自动生成");
        auth.setCreator("iot-bootstrap");
        auth.setUpdater("iot-bootstrap");
        return auth;
    }

    private void validateExistingAuth(IotDeviceAuthDO auth, IotProductDO product, String deviceMac) {
        if (!Objects.equals(auth.getProductRefId(), product.getId())) {
            throw exception(IOT_PRODUCT_CHANGED_NEED_RESET);
        }
        if (!Objects.equals(auth.getProductKey(), product.getProductKey())) {
            throw exception(IOT_PRODUCT_CHANGED_NEED_RESET);
        }
        if (!Objects.equals(auth.getDeviceMac(), deviceMac)) {
            throw exception(IOT_DEVICE_MAC_CHANGED_NEED_RESET);
        }
        if (auth.getAuthStatus() == null || auth.getAuthStatus() != 1) {
            throw exception(IOT_AUTH_DISABLED);
        }
        if (StrUtil.isBlank(auth.getDeviceSecretCipher())) {
            throw exception(IOT_DEVICE_SECRET_LOST);
        }
        // 提前解密一次，保证接口不会把坏密文返回给设备。
        IotSecretUtils.decryptDeviceSecret(auth.getDeviceSecretCipher(), getCheckedMqttSecretKey());
    }

    /**
     * 对已有记录执行轻量修复：如果 clientId、username、topicPrefix 等由规则算出的字段为空或不一致，则自动同步。
     */
    private void syncAuthComputedFields(IotDeviceAuthDO auth, IotProductDO product, String requestIp) {
        String clientId = IotTopicUtils.clientId(auth.getProductKey(), auth.getDeviceMac());
        String username = IotTopicUtils.username(auth.getProductKey(), auth.getDeviceMac());
        String topicPrefix = IotTopicUtils.thingPrefix(auth.getProductKey(), auth.getDeviceMac());
        String topicFilter = IotTopicUtils.topicFilter(auth.getProductKey(), auth.getDeviceMac());

        boolean changed = false;
        if (!Objects.equals(auth.getClientId(), clientId)) {
            auth.setClientId(clientId);
            changed = true;
        }
        if (!Objects.equals(auth.getUsername(), username)) {
            auth.setUsername(username);
            changed = true;
        }
        if (!Objects.equals(auth.getTopicPrefix(), topicPrefix)) {
            auth.setTopicPrefix(topicPrefix);
            changed = true;
        }
        if (!Objects.equals(auth.getTopicFilter(), topicFilter)) {
            auth.setTopicFilter(topicFilter);
            changed = true;
        }
        if (auth.getMqttVersion() == null) {
            auth.setMqttVersion(product.getMqttVersion() == null ? 4 : product.getMqttVersion());
            changed = true;
        }
        if (auth.getKeepalive() == null) {
            auth.setKeepalive(product.getDefaultKeepalive() == null ? 120 : product.getDefaultKeepalive());
            changed = true;
        }
        if (auth.getCleanSession() == null) {
            auth.setCleanSession(product.getCleanSession() == null ? 0 : product.getCleanSession());
            changed = true;
        }

        auth.setProvisionStatus(Math.max(nullToZero(auth.getProvisionStatus()), 1));
        auth.setProvisionCount(nullToZero(auth.getProvisionCount()) + 1);
        auth.setLastProvisionTime(LocalDateTime.now());
        auth.setLastProvisionIp(requestIp);
        auth.setUpdater("iot-bootstrap");
        changed = true;

        if (changed) {
            iotDeviceAuthMapper.updateById(auth);
        }
    }

    /**
     * 每次使用前再次校验，避免启动后配置异常或测试绕过导致使用弱密钥。
     */
    private String getCheckedMqttSecretKey() {
        try {
            return IotMqttSecretKeyValidator.requireValid(mqttSecretKey);
        } catch (IllegalArgumentException ex) {
            log.error("[MQTT三元组][device_secret主密钥配置错误][property={}]",
                    IotMqttSecretKeyValidator.PROPERTY_NAME, ex);
            throw exception(IOT_MQTT_SECRET_KEY_INVALID);
        }
    }

    private int nullToZero(Integer value) {
        return value == null ? 0 : value;
    }

}
