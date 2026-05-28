package com.nexloko.lkl.module.hotel.service.writecard.dto;

import lombok.Data;

@Data
public class RoomAnalysisContextDTO {

    /**
     * 房间ID
     */
    private Long roomId;

    /**
     * 门店ID
     */
    private Long storeId;

    /**
     * 房间名称
     */
    private String roomName;

    /**
     * 房号
     */
    private String roomNum;

    /**
     * 楼栋ID
     */
    private Long buildId;

    /**
     * 楼栋名称
     */
    private String buildName;

    /**
     * 楼栋编码
     */
    private String buildCode;

    /**
     * 楼层ID
     */
    private Long floorId;

    /**
     * 楼层号
     */
    private String floorNumber;

    /**
     * 楼层编码 / 位号
     */
    private String floorCode;
}