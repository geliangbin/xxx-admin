package com.nexloko.lkl.module.hotel.controller.app.lock.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Date;

@Schema(description = "企业端 - 门锁回包参数")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LockBleRespVO {

    @Parameter(name = "roomId", description = "房间ID", example = "1")
    private Long roomId;

    @Parameter(name = "roomNickName", description = "房间号", example = "1")
    private String roomNickName;

    @Parameter(name = "storeId", description = "门店ID", example = "1")
    private Long storeId;

    @Parameter(name = "cardSector", description = "扇区", example = "1")
    private String cardSector;

    @Parameter(name = "cardSectorPwd", description = "扇区密码", example = "1")
    private String cardSectorPwd;

    @Parameter(name = "floorBitNumber", description = "楼层标识", example = "1")
    private String floorBitNumber;

    @Parameter(name = "floorId", description = "楼层Id", example = "1")
    private Long floorId;

    @Parameter(name = "floorNumber", description = "楼层号", example = "1")
    private String floorNumber;

    @Parameter(name = "buildBitNumber", description = "楼栋标识", example = "1")
    private String buildBitNumber;

    @Parameter(name = "buildId", description = "楼栋Id", example = "1")
    private Long buildId;

    @Parameter(name = "buildName", description = "楼栋名称", example = "1")
    private String buildName;

    @Parameter(name = "nickNum", description = "房号号", example = "1")
    private String nickNum;

    @Parameter(name = "suite", description = "套房标识", example = "1")
    private String suite;

    @Parameter(name = "baseIdGeneral", description = "通卡基准Id", example = "1")
    private String baseIdGeneral;

    @Parameter(name = "baseIdFloor", description = "楼层基准Id", example = "1")
    private String baseIdFloor;

    @Parameter(name = "baseIdCustomer", description = "客户基准Id", example = "1")
    private String baseIdCustomer;

    @Parameter(name = "baseIdBuild", description = "楼栋基准Id", example = "1")
    private String baseIdBuild;

    @Parameter(name = "syncTime", description = "同步更新时间", example = "1")
    private String syncTime;

}
