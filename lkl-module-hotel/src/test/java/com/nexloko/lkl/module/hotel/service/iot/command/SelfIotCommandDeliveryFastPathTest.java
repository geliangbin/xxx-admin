package com.nexloko.lkl.module.hotel.service.iot.command;

import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotCommandDispatcher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** afterCommit 少一次 SELECT，但多实例 CAS 与过期保护必须完全保留。 */
class SelfIotCommandDeliveryFastPathTest {
    private SelfIotCommandDeliveryService service;
    private SelfIotCommandMapper mapper;
    private SelfIotCommandDispatcher dispatcher;
    private CommandAckPolicyResolver policy;

    @BeforeEach
    void setup() {
        service = new SelfIotCommandDeliveryService();
        mapper = mock(SelfIotCommandMapper.class);
        dispatcher = mock(SelfIotCommandDispatcher.class);
        policy = mock(CommandAckPolicyResolver.class);
        ReflectionTestUtils.setField(service, "commandMapper", mapper);
        ReflectionTestUtils.setField(service, "commandDispatcher", dispatcher);
        ReflectionTestUtils.setField(service, "ackPolicyResolver", policy);
    }

    private SelfIotCommandDO newClockCommand() {
        SelfIotCommandDO c = new SelfIotCommandDO();
        c.setId(1234L);
        c.setCommandNo("CMD_CLOCK_FAST_TEST");
        c.setAction("remote_unlock_sync_clock");
        c.setStatus(0);
        c.setDeleted(false);
        c.setAckMode("B0");
        c.setExpireTime(LocalDateTime.now().plusSeconds(20));
        return c;
    }

    @Test
    void committedFastPathAvoidsSelectButStillClaimsAndMarksBrokerAccepted() {
        SelfIotCommandDO c = newClockCommand();
        when(mapper.claimForDelivery(1234L)).thenReturn(1);
        when(dispatcher.dispatch(same(c))).thenReturn(true);
        when(policy.waitsForTerminalAck("B0")).thenReturn(true);
        when(mapper.markBrokerAccepted(eq(1234L), any(LocalDateTime.class))).thenReturn(1);

        assertTrue(service.dispatchCommitted(c));
        verify(mapper, never()).selectById(any());
        verify(mapper).claimForDelivery(1234L);
        verify(dispatcher).dispatch(same(c));
        verify(mapper).markBrokerAccepted(eq(1234L), any(LocalDateTime.class));
    }

    @Test
    void duplicateClaimDoesNotPublishAgain() {
        SelfIotCommandDO c = newClockCommand();
        when(mapper.claimForDelivery(1234L)).thenReturn(0);
        assertFalse(service.dispatchCommitted(c));
        verifyNoInteractions(dispatcher);
        verify(mapper, never()).selectById(any());
    }

    @Test
    void expiredCommandNeverReachesBroker() {
        SelfIotCommandDO c = newClockCommand();
        c.setExpireTime(LocalDateTime.now().minusSeconds(1));
        assertFalse(service.dispatchCommitted(c));
        verify(mapper).markTimeout(eq(1234L), anyString());
        verify(mapper, never()).claimForDelivery(any());
        verifyNoInteractions(dispatcher);
    }

    @Test
    void compensationStillReadsPersistedState() {
        SelfIotCommandDO c = newClockCommand();
        when(mapper.selectById(1234L)).thenReturn(c);
        when(mapper.claimForDelivery(1234L)).thenReturn(0);
        assertFalse(service.dispatchById(1234L));
        verify(mapper).selectById(1234L);
        verify(mapper).claimForDelivery(1234L);
        verifyNoInteractions(dispatcher);
    }
}
