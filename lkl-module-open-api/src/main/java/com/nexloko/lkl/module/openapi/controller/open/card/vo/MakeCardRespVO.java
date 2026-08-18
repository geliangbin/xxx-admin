package com.nexloko.lkl.module.openapi.controller.open.card.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Data
@Schema(description = "第三方API - 制卡响应 VO")
public class MakeCardRespVO {

    @Schema(description = "类型标识", example = "writecard")
    private String type;

    @Schema(description = "扇区数据列表")
    private List<SectorDataVO> data;

    @Data
    @Schema(description = "扇区数据")
    public static class SectorDataVO {

        @Schema(description = "扇区号", example = "5")
        private Integer sector;

        @Schema(description = "扇区数据列表（十六进制）", example = "[\"A40002576A83F4E00000006A83C61004\", \"015D7176000000000000000000000002\", \"30000000000000000000000000000003\"]")
        private List<String> data;

        @Schema(description = "扇区密码", example = "FFFFFFFFFFFFFFFF")
        private String sectorPwd;

    }

}