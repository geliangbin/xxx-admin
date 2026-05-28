package com.nexloko.lkl.module.system.controller.admin.tenant.vo.tenant;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

import javax.validation.constraints.AssertTrue;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "管理后台 - 物业创建/修改 Request VO")
@Data
public class TenantSaveReqVO {

    @Schema(description = "物业编号", example = "1024")
    private Long id;

    @Schema(description = "物业名称", requiredMode = Schema.RequiredMode.REQUIRED, example = "测试物业")
    @NotBlank(message = "物业名称不能为空")
    private String name;

    @Schema(description = "联系人", requiredMode = Schema.RequiredMode.REQUIRED, example = "张三")
    @NotBlank(message = "联系人不能为空")
    private String contactName;

    @Schema(description = "联系手机", requiredMode = Schema.RequiredMode.REQUIRED, example = "15601691300")
    @NotBlank(message = "联系手机不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "联系手机格式不正确，请输入11位中国大陆手机号")
    private String contactMobile;

    @Schema(description = "物业状态", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull(message = "物业状态不能为空")
    private Integer status;

    @Schema(description = "绑定域名数组", example = "https://www.iocoder.cn")
    private List<String> websites;

    @Schema(description = "物业套餐编号", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "物业套餐编号不能为空")
    private Long packageId;

    @Schema(description = "过期时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotNull(message = "过期时间不能为空")
    private LocalDateTime expireTime;

    @Schema(description = "账号数量", requiredMode = Schema.RequiredMode.REQUIRED, example = "1024")
    @NotNull(message = "账号数量不能为空")
    private Integer accountCount;

    // ========== 仅【创建】时，需要传递的字段 ==========
    @Schema(
            description = "用户账号，仅新增物业时可填；不填时默认使用联系人手机。4-30位，可为数字、字母或数字字母组合",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED,
            example = "13800138000"
    )
    @Pattern(
            regexp = "^(|[a-zA-Z0-9]{4,30})$",
            message = "用户账号格式不正确，请输入4-30位数字或字母"
    )
    private String username;

    @Schema(
            description = "用户密码，仅新增物业时可填；不填时默认使用联系人手机。4-16位，可为数字、字母或数字字母组合",
            requiredMode = Schema.RequiredMode.NOT_REQUIRED,
            example = "13800138000"
    )
    @Pattern(
            regexp = "^(|[A-Za-z0-9]{4,16})$",
            message = "用户密码格式不正确，请输入4-16位数字或字母"
    )
    private String password;



    /**
     * 新增物业时，用户账号不能为空。
     * 修改物业时，不需要传用户账号。
     */
    @AssertTrue(message = "新增物业时，请填写用户账号")
    @JsonIgnore
    public boolean isUsernameRequiredWhenCreate() {
        return id != null || StrUtil.isNotBlank(username);
    }

    /**
     * 新增物业时，用户密码不能为空。
     * 修改物业时，不需要传用户密码。
     */
    @AssertTrue(message = "新增物业时，请填写用户密码")
    @JsonIgnore
    public boolean isPasswordRequiredWhenCreate() {
        return id != null || StrUtil.isNotBlank(password);
    }

}