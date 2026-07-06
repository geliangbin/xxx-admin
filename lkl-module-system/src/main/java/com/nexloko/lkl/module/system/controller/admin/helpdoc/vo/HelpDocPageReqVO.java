package com.nexloko.lkl.module.system.controller.admin.helpdoc.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 帮助中心文档分页 Request VO")
@Data
public class HelpDocPageReqVO extends PageParam {

    @Schema(description = "标题")
    private String title;

    @Schema(description = "状态：0=启用，1=停用")
    private Integer status;
}
