package com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 设备型号新增/修改 Request VO")
@Data
public class DeviceModelSaveReqVO {

    @Schema(description = "主键ID", example = "4332")
    private Long id;

    @Schema(description = "产品名称，例如：门锁、取电开关、网关、发卡器", requiredMode = Schema.RequiredMode.REQUIRED, example = "门锁")
    @NotEmpty(message = "产品名称不能为空")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "设备类型不能为空")
    private Integer deviceType;

    @Schema(description = "协议版本，例如：20", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "协议版本不能为空")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如：01、02、03、A1、A2、10、50", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "硬件版本不能为空")
    private String hardwareVersion;

    @Schema(description = "设备层级：1主设备/网关，2子设备，3独立设备。不传则后端按设备类型自动填充")
    private Integer deviceLevel;

    @Schema(description = "子设备是否必须绑定父设备：0否，1是。不传则后端按设备层级自动填充")
    private Integer parentRequired;

    @Schema(description = "父设备类型。当前统一为 7=网关。不传则后端自动填充")
    private Integer parentDeviceType;

    @Schema(description = "是否允许绑定到房间：0否，1是。不传则后端自动填充")
    private Integer roomBindable;

    @Schema(description = "默认控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL。不传则后端自动填充")
    private String controlChannelDefault;

    @Schema(description = "硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能描述")
    private String functionDesc;

    @Schema(description = "状态：0禁用，1启用", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态不能为空")
    private Integer status;

    @Schema(description = "备注")
    private String remark;
}
