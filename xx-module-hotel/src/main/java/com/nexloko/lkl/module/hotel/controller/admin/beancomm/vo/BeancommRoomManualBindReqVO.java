package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 手工绑定我方房间与翼数房间 Request VO")
@Data
public class BeancommRoomManualBindReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "我方房间ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "房间ID不能为空")
    private Long roomId;

    @Schema(description = "翼数房间UUID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "翼数房间UUID不能为空")
    private String beancommRoomUuid;

    @Schema(description = "翼数房号", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "翼数房号不能为空")
    private String beancommRoomNo;

    @Schema(description = "翼数房间名称")
    private String beancommRoomName;

    @Schema(description = "翼数楼层")
    private String beancommFloorNo;

    @Schema(description = "翼数楼层名称")
    private String beancommFloorName;
}
