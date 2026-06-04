package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 设备绑定历史记录 Response VO")
@Data
@ExcelIgnoreUnannotated
public class DeviceBindRecordRespVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1594")
    @ExcelProperty("主键ID")
    private Long id;

    @Schema(description = "设备ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1780")
    @ExcelProperty("设备ID")
    private Long deviceId;

    @Schema(description = "设备MAC", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("设备MAC")
    private String deviceMac;

    @Schema(description = "设备类型", example = "1")
    @ExcelProperty("设备类型")
    private Integer deviceType;

    @Schema(description = "产品名称", example = "张三")
    @ExcelProperty("产品名称")
    private String productName;

    @Schema(description = "操作类型：1绑定，2解绑，3换绑", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @ExcelProperty("操作类型：1绑定，2解绑，3换绑")
    private Integer actionType;

    @Schema(description = "原门店ID", example = "11634")
    @ExcelProperty("原门店ID")
    private Long oldStoreId;

    @Schema(description = "原房间ID", example = "5647")
    @ExcelProperty("原房间ID")
    private Long oldRoomId;

    @Schema(description = "原楼栋ID", example = "22526")
    @ExcelProperty("原楼栋ID")
    private Long oldBuildId;

    @Schema(description = "原楼层ID", example = "28785")
    @ExcelProperty("原楼层ID")
    private Long oldFloorId;

    @Schema(description = "新门店ID", example = "22030")
    @ExcelProperty("新门店ID")
    private Long newStoreId;

    @Schema(description = "新房间ID", example = "24430")
    @ExcelProperty("新房间ID")
    private Long newRoomId;

    @Schema(description = "新楼栋ID", example = "4413")
    @ExcelProperty("新楼栋ID")
    private Long newBuildId;

    @Schema(description = "新楼层ID", example = "9303")
    @ExcelProperty("新楼层ID")
    private Long newFloorId;

    @Schema(description = "绑定角色，例如：ROOM_LOCK、GATEWAY、WATER_METER、ELECTRIC_METER")
    @ExcelProperty("绑定角色，例如：ROOM_LOCK、GATEWAY、WATER_METER、ELECTRIC_METER")
    private String bindRole;

    @Schema(description = "设备位置序号")
    @ExcelProperty("设备位置序号")
    private Integer positionNo;

    @Schema(description = "是否主设备：0否，1是")
    @ExcelProperty("是否主设备：0否，1是")
    private Integer primaryFlag;

    @Schema(description = "操作人ID", example = "706")
    @ExcelProperty("操作人ID")
    private Long operatorId;

    @Schema(description = "操作人名称", example = "耐客斯")
    @ExcelProperty("操作人名称")
    private String operatorName;

    @Schema(description = "操作人手机号")
    @ExcelProperty("操作人手机号")
    private String operatorPhone;

    @Schema(description = "备注", example = "你猜")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "创建时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @ExcelProperty("创建时间")
    private LocalDateTime createTime;

}