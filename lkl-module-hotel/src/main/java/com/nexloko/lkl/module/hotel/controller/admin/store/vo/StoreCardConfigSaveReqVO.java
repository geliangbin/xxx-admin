package com.nexloko.lkl.module.hotel.controller.admin.store.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;

@Schema(description = "管理后台 - 门店写卡配置保存 Request VO")
@Data
public class StoreCardConfigSaveReqVO {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "写卡扇区", example = "5")
    private Integer cardSector;

    @Schema(description = "写卡扇区密码", example = "FFFFFFFFFFFF")
    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "扇区密码必须为12位HEX")
    private String cardSectorPwd;

    @Schema(description = "表单打开时的原扇区密码；修改密码时用于并发校验")
    @Pattern(regexp = "(?i)[0-9a-f]{12}", message = "原配置密码必须为12位HEX")
    private String expectedCardSectorPwd;

    @Schema(description = "通卡基准id", example = "78ABCDEF")
    private String baseIdGeneral;

    @Schema(description = "客户卡/房卡基准id", example = "78ABCDEF")
    private String baseIdCustomer;

    @Schema(description = "楼层卡基准id", example = "78ABCDEF")
    private String baseIdFloor;

    @Schema(description = "楼栋卡基准id", example = "78ABCDEF")
    private String baseIdBuild;
}
