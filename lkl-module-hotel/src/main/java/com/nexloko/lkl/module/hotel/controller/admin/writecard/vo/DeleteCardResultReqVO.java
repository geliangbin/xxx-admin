package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Data
public class DeleteCardResultReqVO {
    @NotNull private Long storeId;
    @NotNull private Long recordId;
    @NotBlank private String cardNumber;
    @NotBlank @Pattern(regexp = "[0-9a-f]{64}") private String recordVersion;
    @NotNull private Boolean success;
}
