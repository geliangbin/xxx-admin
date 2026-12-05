package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 设备绑定记录统一展示 VO。
 *
 * <p>一行代表一次设备关系变更事件：绑定 / 解绑 / 换绑。
 * ROOM 表示设备与门店/房间的归属关系；GATEWAY 表示子设备与上级网关的父子关系。</p>
 */
@Schema(description = "管理后台 - 设备绑定历史记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeviceBindRecordRespVO {

    @ExcelProperty("记录ID")
    private Long id;

    @ExcelProperty("设备ID")
    private Long deviceId;

    @ExcelProperty("设备名称")
    private String deviceName;

    @ExcelProperty("设备MAC")
    private String deviceMac;

    @ExcelProperty("设备类型")
    private Integer deviceType;

    @ExcelProperty("设备类型名称")
    private String deviceTypeName;

    @ExcelProperty("产品名称")
    private String productName;

    @ExcelProperty("操作类型")
    private Integer actionType;

    @ExcelProperty("操作类型名称")
    private String actionTypeName;

    @ExcelProperty("关系类型")
    private String relationType;

    @ExcelProperty("关系类型名称")
    private String relationTypeName;

    private Long oldBindId;
    private Long newBindId;

    private Long oldStoreId;
    @ExcelProperty("原门店")
    private String oldStoreName;

    private Long oldRoomId;
    private Long oldBuildId;
    private Long oldFloorId;
    @ExcelProperty("原房间/位置")
    private String oldRoomLabel;

    private Long newStoreId;
    @ExcelProperty("新门店")
    private String newStoreName;

    private Long newRoomId;
    private Long newBuildId;
    private Long newFloorId;
    @ExcelProperty("新房间/位置")
    private String newRoomLabel;

    @ExcelProperty("绑定角色")
    private String bindRole;

    @Schema(description = "网关位置历史快照：来自当次流水的 position，不使用当前绑定位置")
    @ExcelProperty("网关位置")
    private String position;

    @Schema(description = "原门店级网关位置；固定房间流转为空")
    private String oldPosition;

    @Schema(description = "新门店级网关位置；固定房间流转为空")
    private String newPosition;

    private Integer positionNo;
    private Integer primaryFlag;

    private Long gatewayBindId;
    private Long gatewayDeviceId;

    @ExcelProperty("上级网关")
    private String gatewayName;

    @ExcelProperty("上级网关MAC")
    private String gatewayMac;

    private Integer bindSource;
    private String bindSourceName;

    @ExcelProperty("控制通道")
    private String controlChannel;

    private Long operatorId;

    @ExcelProperty("操作人")
    private String operatorName;

    private String operatorPhone;

    @ExcelProperty("绑定对象")
    private String bindingObject;

    @ExcelProperty("变更说明")
    private String changeSummary;

    @ExcelProperty("备注")
    private String remark;

    @ExcelProperty("操作时间")
    private LocalDateTime createTime;

    @Schema(description = "网关拓扑当前关系状态：1当前仍绑定，0历史已解绑；仅 GATEWAY 详情使用")
    private Integer currentBindStatus;

    @Schema(description = "设备当前在线状态：1在线、0离线；不是绑定操作发生时的历史状态")
    private Integer onlineStatus;
    @Schema(description = "上级网关当前在线状态：1在线、0离线，非网关关系为空")
    private Integer gatewayOnlineStatus;
}
