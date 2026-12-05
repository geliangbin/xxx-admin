package com.nexloko.lkl.module.hotel.controller.admin.advertise.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 广告管理新增/修改 Request VO")
@Data
public class AdvertiseSaveReqVO {

    @Schema(description = "序号", example = "3105")
    private Long id;

    @Schema(description = "酒店id", example = "23003")
    private Long storeId;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "是否跳转（1=是，0=否）", example = "0")
    private Integer type;

    @Schema(description = "图片地址")
    private String imageUrl;

    @Schema(description = "图片跳转地址")
    private String imagePath;

    @Schema(description = "开始播放时间，格式：yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束播放时间，格式：yyyy-MM-dd HH:mm:ss")
    private String endTime;
}