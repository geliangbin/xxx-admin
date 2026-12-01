package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import lombok.ToString;
import java.util.List;

/** Known keys are authenticated by the local reader; USB does not expose KeyA plaintext. */
@Data
public class WriteCardPasswordReadContextRespVO {
    private Long configId;
    private String cardNumber;

    private Long storeId;
    private Integer sector;
    @ToString.Exclude private String newPassword;
    @ToString.Exclude private List<String> candidatePasswords;
    private Boolean needsTargetVerification;
    private Boolean historyTruncated;
}
