package com.nexloko.lkl.module.hotel.controller.admin.advertise.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 广告管理分页 Request VO")
@Data
public class AdvertisePageReqVO extends PageParam {

    @Schema(description = "酒店id", example = "23003")
    private Long storeId;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "是否跳转（1=是，2=否）", example = "2")
    private Boolean type;

    @Schema(description = "图片地址", example = "https://www.iocoder.cn")
    private String imageUrl;

    @Schema(description = "图片跳转地址")
    private String imagePath;

    @Schema(description = "开始播放时间，格式：yyyy-MM-dd HH:mm:ss")
    private String beginTime;

    @Schema(description = "结束播放时间，格式：yyyy-MM-dd HH:mm:ss")
    private String endTime;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}