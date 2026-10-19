package com.nexloko.lkl.module.hotel.controller.admin.storegateway.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;
import javax.validation.constraints.NotNull;

@Data
@EqualsAndHashCode(callSuper = true)
public class StoreGatewayPositionPageReqVO extends PageParam {
    @NotNull private Long storeId;
    @Schema(description = "位置或网关MAC/名称关键字") private String keyword;
    @Schema(description = "BLE或WIFI") private String subType;
    @Schema(description = "在线状态：1在线、0离线") private Integer onlineStatus;
}
