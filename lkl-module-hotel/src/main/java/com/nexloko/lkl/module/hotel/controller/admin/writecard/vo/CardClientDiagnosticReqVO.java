package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

@Data
public class CardClientDiagnosticReqVO {
    private Long storeId;
    @NotBlank @Size(max = 80)
    private String reason;
    private Integer sector;
}
