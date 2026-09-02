package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;

@Data
public class IotDevicePageReqVO extends PageParam {

    /**
     * 当前门店 ID。
     *
     * <p>设备管理页面通常由顶部“切换门店”驱动；前端会显式传入该值。
     * 后端同时兼容从 X-Store-Id 请求头读取，保证分页、选择器等复用接口也能按当前门店隔离。</p>
     */
    private Long storeId;

    private String deviceName;
    private String deviceMac;
    private Long productId;
    private Integer deviceType;
    private Integer state;
    private Integer status;
    private String nickname;
    private Long groupId;
    private Long gatewayId;
    private String keyword;
}
