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
    /** h_device_model.device_type：1门锁、4取电、7网关等 */
    private Integer businessDeviceType;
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
    /** 兼容旧接口保留，不再在产品管理页统计设备数量。 */
    private Long deviceCount;
    private LocalDateTime createTime;
}
