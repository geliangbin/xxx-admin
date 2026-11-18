package com.nexloko.lkl.module.hotel.service.log;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

final class UnifiedLockLogProtocol {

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

    static boolean isFactoryBroadcast(String hex) {
        return hex.length() >= 6 && hex.startsWith("FFF") && "20".equals(byteAt(hex, 2));
    }

    // Protocol 0x20: format variants keep these bytes fixed and end in the embedded device MAC.
    static Broadcast broadcast(String hex, String mac) {
        if (hex.length() < 38 || !"20".equals(byteAt(hex, 2)) || !hex.endsWith(mac)) {
            return null;
        }
        int power = Integer.parseInt(byteAt(hex, 6), 16);
        return new Broadcast(byteAt(hex, 2), byteAt(hex, 3), byteAt(hex, 4), power <= 100 ? power : null);
    }

    static String commandCode(String hex) {
        String cmd = hex.substring(0, 2);
        String mode = switch (cmd) {
            case "A1", "A2", "B1" -> byteAt(hex, 8);
            case "A4" -> hex.length() == 40 ? byteAt(hex, 15) : hex.length() == 20 ? byteAt(hex, 8) : null;
            case "B0" -> byteAt(hex, 1);
            case "B2" -> hex.length() == 32 ? byteAt(hex, 9) : null;
            
            default -> null;
        };
        return mode == null ? cmd : cmd + mode;
    }

    static String sequence(String hex) {
        String cmd = hex.substring(0, 2);
        if (cmd.startsWith("A") && hex.length() >= 8) {
            return hex.substring(2, 8);
        }
        if ("B4".equals(cmd) && hex.length() == 22) {
            return hex.substring(2, 8);
        }
        if ("B0".equals(cmd) && hex.length() >= 10) {
            return hex.substring(4, 10);
        }
        if ("B1".equals(cmd) && hex.length() >= 16) {
            return hex.substring(10, 16);
        }
        if ("B2".equals(cmd) && hex.length() == 32) {
            return hex.substring(12, 18);
        }
        return null;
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

    record Broadcast(String protocol, String hardware, String firmware, Integer power) {
    }
}
