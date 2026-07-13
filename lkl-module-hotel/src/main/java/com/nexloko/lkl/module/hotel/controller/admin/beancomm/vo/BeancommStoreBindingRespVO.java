package com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "管理后台 - 当前门店翼数酒店绑定状态")
@Data
public class BeancommStoreBindingRespVO {

    @Schema(description = "我方门店ID")
    private Long storeId;

    @Schema(description = "我方门店名称")
    private String storeName;

    @Schema(description = "是否已经绑定翼数酒店")
    private Boolean bound;

    @Schema(description = "翼数酒店ID")
    private Long beancommHotelId;

    @Schema(description = "翼数酒店名称")
    private String beancommHotelName;

    @Schema(description = "翼数同步状态")
    private Integer beancommSyncStatus;

    @Schema(description = "翼数同步说明")
    private String beancommSyncMsg;

    @Schema(description = "翼数最近同步时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private LocalDateTime beancommSyncTime;
}
