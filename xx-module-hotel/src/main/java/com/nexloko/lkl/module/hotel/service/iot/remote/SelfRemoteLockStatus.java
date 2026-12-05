package com.nexloko.lkl.module.hotel.service.iot.remote;
import lombok.Data;
@Data
public class SelfRemoteLockStatus {
    private String commandNo;
    /** C端请求唯一关联键：仅用于回执追踪和幂等，不暴露凭证/密码。 */
    private String requestId;
    /** BLE 3字节指令号，示例 000336；不要与网关下行commandId混淆。 */
    private String bleSequenceHex;
    private Long gatewayProtocolCommandId;
    private String state;
    /** A4阶段/本次命令当前的执行阶段，用于前端安全降级。 */
    private String phase;
    /** 有 A4 持久化命令记录才为 true；并不代表门锁已执行。 */
    private Boolean a4Submitted;
    /** 仅A0已确定失败、A4确定未下发时允许自动切换手机BLE。 */
    private Boolean safeToAutoBle;
    /** B0 与本次 A4 已唯一匹配、可确认设备执行结果。 */
    private boolean executionConfirmed;
    /** B0 已返回明确结果（含拒绝）。 */
    private boolean terminal;
    /** 内部桥接/提交状态无法确认时严禁自动重复下发 A4。 */
    private boolean deliveryUnknown;
    private String message;
    /** 仅本轮B0失败时返回专用业务错误码；无回执时保持null，禁止把待确认当成失败。 */
    private Integer errorCode;
    private String deviceResultCode;
    private Long b0EventId;
    /** 本轮A4执行成功的证据仅取严格匹配的B0，不把B1作为A4 ACK。 */
    private String confirmationSource;
    /** B1属于物理操作记录，无A4序号，附近B1仅做辅助观测，绝不作为执行成功依据。 */
    private Boolean nearbyB1Observed;
    private Long nearbyB1EventId;
    private Long nearbyB1ReceiveUtcSeconds;
    private String b1CorrelationLevel;
    /** B0报文中的门锁UTC秒，原始设备值（不做+8转换）。 */
    private Long deviceUtcSeconds;
    /** 按B0接收时刻估算的UTC时间；仅用于时钟排障。 */
    private Long receiveUtcSeconds;
    /** A4构造时固定的门锁有效期截止UTC秒。 */
    private Long validUntilUtcSeconds;
    /** 设备B0时钟与后台的偏移秒数，约28800时重点检查固件+8混用。 */
    private Long deviceClockSkewSeconds;
}
