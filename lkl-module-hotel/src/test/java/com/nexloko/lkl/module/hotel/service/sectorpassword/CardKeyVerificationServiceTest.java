package com.nexloko.lkl.module.hotel.service.sectorpassword;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.sectorpassword.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.writecard.WriteCardDO;
import com.nexloko.lkl.module.hotel.dal.mysql.sectorpassword.CardSectorPasswordLogMapper;
import org.junit.jupiter.api.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.Locale;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CardKeyVerificationServiceTest {
    private final CardSectorPasswordService passwords = mock(CardSectorPasswordService.class);
    private final CardSectorPasswordLogMapper logs = mock(CardSectorPasswordLogMapper.class);
    private final CardKeyVerificationService service = new CardKeyVerificationService();
    private final CardSectorPasswordLogDO probe = new CardSectorPasswordLogDO();
    private final SingleCardPasswordConfigDO config = new SingleCardPasswordConfigDO();
    private final WriteCardPasswordResultReqVO receipt = new WriteCardPasswordResultReqVO();
    private static final String UID = "001122334455", MAC = "112233445566", KEY = "001122334466";

    @BeforeEach
    void prepare() {
        SecurityFrameworkUtils.setLoginUser(new LoginUser().setId(7L), new org.springframework.mock.web.MockHttpServletRequest());
        ReflectionTestUtils.setField(service, "passwords", passwords);
        ReflectionTestUtils.setField(service, "logs", logs);
        StoreDO store = new StoreDO();
        store.setId(9L);
        store.setCardSector(5);
        when(passwords.lockCardStore(9L)).thenReturn(store);
        config.setId(11L);
        config.setNewPassword(KEY);
        when(passwords.latestConfig(9L, UID)).thenReturn(config);
        WriteCardDO reader = new WriteCardDO();
        reader.setId(8L);
        reader.setDeviceMac(MAC);
        when(passwords.resolveReader(any())).thenReturn(reader);
        probe.setOperatorId(7L);
        probe.setStoreId(9L);
        probe.setSource("CARD_VERIFY_PROBE");
        probe.setCreateTime(LocalDateTime.now());
        when(passwords.newEntry(9L, 8L, "CARD_VERIFY_PROBE")).thenReturn(probe);
        WriteCardPasswordPrepareReqVO request = new WriteCardPasswordPrepareReqVO();
        request.setStoreId(9L);
        request.setSector(5);
        request.setCardNumber(UID);
        request.setDeviceMac(MAC);
        request.setExpectedNewPassword(KEY);
        request.setConfigId(config.getId());
        WriteCardPasswordPrepareRespVO session = service.prepare(request);
        when(logs.selectOperationForUpdate(9L, session.getOperationId())).thenReturn(probe);
        when(logs.updateById(probe)).thenReturn(1);
        receipt.setOperationId(session.getOperationId());
        receipt.setStoreId(9L);
        receipt.setVerifiedCardUid(UID);
        receipt.setVerifiedSector(5);
        receipt.setNewPasswordReadVerified(true);
        receipt.setDriverCrcVerified(true);
        receipt.setResponseHex(frame("B3A20201" + session.getCommandId() + UID + "05"));
        String issuerId = String.format(Locale.ROOT, "%08X", Long.parseLong(session.getCommandId(), 16) ^ 0x20000000L);
        receipt.setIssuerResponseHex(frame("B3A00101" + issuerId + MAC + "6008"));
    }

    @AfterEach void logout() { SecurityContextHolder.clearContext(); }

    @Test void confirmsAndReplaysOnce() {
        assertTrue(service.confirm(receipt));
        assertTrue(service.confirm(receipt));
        assertEquals("CARD_VERIFY", probe.getSource());
        verify(logs, times(1)).updateById(probe);
    }

    @Test void refusesWrongCardEvenWithCorrectChecksum() {
        receipt.setResponseHex(frame("B3A20201" + probe.getCommandId() + "00112233445605"));
        assertThrows(ServiceException.class, () -> service.confirm(receipt));
        verify(logs, never()).updateById(any(CardSectorPasswordLogDO.class));
    }

    @Test void refusesCorruptChecksum() {
        String read = receipt.getResponseHex();
        receipt.setResponseHex(read.substring(0, 126) + (read.endsWith("00") ? "01" : "00"));
        assertThrows(ServiceException.class, () -> service.confirm(receipt));
    }

    @Test void refusesWrongIssuerChallenge() {
        receipt.setIssuerResponseHex(frame("B3A00101" + probe.getCommandId() + MAC + "6008"));
        assertThrows(ServiceException.class, () -> service.confirm(receipt));
    }

    @Test void refusesStaleTargetEvenIfPasswordMatchesAgain() {
        config.setId(12L);
        assertThrows(ServiceException.class, () -> service.confirm(receipt));
    }

    @Test void refusesExpiredProof() {
        probe.setCreateTime(LocalDateTime.now().minusMinutes(3));
        assertThrows(ServiceException.class, () -> service.confirm(receipt));
    }

    private static String frame(String prefix) {
        StringBuilder body = new StringBuilder(prefix);
        while (body.length() < 126) body.append("00");
        int sum = 0;
        for (int i = 0; i < 126; i += 2) sum += Integer.parseInt(body.substring(i, i + 2), 16);
        return body.toString() + String.format(Locale.ROOT, "%02X", sum & 255);
    }

    @Test void automaticCheckAlwaysChallengesEvenPreviouslyConfirmedSameTarget() {
        CardSectorPasswordLogDO confirmed = new CardSectorPasswordLogDO();
        confirmed.setId(222L);
        confirmed.setStatus("SUCCESS");
        confirmed.setNewPassword(KEY);
        when(passwords.latestPhysicalOperation(9L, UID, 5)).thenReturn(confirmed);
        WriteCardPasswordPrepareReqVO req = new WriteCardPasswordPrepareReqVO();
        req.setStoreId(9L);
        req.setSector(5);
        req.setCardNumber(UID);
        req.setTargetMode("LATEST");
        req.setConfigId(10L);
        req.setExpectedNewPassword(KEY);
        assertThrows(ServiceException.class, () -> service.prepare(req));
        req.setConfigId(config.getId());
        WriteCardPasswordPrepareRespVO fresh = service.prepare(req);
        assertNotNull(fresh.getCommandId());
        assertNotNull(fresh.getOperationId());
        assertNotEquals(receipt.getOperationId(), fresh.getOperationId());
    }
}
