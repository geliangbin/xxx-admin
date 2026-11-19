package com.nexloko.lkl.module.hotel.dal.mongo.log;

import org.springframework.data.mongodb.core.query.Criteria;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Candidate filters only; historicalGroups/matchesGroup remain the authority for old records. */
final class UnifiedLockLogCommandCriteria {

    private static final List<String> LEGACY_RAW_FIELDS = List.of(
            "contentStr", "content_str", "description", "sendCmd", "send_cmd", "content");
    // Offsets and lengths mirror UnifiedLockLogProtocol.commandCode, including compact RCU packets.
    private static final List<Layout> LAYOUTS = List.of(
            new Layout("A1", 26, 16, "A1"),
            new Layout("A2", 38, 16, "A2"), new Layout("A2", 24, 8, "A2"),
            new Layout("A4", 40, 30, "A4"), new Layout("A4", 20, 16, "A4"),
            new Layout("B0", 38, 2, "B0"), new Layout("B0", 40, 2, "B0"),
            new Layout("B1", 40, 16, "B1"),
            new Layout("B2", 32, 18, "B2"), new Layout("B2", 18, 4, "B2A2"));

    private UnifiedLockLogCommandCriteria() { }

    static Criteria frame(String side, String prefix) {
        return Criteria.where(side + ".raw_hex").regex(wirePattern(prefix, true));
    }

    static Criteria legacy(String prefix) {
        // Old numeric cmd values are converted to strings by the renderer. A regex cannot
        // match BSON numbers, so keep the existing verification path for non-A/B searches.
        if (!prefix.startsWith("A") && !prefix.startsWith("B")) return new Criteria();
        List<Criteria> alternatives = new ArrayList<>();
        String head = prefix.substring(0, Math.min(2, prefix.length()));
        Criteria header = Criteria.where("cmd").regex("^\\s*(?:0x)?" + head, "i");
        if (prefix.length() <= 2) {
            alternatives.add(header);
        } else {
            // A saved four-character command or explicit mode is also valid when only data bytes
            // were recorded. Do not require a full packet for these historical representations.
            String tail = prefix.substring(2);
            List<Criteria> modes = new ArrayList<>();
            modes.add(Criteria.where("cmd").regex("^\\s*(?:0x)?" + prefix
                    + "[0-9a-f]{" + (4 - prefix.length()) + "}\\s*$", "i"));
            List<String> fields = switch (head) {
                case "A1", "A2", "A4", "B1", "B2" -> List.of("functionMode", "function_mode");
                case "B0" -> List.of("sendCmd", "send_cmd");
                default -> List.of();
            };
            List<Integer> numericModes = new ArrayList<>();
            for (int value = 10; value <= 99; value++) {
                if (String.valueOf(value).startsWith(tail)) numericModes.add(value);
            }
            for (String field : fields) {
                modes.add(Criteria.where(field).regex("^\\s*(?:0x)?" + tail
                        + "[0-9a-f]{" + (2 - tail.length()) + "}\\s*$", "i"));
                if (!numericModes.isEmpty()) modes.add(Criteria.where(field).in(numericModes));
            }
            modes.add(legacyWire(prefix));
            alternatives.add(new Criteria().andOperator(header, or(modes)));
        }
        // A complete reply can override a stale saved cmd (type=2 logs often retain the downlink
        // header). Keep all decoder input fields and separators; final Java verification removes
        // false positives, while this superset never discards a supported historical packet.
        if (prefix.startsWith("B") || prefix.length() == 1) alternatives.add(legacyWire(prefix));
        return or(alternatives);
    }

    private static Criteria legacyWire(String prefix) {
        Pattern pattern = wirePattern(prefix, false);
        return or(LEGACY_RAW_FIELDS.stream().map(field -> Criteria.where(field).regex(pattern)).toList());
    }

    static Pattern wirePattern(String prefix, boolean normalized) {
        if (prefix.length() <= 2) return Pattern.compile((normalized ? "^" : "")
                + literal(prefix, normalized), Pattern.CASE_INSENSITIVE);
        List<String> variants = new ArrayList<>();
        for (Layout layout : LAYOUTS) {
            if (!layout.head().equals(prefix.substring(0, 2))) continue;
            String pattern = literal(layout.start(), normalized)
                    + hex(layout.modeOffset() - layout.start().length(), normalized)
                    + literal(prefix.substring(2), normalized)
                    + hex(layout.length() - layout.modeOffset() - (prefix.length() - 2), normalized);
            variants.add(pattern);
        }
        String body = variants.isEmpty() ? "(?!)" : "(?:" + String.join("|", variants) + ")";
        return Pattern.compile(normalized ? "^" + body + "$" : body, Pattern.CASE_INSENSITIVE);
    }

    private static String literal(String value, boolean normalized) {
        if (normalized) return value;
        return String.join(separator(), value.split("")) + separator();
    }

    private static String hex(int count, boolean normalized) {
        return normalized ? "[0-9a-f]{" + count + "}" : "(?:[0-9a-f]" + separator() + "){" + count + "}";
    }

    private static String separator() {
        return "[\\s:：,，、-]*(?:0x)?";
    }

    private static Criteria or(List<Criteria> filters) {
        return filters.size() == 1 ? filters.get(0) : new Criteria().orOperator(filters.toArray(Criteria[]::new));
    }

    private record Layout(String head, int length, int modeOffset, String start) { }
}
