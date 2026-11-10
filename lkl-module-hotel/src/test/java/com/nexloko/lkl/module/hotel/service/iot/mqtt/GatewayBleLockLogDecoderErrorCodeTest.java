package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_228;
import static org.junit.jupiter.api.Assertions.*;

class GatewayBleLockLogDecoderErrorCodeTest {
    @Test
    void malformedHexIsReportedAsBusinessErrorCode() {
        ServiceException error = assertThrows(ServiceException.class, () -> GatewayBleLockLogDecoder.decode("NOT-HEX"));
        assertEquals(HOTEL_GATEWAY_BLE_LOCK_LOG_DECODER_228.getCode(), error.getCode());
        assertNotNull(error.getMessage());
    }
}
