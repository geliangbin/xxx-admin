package com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 设备型号 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeviceModelRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "4332")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "产品名称，例如：门锁、取电开关、网关、发卡器", requiredMode = Schema.RequiredMode.REQUIRED, example = "耐客斯")
    @ExcelProperty("产品名称，例如：门锁、取电开关、网关、发卡器")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁")
    private Integer deviceType;

    @Schema(description = "协议版本，例如：20", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("协议版本，例如：20")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如：01、02、03、A1、A2、10、50", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("硬件版本，例如：01、02、03、A1、A2、10、50")
    private String hardwareVersion;

    @Schema(description = "硬件配置说明")
    @ExcelProperty("硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能描述")
    @ExcelProperty("功能描述")
    private String functionDesc;

    @Schema(description = "状态：0禁用，1启用", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("状态：0禁用，1启用")
    private Integer status;

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}