package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;

/**
 * 网关绑定记录分页查询。
 *
 * <p>绑定记录属于门店业务数据，storeId 必须与顶部当前门店一致；
 * relationStatus 支持 BOUND / UNBOUND；keyword 同时匹配网关、子设备、房间和操作人。</p>
 */
@Data
public class IotGatewayBindingHistoryPageReqVO extends PageParam {

    private Long storeId;

    /** BOUND / UNBOUND；为空表示全部。 */
    private String relationStatus;

    /** 网关/子设备名称、MAC、房间、绑定人、解绑人。 */
    private String keyword;

    /** 可选：仅查看某一个网关的历史。 */
    private Long gatewayId;
}
