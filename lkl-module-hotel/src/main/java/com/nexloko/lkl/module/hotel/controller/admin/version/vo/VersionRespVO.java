package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 版本升级 Response VO")
@Data
@ExcelIgnoreUnannotated
public class VersionRespVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "17648")
    @ExcelProperty("序号")
    private Long id;

    @Schema(description = "文件类型（1=智能门锁固件包，2=发卡器驱动包，3=固件升级包）", example = "1")
    @ExcelProperty("文件类型")
    private Integer fileType;

    @Schema(description = "别名")
    @ExcelProperty("别名")
    private String alias;

    @Schema(description = "协议版本")
    @ExcelProperty("协议版本")
    private String protocol;

    @Schema(description = "硬件型号")
    @ExcelProperty("硬件型号")
    private String deviceModel;

    @Schema(description = "固件版本")
    @ExcelProperty("固件版本")
    private String version;

    @Schema(description = "文件大小")
    @ExcelProperty("文件大小")
    private String fileSize;

    @Schema(description = "url地址", example = "https://www.iocoder.cn")
    @ExcelProperty("url地址")
    private String url;

    @Schema(description = "文件名")
    @ExcelProperty("文件名")
    private String original;

    @Schema(description = "创建时间")
    @ExcelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "状态（1=开启，0=关闭）", example = "2")
    @ExcelProperty("状态（1=开启，0=关闭）")
    private Integer status;

}