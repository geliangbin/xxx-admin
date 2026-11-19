package com.nexloko.lkl.module.hotel.dal.mongo.log;

import org.springframework.data.mongodb.core.query.Criteria;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Database candidate filters for historical command sequences. The protocol decoder and
 * matchesGroup still verify the selected packet, pairing and actual frame time afterwards.
 * In particular, B1/B5 local record numbers must never be treated as command sequences.
 */
final class UnifiedLockLogSequenceCriteria {

    private static final List<String> RAW_FIELDS = List.of(
            "contentStr", "content_str", "description", "sendCmd", "send_cmd", "content");
    private static final String SEPARATOR = "[\\s:：,，、-]*(?:0[xX])?";

    private UnifiedLockLogSequenceCriteria() { }

    static Criteria frames(String serial, boolean partial) {
        Pattern wire = wirePattern(serial, partial, true);
        return or(List.of(Criteria.where("send.raw_hex").regex(wire),
                Criteria.where("reply.raw_hex").regex(wire), Criteria.where("reply_b2.raw_hex").regex(wire)));
    }

    static Criteria legacy(String serial, boolean partial) {
        List<Criteria> choices = new ArrayList<>();
        Pattern wire = wirePattern(serial, partial, false);
        RAW_FIELDS.forEach(field -> choices.add(Criteria.where(field).regex(wire)));
        // Only the renderer may decide whether a saved messageId is authoritative. A stale
        // value or recordMessageId must not override a valid packet's command sequence.
        String stored = partial ? Pattern.quote(serial) : "^\\s*" + Pattern.quote(serial) + "\\s*$";
        for (String field : List.of("messageId", "message_id")) {
            choices.add(Criteria.where(field).regex(stored, "i"));
            if (partial) {
                // Legacy numeric values are rendered as decimal text, then checked as 6 HEX digits.
                choices.add(Criteria.where(field).type(16));
                choices.add(Criteria.where(field).type(18));
            } else if (serial.matches("[1-9][0-9]{5}")) {
                choices.add(Criteria.where(field).is(Integer.parseInt(serial)));
            }
        }
        return or(choices);
    }

    static Pattern wirePattern(String serial, boolean partial, boolean normalized) {
        String id = literal(serial, normalized);
        if (partial) {
            String gap = normalized ? "[0-9a-f]{0," + (6 - serial.length()) + "}"
                    : "(?:[0-9a-f]" + SEPARATOR + "){0," + (6 - serial.length()) + "}";
            id = "(?=" + gap + id + ")" + hex(6, normalized);
        }
        List<String> packets = new ArrayList<>();
        // Match only the sequence-bearing prefix. Length and packet validity are checked by
        // the decoder. Expanding all lengths and all partial-ID positions with legacy separators
        // can exceed MongoDB/PCRE's compiled-regex limit even for a two-character search.
        for (String head : List.of("A0", "A1", "A2", "A4", "B4")) {
            packets.add(literal(head, normalized) + id);
        }
        packets.add(literal("B0", normalized) + hex(2, normalized) + id);
        packets.add(literal("B2", normalized) + hex(8, normalized) + literal("A2", normalized)
                + id);
        for (String head : List.of("B1", "B5")) {
            packets.add(literal(head, normalized) + hex(26, normalized) + literal("1500", normalized)
                    + id);
        }
        String body = "(?:" + String.join("|", packets) + ")";
        return Pattern.compile(normalized ? "^" + body + "[0-9a-f]*$" : body, Pattern.CASE_INSENSITIVE);
    }

    private static String literal(String value, boolean normalized) {
        return normalized ? value : String.join(SEPARATOR, value.split("")) + SEPARATOR;
    }

    private static String hex(int count, boolean normalized) {
        return normalized ? "[0-9a-f]{" + count + "}"
                : "(?:[0-9a-f]" + SEPARATOR + "){" + count + "}";
    }

    private static Criteria or(List<Criteria> choices) {
        return new Criteria().orOperator(choices.toArray(Criteria[]::new));
    }
}
