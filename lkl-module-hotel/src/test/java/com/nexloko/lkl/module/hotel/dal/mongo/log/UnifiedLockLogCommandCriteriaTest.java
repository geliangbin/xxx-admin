package com.nexloko.lkl.module.hotel.dal.mongo.log;

import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogProtocol;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class UnifiedLockLogCommandCriteriaTest {
    @Test
    void allModeBytesAndSupportedLayoutsAgreeWithTheProtocolDecoder() {
        for (String layout : List.of("A1:26:16:A1", "A2:38:16:A2", "A2:24:8:A2", "A4:40:30:A4",
                "A4:20:16:A4", "B0:38:2:B0", "B0:40:2:B0", "B1:40:16:B1", "B2:32:18:B2", "B2:18:4:B2A2")) {
            String[] parts = layout.split(":");
            int length = Integer.parseInt(parts[1]), offset = Integer.parseInt(parts[2]);
            for (int mode = 0; mode < 256; mode++) {
                String raw = parts[3] + "0".repeat(length - parts[3].length());
                raw = raw.substring(0, offset) + String.format("%02X", mode) + raw.substring(offset + 2);
                String code = UnifiedLockLogProtocol.commandCode(raw);
                for (int size = 1; size <= code.length(); size++) {
                    String prefix = code.substring(0, size);
                    assertTrue(UnifiedLockLogCommandCriteria.wirePattern(prefix, true).matcher(raw).find(), layout + "/" + prefix);
                    assertTrue(UnifiedLockLogCommandCriteria.wirePattern(prefix, true).matcher(raw.toLowerCase()).find());
                    String spaced = "原始数据: " + raw.replaceAll("(..)", "0x$1 ： ") + "结束";
                    assertTrue(UnifiedLockLogCommandCriteria.wirePattern(prefix, false).matcher(spaced).find(), layout + "/" + prefix);
                }
                String wrong = code.substring(0, 3) + (code.charAt(3) == 'F' ? "E" : "F");
                assertFalse(UnifiedLockLogCommandCriteria.wirePattern(wrong, true).matcher(raw).find());
            }
        }
    }

    @Test
    void modeLessOrWrongLengthPacketsDoNotBecomeDetailedCommands() {
        for (String raw : List.of("A2000000000000000000", "A3000000000000000000", "B400000000000000000000")) {
            assertEquals(raw.substring(0, 2), UnifiedLockLogProtocol.commandCode(raw));
            assertFalse(UnifiedLockLogCommandCriteria.wirePattern(raw.substring(0, 2) + "00", true).matcher(raw).find());
        }
    }
}
