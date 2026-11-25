package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Positive;
import javax.validation.constraints.PositiveOrZero;

@Getter
public class CardLogConfigSaveReqVO {

    @NotNull(message = "请选择门店")
    @Positive(message = "门店编号无效")
    private final Long storeId;

    @Min(value = 1, message = "开锁日志扇区应为 1–15")
    @Max(value = 15, message = "开锁日志扇区应为 1–15")
    private final Integer cardSector;

    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "开锁日志扇区密码必须为 12 位十六进制字符")
    private final String cardSectorPwd;

    @NotNull(message = "缺少开锁日志配置版本，请重新读取")
    @PositiveOrZero(message = "开锁日志配置版本无效")
    private final Integer version;

    @JsonCreator
    public CardLogConfigSaveReqVO(@JsonProperty("storeId") Long storeId,
                                  @JsonProperty(value = "cardSector", required = true) Integer cardSector,
                                  @JsonProperty(value = "cardSectorPwd", required = true) String cardSectorPwd,
                                  @JsonProperty("version") Integer version) {
        this.storeId = storeId;
        this.cardSector = cardSector;
        this.cardSectorPwd = cardSectorPwd;
        this.version = version;
    }
}
