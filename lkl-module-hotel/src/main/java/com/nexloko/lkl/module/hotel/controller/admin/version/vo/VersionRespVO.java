package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 产品统一固件版本 Response VO")
@Data
@ExcelIgnoreUnannotated
public class VersionRespVO {

    @ExcelProperty("序号")
    private Long id;

    @ExcelProperty("文件类型")
    private Integer fileType;

    @ExcelProperty("产品分类ID")
    private Long categoryId;
    @ExcelProperty("产品分类")
    private String categoryName;

    @ExcelProperty("产品ID")
    private Long productId;
    @ExcelProperty("产品")
    private String productName;

    @ExcelProperty("型号ID")
    private Long modelId;
    @ExcelProperty("设备类型")
    private Integer deviceType;

    @ExcelProperty("别名")
    private String alias;
    @ExcelProperty("协议版本")
    private String protocol;
    @ExcelProperty("硬件型号")
    private String deviceModel;
    @ExcelProperty("固件版本")
    private String version;
    @ExcelProperty("版本标记")
    private String releaseType;

    @ExcelProperty("文件大小")
    private String fileSize;
    private Long fileSizeBytes;
    private String fileMd5;

    @ExcelProperty("URL地址")
    private String url;
    @ExcelProperty("文件名")
    private String original;
    private String upgradeMode;

    @ExcelProperty("创建时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime createTime;

    /** 继承自 BaseDO.updateTime，由 MyBatis-Plus INSERT_UPDATE 自动填充。 */
    @ExcelProperty("更新时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime updateTime;

    @ExcelProperty("备注")
    private String remark;
    @ExcelProperty("状态（1开启，0禁用）")
    private Integer status;
}
