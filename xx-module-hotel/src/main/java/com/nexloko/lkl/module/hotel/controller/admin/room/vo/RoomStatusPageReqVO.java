package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "管理后台 - 房态分页 Request VO")
@Data
public class RoomStatusPageReqVO extends PageParam {

    @Schema(description = "门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "47")
    private Long storeId;

    @Schema(description = "房号关键字，模糊匹配展示房号 nickNum / 内部房号 num", example = "805")
    private String keyword;

    @Schema(description = "楼栋ID，兼容旧单选参数", example = "1")
    private Long buildId;

    @Schema(description = "楼层ID，兼容旧单选参数", example = "1")
    private Long floorId;

    @Schema(description = "房型ID，兼容旧单选参数", example = "1")
    private Long typeId;

    @Schema(description = "楼栋ID集合，多选查询。GET 可传 buildIds=1,2,3 或 buildIds=1&buildIds=2", example = "1,2,3")
    private List<Long> buildIds;

    @Schema(description = "楼层ID集合，多选查询。GET 可传 floorIds=1,2,3 或 floorIds=1&floorIds=2", example = "1,2,3")
    private List<Long> floorIds;

    @Schema(description = "房型ID集合，多选查询。GET 可传 typeIds=1,2,3 或 typeIds=1&typeIds=2", example = "1,2,3")
    private List<Long> typeIds;

    @Schema(description = "入住筛选：1=入住中，0=空房/非入住中", example = "1")
    private Integer liveStatus;

    @Schema(description = "首页今日应退：仅显示今日到期且入住中的房间")
    private Boolean dueToday;

    @Schema(description = "首页逾期未退：仅显示退房时间早于当前时刻的在住房间")
    private Boolean overdue;

    @Schema(description = "启用状态：1=启用，0=停用", example = "1")
    private String status;

    @Schema(description = "清洁状态：干净房 / 脏房", example = "脏房")
    private String cleanState;

    @Schema(description = "主门锁绑定筛选：1=已绑定主门锁，2=未绑定主门锁，不传=不限", example = "1")
    private Integer bindStatus;
}
