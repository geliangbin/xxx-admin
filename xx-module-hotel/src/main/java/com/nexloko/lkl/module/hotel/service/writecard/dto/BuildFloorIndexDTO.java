package com.nexloko.lkl.module.hotel.service.writecard.dto;

import lombok.Data;

/**
 * 楼栋楼层索引 DTO
 */
@Data
public class BuildFloorIndexDTO {

    private Long buildId;

    private String buildCode;

    private Long floorId;

    private Integer floorNumber;

}