package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import lombok.Data;
import lombok.ToString;
import javax.validation.constraints.*;

@Data
public class CardLogConfigVO {
    @NotNull @Positive
    private Long storeId;
    @NotNull @Min(1) @Max(15)
    private Integer cardSector;
    @NotNull @Pattern(regexp = "[0-9a-fA-F]{12}", message = "日志扇区密码必须为 12 位十六进制")
    @ToString.Exclude
    private String cardSectorPwd;
    @NotNull @Min(0)
    private Integer version;
}
