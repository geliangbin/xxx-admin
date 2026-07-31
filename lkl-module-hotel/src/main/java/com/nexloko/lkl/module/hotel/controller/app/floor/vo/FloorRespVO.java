package com.nexloko.lkl.module.hotel.controller.app.floor.vo;

import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 酒店楼层 Response VO")
@Data
public class FloorRespVO {

    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "唯一编码，固定 6 位十进制数字", example = "004827")
    private String code;

    @Schema(description = "所属门店 ID", example = "2")
    private Long storeId;

    @Schema(description = "所属楼栋 ID", example = "4")
    private Long buildId;

    @Schema(description = "楼栋名称", example = "A栋")
    private String buildName;

    @Schema(description = "楼层号", example = "8")
    private Integer floorNumber;

    @Schema(description = "楼层编码", example = "8")
    private String floorCode;

    @Schema(description = "楼层映射编号", example = "08")
    private String bitNumber;

    @Schema(description = "楼层名称", example = "8楼")
    private String name;

    @Schema(description = "描述")
    private String description;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "房间列表")
    private List<RoomStatusRespVO> roomCOList;
}

