package com.nexloko.lkl.module.hotel.controller.admin.evaluate.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Schema(description = "管理后台 - 酒店评价新增/修改 Request VO")
@Data
public class EvaluateSaveReqVO {

    @Schema(description = "评价 ID，修改时必传", example = "20628")
    private Long id;

    @Schema(description = "门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1609")
    @NotNull(message = "门店 ID 不能为空")
    private Long storeId;

    @Schema(description = "订单 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "20613")
    @NotNull(message = "订单 ID 不能为空")
    private Long orderId;

    @Schema(description = "房间 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "27895")
    @NotNull(message = "房间 ID 不能为空")
    private Long roomId;

    @Schema(description = "提交人手机号码")
    @NotBlank(message = "提交人手机号码不能为空")
    @Size(max = 50, message = "提交人手机号码长度不能超过 50 个字符")
    private String submitPhone;

    @Schema(description = "头像")
    @Size(max = 255, message = "头像地址长度不能超过 255 个字符")
    private String image;

    @Schema(description = "名称", example = "李四")
    @Size(max = 50, message = "名称长度不能超过 50 个字符")
    private String name;

    @Schema(description = "评价内容")
    @NotBlank(message = "评价内容不能为空")
    @Size(max = 255, message = "评价内容长度不能超过 255 个字符")
    private String content;

    @Schema(description = "是否评价（1=已评价，0=未评价/无效）", example = "1")
    private Integer status;

    @Schema(description = "评分（1-5）")
    @NotNull(message = "评分不能为空")
    @Min(value = 1, message = "评分不能小于 1")
    @Max(value = 5, message = "评分不能大于 5")
    private Integer score;

    @Schema(description = "更新人")
    @Size(max = 50, message = "更新人长度不能超过 50 个字符")
    private String updateBy;
}
