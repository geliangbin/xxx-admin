package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 创建酒店写卡器 ReqVO
 */
@Schema(description = "管理后台 - 创建酒店写卡器 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class WriteCardCreateReqVO extends WriteCardBaseVO {
}