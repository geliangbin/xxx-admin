package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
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

    @Schema(description = "本次执行时清理的旧设备绑定数量")
    private Integer clearedCount = 0;

    @Schema(description = "本次同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime syncTime;

    @Schema(description = "明细")
    private List<BeancommDeviceSyncItemRespVO> items = new ArrayList<>();
}
