package com.nexloko.lkl.module.hotel.service.selfiot.protocol;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** v5 旧转换器必须 fail-closed，防止再次把 v2.3 错发为 0x23。 */
class GatewayFirmwareVersionCodecTest {

    @Test
    void deprecatedCodecMustNotConvertFirmwareDisplayVersion() {
        assertThrows(UnsupportedOperationException.class,
                () -> GatewayFirmwareVersionCodec.toProtocolByte("v2.3"));
    }
}
