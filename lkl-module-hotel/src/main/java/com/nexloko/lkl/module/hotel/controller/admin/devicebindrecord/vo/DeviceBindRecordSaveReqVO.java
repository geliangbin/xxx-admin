package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;
import java.util.*;
import javax.validation.constraints.*;

@Schema(description = "管理后台 - 设备绑定历史记录新增/修改 Request VO")
@Data
public class DeviceBindRecordSaveReqVO {

    @Schema(description = "主键ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1594")
    private Long id;

    @Schema(description = "设备ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1780")
    @NotNull(message = "设备ID不能为空")
    private Long deviceId;

    @Schema(description = "设备MAC", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotEmpty(message = "设备MAC不能为空")
    private String deviceMac;

    @Schema(description = "设备类型", example = "1")
    private Integer deviceType;

    @Schema(description = "产品名称", example = "张三")
    private String productName;

    @Schema(description = "操作类型：1绑定，2解绑，3换绑", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "操作类型：1绑定，2解绑，3换绑不能为空")
    private Integer actionType;

    @Schema(description = "关系类型：ROOM 房间绑定，GATEWAY 上级网关绑定")
    private String relationType;

    @Schema(description = "原绑定ID")
    private Long oldBindId;

    @Schema(description = "新绑定ID")
    private Long newBindId;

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

    @Schema(description = "上级网关绑定ID")
    private Long gatewayBindId;

    @Schema(description = "上级网关设备ID")
    private Long gatewayDeviceId;

    @Schema(description = "上级网关MAC")
    private String gatewayMac;

    @Schema(description = "绑定来源：1自有后台 2翼数同步 3工厂导入 4历史迁移")
    private Integer bindSource;

    @Schema(description = "控制通道：SELF_GATEWAY / BEANCOMM / MOBILE_BLE / MANUAL")
    private String controlChannel;

    @Schema(description = "操作人ID", example = "706")
    private Long operatorId;

    @Schema(description = "操作人名称", example = "耐客斯")
    private String operatorName;

    @Schema(description = "操作人手机号")
    private String operatorPhone;

    @Schema(description = "备注", example = "你猜")
    private String remark;

}