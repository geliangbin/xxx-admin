package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import lombok.ToString;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;

@Data
public class WriteCardSectorPasswordReqVO {
    @NotNull @Positive private Long storeId;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "卡片UID必须为6字节HEX")
    private String cardNumber;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "扇区密码必须为12位HEX")
    @ToString.Exclude private String cardSectorPwd;
    /** Null means that this card has no configuration yet. */
    @Positive private Long expectedConfigId;
}
