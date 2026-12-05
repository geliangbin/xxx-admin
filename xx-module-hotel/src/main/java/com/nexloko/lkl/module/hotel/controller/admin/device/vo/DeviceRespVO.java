package com.nexloko.lkl.module.hotel.controller.admin.device.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 设备管理 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeviceRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "8304")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "设备MAC地址，统一大写且去掉冒号/横杠/空格，全局唯一", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("设备MAC地址，统一大写且去掉冒号/横杠/空格，全局唯一")
    private String deviceMac;

    @Schema(description = "设备SN/二维码编号")
    @ExcelProperty("设备SN/二维码编号")
    private String deviceSn;

    @Schema(description = "设备名称", example = "王五")
    @ExcelProperty("设备名称")
    private String deviceName;

    @Schema(description = "产品名称：门锁/取电开关/网关/门禁等", example = "李四")
    @ExcelProperty("产品名称：门锁/取电开关/网关/门禁等")
    private String productName;

    @Schema(description = "设备型号ID，对应 h_device_model.id")
    @ExcelProperty("设备型号ID")
    private Long modelId;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @ExcelProperty("设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知")
    private Integer deviceType;

    @Schema(description = "设备来源：1工厂测试，2锁测试，3后台导入，4历史迁移", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("设备来源：1工厂测试，2锁测试，3后台导入，4历史迁移")
    private Integer deviceSource;

    @Schema(description = "协议版本，例如 20")
    @ExcelProperty("协议版本，例如 20")
    private String protocolVersion;

    @Schema(description = "硬件版本，例如 01、02、A1、A2")
    @ExcelProperty("硬件版本，例如 01、02、A1、A2")
    private String hardwareVersion;

    @Schema(description = "固件版本")
    @ExcelProperty("固件版本")
    private String firmwareVersion;

    @Schema(description = "硬件配置说明")
    @ExcelProperty("硬件配置说明")
    private String hardwareConfig;

    @Schema(description = "功能说明")
    @ExcelProperty("功能说明")
    private String functionDesc;

    @Schema(description = "激活状态：0未知，1未激活，2已激活，3测试模式", example = "2")
    @ExcelProperty("激活状态：0未知，1未激活，2已激活，3测试模式")
    private Integer activationStatus;

    @Schema(description = "锁体/设备状态码", example = "1")
    @ExcelProperty("锁体/设备状态码")
    private String lockStatus;

    @Schema(description = "电量百分比")
    @ExcelProperty("电量百分比")
    private Integer power;

    @Schema(description = "读卡扇区")
    @ExcelProperty("读卡扇区")
    private String readCardRegion;

    @Schema(description = "最后一次广播原始数据")
    @ExcelProperty("最后一次广播原始数据")
    private String lastBroadcast;

    @Schema(description = "最后一次广播时间")
    @ExcelProperty("最后一次广播时间")
    private LocalDateTime lastBroadcastTime;

    @Schema(description = "最新 lock_test_record ID", example = "7785")
    @ExcelProperty("最新 lock_test_record ID")
    private Long latestLockTestRecordId;

    @Schema(description = "最新 factory_test_record ID", example = "19718")
    @ExcelProperty("最新 factory_test_record ID")
    private Long latestFactoryTestRecordId;

    @Schema(description = "测试状态：0未测试，1测试通过，2测试失败", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @ExcelProperty("测试状态：0未测试，1测试通过，2测试失败")
    private Integer testStatus;

    @Schema(description = "绑定状态：0未绑定，1已绑定", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("绑定状态：0未绑定，1已绑定")
    private Integer bindStatus;

    @Schema(description = "在线状态：0未知/离线，1在线", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @ExcelProperty("在线状态：0未知/离线，1在线")
    private Integer onlineStatus;

    @Schema(description = "设备状态：1正常，2停用，3故障，4报废", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @ExcelProperty("设备状态：1正常，2停用，3故障，4报废")
    private Integer status;

    @Schema(description = "最后测试人员手机号")
    @ExcelProperty("最后测试人员手机号")
    private String testerPhone;

    @Schema(description = "最后安装人员手机号")
    @ExcelProperty("最后安装人员手机号")
    private String installerPhone;

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;


    @Schema(description = "绑定位置，格式：门店/楼栋/楼层/房间号", example = "总店/1号楼/3层/301")
    @ExcelProperty("绑定位置")
    private String bindLocation;

    @Schema(description = "当前登录账号是否无权操作原绑定门店；true 时仅展示绑定位置，不允许直接换绑", example = "false")
    private Boolean permissionDenied;

}
