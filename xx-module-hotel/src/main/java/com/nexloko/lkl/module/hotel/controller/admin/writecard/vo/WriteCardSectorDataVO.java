package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 写卡器扇区数据 VO
 */
@Data
@Schema(description = "写卡器扇区数据 VO")
public class WriteCardSectorDataVO {

    @Schema(description = "扇区号", example = "5")
    private Integer sector;

    @Schema(description = "写入扇区的数据")
    private List<String> data;

    /**
     * 注意：
     * 前端 / 本地写卡器需要的是 sector_pwd，
     * 所以这里使用 @JsonProperty 保持返回字段不变。
     */
    @JsonProperty("sector_pwd")
    @Schema(description = "扇区密码", example = "FFFFFFFFFFFF")
    private String sectorPwd;

    /**
     * 上一次的扇区密码（门店改密前的值）。小程序制卡时把它加入扇区认证候选，
     * 用于认证并覆盖用旧密码制作的卡片；门店未改过密码时回退返回当前扇区密码。
     */
    @JsonProperty("pre_sector_pwd")
    @Schema(description = "上一次的扇区密码（改密前，用于旧卡认证候选）", example = "FFFFFFFFFFFF")
    private String preSectorPwd;

}