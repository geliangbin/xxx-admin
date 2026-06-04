package com.nexloko.lkl.module.hotel.controller.admin.devicemodel.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 设备型号分页 Request VO")
@Data
public class DeviceModelPageReqVO extends PageParam {

    @Schema(description = "产品名称，例如：门锁、取电开关、网关、发卡器", example = "耐客斯")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁", example = "1")
    private Integer deviceType;

    @Schema(description = "协议版本，例如：20")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如：01、02、03、A1、A2、10、50")
    private String hardwareVersion;

    @Schema(description = "硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能描述")
    private String functionDesc;

    @Schema(description = "状态：0禁用，1启用", example = "1")
    private Integer status;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}