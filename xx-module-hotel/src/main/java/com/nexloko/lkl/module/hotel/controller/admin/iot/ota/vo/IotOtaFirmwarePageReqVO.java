package com.nexloko.lkl.module.hotel.controller.admin.iot.ota.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

/**
 * 自有 IoT OTA 固件分页查询参数。
 *
 * <p>兼容前端原 /iot/ota/firmware/page 请求，不依赖已禁用的 lkl-module-iot。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class IotOtaFirmwarePageReqVO extends PageParam {

    private String name;

    private Long productId;

    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}
