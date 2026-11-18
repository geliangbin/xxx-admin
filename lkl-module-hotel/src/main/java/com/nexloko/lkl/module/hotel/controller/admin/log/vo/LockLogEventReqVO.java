package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;

@Data
public class LockLogEventReqVO {

    @NotBlank
    @Size(max = 24)
    private String mac;

    @Positive
    private Long storeId;

    @Positive
    private Long roomId;

    @Size(max = 100)
    @Pattern(regexp = "[a-zA-Z0-9_.:-]+")
    private String eventId;

    @Size(max = 100)
    @Pattern(regexp = "[a-zA-Z0-9_.:-]+")
    private String exchangeId;

    @Pattern(regexp = "SEND|REPLY")
    private String direction;

    @NotBlank
    @Size(max = 4096)
    @Pattern(regexp = "[a-fA-F0-9]+")
    private String rawHex;

    @NotNull
    @Positive
    private Long observedAt;

    @Min(-127)
    @Max(20)
    private Integer rssi;

    @Size(max = 100)
    @Pattern(regexp = "[a-zA-Z0-9_.:-]+")
    private String scanSessionId;

    @Size(max = 120)
    private String entrypoint;

    // Only the profile bridge may supply an identity. The B endpoint uses its authenticated principal.
    @Size(max = 32)
    private String operatorPhone;
}
