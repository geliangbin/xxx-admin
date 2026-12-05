package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.util.date.DateUtils.FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND;

@Data
@EqualsAndHashCode(callSuper = true)
public class UnifiedLockLogPageReqVO extends PageParam {

    /** Optional page-route capability; absent/false keeps the normal page response. */
    private Boolean countOnly;

    private Long storeId;
    @Size(max = 50)
    private String room;
    private Boolean roomExact;
    /** Opt in to substring matching for room, MAC, sequence and broadcast versions. */
    private Boolean fuzzy;
    @Size(max = 24)
    private String deviceMac;
    @Pattern(regexp = "BROADCAST|EXCHANGE")
    private String logKind;
    @Pattern(regexp = "B|C|PC|UNKNOWN")
    private String sourceClient;
    @Pattern(regexp = "BLE|GATEWAY")
    private String transport;
    @Pattern(regexp = "ANY|SEND|REPLY")
    private String matchSide;
    @Pattern(regexp = "PAIRED|NO_REPLY|UNMATCHED_REPLY")
    private String pairStatus;
    @Size(max = 8)
    private String commandPrefix;
    @Size(max = 8)
    private String sendCommandPrefix;
    @Size(max = 8)
    private String replyCommandPrefix;
    @Size(max = 8)
    private String messageId;
    @Size(max = 24)
    private String firmware;
    @Size(max = 24)
    private String hardware;
    @Min(0)
    @Max(100)
    private Integer powerMin;
    @Min(0)
    @Max(100)
    private Integer powerMax;
    @Min(-127)
    @Max(20)
    private Integer rssiMin;
    @Min(-127)
    @Max(20)
    private Integer rssiMax;
    @DateTimeFormat(pattern = FORMAT_YEAR_MONTH_DAY_HOUR_MINUTE_SECOND)
    private LocalDateTime[] createTime;
}
