package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "管理后台 - 微信服务号可绑定后台用户 Response VO")
@Data
public class WxBindUserRespVO {

    @Schema(description = "后台用户ID")
    private Long userId;

    @Schema(description = "用户账号")
    private String username;

    @Schema(description = "用户昵称")
    private String nickname;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "门店ID")
    private Long storeId;

    @Schema(description = "门店名称（当前选中酒店）")
    private String storeName;

    @Schema(description = "用户当前生效的角色名称，多个角色用顿号分隔")
    private String roleName;

    @Schema(description = "匹配来源：STORE_DEPT_ID / STORE_DEPT_NAME / USER_STORE")
    private String matchedBy;
}
