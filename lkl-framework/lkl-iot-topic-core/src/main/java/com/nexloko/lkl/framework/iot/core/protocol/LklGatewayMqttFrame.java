package com.nexloko.lkl.framework.iot.core.protocol;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.time.Instant;
import java.util.Arrays;

/**
 * LKL 网关 MQTT 二进制帧。
 *
 * <p>下行帧：50 + gatewayMac(6B) + cmdType(1B) + cmdSubType(1B) + len(1B) + content(NB)。</p>
 * <p>上行帧：51 + gatewayMac(6B) + utc(4B) + logId(3B) + logType(1B) + logSubType(1B) + len(1B) + content(NB)。</p>
 *
 * <p>注意：这里保存的 payload / content 都是原始 byte[]，日志和接口展示才转换成 HEX 字符串。</p>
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

    /** 上行专用：设备侧 UTC 秒。 */
    private final Long utcSeconds;
    /** 上行专用：3 字节日志流水号。 */
    private final Integer logId;

    LklGatewayMqttFrame(Direction direction,
                        int frameHead,
                        String gatewayMac,
                        int commandType,
                        int commandSubType,
                        int contentLength,
                        byte[] content,
                        byte[] rawPayload,
                        Long utcSeconds,
                        Integer logId) {
        this.direction = direction;
        this.frameHead = frameHead & 0xFF;
        this.gatewayMac = gatewayMac;
        this.commandType = commandType & 0xFF;
        this.commandSubType = commandSubType & 0xFF;
        this.contentLength = contentLength & 0xFF;
        this.content = content == null ? new byte[0] : Arrays.copyOf(content, content.length);
        this.rawPayload = rawPayload == null ? new byte[0] : Arrays.copyOf(rawPayload, rawPayload.length);
        this.utcSeconds = utcSeconds;
        this.logId = logId;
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

    public Long getUtcSeconds() {
        return utcSeconds;
    }

    public Instant getUtcInstant() {
        return utcSeconds == null ? null : Instant.ofEpochSecond(utcSeconds);
    }

    public Integer getLogId() {
        return logId;
    }

    public String getLogIdHex() {
        if (logId == null) {
            return null;
        }
        return String.format("%06X", logId & 0xFFFFFF);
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
}
