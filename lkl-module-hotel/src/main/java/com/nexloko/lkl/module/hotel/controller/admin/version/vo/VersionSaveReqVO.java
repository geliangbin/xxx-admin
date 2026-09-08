package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import com.nexloko.lkl.framework.common.validation.InEnum;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;

@Schema(description = "管理后台 - 产品统一固件版本新增/修改 Request VO")
@Data
public class VersionSaveReqVO {

    @Schema(description = "序号")
    private Long id;

    @Schema(description = "文件类型：1产品固件包、2设备驱动/配套包、3升级工具/APP", example = "1")
    @InEnum(value = VersionFileTypeEnum.class, message = "文件类型必须是 {value}")
    private Integer fileType;

    // 兼容版本管理旧页面：这三个关联字段可不传。
    // OTA 专用入口仍会完整传入 categoryId/productId/modelId，并继续走严格主数据校验。
    @Schema(description = "产品分类ID")
    private Long categoryId;

    @Schema(description = "产品ID")
    private Long productId;

    @Schema(description = "硬件型号ID（h_device_model.id）")
    private Long modelId;

    @Schema(description = "别名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "别名不能为空")
    private String alias;

    /**
     * 协议版本属于版本包自身属性，可以随固件版本变化，不要求与 h_device_model.protocol_version 一致。
     */
    @Schema(description = "协议版本", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "协议版本不能为空")
    private String protocol;

    /**
     * 硬件型号必须存在于 h_device_model.hardware_version；服务端会再次按该字段匹配并校验产品。
     */
    @Schema(description = "硬件型号编码", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "硬件型号不能为空")
    private String deviceModel;

    @Schema(description = "固件展示版本", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "固件版本不能为空")
    private String version;

    @Schema(description = "OTA协议版本码，F1/09 content 的1字节数值，范围0~255", example = "6")
    @Min(value = 0, message = "OTA版本码不能小于0")
    @Max(value = 255, message = "OTA版本码不能大于255")
    private Integer otaVersionCode;

    @Schema(description = "版本标记：test测试版本、release正式版本", example = "release")
    @Pattern(regexp = "^(test|release)$", message = "版本标记只能是 test 或 release")
    private String releaseType;

    @Schema(description = "文件大小（展示文本）")
    private String fileSize;

    @Schema(description = "文件字节数")
    private Long fileSizeBytes;

    @Schema(description = "文件MD5")
    private String fileMd5;

    @Schema(description = "稳定文件URL", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "固件文件不能为空")
    private String url;

    @Schema(description = "文件名")
    private String original;

    @Schema(description = "升级模式，默认 gateway")
    private String upgradeMode;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "状态：1开启，0禁用", example = "1")
    private Integer status;
}
