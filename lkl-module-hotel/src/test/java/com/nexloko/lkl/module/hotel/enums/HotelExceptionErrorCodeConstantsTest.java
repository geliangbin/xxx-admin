package com.nexloko.lkl.module.hotel.enums;

import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static org.junit.jupiter.api.Assertions.*;

/** 酒店专项错误码回归：禁止重复编码、空提示或跨越保留区间。 */
class HotelExceptionErrorCodeConstantsTest {
    @Test
    void everyHotelErrorHasUniqueCodeAndMessage() throws IllegalAccessException {
        Set<Integer> codes = new HashSet<>();
        int total = 0;
        for (Field field : HotelExceptionErrorCodeConstants.class.getFields()) {
            if (field.getType() != ErrorCode.class) {
                continue;
            }
            ErrorCode error = (ErrorCode) field.get(null);
            assertNotNull(error);
            assertTrue(error.getCode() >= 1_002_097_001 && error.getCode() <= 1_002_099_900,
                    () -> field.getName() + " 错误码越界");
            assertFalse(error.getMsg().isBlank(), () -> field.getName() + " 错误描述为空");
            assertTrue(codes.add(error.getCode()), () -> field.getName() + " 错误码重复");
            total++;
        }
        assertTrue(total >= 500, "错误码专项清理不应丢失已有定义");
    }

    @Test
    void dynamicParametersProduceStructuredServiceException() {
        ServiceException result = exception(
                HotelExceptionErrorCodeConstants.HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_006,
                "楼栋", "A9");
        assertEquals(HotelExceptionErrorCodeConstants.HOTEL_CARD_BUILDING_FLOOR_IDENTIFIER_006.getCode(), result.getCode());
        assertEquals("楼栋bitNumber必须是十进制数字，value=A9", result.getMessage());
    }
}
