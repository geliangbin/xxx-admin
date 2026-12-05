package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.Map;

@Schema(description = "管理后台 - 翼数房间设备展示 VO")
@Data
public class BeancommRoomDeviceRespVO {

    @Schema(description = "绑定ID")
    private Long bindId;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "房间ID")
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

    @Schema(description = "翼数房号")
    private String beancommRoomNo;

    @Schema(description = "绑定角色")
    private String bindRole;

    @Schema(description = "绑定角色名称")
    private String bindRoleName;

    @Schema(description = "设备序号")
    private Integer positionNo;

    @Schema(description = "我方设备MAC")
    private String deviceMac;

    @Schema(description = "我方产品名称")
    private String productName;

    @Schema(description = "翼数设备类型")
    private String beancommDeviceType;

    @Schema(description = "翼数设备名称")
    private String beancommDeviceName;

    @Schema(description = "翼数设备MAC")
    private String beancommMac;

    @Schema(description = "翼数dlocId")
    private Integer beancommDlocId;

    @Schema(description = "翼数naddr")
    private Integer beancommNaddr;

    @Schema(description = "翼数开关路数")
    private Integer beancommSwitchNum;

    @Schema(description = "翼数在线状态")
    private String beancommOnlineStatus;

    @Schema(description = "翼数最近状态JSON")
    private Map<String, Object> beancommLastStatus;

    @Schema(description = "翼数原始设备JSON")
    private Map<String, Object> beancommRawJson;

    @Schema(description = "翼数同步状态")
    private Integer beancommSyncStatus;

    @Schema(description = "翼数同步信息")
    private String beancommSyncMsg;

    @Schema(description = "翼数同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime beancommSyncTime;
}
