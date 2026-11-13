package com.nexloko.lkl.module.hotel.service.iot.remote;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** A0不能因为只写入命令表就误认为已发布，更不能把A0结果当A4开锁成功。 */
class SelfRemoteLockA0FastPathTest {
    private SelfIotCommandDO command(Integer status, String code) {
        SelfIotCommandDO command = new SelfIotCommandDO();
        command.setStatus(status);
        command.setResultCode(code);
        return command;
    }

    @Test void brokerAcceptedCanContinueWithoutB0() {
        assertTrue(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(1, "BROKER_ACCEPTED")));
    }

    @Test void extremelyFastRealA0B0IsAlsoAccepted() {
        assertTrue(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(2, "BLE_A0_01")));
    }

    @Test void persistedOnlyOrUnknownDeliveryMustBlockA4() {
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(null));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(0, "CREATED")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(0, "DISPATCHING")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(0, "MQTT_NOT_READY")));
    }

    @Test void a4DeliveryRequiresActualBrokerOrMatchedDeviceTerminal() {
        assertTrue(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(1, "BROKER_ACCEPTED")));
        assertTrue(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(2, "BLE_A4_01")));
        // 设备明确拒绝也证明 A4 曾被门锁收到，不表示开锁成功。
        assertTrue(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(3, "BLE_A4_E5")));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(null));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(0, "CREATED")));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(0, "DISPATCHING")));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(1, "CREATED")));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(3, "PUBLISH_FAILED")));
        assertFalse(SelfRemoteLockServiceImpl.a4DeliveryConfirmed(command(2, "BLE_A0_01")));
    }

    @Test void failureOrWrongAckCannotContinue() {
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(3, "PUBLISH_FAILED")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(3, "PUBLISH_RESULT_UNKNOWN")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(3, "BLE_A0_E5")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(2, "BLE_A4_01")));
        assertFalse(SelfRemoteLockServiceImpl.a0BrokerAccepted(command(1, "CREATED")));
    }
}
