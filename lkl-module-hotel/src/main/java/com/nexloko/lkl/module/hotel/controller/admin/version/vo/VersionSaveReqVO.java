package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import com.nexloko.lkl.framework.common.validation.InEnum;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Schema(description = "管理后台 - 产品统一固件版本新增/修改 Request VO")
@Data
public class VersionSaveReqVO {

    @Schema(description = "序号")
    private Long id;

    @Schema(description = "文件类型：1产品固件包、2设备驱动/配套包、3升级工具/APP", example = "1")
    @InEnum(value = VersionFileTypeEnum.class, message = "文件类型必须是 {value}")
    private Integer fileType;

    @Schema(description = "产品分类ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "产品分类不能为空")
    private Long categoryId;

    @Schema(description = "产品ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "产品不能为空")
    private Long productId;

    @Schema(description = "硬件型号ID（h_device_model.id）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "硬件型号不能为空")
    private Long modelId;

    @Schema(description = "别名", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "别名不能为空")
    private String alias;

    /**
     * 兼容字段。前端可以回显/提交，但服务端最终以 h_device_model 为准覆盖。
     */
    @Schema(description = "协议版本（服务端以硬件型号主数据为准）")
    private String protocol;

    /** 兼容字段，服务端以 h_device_model.hardware_version 为准覆盖。 */
    @Schema(description = "硬件型号编码（服务端以硬件型号主数据为准）")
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
