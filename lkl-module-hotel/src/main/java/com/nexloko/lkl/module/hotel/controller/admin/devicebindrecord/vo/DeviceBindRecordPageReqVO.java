package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import lombok.*;
import java.util.*;
import io.swagger.v3.oas.annotations.media.Schema;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 设备绑定历史记录分页 Request VO")
@Data
public class DeviceBindRecordPageReqVO extends PageParam {

    @Schema(description = "设备ID", example = "1780")
    private Long deviceId;

    @Schema(description = "设备MAC")
    private String deviceMac;

    @Schema(description = "设备类型", example = "1")
    private Integer deviceType;

    @Schema(description = "产品名称", example = "张三")
    private String productName;

    @Schema(description = "操作类型：1绑定，2解绑，3换绑", example = "1")
    private Integer actionType;

    @Schema(description = "原门店ID", example = "11634")
    private Long oldStoreId;

    @Schema(description = "原房间ID", example = "5647")
    private Long oldRoomId;

    @Schema(description = "原楼栋ID", example = "22526")
    private Long oldBuildId;

    @Schema(description = "原楼层ID", example = "28785")
    private Long oldFloorId;

    @Schema(description = "新门店ID", example = "22030")
    private Long newStoreId;

    @Schema(description = "新房间ID", example = "24430")
    private Long newRoomId;

    @Schema(description = "新楼栋ID", example = "4413")
    private Long newBuildId;

    @Schema(description = "新楼层ID", example = "9303")
    private Long newFloorId;

    @Schema(description = "绑定角色，例如：ROOM_LOCK、GATEWAY、WATER_METER、ELECTRIC_METER")
    private String bindRole;

    @Schema(description = "设备位置序号")
    private Integer positionNo;

    @Schema(description = "是否主设备：0否，1是")
    private Integer primaryFlag;

    @Schema(description = "操作人ID", example = "706")
    private Long operatorId;

    @Schema(description = "操作人名称", example = "耐客斯")
    private String operatorName;

    @Schema(description = "操作人手机号")
    private String operatorPhone;

    @Schema(description = "备注", example = "你猜")
    private String remark;

    @Schema(description = "创建时间")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;

}