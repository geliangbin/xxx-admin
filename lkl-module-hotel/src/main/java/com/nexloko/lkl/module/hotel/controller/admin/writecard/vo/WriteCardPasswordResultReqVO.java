package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class WriteCardPasswordResultReqVO {
    @NotNull private Long storeId;
    @NotBlank @Size(max = 36) private String operationId;
    @Size(max = 128) private String responseHex;
    private Boolean driverCrcVerified;
    private Boolean newPasswordReadVerified;
    @Size(max = 12) private String verifiedCardUid;
    private Integer verifiedSector;
    @Size(max = 200) private String message;
}
