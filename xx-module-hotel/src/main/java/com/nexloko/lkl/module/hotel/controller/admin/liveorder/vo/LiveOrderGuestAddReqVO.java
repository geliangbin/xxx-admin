package com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Schema(description = "管理后台 - 入住单新增入住人 Request VO")
@Data
public class LiveOrderGuestAddReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "36")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "入住单ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "198")
    @NotNull(message = "入住单ID不能为空")
    private Long orderId;

    @Schema(description = "入住人姓名", example = "张三")
    private String name;

    @Schema(description = "手机号", example = "13800138000")
    private String phone;

    @Schema(description = "微信手机号授权码（扫码添加同住人使用）", example = "xxxxx")
    private String phoneCode;

    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.trim();
    }

    public void setName(String name) {
        this.name = name == null ? null : name.trim();
    }

    @Schema(description = "身份证号", example = "440xxxxxxxxxxxxxxx")
    private String idNumber;

    @Schema(description = "是否主入住人：0否 1是", example = "0")
    private Integer isMain;

    @Schema(description = "备注")
    private String remark;
}