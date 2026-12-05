package com.nexloko.lkl.module.hotel.controller.admin.floor.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Schema(description = "管理后台 - 酒店楼层新增 Request VO")
@Data
@EqualsAndHashCode(callSuper = true)
public class FloorCreateReqVO extends FloorBaseVO {
}