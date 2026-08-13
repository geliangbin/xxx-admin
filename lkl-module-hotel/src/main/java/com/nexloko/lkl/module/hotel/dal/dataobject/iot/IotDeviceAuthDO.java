package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * MQTT 设备三元组认证 DO。
 *
 * <p>设备端只返回 product_key、device_mac、device_secret。</p>
 * <p>EMQX 认证使用 client_id、username、password_hash、salt。</p>
 */
@TableName("iot_device_auth")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class IotDeviceAuthDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long productRefId;

    private String productKey;

    private Long deviceDbId;

    private String deviceMac;

    private String clientId;

    private String username;

    private String passwordHash;

    private String salt;

    private String deviceSecretCipher;

    private String deviceSecretMask;

    private String credentialHash;

    private Integer secretVersion;

    /** 认证状态：0禁用，1启用，2冻结，3待轮换 */
    private Integer authStatus;

    /** 下发状态：0未下发，1已下发，2已激活，3已重置 */
    private Integer provisionStatus;

    private Integer provisionCount;

    private LocalDateTime firstProvisionTime;

    private LocalDateTime lastProvisionTime;

    private String lastProvisionIp;

    private Integer mqttVersion;

    private Integer keepalive;

    private Integer cleanSession;

    private String topicPrefix;

    private String topicFilter;

    private LocalDateTime lastAuthTime;

    private LocalDateTime lastAuthFailTime;

    private String lastAuthFailReason;

    private String remark;

}
