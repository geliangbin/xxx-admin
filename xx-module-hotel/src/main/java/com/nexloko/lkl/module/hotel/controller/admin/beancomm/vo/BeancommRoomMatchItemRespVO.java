package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 翼数房间匹配明细")
@Data
public class BeancommRoomMatchItemRespVO {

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

    @Schema(description = "我方楼层号")
    private String localFloorNo;

    @Schema(description = "我方房号")
    private String localRoomNo;

    @Schema(description = "翼数房间UUID")
    private String beancommRoomUuid;

    @Schema(description = "翼数楼层")
    private String beancommFloorNo;

    @Schema(description = "翼数楼层名称")
    private String beancommFloorName;

    @Schema(description = "翼数房号")
    private String beancommRoomNo;

    @Schema(description = "翼数房间名称")
    private String beancommRoomName;

    @Schema(description = "匹配状态：MATCHED/LOCAL_NOT_FOUND/REMOTE_NOT_FOUND/DUPLICATE/FLOOR_ROOM_DUPLICATE")
    private String matchStatus;

    @Schema(description = "说明")
    private String message;

    @Schema(description = "本条房间映射同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime beancommSyncTime;

    @Schema(description = "原始数据JSON，排查字段映射时使用")
    private String rawJson;
}
