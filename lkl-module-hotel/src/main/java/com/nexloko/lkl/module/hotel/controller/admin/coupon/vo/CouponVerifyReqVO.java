package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "权益券公共核销 Request VO")
@Data
public class CouponVerifyReqVO {

    @Schema(description = "核销码", requiredMode = Schema.RequiredMode.REQUIRED, example = "CP202607220001")
    @NotBlank(message = "核销码不能为空")
        private String code;

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "本次核销数量；不传默认 1", example = "1")
    @Min(value = 1, message = "核销数量必须大于 0")
    private Integer verifyCount;

    @Schema(description = "核销人；PC 可不传，默认当前登录用户；小程序建议传昵称/账号")
    private String verifyUser;

    @Schema(description = "核销来源：1=PC后台，2=B端小程序，3=C端/其它；不传默认 1", example = "1")
    private Integer verifySource;

    @Schema(description = "备注")
    private String remark;
}
