package com.nexloko.lkl.module.openapi.controller.open.room.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "第三方API - 房间列表响应")
@Data
public class RoomListRespVO {

    @Schema(description = "房间ID")
    private Long roomId;

    @Schema(description = "房间号")
    private String roomNo;

    @Schema(description = "房型ID")
    private Long roomTypeId;

    @Schema(description = "房型名称")
    private String roomTypeName;

//    @Schema(description = "楼栋ID")
//    private Long buildingId;

//    @Schema(description = "楼栋名称")
//    private String buildingName;

//    @Schema(description = "楼层ID")
//    private Long floorId;
//
//    @Schema(description = "楼层名称")
//    private String floorName;

}