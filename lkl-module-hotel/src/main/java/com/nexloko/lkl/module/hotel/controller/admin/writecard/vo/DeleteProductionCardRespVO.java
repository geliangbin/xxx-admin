package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 管理后台 - 删卡返回 VO
 *
 * 返回结构保持和旧逻辑一致：
 *
 * {
 *   "type": "writecard",
 *   "data": [
 *     {
 *       "sector": 5,
 *       "data": [
 *         "00000000000000000000000000000000",
 *         "00000000000000000000000000000000",
 *         "00000000000000000000000000000000"
 *       ],
 *       "sector_pwd": "FFFFFFFFFFFFFFFF",
 *       "pre_sector_pwd": "123456789012"
 *     }
 *   ]
 * }
 */
@Data
@Schema(description = "管理后台 - 删卡返回 VO")
public class DeleteProductionCardRespVO {

    @Schema(description = "写卡器操作类型", example = "writecard")
    private String type;

    @Schema(description = "写卡器扇区数据")
    private List<WriteCardSectorDataVO> data;

}