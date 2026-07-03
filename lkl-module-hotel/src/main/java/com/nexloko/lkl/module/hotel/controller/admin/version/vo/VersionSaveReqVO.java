package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.validation.InEnum;
import com.nexloko.lkl.module.hotel.enums.version.VersionFileTypeEnum;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 版本升级新增/修改 Request VO")
@Data
public class VersionSaveReqVO {

    @Schema(description = "序号", requiredMode = Schema.RequiredMode.REQUIRED, example = "17648")
    private Long id;

    @Schema(description = "文件类型（1=智能门锁固件包，2=发卡器驱动包，3=固件升级包），默认 1=智能门锁固件包", example = "1")
    @InEnum(value = VersionFileTypeEnum.class, message = "文件类型必须是 {value}")
    private Integer fileType;

    @Schema(description = "别名")
    private String alias;

    @Schema(description = "协议版本")
    private String protocol;

    @Schema(description = "硬件型号")
    private String deviceModel;

    @Schema(description = "固件版本")
    private String version;

    @Schema(description = "文件大小")
    private String fileSize;

    @Schema(description = "url地址", example = "https://www.iocoder.cn")
    private String url;

    @Schema(description = "文件名")
    private String original;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "状态（1=开启，0=关闭）", example = "2")
    private Integer status;

}