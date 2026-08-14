package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.util.List;

@Data
@Schema(description = "第三方API - 制卡响应 VO")
public class MakeCardRespVO {

    @Schema(description = "写卡器设备ID", example = "1001")
    private Long writeCardId;

    @Schema(description = "写卡器MAC地址", example = "AA:BB:CC:DD:EE:FF")
    private String deviceMac;

    @Schema(description = "扇区数据列表")
    private List<SectorDataVO> sectorData;

    @Schema(description = "制卡记录ID", example = "20001")
    private Long cardRecordId;

    @Schema(description = "卡类型（0=房卡，1=楼栋卡，2=楼层卡，3=全通卡）", example = "0")
    private Integer cardType;

    @Schema(description = "权限（0=普通权限，1=应急权限）", example = "0")
    private Integer permission;

    @Data
    @Schema(description = "扇区数据")
    public static class SectorDataVO {

        @Schema(description = "扇区号", example = "5")
        private Integer sector;

        @Schema(description = "块号", example = "0")
        private Integer block;

        @Schema(description = "扇区数据（十六进制）", example = "A400002669463C910000000000000004")
        private String data;

    }

}