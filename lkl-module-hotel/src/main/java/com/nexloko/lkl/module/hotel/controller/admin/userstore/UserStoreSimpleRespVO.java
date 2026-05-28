package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户门店授权 - 门店简单信息响应 VO
 */
@Schema(description = "管理后台 - 门店简单信息响应 VO")
@Data
public class UserStoreSimpleRespVO {

    /**
     * 门店 ID
     */
    @Schema(description = "门店ID", example = "1")
    private Long id;

    /**
     * 门店名称
     */
    @Schema(description = "门店名称", example = "深圳南山门店")
    private String name;

    /**
     * 门店编码
     */
    @Schema(description = "门店编码", example = "SZNS001")
    private String code;

}