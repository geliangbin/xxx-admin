package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "管理后台 - 翼数远程控制响应 VO")
@Data
public class BeancommRemoteControlRespVO {

    @Schema(description = "是否成功")
    private Boolean success;

    @Schema(description = "提示信息")
    private String message;

    @Schema(description = "我方门店ID")
    private Long storeId;

    @Schema(description = "我方房间ID")
    private Long roomId;

    @Schema(description = "我方订单ID")
    private Long orderId;

    @Schema(description = "房间设备绑定ID")
    private Long bindId;

    @Schema(description = "翼数酒店ID")
    private Long beancommHotelId;

    @Schema(description = "翼数房间UUID")
    private String beancommRoomUuid;

    @Schema(description = "翼数房号")
    private String beancommRoomNo;

    @Schema(description = "翼数设备MAC")
    private String deviceMac;

    @Schema(description = "翼数设备类型")
    private String beancommDeviceType;

    @Schema(description = "翼数设备名称")
    private String beancommDeviceName;

    @Schema(description = "执行动作")
    private String action;

    @Schema(description = "下发 payload")
    private Map<String, Object> payload;

    @Schema(description = "执行后的状态")
    private Map<String, Object> status;

    @Schema(description = "最新门锁/房间电量，0-100；如果回包为 255 或超范围则为空")
    private Integer power;

    @Schema(description = "最新门锁/房间电量文本，例如 80%")
    private String powerText;

    @Schema(description = "电量更新时间")
    private LocalDateTime powerReportTime;
}
