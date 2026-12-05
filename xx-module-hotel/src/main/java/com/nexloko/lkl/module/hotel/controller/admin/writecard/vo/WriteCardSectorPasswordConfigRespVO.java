package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Data
@Schema(description = "管理后台 - 门店统一扇区密码配置")
public class WriteCardSectorPasswordConfigRespVO {
    private Long storeId;
    private Integer cardSector;
    @ToString.Exclude
    private String cardSectorPwd;
}
