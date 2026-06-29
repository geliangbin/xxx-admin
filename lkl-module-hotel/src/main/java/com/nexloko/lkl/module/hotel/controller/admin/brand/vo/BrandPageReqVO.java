package com.nexloko.lkl.module.hotel.controller.admin.brand.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 品牌分页 Request VO")
@Data
public class BrandPageReqVO extends PageParam {

    @Schema(description = "不再使用，所属集团ID", example = "19422")
    private Long groupId;

    @Schema(description = "所属门店ID", example = "1001")
    private Long storeId;

    @Schema(description = "不再使用，所属集团", example = "赵六")
    private String groupName;

    @Schema(description = "名称", example = "赵六")
    private String name;

    @Schema(description = "不再使用，编码")
    private String code;

    @Schema(description = "不再使用，所属区域")
    private String region;

    @Schema(description = "不再使用，logo")
    private String logo;

    @Schema(description = "描述", example = "你说的对")
    private String description;

    @Schema(description = "状态（0=正常，1=停用）", example = "1")
    private Integer status;

    @Schema(description = "删除标志（0代表存在，2代表删除）")
    private Integer delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "创时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "随便")
    private String remark;

    @Schema(description = "不再使用，管理员用户ID", example = "30847")
    private Integer managerId;

}