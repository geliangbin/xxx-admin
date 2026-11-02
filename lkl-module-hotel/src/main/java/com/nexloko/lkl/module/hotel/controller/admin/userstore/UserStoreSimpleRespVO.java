package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户门店授权 - 门店简单信息响应 VO
 */
@Schema(description = "管理后台 - 门店简单信息响应 VO")
@Data
public class UserStoreSimpleRespVO {

    /**
     * 门店 ID
     */
    @Schema(description = "门店ID", example = "1")
    private Long id;

    /**
     * 门店名称
     */
    @Schema(description = "门店名称", example = "深圳南山门店")
    private String name;

    /**
     * 门店编码
     */
    @Schema(description = "门店编码", example = "SZNS001")
    private String code;

    /**
     * 关联系统部门 ID
     *
     * 说明：
     * 1. 每个门店在创建时都会同步创建一个 system_dept；
     * 2. h_store.dept_id 保存该门店对应的部门 ID；
     * 3. 后台用户 system_users.dept_id（归属门店）应选择该部门。
     */
    @Schema(description = "关联系统部门ID（门店归属部门）", example = "1")
    private Long deptId;


    /** 门店地址（用于授权选择器展示完整门店信息）。 */
    @Schema(description = "门店地址", example = "广东省深圳市南山区科技园")
    private String address;

    /** 所在省份。 */
    @Schema(description = "所在省份", example = "广东省")
    private String province;

    /** 所在城市。 */
    @Schema(description = "所在城市", example = "深圳市")
    private String city;

}