package com.nexloko.lkl.module.hotel.controller.admin.lockinstalllog.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import com.alibaba.fastjson.JSON;

@Schema(description = "管理后台 - 门锁安装日志 Response VO")
@Data
public class LockInstallLogRespVO {

    @Schema(description = "ID", example = "1")
    private String id;

    @Schema(description = "门店ID", example = "1")
    private Long storeId;

    @Schema(description = "门店编码", example = "STORE001")
    private String storeCode;

    @Schema(description = "门店名称", example = "测试酒店")
    private String storeName;

    @Schema(description = "房间号", example = "8001")
    private String roomNickNum;  // 新增

    @Schema(description = "设备MAC", example = "C51EFC2C8902")
    private String deviceMac;

    @Schema(description = "测试项JSON", example = "[{\"tabType\":\"physical\",\"testItem\":\"面板安装牢固无歪斜\",\"testResult\":\"成功\",\"testTime\":\"2024-01-01 10:00:00\"}]")
    private String testItemsJson;

    @Schema(description = "操作人", example = "张三")
    private String phone;

    @Schema(description = "操作人手机号", example = "13800138000")
    private String operatorPhone;


    @Schema(description = "创建时间", example = "2024-01-01 10:00:01")
    private String createTime;
}