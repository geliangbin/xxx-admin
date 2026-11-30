package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertReceiverMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxBindQrCodeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxUserBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.notice.BusinessNoticeReceiverSync;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WxScanReceiverSyncTest {
    private static final long USER = 12L;
    private static final long STORE = 23L;
    private static final String OPENID = "sample-wechat";
    private static final String SCENE = "B23_12_abcdabcd";
    private final long scanSecond = Instant.now().getEpochSecond() - 90;
    private final LocalDateTime scanTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(scanSecond), ZoneId.systemDefault());
    private final StoreDO store = StoreDO.builder().id(STORE).tenantId(17).build();
    private final WxBindQrCodeDO qr = WxBindQrCodeDO.builder().id(45L).userId(USER).storeId(STORE)
            .status(0).sceneStr(SCENE).expireTime(LocalDateTime.now().plusHours(1)).build();

    @Mock private WxBindQrCodeMapper qrCodes;
    @Mock private WxUserBindMapper binds;
    @Mock private BusinessNoticeReceiverSync receivers;
    @Mock private AdminUserMapper users;
    @Mock private StoreMapper stores;
    @Mock private UserStoreMapper grants;
    @Mock private PermissionService permissions;
    @Mock private AlertReceiverMapper alerts;
    @Mock private FlyRoomAccessGuard guard;
    @InjectMocks private WxOfficialAccountServiceImpl service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        when(qrCodes.lockBySceneStr(SCENE)).thenReturn(qr);
        when(receivers.lockUser(USER)).thenReturn(true);
        AdminUserDO user = new AdminUserDO();
        user.setId(USER);
        user.setMobile("13800000000");
        when(users.selectById(USER)).thenReturn(user);
        when(stores.selectByIdAndDeletedFalse(STORE)).thenReturn(store);
        when(grants.selectStoreIdsByUserId(USER)).thenReturn(List.of(STORE));
        when(stores.selectListByIds(List.of(STORE))).thenReturn(List.of(store));
        when(qrCodes.tryClaim(eq(45L), any())).thenReturn(1);
    }

    @Test
    void firstScanInitializesOnlyTheSelectedStore() {
        WxUserBindDO created = service.handleSubscribeOrScan(OPENID, "qrscene_" + SCENE, scanSecond);
        assertEquals(scanTime, created.getBindTime());
        assertEquals(STORE, created.getStoreId());
        verify(binds).insert(created);
        verify(receivers).recordScan(store, USER, scanTime);
    }

    @Test
    void repeatedScanRefreshesTimeButItsRetryAndOlderDeliveryDoNot() {
        qr.setStatus(1);
        WxUserBindDO current = WxUserBindDO.builder().userId(USER).storeId(STORE).bindScene(SCENE)
                .openid(OPENID).bindTime(scanTime.minusSeconds(5)).bindStatus(1).build();
        when(binds.selectByOpenidAndStoreId(OPENID, STORE)).thenReturn(current);
        when(binds.selectListByOpenid(OPENID)).thenReturn(List.of(current));
        assertSame(current, service.handleSubscribeOrScan(OPENID, SCENE, scanSecond));
        assertEquals(scanTime, current.getBindTime());
        assertSame(current, service.handleSubscribeOrScan(OPENID, SCENE, scanSecond));
        assertSame(current, service.handleSubscribeOrScan(OPENID, SCENE, scanSecond - 2));
        assertSame(current, service.handleSubscribeOrScan(OPENID, SCENE));
        verify(receivers).recordScan(store, USER, scanTime);
        verify(binds).updateById(current);
        verify(qrCodes, never()).tryClaim(any(), any());
    }

    @Test
    void unusedSupersededInvitationCannotReplaceCurrentWechat() {
        when(qrCodes.superseded(USER, STORE, OPENID, 45L, scanTime)).thenReturn(true);
        assertNull(service.handleSubscribeOrScan(OPENID, SCENE, scanSecond));
        verify(qrCodes, never()).tryClaim(any(), any());
        verifyNoInteractions(binds);
        verify(receivers, never()).recordScan(any(), anyLong(), any());
    }

    @Test
    void usedInvitationRejectsDifferentWechatAndRevokedBinding() {
        qr.setStatus(1);
        assertNull(service.handleSubscribeOrScan("different-wechat", SCENE, scanSecond));
        when(binds.selectByOpenidAndStoreId(OPENID, STORE)).thenReturn(
                WxUserBindDO.builder().userId(USER).bindScene(SCENE).bindStatus(0).build());
        assertNull(service.handleSubscribeOrScan(OPENID, SCENE, scanSecond));
        verify(receivers, never()).recordScan(any(), anyLong(), any());
    }
}
