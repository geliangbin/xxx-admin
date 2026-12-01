package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

@Data
public class WriteCardPasswordResultReqVO {
    /** The requesting client discarded a prepared operation before invoking the reader. */
    private Boolean cancelledBeforeDispatch;
    @NotNull private Long storeId;
    @NotBlank @Size(max = 36) private String operationId;
    @Size(max = 128) private String responseHex;
    @javax.validation.constraints.Pattern(regexp = "STRICT_CRC_V1|LEGACY_READBACK_V1")
    private String evidenceMode;
    @Size(max = 128) private String issuerResponseHex;
    @Size(max = 128) private String oldPasswordReadResponseHex;
    @Size(max = 128) private String newPasswordReadResponseHex;
    private Boolean driverCrcVerified;
    private Boolean newPasswordReadVerified;
    @Size(max = 12) private String verifiedCardUid;
    private Integer verifiedSector;
    @Size(max = 200) private String message;
}
