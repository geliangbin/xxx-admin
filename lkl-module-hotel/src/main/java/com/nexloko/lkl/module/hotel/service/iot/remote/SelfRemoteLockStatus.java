package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockStatus {
    private String commandNo;
    private String state;
    private String message;
    /** 仅本轮B0失败时返回专用业务错误码；无回执时保持null，禁止把待确认当成失败。 */
    private Integer errorCode;
    private String deviceResultCode;
    private Long b0EventId;
}
