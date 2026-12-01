package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Data
public class WriteCardSectorPasswordReqVO {
    /** Legacy compatibility only; the unified configuration never binds to a reader. */
    private Long id;
    @NotNull private Long storeId;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "扇区密码必须为12位HEX")
    private String cardSectorPwd;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "原配置密码必须为12位HEX")
    private String expectedCardSectorPwd;
}
