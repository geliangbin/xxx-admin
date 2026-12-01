package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.ToString;

@Schema(description = "管理后台 - 门店写卡配置 Response VO")
@Data
public class StoreCardConfigRespVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    private Long storeId;

    @Schema(description = "写卡扇区", example = "5")
    private Integer cardSector;

    @Schema(description = "指定卡 UID 时返回当前门店默认扇区密码", accessMode = Schema.AccessMode.READ_ONLY)
    @ToString.Exclude
    private String storeSectorPwd;

    @Schema(description = "指定卡 UID 时返回该卡业务扇区的认证密码，否则返回门店默认扇区密码")
    @ToString.Exclude
    private String cardSectorPwd;

    @Schema(description = "指定卡 UID 时返回相邻日志扇区的认证密码")
    @ToString.Exclude
    private String logSectorPwd;

    @Schema(description = "通卡基准id", example = "78ABCDEF")
    private String baseIdGeneral;

    @Schema(description = "客户卡/房卡基准id", example = "78ABCDEF")
    private String baseIdCustomer;

    @Schema(description = "楼层卡基准id", example = "78ABCDEF")
    private String baseIdFloor;

    @Schema(description = "楼栋卡基准id", example = "78ABCDEF")
    private String baseIdBuild;
}
