package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Data
public class WriteCardPasswordPrepareReqVO {
    /** LATEST requires the current configId for automatic verification and writes. */
    @Pattern(regexp = "CONFIG|MANUAL|LATEST")
    private String targetMode;
    @javax.validation.constraints.Positive private Long configId;

    /** Existing callers may pass id; room-status callers may instead pass deviceMac. */
    private Long id;
    /** Absent means strict; compatibility requires an explicitly allowed registered reader. */
    @Pattern(regexp = "STRICT_CRC_V1|LEGACY_READBACK_V1")
    private String evidenceMode;
    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "发卡器MAC必须为12位HEX")
    private String deviceMac;
    @NotNull private Long storeId;
    /** Absent retains the original sector-5 behavior. */
    private Integer sector;
    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "目标密码必须为12位HEX")
    @lombok.ToString.Exclude
    private String expectedNewPassword;
    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "卡片旧密码必须为12位HEX")
    @lombok.ToString.Exclude
    private String oldPassword;
    @NotBlank @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "卡片UID必须为协议定义的6字节HEX")
    private String cardNumber;

    @com.fasterxml.jackson.annotation.JsonIgnore
    @javax.validation.constraints.AssertTrue(message = "请提供本次改密的旧密码")
    public boolean isOldPasswordProvided() {
        return "LATEST".equals(targetMode) || (oldPassword != null && !oldPassword.trim().isEmpty());
    }
}
