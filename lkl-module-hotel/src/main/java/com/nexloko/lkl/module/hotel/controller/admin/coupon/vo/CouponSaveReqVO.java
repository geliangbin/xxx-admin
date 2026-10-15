package com.nexloko.lkl.module.hotel.controller.admin.coupon.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.nexloko.lkl.framework.common.util.date.LocalDateTimeUtils;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

@Schema(description = "管理后台 - 权益券新增/修改 Request VO")
@Data
public class CouponSaveReqVO {

    @Schema(description = "序号", example = "4491")
    private Long id;

    @Schema(description = "类型ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "20765")
    @NotNull(message = "券类型不能为空")
    private Long typeId;

    @Schema(description = "类型名称快照，例如：早餐券、下午茶")
    private String type;

    @Schema(description = "开始时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    private LocalDateTime beginTime;

    @Schema(description = "截止时间", requiredMode = Schema.RequiredMode.REQUIRED)
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    private LocalDateTime endTime;

    @Schema(description = "生效日期（格式：yyyy-MM-dd，前端传入，后端拼接beginTime）", example = "2026-07-21")
    private String beginDate;

    @Schema(description = "失效日期（格式：yyyy-MM-dd，前端传入，后端拼接endTime）", example = "2026-07-22")
    private String endDate;

    @Schema(description = "使用状态：1=未使用，0=已使用，2=已过期", example = "1")
    private Integer status;

    @Schema(description = "入住订单ID（内部主键；兼容旧接口。优先建议传 orderCode）", example = "30465")
    private Long orderId;

    @Schema(description = "入住订单编号", example = "RZ2026072100000388")
    private String orderCode;

    @Schema(description = "住客手机号；C端小程序按该手机号查询权益券", example = "13800138000")
    private String phone;

    @Schema(description = "所属门店ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "10083")
    @NotNull(message = "门店ID不能为空")
    private Long storeId;

    @Schema(description = "发放数量", requiredMode = Schema.RequiredMode.REQUIRED, example = "2")
    @NotNull(message = "数量不能为空")
    @Min(value = 1, message = "数量必须大于 0")
    private Integer number;

    @Schema(description = "核销码；不传时后端自动生成")
    private String code;

    @Schema(description = "已核销数量", example = "0")
    private Integer couponCount;

    @Schema(description = "最近一次核销人")
    private String verifyUser;

    @Schema(description = "最近一次核销时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeUtils.JacksonSerializer.class)
    @JsonDeserialize(using = LocalDateTimeUtils.JacksonDeserializer.class)
    private LocalDateTime verifyTime;

    @Schema(description = "最近一次核销来源：1=PC后台，2=B端小程序，3=C端/其它")
    private Integer verifySource;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "核销开始时间（格式：HH:mm）")
    private String verifyStartTime;

    @Schema(description = "核销结束时间（格式：HH:mm）")
    private String verifyEndTime;
}