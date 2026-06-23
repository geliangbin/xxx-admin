package com.nexloko.lkl.module.hotel.controller.admin.alert.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Schema(description = "管理后台 - 告警接收人保存 Request VO")
@Data
public class AlertReceiverSaveReqVO {
    private Long id;
    @NotNull(message = "门店不能为空") private Long storeId;
    private Long userId;
    @NotBlank(message = "接收人姓名不能为空") private String receiverName;
    @NotBlank(message = "接收人手机号不能为空") private String phone;
    private String roleName;
    @NotNull(message = "启用状态不能为空") private Integer enableStatus;
    private String receiveEventTypes;
    private String receiveLevels;
    private String remark;
}
