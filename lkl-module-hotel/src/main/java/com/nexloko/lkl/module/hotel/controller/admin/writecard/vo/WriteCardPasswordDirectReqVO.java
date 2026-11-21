package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

/** The caller selects the card's provenance. The server supplies the credential for the device. */
@Data
public class WriteCardPasswordDirectReqVO {
    @NotNull private Long storeId;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}") private String cardNumber;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}") private String deviceMac;
    @NotBlank @Pattern(regexp = "CARD_RECORD|FACTORY_NEW") private String keySource;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{64}") private String expectedTargetDigest;
}
