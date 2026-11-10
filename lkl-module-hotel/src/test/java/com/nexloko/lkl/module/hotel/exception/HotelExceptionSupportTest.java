package com.nexloko.lkl.module.hotel.exception;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.HOTEL_LOCK_UTIL2_029;
import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;
import static org.junit.jupiter.api.Assertions.*;

/** 内部根因可追踪，响应业务码和用户提示不泄露原始异常字符串。 */
class HotelExceptionSupportTest {
    @Test
    void originalCauseIsKeptWithoutLeakingPrivateDetails() {
        IllegalStateException cause = new IllegalStateException("private-details-for-logs-only");
        ServiceException error = exceptionWithCause(HOTEL_LOCK_UTIL2_029, cause);
        assertEquals(HOTEL_LOCK_UTIL2_029.getCode(), error.getCode());
        assertEquals("门锁数据处理异常，请稍后重试", error.getMessage());
        assertSame(cause, error.getCause());
        assertFalse(error.getMessage().contains("private-details"));
    }
}
