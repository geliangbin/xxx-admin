package com.nexloko.lkl.module.hotel.dal.dataobject.iot;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

/**
 * MQTT 产品身份 DO。
 *
 * <p>最终 Topic 使用：sys/${product_key}/${device_mac}/thing/...</p>
 */
@TableName("iot_product")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
public class IotProductDO extends BaseDO {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    /** 关联 h_device_model.id */
    private Long modelId;

    private String productName;

    /** 业务硬件类型：1门锁、4取电、7网关等。禁止与连接形态混用。 */
    private Integer deviceType;

    /** 连接形态：0直连/独立设备，1网关子设备，2网关设备。 */
    private Integer connectType;

    private Long categoryId;

    /** MQTT 产品 Key，设备端返回字段 product_key */
    private String productKey;

    /** 产品密钥密文，预留 HTTP 请求签名使用，不返回设备 */
    private String productSecretCipher;

    /** 是否允许“尚无认证记录”的设备首次动态取证。 */
    private Integer registerEnabled;

    private Long protocolId;
    private Integer netType;
    private String protocolType;
    private String serializeType;
    private String icon;
    private String picUrl;
    private String description;

    private String topicTemplate;

    private Integer mqttEnabled;

    private Integer mqttVersion;

    private Integer defaultQos;

    private Integer defaultKeepalive;

    private Integer cleanSession;

    private String authAlgorithm;

    private String saltPosition;

    private Integer secretVersion;

    /** 状态：0禁用，1启用 */
    private Integer status;

    private String remark;

}
