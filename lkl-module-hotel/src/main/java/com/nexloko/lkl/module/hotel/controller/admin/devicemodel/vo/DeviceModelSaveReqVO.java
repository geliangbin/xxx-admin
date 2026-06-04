package com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 设备型号新增/修改 Request VO")
@Data
public class DeviceModelSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "4332")
    private Long id;

    @Schema(description = "产品名称，例如：门锁、取电开关、网关、发卡器", requiredMode = Schema.RequiredMode.REQUIRED, example = "耐客斯")
    @NotEmpty(message = "产品名称，例如：门锁、取电开关、网关、发卡器不能为空")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁不能为空")
    private Integer deviceType;

    @Schema(description = "协议版本，例如：20", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "协议版本，例如：20不能为空")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如：01、02、03、A1、A2、10、50", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "硬件版本，例如：01、02、03、A1、A2、10、50不能为空")
    private String hardwareVersion;

    @Schema(description = "硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能描述")
    private String functionDesc;

    @Schema(description = "状态：0禁用，1启用", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "状态：0禁用，1启用不能为空")
    private Integer status;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

}