package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 翼数设备同步明细")
@Data
public class BeancommDeviceSyncItemRespVO {

    @Schema(description = "我方绑定ID")
    private Long bindId;

    @Schema(description = "我方房间ID")
    private Long roomId;

    @Schema(description = "我方楼栋ID")
    private Long buildId;

    @Schema(description = "我方楼栋名称")
    private String localBuildName;

    @Schema(description = "我方楼层ID")
    private Long floorId;

    @Schema(description = "我方楼层名称")
    private String localFloorName;

    @Schema(description = "我方房号")
    private String localRoomNo;

    @Schema(description = "翼数楼栋，对方无楼栋，通常为--")
    private String beancommBuildName;

    @Schema(description = "翼数楼层")
    private String beancommFloorNo;

    @Schema(description = "翼数楼层名称")
    private String beancommFloorName;

    @Schema(description = "翼数房号")
    private String beancommRoomNo;

    @Schema(description = "翼数房间名称")
    private String beancommRoomName;

    @Schema(description = "翼数房间UUID")
    private String beancommRoomUuid;

    @Schema(description = "绑定角色：GATEWAY/POWER_SWITCH")
    private String bindRole;

    @Schema(description = "绑定角色名称")
    private String bindRoleName;

    @Schema(description = "设备位置序号")
    private Integer positionNo;

    @Schema(description = "翼数设备类型")
    private String beancommDeviceType;

    @Schema(description = "翼数设备名称")
    private String beancommDeviceName;

    @Schema(description = "翼数设备MAC")
    private String beancommMac;

    @Schema(description = "翼数设备dlocId")
    private Integer beancommDlocId;

    @Schema(description = "翼数设备naddr")
    private Integer beancommNaddr;

    @Schema(description = "开关路数")
    private Integer beancommSwitchNum;

    @Schema(description = "翼数在线状态")
    private String beancommOnlineStatus;

    @Schema(description = "同步状态：SYNCED/CREATED/UPDATED/DEVICE_NOT_FOUND/CONFLICT/ROOM_NOT_BOUND")
    private String syncStatus;

    @Schema(description = "说明")
    private String message;

    @Schema(description = "本条设备同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime beancommSyncTime;

    @Schema(description = "原始数据JSON")
    private String rawJson;
}
