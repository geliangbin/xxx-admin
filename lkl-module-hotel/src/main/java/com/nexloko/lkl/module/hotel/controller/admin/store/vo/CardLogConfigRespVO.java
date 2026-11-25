package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@JsonInclude(JsonInclude.Include.ALWAYS)
public class CardLogConfigRespVO {

    private Long storeId;
    private Integer cardSector;
    private String cardSectorPwd;
    private Integer version;
}
