package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/**
 * IoT 产品保存请求 VO。
 *
 * <p>产品管理是产品 + 硬件型号的统一维护入口：</p>
 * <ul>
 *     <li>创建产品时，由后端先创建 h_device_model，再创建 iot_product 并写入 model_id；</li>
 *     <li>修改产品时，同步修改 iot_product 与其关联的 h_device_model；</li>
 *     <li>设备类型由 h_device_type 统一维护；选择已有类型时传 deviceType，手工输入新类型时
 *         传 deviceTypeName + deviceLevel，后端在同一事务中自动创建类型编码。</li>
 * </ul>
 */
@Data
public class IotProductSaveReqVO {

    /** 新增为空，修改必传。 */
    private Long id;

    /** 关联 iot_product_category.id。 */
    @NotNull(message = "产品分类不能为空")
    private Long categoryId;

    /** 产品名称，同时写入 iot_product.product_name 与 h_device_model.product_name。 */
    @NotBlank(message = "产品名称不能为空")
    @Size(max = 64, message = "产品名称不能超过64个字符")
    private String productName;

    /**
     * 业务设备类型编码。既有类型沿用 1~9；自定义类型由 h_device_type 从 100 起自动生成。
     * 老版本前端只传该字段时仍兼容。
     */
    @Min(value = 1, message = "设备类型编码必须大于0")
    private Integer deviceType;

    /**
     * 设备类型名称。新类型允许手工输入，例如“摄像头”“智能门铃”。
     * 当 deviceType 为空且名称不存在时，后端自动写入 h_device_type。
     */
    @Size(max = 64, message = "设备类型名称不能超过64个字符")
    private String deviceTypeName;

    /**
     * 设备层级：1主设备/网关，2子设备，3独立设备。
     * 仅首次创建自定义设备类型时必需；已有类型以后端主数据为准。
     */
    @Min(value = 1, message = "设备层级只能为1、2、3")
    @Max(value = 3, message = "设备层级只能为1、2、3")
    private Integer deviceLevel;

    /** 协议版本为 1Byte HEX，例如 20。 */
    @NotBlank(message = "协议版本不能为空")
    @Pattern(regexp = "(?i)^(?:0x)?[0-9a-f]{2}$", message = "协议版本必须是1Byte HEX，例如20")
    private String protocolVersion;

    /** 硬件版本为 1Byte HEX，例如 01、A1、10、51。 */
    @NotBlank(message = "硬件版本不能为空")
    @Pattern(regexp = "(?i)^(?:0x)?[0-9a-f]{2}$", message = "硬件版本必须是1Byte HEX，例如01、A1、10、51")
    private String hardwareVersion;

    /** ProductKey；新增可为空（后端自动生成），修改时不可变。 */
    @Size(max = 64, message = "ProductKey不能超过64个字符")
    private String productKey;

    /** 状态：0 禁用，1 启用；同时同步到 h_device_model.status。 */
    @Min(value = 0, message = "状态只能为0或1")
    @Max(value = 1, message = "状态只能为0或1")
    private Integer status;
}
