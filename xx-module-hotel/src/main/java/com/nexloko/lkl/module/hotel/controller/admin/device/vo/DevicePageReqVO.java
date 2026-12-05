package com.nexloko.lkl.module.hotel.controller.admin.device.vo;

import lombok.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 设备管理分页 Request VO")
@Data
public class DevicePageReqVO extends PageParam {

    @Schema(description = "当前绑定目标门店ID；绑定候选搜索时用于服务端门店权限校验", example = "66")
    private Long storeId;

    @Schema(description = "设备MAC地址，统一大写且去掉冒号/横杠/空格，全局唯一")
    private String deviceMac;

    @Schema(description = "绑定弹窗模糊搜索关键字：支持 MAC / SN / 设备名称 / 产品名称")
    private String keyword;

    @Schema(description = "设备SN/二维码编号")
    private String deviceSn;

    @Schema(description = "设备名称", example = "王五")
    private String deviceName;

    @Schema(description = "产品名称：门锁/取电开关/网关/门禁等", example = "李四")
    private String productName;

    @Schema(description = "设备类型：1门锁，2干接点模块，3门锁模块，4取电开关，5蓝牙485模块，6发卡器，7网关，8梯禁，9门禁，99未知", example = "2")
    private Integer deviceType;

    @Schema(description = "设备型号ID，对应 h_device_model.id")
    private Long modelId;

    @Schema(description = "设备来源：1工厂测试，2锁测试，3后台导入，4历史迁移")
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
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] lastBroadcastTime;

    @Schema(description = "最新 lock_test_record ID", example = "7785")
    private Long latestLockTestRecordId;

    @Schema(description = "最新 factory_test_record ID", example = "19718")
    private Long latestFactoryTestRecordId;

    @Schema(description = "测试状态：0未测试，1测试通过，2测试失败", example = "2")
    private Integer testStatus;

    @Schema(description = "绑定状态：0未绑定，1已绑定", example = "1")
    private Integer bindStatus;

    @Schema(description = "在线状态：0未知/离线，1在线", example = "2")
    private Integer onlineStatus;

    @Schema(description = "设备状态：1正常，2停用，3故障，4报废", example = "2")
    private Integer status;

    @Schema(description = "最后测试人员手机号")
    private String testerPhone;

    @Schema(description = "最后安装人员手机号")
    private String installerPhone;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "设备类型",example = "BLE：蓝牙； WIFI：wifi")
    private String subType;

}