package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 微信用户绑定 Response VO")
@Data
public class WxUserBindRespVO {
    private Long id;
    private String openid;
    private String unionid;
    private Long userId;
    private Long storeId;
    private String phone;
    private String nickname;
    private Integer subscribeStatus;
    private Integer bindStatus;
    private String bindScene;
    private LocalDateTime bindTime;
    private LocalDateTime lastOperationTime;
    private LocalDateTime unsubscribeTime;
    private LocalDateTime createTime;
}
