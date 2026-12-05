package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.Collections;
import java.util.List;

/**
 * 用户门店授权请求 VO
 */
@Schema(description = "管理后台 - 用户门店授权请求 VO")
@Data
public class UserStoreAssignReqVO {

    /**
     * 用户 ID
     */
    @Schema(description = "用户ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1001")
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /**
     * 授权门店 ID 集合
     *
     * 说明：
     * 1. 传空数组表示清空该用户的门店授权；
     * 2. 不能传 null；
     * 3. 后端会自动去重、过滤 null。
     */
    @Schema(description = "门店ID集合", example = "[1,2,3]")
    private List<Long> storeIds = Collections.emptyList();

}