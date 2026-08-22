package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "企业端 - 门锁指令参数")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockBleReqVO {
    
    @Parameter(name = "roomId", description = "房间ID", example = "1")
    private Long roomId;

    @Parameter(name = "storeId", description = "门店ID", example = "1")
    private Long storeId;
}
