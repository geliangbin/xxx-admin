package com.nexloko.lkl.module.hotel.service.liveorder;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.LiveOrderController;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.AppLiveOrderController;
import com.nexloko.lkl.module.system.api.social.SocialClientApi;
import com.nexloko.lkl.module.system.api.social.dto.SocialWxPhoneNumberInfoRespDTO;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.service.operationlog.OperationLogService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Arrays;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LiveOrderAuthorizationTest {
    @Mock private LiveOrderMapper liveOrderMapper;
    @Mock private UserStoreService userStoreService;
    @Mock private GuestsMapper guestsMapper;
    @Mock private OperationLogService operationLogService;
    @InjectMocks private LiveOrderServiceImpl service;
    @Test void guessedOrderCannotReadOrDeleteForeignStore() {
        LiveOrderDO order = order(7L, 99L); when(liveOrderMapper.selectById(7L)).thenReturn(order);
        assertThrows(ServiceException.class, () -> service.getLiveOrder(7L));
        assertThrows(ServiceException.class, () -> service.deleteLiveOrder(7L));
        verifyNoInteractions(operationLogService);
        verify(liveOrderMapper, never()).deleteById(anyLong());
    }
    @Test void mixedStoreBulkDeleteValidatesAllBeforeAnyAuditWrite() {
        when(liveOrderMapper.selectById(7L)).thenReturn(order(7L,47L));
        when(liveOrderMapper.selectById(8L)).thenReturn(order(8L,99L));
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        assertThrows(ServiceException.class, () -> service.deleteLiveOrderListByIds(Arrays.asList(7L,8L)));
        verifyNoInteractions(operationLogService);
        verify(liveOrderMapper, never()).deleteByIds(anyList());
    }
    @Test void emptyStoreSetCannotReachOrderPageSql() {
        assertEquals(0L, service.getLiveOrderPage(new LiveOrderPageReqVO()).getTotal());
        verifyNoInteractions(liveOrderMapper);
    }
    @Test void manualCheckoutCannotInvokeTrustedJobPath() {
        assertThrows(ServiceException.class, () -> service.checkOut(7L,99L));
        verifyNoInteractions(liveOrderMapper);
    }
    @Test void normalAddGuestRequiresBusinessStoreAuthorization() {
        LiveOrderGuestAddReqVO req = new LiveOrderGuestAddReqVO(); req.setStoreId(99L); req.setOrderId(7L);
        assertThrows(ServiceException.class, () -> service.addGuest(req));
        verifyNoInteractions(liveOrderMapper);
    }
    @Test void allowedStoreOrderStillVisible() {
        LiveOrderDO order = order(7L,47L); when(liveOrderMapper.selectById(7L)).thenReturn(order);
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        assertSame(order, service.getLiveOrder(7L));
    }
    @Test void multipleAssignedStoresReachOnlyScopedPageSql() {
        LiveOrderPageReqVO req = new LiveOrderPageReqVO();
        java.util.List<Long> ids = Arrays.asList(47L,48L);
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(ids);
        PageResult<LiveOrderDO> result = PageResult.empty();
        when(liveOrderMapper.selectPageInStores(req,ids)).thenReturn(result);
        assertSame(result, service.getLiveOrderPage(req));
        verify(liveOrderMapper, never()).selectPage(any(LiveOrderPageReqVO.class));
    }
    @Test void onlyExplicitGlobalDecisionCanUseUnfilteredOrderPage() {
        LiveOrderPageReqVO req = new LiveOrderPageReqVO();
        when(userStoreService.hasGlobalStoreAccess()).thenReturn(true);
        PageResult<LiveOrderDO> result = PageResult.empty();
        when(liveOrderMapper.selectPage(req)).thenReturn(result);
        assertSame(result, service.getLiveOrderPage(req));
        verify(userStoreService, never()).getLoginAuthorizedStoreIds();
    }
    @Test void httpAutoCheckoutFlagCannotSelectTrustedSchedulerMethod() {
        LiveOrderService mockedService = mock(LiveOrderService.class);
        LiveOrderController controller = new LiveOrderController();
        ReflectionTestUtils.setField(controller, "liveOrderService", mockedService);
        controller.checkOut(7L,99L,true);
        verify(mockedService).checkOut(7L,99L);
        verify(mockedService, never()).autoCheckOut(anyLong(),anyLong());
    }
    @Test void foreignDetailAndLockLogsDeniedBeforeDataRead() {
        assertThrows(ServiceException.class, () -> service.getDetailInfo(7L,99L));
        assertThrows(ServiceException.class, () -> service.getRoomDetailByLiveOrderId(7L,99L));
        RoomLockLogPageReqVO req = new RoomLockLogPageReqVO(); req.setStoreId(99L);
        assertThrows(ServiceException.class, () -> service.getRoomLockLogPage(7L,req));
        assertThrows(ServiceException.class, () -> service.getRoomLockLogPage(req));
        verifyNoInteractions(liveOrderMapper);
    }
    @Test void orderMapperKeepsAssignedStorePredicateInSql() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),""),LiveOrderDO.class);
        LiveOrderPageReqVO req = new LiveOrderPageReqVO();
        java.util.List<Long> ids = Arrays.asList(47L,48L);
        doCallRealMethod().when(liveOrderMapper).selectPageInStores(req,ids);
        when(liveOrderMapper.selectPage(any(PageParam.class),any(LambdaQueryWrapper.class)))
                .thenReturn(PageResult.empty());
        liveOrderMapper.selectPageInStores(req,ids);
        verify(liveOrderMapper).selectPage(any(PageParam.class),argThat(wrapper -> {
            LambdaQueryWrapper<?> query = (LambdaQueryWrapper<?>)wrapper;
            return query.getSqlSegment().contains("store_id IN")
                    && query.getParamNameValuePairs().values().containsAll(ids);
        }));
    }
    @Test void publicQrCannotPromotePrimaryGuestOrSpoofVerifiedPhone() {
        LiveOrderService targetService = mock(LiveOrderService.class);
        SocialClientApi socialApi = mock(SocialClientApi.class);
        AppLiveOrderController controller = new AppLiveOrderController();
        ReflectionTestUtils.setField(controller,"liveOrderService",targetService);
        ReflectionTestUtils.setField(controller,"socialClientApi",socialApi);
        SocialWxPhoneNumberInfoRespDTO phone = new SocialWxPhoneNumberInfoRespDTO();
        phone.setPhoneNumber("13800138000");
        when(socialApi.getWxMaPhoneNumberInfo(2,"verified-code")).thenReturn(phone);
        LiveOrderGuestAddReqVO req = new LiveOrderGuestAddReqVO();
        req.setStoreId(47L); req.setOrderId(7L); req.setPhoneCode("verified-code");
        req.setIsMain(1); req.setPhone("13999999999"); req.setName("spoofed");
        when(targetService.addGuestFromQrcode(any(LiveOrderGuestAddReqVO.class))).thenAnswer(call -> {
            LiveOrderGuestAddReqVO verified = call.getArgument(0);
            assertEquals(0,verified.getIsMain());
            assertEquals("13800138000",verified.getPhone());
            assertEquals("8000",verified.getName());
            return 71L;
        });
        assertEquals(71L,controller.addGuestQrcode(req).getData());
        verify(targetService,never()).addGuest(any());
    }
    @Test void publicQrGuestFlowStillCreatesOrderBoundCoGuest() {
        LiveOrderGuestAddReqVO req = guestRequest();
        LiveOrderDO order = order(7L,47L); order.setLiveOutAt(LocalDateTime.now().plusDays(1));
        when(liveOrderMapper.selectByIdAndStoreIdForUpdate(7L,47L)).thenReturn(order);
        doAnswer(call -> { GuestsDO guest=call.getArgument(0); guest.setId(71L); return 1; })
                .when(guestsMapper).insert(any(GuestsDO.class));
        assertEquals(71L,service.addGuestFromQrcode(req));
        verify(guestsMapper).insert(argThat((GuestsDO guest) -> guest.getStoreId().equals(47L)
                && guest.getOrderId().equals(7L) && guest.getIsMain().equals(0)
                && guest.getStatus().equals(1) && guest.getLiveOutAt().equals(order.getLiveOutAt())));
        // This test records the legacy public contract; invitation authorization is still unresolved.
        verifyNoInteractions(userStoreService);
    }
    @Test void assignedStoreBusinessGuestFlowStillCreatesGuest() {
        LiveOrderGuestAddReqVO req = guestRequest();
        LiveOrderDO order = order(7L,47L); order.setLiveOutAt(LocalDateTime.now().plusDays(1));
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        when(liveOrderMapper.selectByIdAndStoreIdForUpdate(7L,47L)).thenReturn(order);
        doAnswer(call -> { GuestsDO guest=call.getArgument(0); guest.setId(72L); return 1; })
                .when(guestsMapper).insert(any(GuestsDO.class));
        assertEquals(72L,service.addGuest(req));
    }
    private LiveOrderGuestAddReqVO guestRequest() {
        LiveOrderGuestAddReqVO req=new LiveOrderGuestAddReqVO();
        req.setStoreId(47L); req.setOrderId(7L); req.setPhone("13800138000");
        req.setName("8000"); req.setIsMain(0); return req;
    }
    private LiveOrderDO order(Long id,Long storeId) {
        LiveOrderDO order=new LiveOrderDO(); order.setId(id); order.setStoreId(storeId); return order;
    }
}
