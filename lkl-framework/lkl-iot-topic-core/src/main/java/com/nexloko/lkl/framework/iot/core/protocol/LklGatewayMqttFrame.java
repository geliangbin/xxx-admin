package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.time.Instant;
import java.util.Arrays;

/**
 * LKL 网关 MQTT 二进制帧。
 *
 * <p>下行核心帧：50 + gatewayMac(6B) + commandId(4B) + cmdType(1B)
 * + cmdSubType(1B) + len(1B) + content(NB)。协议  还定义了可选解析的
 * checkPassword(3B) + checksum(1B) 尾部。</p>
 * <p>上行帧：51 + gatewayMac(6B) + utc(4B) + logId(4B) + logType(1B)
 * + logSubType(1B) + len(1B) + content(NB)。</p>
 *
 * <p>4 字节 ID 使用 {@link Long} 保存无符号值，避免 0x80000000~0xFFFFFFFF
 * 在 Java {@code int} 中变成负数。</p>
 */
public class LklGatewayMqttFrame {

    public enum Direction {
        DOWNLINK,
        UPLINK
    }

    private final Direction direction;
    private final int frameHead;
    private final String gatewayMac;
    private final int commandType;
    private final int commandSubType;
    private final int contentLength;
    private final byte[] content;
    private final byte[] rawPayload;

    /** 下行专用：4 字节指令 ID，协议定义为 UTC 秒。 */
    private final Long commandId;
    /** 上行专用：设备侧 4 字节 UTC 秒。 */
    private final Long utcSeconds;
    /** 上行专用：4 字节日志流水号；响应下行时等于 commandId。 */
    private final Long logId;
    /** 下行  完整帧尾部：3 字节校验密码。 */
    private final byte[] checkPassword;
    /** 下行  完整帧尾部：1 字节校验位。 */
    private final Integer checksum;

    LklGatewayMqttFrame(Direction direction,
                        int frameHead,
                        String gatewayMac,
                        int commandType,
                        int commandSubType,
                        int contentLength,
                        byte[] content,
                        byte[] rawPayload,
                        Long commandId,
                        Long utcSeconds,
                        Long logId,
                        byte[] checkPassword,
                        Integer checksum) {
        this.direction = direction;
        this.frameHead = frameHead & 0xFF;
        this.gatewayMac = gatewayMac;
        this.commandType = commandType & 0xFF;
        this.commandSubType = commandSubType & 0xFF;
        this.contentLength = contentLength & 0xFF;
        this.content = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        this.rawPayload = rawPayload == null ? new byte[0] : Arrays.copyOf(rawPayload, rawPayload.length);
        this.commandId = commandId;
        this.utcSeconds = utcSeconds;
        this.logId = logId;
        this.checkPassword = checkPassword == null ? new byte[0] : Arrays.copyOf(checkPassword, checkPassword.length);
        this.checksum = checksum == null ? null : checksum & 0xFF;
    }

    public Direction getDirection() {
        return direction;
    }

    public int getFrameHead() {
        return frameHead;
    }

    public String getFrameHeadHex() {
        return oneByteHex(frameHead);
    }

    public String getGatewayMac() {
        return gatewayMac;
    }

    public int getCommandType() {
        return commandType;
    }

    public String getCommandTypeHex() {
        return oneByteHex(commandType);
    }

    public int getCommandSubType() {
        return commandSubType;
    }

    public String getCommandSubTypeHex() {
        return oneByteHex(commandSubType);
    }

    public int getContentLength() {
        return contentLength;
    }

    public byte[] getContent() {
        return Arrays.copyOf(content, content.length);
    }

    public String getContentHex() {
        return LklHexUtils.toHex(content);
    }

    public byte[] getRawPayload() {
        return Arrays.copyOf(rawPayload, rawPayload.length);
    }

    public String getRawPayloadHex() {
        return LklHexUtils.toHex(rawPayload);
    }

    public Long getCommandId() {
        return commandId;
    }

    public String getCommandIdHex() {
        return unsignedInt32Hex(commandId);
    }

    public Long getUtcSeconds() {
        return utcSeconds;
    }

    public Instant getUtcInstant() {
        return utcSeconds == null ? null : Instant.ofEpochSecond(utcSeconds);
    }

    public Long getLogId() {
        return logId;
    }

    public String getLogIdHex() {
        return unsignedInt32Hex(logId);
    }

    public byte[] getCheckPassword() {
        return Arrays.copyOf(checkPassword, checkPassword.length);
    }

    public String getCheckPasswordHex() {
        return checkPassword.length == 0 ? null : LklHexUtils.toHex(checkPassword);
    }

    public Integer getChecksum() {
        return checksum;
    }

    public String getChecksumHex() {
        return checksum == null ? null : oneByteHex(checksum);
    }

    public boolean hasDownlinkTrailer() {
        return checkPassword.length == 3 && checksum != null;
    }

    public boolean isDownlink() {
        return Direction.DOWNLINK.equals(direction);
    }

    public boolean isUplink() {
        return Direction.UPLINK.equals(direction);
    }

    private static String oneByteHex(int value) {
        return String.format("%02X", value & 0xFF);
    }

    private static String unsignedInt32Hex(Long value) {
        return value == null ? null : String.format("%08X", value & 0xFFFFFFFFL);
    }
}
