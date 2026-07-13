package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 翼数酒店重新绑定并全量同步结果")
@Data
public class BeancommRebindSyncResultVO {

    @Schema(description = "我方门店ID")
    private Long storeId;

    @Schema(description = "翼数酒店ID")
    private Long beancommHotelId;

    @Schema(description = "翼数酒店名称")
    private String beancommHotelName;

    @Schema(description = "酒店绑定是否发生变化")
    private Boolean hotelChanged;

    @Schema(description = "切换酒店时清理的旧房间映射数量")
    private Integer clearedRoomCount = 0;

    @Schema(description = "切换酒店时清理的旧翼数设备绑定数量")
    private Integer clearedDeviceBindCount = 0;

    @Schema(description = "房间映射同步结果")
    private BeancommRoomSyncResultVO roomResult;

    @Schema(description = "房间设备同步结果")
    private BeancommDeviceSyncResultVO deviceResult;

    @Schema(description = "本次全量同步完成时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime syncTime;
}
