package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

@Data
@Schema(description = "管理后台 - 酒店启用的全局预警规则配置")
public class AlertStoreRuleSaveReqVO {
    @NotNull(message = "酒店不能为空")
    private Long storeId;
    @NotNull(message = "规则列表不能为空；可以提交空数组表示全部停用")
    private List<Long> ruleIds;
}
