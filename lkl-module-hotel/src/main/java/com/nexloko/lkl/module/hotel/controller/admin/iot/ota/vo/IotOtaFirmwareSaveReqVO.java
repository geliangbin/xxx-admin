package com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;

/**
 * 自有 IoT OTA 固件保存参数。
 */
@Data
public class IotOtaFirmwareSaveReqVO {

    private Long id;

    @NotBlank(message = "固件名称不能为空")
    private String name;

    private String description;

    /** 创建时必填；更新时前端只提交可编辑字段，因此允许为空。 */
    private Long productId;

    /** 创建时必填；更新时保持原版本不变，因此允许为空。 */
    private String version;

    /** 创建时必填；更新时保持原文件不变，因此允许为空。 */
    private String fileUrl;

    /** 仅网关产品需要；非网关产品由版本服务统一清空。 */
    @Min(value = 0, message = "OTA版本码不能小于0")
    @Max(value = 255, message = "OTA版本码不能大于255")
    private Integer otaVersionCode;

    private Long fileSize;

    private String fileDigestAlgorithm;

    private String fileDigestValue;
}
