package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 我方房间简单信息")
@Data
public class BeancommLocalRoomSimpleRespVO {

    @Schema(description = "房间ID")
    private Long id;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "楼栋ID")
    private Long buildId;

    @Schema(description = "楼栋名称")
    private String buildName;

    @Schema(description = "楼层ID")
    private Long floorId;

    @Schema(description = "楼层号")
    private String floorNo;

    @Schema(description = "楼层名称")
    private String floorName;

    @Schema(description = "房间名称")
    private String name;

    @Schema(description = "房间序号")
    private String num;

    @Schema(description = "房号")
    private String nickNum;

    @Schema(description = "展示名称")
    private String displayName;
}
