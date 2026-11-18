package com.nexloko.lkl.module.hotel.service.log;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public final class UnifiedLockLogProtocol {

    static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Pattern MAC = Pattern.compile("[0-9A-F]{12}");
    private static final Pattern HEX = Pattern.compile("[0-9A-Fa-f]{2,4096}");
    private static final Pattern FRAME_HEADER = Pattern.compile("[AB][0-9A-F]");
    private static final Pattern PREFIX = Pattern.compile("[0-9A-F]{1,4}");

    private UnifiedLockLogProtocol() {
    }

    static String mac(String input) {
        if (input == null) {
            return null;
        }
        String value = input.replaceAll("[:\\s-]", "").toUpperCase(Locale.ROOT);
        return MAC.matcher(value).matches() ? value : null;
    }

    static String packet(String input) {
        return input != null && (input.length() & 1) == 0 && HEX.matcher(input).matches() ? input.toUpperCase(Locale.ROOT) : null;
    }

    static boolean isFrame(String hex) {
        return FRAME_HEADER.matcher(hex.substring(0, 2)).matches();
    }

    static String byteAt(String hex, int byteIndex) {
        int start = byteIndex * 2;
        return hex.length() >= start + 2 ? hex.substring(start, start + 2) : null;
    }

    // Manufacturer data can include a vendor prefix. Both documented layouts end in the lock MAC.
    static String broadcastFrame(String hex) {
        if (hex == null || hex.length() < 38) return null;
        for (int length : new int[] {50, 40, 38}) {
            int start = hex.length() - length;
            if (start < 0) continue;
            String frame = hex.substring(start);
            if ((frame.startsWith("0000") || frame.startsWith("0001") || frame.startsWith("FFF"))
                    && "20".equals(byteAt(frame, 2))) return frame;
        }
        // Preserve older length variants already accepted when there is no manufacturer prefix.
        return "20".equals(byteAt(hex, 2))
                && (hex.startsWith("0000") || hex.startsWith("0001") || hex.startsWith("FFF")) ? hex : null;
    }

    static boolean isFactoryBroadcast(String hex) {
        String frame = broadcastFrame(hex);
        return (frame != null && frame.startsWith("FFF"))
                || (hex != null && hex.startsWith("FFF") && "20".equals(byteAt(hex, 2)));
    }

    // Protocol 0x20: format variants keep these bytes fixed and end in the embedded device MAC.
    static Broadcast broadcast(String hex, String mac) {
        String frame = broadcastFrame(hex);
        if (frame == null || frame.startsWith("FFF") || mac == null || !frame.endsWith(mac)) return null;
        int power = Integer.parseInt(byteAt(frame, 6), 16);
        return new Broadcast(byteAt(frame, 2), byteAt(frame, 3), byteAt(frame, 4), power <= 100 ? power : null);
    }

    /** Compact RCU frames place their mode at a different offset from full BLE frames. */
    public static String commandCode(String value) {
        String hex = packet(value);
        if (hex == null) return null;
        String cmd = hex.substring(0, 2);
        String mode = switch (cmd) {
            case "A1" -> hex.length() == 26 ? byteAt(hex, 8) : null;
            case "A2" -> hex.length() == 38 ? byteAt(hex, 8) : hex.length() == 24 ? byteAt(hex, 4) : null;
            case "A4" -> hex.length() == 40 ? byteAt(hex, 15) : hex.length() == 20 ? byteAt(hex, 8) : null;
            case "B0" -> isFullB0(hex) ? byteAt(hex, 1) : null;
            case "B1" -> hex.length() == 40 ? byteAt(hex, 8) : null;
            case "B2" -> hex.length() == 32 ? byteAt(hex, 9)
                    : hex.length() == 18 && "A2".equals(byteAt(hex, 1)) ? byteAt(hex, 2) : null;
            default -> null;
        };
        return mode == null ? cmd : cmd + mode;
    }

    /** Three-byte command sequence encoded in the packet, never a lock's local history index. */
    public static String sequence(String value) {
        String hex = packet(value);
        if (hex == null) return null;
        String cmd = hex.substring(0, 2);
        if (isCompleteDownlink(hex, cmd) || isRcuCommand(hex) || ("B4".equals(cmd) && hex.length() == 22)) {
            return hex.substring(2, 8);
        }
        if ("B0".equals(cmd) && isFullB0(hex)) {
            return hex.substring(4, 10);
        }
        if (("B1".equals(cmd) || "B5".equals(cmd)) && hex.length() == 40
                && "15".equals(byteAt(hex, 14)) && "00".equals(byteAt(hex, 15))) {
            // For a Bluetooth unlock only, the four-byte content carries the original command ID.
            return hex.substring(32, 38);
        }
        if ("B2".equals(cmd) && hex.length() == 32 && "A2".equals(byteAt(hex, 5))) {
            return hex.substring(12, 18);
        }
        return null;
    }

    static boolean isRcuCommand(String hex) {
        return hex != null && ((hex.startsWith("A0") && hex.length() == 18)
                || (hex.startsWith("A2") && hex.length() == 24)
                || (hex.startsWith("A4") && hex.length() == 20));
    }

    public static boolean matchesConfigurationReply(String send, String reply) {
        if (!reply.startsWith("B2")) return true;
        // A2/0C content is six bytes, left padded. The requested item is its last byte.
        return send.startsWith("A2") && send.length() == 38 && "0C".equals(byteAt(send, 8))
                && reply.length() == 32 && byteAt(send, 14).equals(byteAt(reply, 9));
    }

    static String bleCorrelation(String hex, String mac, boolean send) {
        String cmd = hex.substring(0, 2);
        if (send && isCompleteDownlink(hex, cmd)) {
            return cmd + sequence(hex);
        }
        if (!send && "B0".equals(cmd) && isFullB0(hex) && hex.substring(26, 38).equals(mac)
                && hex.substring(2, 4).matches("A[0-9A-F]")) {
            return hex.substring(2, 4) + sequence(hex);
        }
        if (!send && "B2".equals(cmd) && hex.length() == 32 && "A2".equals(byteAt(hex, 5))) {
            return "A2" + sequence(hex);
        }
        return null;
    }

    static boolean containsMismatchedMac(String hex, String mac) {
        return isFullB0(hex) && hex.startsWith("B0") && !hex.substring(26, 38).equals(mac);
    }

    private static boolean isFullB0(String hex) {
        return hex.length() == 38 || hex.length() == 40;
    }

    public static boolean isCompleteReply(String hex) {
        if (hex == null || hex.length() < 2) return false;
        return switch (hex.substring(0, 2)) {
            case "B0" -> isFullB0(hex);
            case "B1", "B3", "B5" -> hex.length() == 40;
            case "B2" -> hex.length() == 32 || (hex.length() == 18 && hex.startsWith("B2A2"));
            case "B4" -> hex.length() == 22;
            default -> false;
        };
    }

    private static boolean isCompleteDownlink(String hex, String cmd) {
        return switch (cmd) {
            case "A0" -> hex.length() == 24;
            case "A1" -> hex.length() == 26;
            case "A2" -> hex.length() == 38;
            case "A4" -> hex.length() == 40;
            default -> false;
        };
    }

    static LocalDateTime physicalTime(String hex) {
        if (!hex.startsWith("B1") || hex.length() < 40) {
            return null;
        }
        Instant event = Instant.ofEpochSecond(Long.parseLong(hex.substring(2, 10), 16));
        if (event.isBefore(Instant.parse("2020-01-01T00:00:00Z")) || event.isAfter(Instant.now().plusSeconds(600))) {
            return null;
        }
        return LocalDateTime.ofInstant(event, CHINA_ZONE);
    }

    static String searchPrefix(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT).replaceFirst("^0X", "").replaceFirst("X+$", "");
        return PREFIX.matcher(normalized).matches() ? normalized : null;
    }

    static List<String> prefixes(String commandCode) {
        List<String> result = new ArrayList<>();
        for (int i = 1; i <= commandCode.length(); i++) {
            result.add(commandCode.substring(0, i));
        }
        return result;
    }

    public record Broadcast(String protocol, String hardware, String firmware, Integer power) {
    }
}
