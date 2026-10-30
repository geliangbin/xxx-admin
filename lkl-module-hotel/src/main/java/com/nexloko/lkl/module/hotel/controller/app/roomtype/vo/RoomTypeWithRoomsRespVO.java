package com.nexloko.lkl.module.hotel.controller.app.roomtype.vo;

import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "企业端 - 房型（包含房间列表） Response VO")
@Data
public class RoomTypeWithRoomsRespVO {

    @Schema(description = "id", example = "25240")
    private Long id;

    @Schema(description = "所属门店", example = "14298")
    private Long storeId;

    @Schema(description = "名称", example = "豪华大床房")
    private String name;

    @Schema(description = "房间类型字典值")
    private String roomType;

    @Schema(description = "房型编码")
    private String code;

    @Schema(description = "床位数", example = "2")
    private Integer bedCount;

    @Schema(description = "面积")
    private Integer area;

    @Schema(description = "最大入住人数")
    private String maxPeople;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "房间列表")
    private List<RoomStatusRespVO> roomCOList;
}