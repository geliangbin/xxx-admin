package com.nexloko.lkl.module.hotel.controller.admin.devicebindrecord.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 单设备绑定动作详情分页。
 */
@Schema(description = "管理后台 - 单设备绑定动作详情分页 Request VO")
@Data
public class DeviceBindRecordHistoryPageReqVO extends PageParam {

    @Schema(description = "设备 ID；MAC 为空时作为兜底定位条件")
    private Long deviceId;

    @Schema(description = "设备 MAC；服务端会统一去除冒号/横线/空格并转大写")
    private String deviceMac;
}
