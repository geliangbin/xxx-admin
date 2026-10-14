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
    /** B0报文中的门锁UTC秒，原始设备值（不做+8转换）。 */
    private Long deviceUtcSeconds;
    /** 按B0接收时刻估算的UTC时间；仅用于时钟排障。 */
    private Long receiveUtcSeconds;
    /** A4构造时固定的门锁有效期截止UTC秒。 */
    private Long validUntilUtcSeconds;
    /** 设备B0时钟与后台的偏移秒数，约28800时重点检查固件+8混用。 */
    private Long deviceClockSkewSeconds;
}
