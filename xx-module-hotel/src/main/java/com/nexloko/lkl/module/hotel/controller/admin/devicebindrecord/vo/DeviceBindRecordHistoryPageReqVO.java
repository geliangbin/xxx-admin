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

    @Schema(description = "关键字：子设备名称/MAC、产品、门店、房间、操作人、备注")
    private String keyword;

    @Schema(description = "动作类型：1绑定，2解绑，3换绑")
    private Integer actionType;

    @Schema(description = "子设备类型：1门锁、4取电等")
    private Integer deviceType;

    @Schema(description = "当前关系状态：1当前仍绑定，0历史已解绑；为空表示全部")
    private Integer currentBindStatus;
}
