package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeRespVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import java.time.LocalDateTime;
import cn.idev.excel.annotation.*;

@Schema(description = "管理后台 - 房间 Response VO")
@Data
@ExcelIgnoreUnannotated
public class RoomRespVO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "17192")
    @ExcelProperty("id")
    private Long id;

    @Schema(description = "所属门店", example = "2334")
    @ExcelProperty("所属门店")
    private Long storeId;

    @Schema(description = "名称", example = "赵六")
    @ExcelProperty("名称")
    private String name;

    @Schema(description = "所属建筑", example = "2273")
    @ExcelProperty("所属建筑")
    private Long buildId;

    @Schema(description = "所属楼层", example = "23695")
    @ExcelProperty("所属楼层")
    private Long floorId;

    @Schema(description = "房间类型", example = "17294")
    @ExcelProperty("房间类型")
    private Long typeId;

    @Schema(description = "房间序号")
    @ExcelProperty("房间序号")
    private String num;

    @Schema(description = "房间号")
    @ExcelProperty("房间号")
    private String nickNum;

    @Schema(description = "房间状态(启停状态: 0停用 1启用 )", example = "1")
    @ExcelProperty("房间状态(启停状态: 0停用 1启用 )")
    private String status;

    @Schema(description = "兼容旧字段：主门锁MAC", example = "C51EFC2C8902")
    @ExcelProperty("主门锁MAC")
    private String deviceId;

    @Schema(description = "主门锁绑定关系ID")
    private Long masterLockBindId;

    @Schema(description = "主门锁设备管理表ID")
    private Long masterLockDeviceId;

    @Schema(description = "主门锁MAC")
    private String masterLockDeviceMac;

    @Schema(description = "是否已绑定主门锁")
    private Boolean hasMasterLock;

    @Schema(description = "当前主门锁版本、电量和最近广播时间")
    private LockBroadcastRespVO lockBroadcast;

    @Schema(description = "干净房，脏房")
    @ExcelProperty("干净房，脏房")
    private String cleanState;

    @Schema(description = "入住状态 0:未知 1:入住中 2:空房", example = "2")
    @ExcelProperty("入住状态 0:未知 1:入住中 2:空房")
    private Boolean liveStatus;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    @ExcelProperty("删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    @ExcelProperty("创建者")
    private String createBy;

    @Schema(description = "创时间")
    @ExcelProperty("创时间")
    private LocalDateTime createTime;

    @Schema(description = "更新者")
    @ExcelProperty("更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你说的对")
    @ExcelProperty("备注")
    private String remark;

    @Schema(description = "设备消息id（自增）")
    @ExcelProperty("设备消息id（自增）")
    private String deviceNumber;

    @Schema(description = "wifi名称", example = "赵六")
    @ExcelProperty("wifi名称")
    private String wifiName;

    @Schema(description = "Wi-Fi密码")
    @ExcelProperty("Wi-Fi密码")
    private String wifiPwd;

    @Schema(description = "类型（0=正常房间，1=公用房间）", example = "1")
    @ExcelProperty("类型（0=正常房间，1=公用房间）")
    private Boolean type;

    @Schema(description = "基准id", example = "26841")
    @ExcelProperty("基准id")
    private String baseId;

    @Schema(description = "楼层名", example = "1楼")
    private String floorName;

    @Schema(description = "房型名", example = "大床房")
    private String typeName;

    @Schema(description = "房型编码", example = "big_bed")
    private String typeCode;

    @Schema(description = "房型别名列表")
    private List<RoomTypeRespVO> roomTypeList;

}
