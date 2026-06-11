package com.nexloko.lkl.module.hotel.controller.admin.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import javax.validation.constraints.*;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 设备管理新增/修改 Request VO")
@Data
public class DeviceSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "8304")
    private Long id;

    @Schema(description = "设备MAC地址，统一大写且去掉冒号/横杠/空格，全局唯一", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "设备MAC地址，统一大写且去掉冒号/横杠/空格，全局唯一不能为空")
    private String deviceMac;

    @Schema(description = "设备SN/二维码编号")
    private String deviceSn;

    @Schema(description = "设备名称", example = "王五")
    private String deviceName;

    @Schema(description = "产品名称：门锁/取电开关/网关/门禁等", example = "李四")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知不能为空")
    private Integer deviceType;

    @Schema(description = "设备来源：1工厂测试，2锁测试，3后台导入，4历史迁移", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "设备来源：1工厂测试，2锁测试，3后台导入，4历史迁移不能为空")
    private Integer deviceSource;

    @Schema(description = "协议版本，例如 20")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如 01、02、A1、A2")
    private String hardwareVersion;

    @Schema(description = "固件版本")
    private String firmwareVersion;

    @Schema(description = "硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能说明")
    private String functionDesc;

    @Schema(description = "激活状态：0未知，1未激活，2已激活，3测试模式", example = "2")
    private Integer activationStatus;

    @Schema(description = "锁体/设备状态码", example = "1")
    private String lockStatus;

    @Schema(description = "电量百分比")
    private Integer power;

    @Schema(description = "读卡扇区")
    private String readCardRegion;

    @Schema(description = "最后一次广播原始数据")
    private String lastBroadcast;

    @Schema(description = "最后一次广播时间")
    private LocalDateTime lastBroadcastTime;

    @Schema(description = "最新 lock_test_record ID", example = "7785")
    private Long latestLockTestRecordId;

    @Schema(description = "最新 factory_test_record ID", example = "19718")
    private Long latestFactoryTestRecordId;

    @Schema(description = "测试状态：0未测试，1测试通过，2测试失败", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "测试状态：0未测试，1测试通过，2测试失败不能为空")
    private Integer testStatus;

    @Schema(description = "绑定状态：0未绑定，1已绑定", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "绑定状态：0未绑定，1已绑定不能为空")
    private Integer bindStatus;

    @Schema(description = "在线状态：0未知/离线，1在线", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "在线状态：0未知/离线，1在线不能为空")
    private Integer onlineStatus;

    @Schema(description = "设备状态：1正常，2停用，3故障，4报废", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "设备状态：1正常，2停用，3故障，4报废不能为空")
    private Integer status;

    @Schema(description = "最后测试人员手机号")
    private String testerPhone;

    @Schema(description = "最后安装人员手机号")
    private String installerPhone;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

}