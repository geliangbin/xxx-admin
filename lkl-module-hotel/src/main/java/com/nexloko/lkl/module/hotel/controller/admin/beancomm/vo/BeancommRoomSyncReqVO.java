package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;

@Schema(description = "管理后台 - 同步翼数房间/设备 Request VO")
@Data
public class BeancommRoomSyncReqVO {

    @Schema(description = "我方门店ID", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "是否只预览，不落库。true=只返回匹配结果；false=写入数据库")
    private Boolean previewOnly = false;

    @Schema(description = "页码，默认1")
    private Integer page = 1;

    @Schema(description = "每页条数，默认100")
    private Integer limit = 100;
}
