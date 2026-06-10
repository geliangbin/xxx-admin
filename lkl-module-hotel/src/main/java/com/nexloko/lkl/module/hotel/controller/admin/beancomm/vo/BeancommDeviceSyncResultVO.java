package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Schema(description = "管理后台 - 翼数设备同步结果")
@Data
public class BeancommDeviceSyncResultVO {

    @Schema(description = "是否预览")
    private Boolean previewOnly;

    @Schema(description = "我方门店ID")
    private Long storeId;

    @Schema(description = "翼数酒店ID")
    private Long beancommHotelId;

    @Schema(description = "处理房间数量")
    private Integer roomCount = 0;

    @Schema(description = "成功同步数量")
    private Integer syncedCount = 0;

    @Schema(description = "失败数量")
    private Integer failCount = 0;

    @Schema(description = "明细")
    private List<BeancommDeviceSyncItemRespVO> items = new ArrayList<>();
}
