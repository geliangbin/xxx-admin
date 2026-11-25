package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class IotProductRespVO {
    private Long id;
    private String name;

    /** h_device_model.id */
    private Long modelId;
    /** 型号展示名称，例如：蓝牙网关 / P20-H51 */
    private String modelName;
    /** h_device_model.device_type：业务设备类型编码 */
    private Integer businessDeviceType;
    /** h_device_type.type_name：动态设备类型名称 */
    private String deviceTypeName;
    /** h_device_model.protocol_version */
    private String protocolVersion;
    /** h_device_model.hardware_version */
    private String hardwareVersion;
    /** h_device_model.device_level：1网关、2子设备、3独立设备 */
    private Integer deviceLevel;

    private String productKey;
    private String productSecret;
    private Boolean registerEnabled;
    private Long protocolId;
    private Long categoryId;
    private String categoryName;
    private String icon;
    private String picUrl;
    private String description;
    private Integer status;

    /** 兼容旧页面：连接形态 0直连/独立、1网关子设备、2网关设备 */
    private Integer deviceType;
    private Integer netType;
    private String protocolType;
    private String serializeType;
    /** 当前产品型号下的设备总数，实时从 h_device 按 model_id 统计。 */
    private Long deviceCount;
    /** 当前房间已绑定该型号设备的 MAC；仅 store-products 传 roomId 时回填。 */
    private String boundMac;
    private LocalDateTime createTime;
}
