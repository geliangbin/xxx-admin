package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Schema(description = "管理后台 - 翼数房间同步结果")
@Data
public class BeancommRoomSyncResultVO {

    @Schema(description = "是否预览")
    private Boolean previewOnly;

    @Schema(description = "我方门店ID")
    private Long storeId;

    @Schema(description = "翼数酒店ID")
    private Long beancommHotelId;

    @Schema(description = "远程房间数量")
    private Integer remoteRoomCount = 0;

    @Schema(description = "成功匹配数量")
    private Integer matchedCount = 0;

    @Schema(description = "未匹配数量")
    private Integer unmatchedCount = 0;

    @Schema(description = "冲突数量")
    private Integer conflictCount = 0;

    @Schema(description = "本次执行时清理的旧房间映射数量")
    private Integer clearedCount = 0;

    @Schema(description = "本次同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime syncTime;

    @Schema(description = "匹配明细")
    private List<BeancommRoomMatchItemRespVO> items = new ArrayList<>();
}
