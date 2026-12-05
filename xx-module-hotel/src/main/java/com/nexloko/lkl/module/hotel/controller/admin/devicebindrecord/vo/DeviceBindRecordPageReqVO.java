package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * 设备绑定记录分页查询。
 *
 * <p>这个页面是“设备级统一审计页”，不跟随顶部当前门店：
 * 不传 storeId 时查询当前登录账号有权限的全部门店；传 storeId 时只查询该门店。</p>
 */
@Schema(description = "管理后台 - 设备绑定历史记录分页 Request VO")
@Data
public class DeviceBindRecordPageReqVO extends PageParam {

    @Schema(description = "页面门店筛选。为空时查询当前账号有权限的全部门店")
    private Long storeId;

    @Schema(description = "统一关键字：设备名称/MAC/产品/房间/门店/网关/操作人/备注")
    private String keyword;

    @Schema(description = "关系类型：ROOM 房间绑定，GATEWAY 上级网关绑定")
    private String relationType;

    @Schema(description = "设备ID")
    private Long deviceId;

    @Schema(description = "设备MAC")
    private String deviceMac;

    @Schema(description = "设备类型：1门锁，2干接点，3门锁模块，4取电，5蓝牙485，6发卡器，7网关，8梯禁，9门禁")
    private Integer deviceType;

    @Schema(description = "产品名称")
    private String productName;

    @Schema(description = "操作类型：1绑定，2解绑，3换绑")
    private Integer actionType;

    // 以下字段保留给历史接口/导出兼容使用。
    private Long oldStoreId;
    private Long oldRoomId;
    private Long oldBuildId;
    private Long oldFloorId;
    private Long newStoreId;
    private Long newRoomId;
    private Long newBuildId;
    private Long newFloorId;
    private String bindRole;
    private Integer positionNo;
    private Integer primaryFlag;
    private Long gatewayDeviceId;
    private String gatewayMac;
    private Integer bindSource;
    private String controlChannel;
    private Long operatorId;
    private String operatorName;
    private String operatorPhone;
    private String remark;

    @Schema(description = "操作时间范围")
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}
