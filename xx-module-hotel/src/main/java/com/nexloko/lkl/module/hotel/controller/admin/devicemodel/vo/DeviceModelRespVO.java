package com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 设备型号 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeviceModelRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "4332")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "产品名称，例如：门锁、取电开关、网关、发卡器", requiredMode = Schema.RequiredMode.REQUIRED, example = "门锁")
    @ExcelProperty("产品名称")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("设备类型")
    private Integer deviceType;

    @Schema(description = "协议版本，例如：20", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("协议版本")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如：01、02、03、A1、A2、10、50", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("硬件版本")
    private String hardwareVersion;

    @Schema(description = "设备层级：1主设备/网关，2子设备，3独立设备", example = "2")
    @ExcelProperty("设备层级")
    private Integer deviceLevel;

    @Schema(description = "子设备是否必须绑定父设备：0否，1是", example = "1")
    @ExcelProperty("是否必须父设备")
    private Integer parentRequired;

    @Schema(description = "父设备类型。当前统一为 7=网关", example = "7")
    @ExcelProperty("父设备类型")
    private Integer parentDeviceType;

    @Schema(description = "是否允许绑定到房间：0否，1是", example = "1")
    @ExcelProperty("允许房间绑定")
    private Integer roomBindable;

    @Schema(description = "默认控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL")
    @ExcelProperty("默认控制通道")
    private String controlChannelDefault;

    @Schema(description = "硬件配置说明")
    @ExcelProperty("硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能描述")
    @ExcelProperty("功能描述")
    private String functionDesc;

    @Schema(description = "状态：0禁用，1启用", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("状态")
    private Integer status;

    @Schema(description = "备注")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;
}
