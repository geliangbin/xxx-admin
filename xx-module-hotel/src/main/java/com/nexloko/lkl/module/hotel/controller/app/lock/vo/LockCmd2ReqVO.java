package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Schema(description = "企业端 - 门锁写卡器指令第二部分请求")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockCmd2ReqVO {

    @Parameter(name = "code", description = "指令码：A4开锁", example = "A4", required = true)
    private String code;

    @Parameter(name = "macValue", description = "设备MAC地址", example = "020000000001", required = true)
    private String macValue;

    @Parameter(name = "storeId", description = "门店ID", example = "1", required = true)
    private Long storeId;

    @Parameter(name = "storeCode", description = "门店编码", example = "STORE001", required = true)
    private String storeCode;

    @Parameter(name = "phone", description = "用户手机号", example = "13800138000")
    private String phone;

    @Parameter(name = "building", description = "楼栋标识", example = "00")
    private String building;

    @Parameter(name = "floor", description = "楼层标识", example = "0000")
    private String floor;

    @Parameter(name = "baseId", description = "基准ID", example = "00000000")
    private String baseId;

    @Parameter(name = "validSeconds", description = "指令有效期(秒)", example = "10")
    private Integer validSeconds;
}