package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 微信 openid 手工绑定 Request VO")
@Data
public class WxManualBindReqVO {
    @NotBlank(message = "openid不能为空") private String openid;
    @NotNull(message = "门店不能为空") private Long storeId;
    private Long userId;
    @NotBlank(message = "手机号不能为空") private String phone;
    private String nickname;
}
