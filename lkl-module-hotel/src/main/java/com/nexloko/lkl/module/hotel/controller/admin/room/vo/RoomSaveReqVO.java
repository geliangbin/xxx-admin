package com.nexloko.lkl.module.hotel.controller.admin.room.vo;

import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 房间新增/修改 Request VO")
@Data
public class RoomSaveReqVO extends BaseDO {

    @Schema(description = "id", requiredMode = Schema.RequiredMode.REQUIRED, example = "17192")
    private Long id;

    @Schema(description = "所属门店 ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "35")
    @NotNull(message = "所属门店不能为空")
    private Long storeId;

    @Schema(description = "名称", example = "赵六")
    private String name;

    @Schema(description = "所属建筑", example = "2273")
    private Long buildId;

    @Schema(description = "所属楼层", example = "23695")
    private Long floorId;

    @Schema(description = "房间类型", example = "17294")
    private Long typeId;

    @Schema(description = "房间号：仅允许 ASCII 数字 0-9，保留前导零")
    @NotBlank(message = "房间号不能为空")
    @Pattern(regexp = "[0-9]+", message = "房间号只能输入数字0-9")
    private String num;

    @Schema(description = "房间号")
    private String nickNum;

    @Schema(description = "房间状态(启停状态: 0停用 1启用 )", example = "1")
    private String status;

    @Schema(description = "门锁ID", example = "26257")
    private String deviceId;

    @Schema(description = "干净房，脏房")
    private String cleanState;

    @Schema(description = "入住状态 0:未知 1:入住中 2:空房", example = "2")
    private Boolean liveStatus;

    @Schema(description = "删除标志（0代表存在 2代表删除）")
    private String delFlag;

    @Schema(description = "创建者")
    private String createBy;

    @Schema(description = "更新者")
    private String updateBy;

    @Schema(description = "备注", example = "你说的对")
    private String remark;

    @Schema(description = "设备消息id（自增）")
    private String deviceNumber;

    @Schema(description = "wifi名称", example = "赵六")
    private String wifiName;

    @Schema(description = "Wi-Fi密码")
    private String wifiPwd;

    @Schema(description = "类型（0=正常房间，1=公用房间）", example = "1")
    private Boolean type;

    @Schema(description = "基准id", example = "26841")
    private String baseId;

}