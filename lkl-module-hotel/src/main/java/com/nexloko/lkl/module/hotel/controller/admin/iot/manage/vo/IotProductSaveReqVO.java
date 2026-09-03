package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * IoT 产品保存请求 VO
 *
 * 用于新增或修改 IoT 产品信息。
 */
@Data
public class IotProductSaveReqVO {

    /**
     * 产品 ID
     *
     * 新增时为空，修改时必填。
     */
    private Long id;

    /**
     * 产品名称
     */
    @NotBlank(message = "产品名称不能为空")
    private String name;

    /**
     * 硬件型号 ID
     */
    @NotNull(message = "硬件型号不能为空")
    private Long modelId;

    /**
     * 产品唯一标识 Key
     */
    private String productKey;

    /**
     * 产品分类 ID
     */
    private Long categoryId;

    /**
     * 是否启用设备注册
     */
    private Boolean registerEnabled;

    /**
     * 通信协议 ID
     */
    private Long protocolId;

    /**
     * 联网类型
     *
     * 具体取值以项目中的枚举定义为准。
     */
    private Integer netType;

    /**
     * 协议类型
     *
     * 例如 MQTT、HTTP、TCP 等，
     * 具体以项目实际定义为准。
     */
    private String protocolType;

    /**
     * 序列化类型
     *
     * 例如 JSON、HEX、二进制等，
     * 具体以项目实际定义为准。
     */
    private String serializeType;

    /**
     * 产品图标
     */
    private String icon;

    /**
     * 产品图片地址
     */
    private String picUrl;

    /**
     * 产品描述
     */
    private String description;

    /**
     * 产品状态
     *
     * 具体取值以项目中的状态枚举定义为准。
     */
    private Integer status;

    /**
     * 设备类型
     *
     * 例如：
     * 网关设备、直连设备、网关子设备等。
     *
     * 具体取值以项目中的设备类型枚举定义为准。
     */
    private Integer deviceType;

}
