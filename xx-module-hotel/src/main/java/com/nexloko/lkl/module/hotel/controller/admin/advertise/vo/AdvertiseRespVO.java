package com.nexloko.lkl.module.hotel.controller.admin.advertise.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 广告管理 Response VO")
@Data
@ExcelIgnoreUnannotated
public class AdvertiseRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "3105")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "酒店id", example = "23003")
    @ExcelProperty("酒店id")
    private Long storeId;

    @Schema(description = "标题")
    @ExcelProperty("标题")
    private String title;

    @Schema(description = "是否跳转（1=是，2=否）", example = "2")
    @ExcelProperty("是否跳转（1=是，2=否）")
    private Boolean type;

    @Schema(description = "图片地址", example = "https://www.iocoder.cn")
    @ExcelProperty("图片地址")
    private String imageUrl;

    @Schema(description = "图片跳转地址")
    @ExcelProperty("图片跳转地址")
    private String imagePath;

    @Schema(description = "开始播放时间")
    @ExcelProperty("开始播放时间")
    private LocalDateTime beginTime;

    @Schema(description = "接收播放时间")
    @ExcelProperty("接收播放时间")
    private LocalDateTime endTime;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}
