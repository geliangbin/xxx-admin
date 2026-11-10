package com.nexloko.lkl.module.hotel.service.storegateway;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 固定房间自动模糊搜索只放宽房间候选接口，既有位置候选规则保持不变。 */
class RoomGatewayCandidateSearchTest {
    private StoreGatewayPositionManageService service;
    private DeviceMapper deviceMapper;
    private UserStoreService userStoreService;

    @BeforeEach
    void setUp() {
        service = new StoreGatewayPositionManageService();
        deviceMapper = mock(DeviceMapper.class);
        userStoreService = mock(UserStoreService.class);
        ReflectionTestUtils.setField(service, "deviceMapper", deviceMapper);
        ReflectionTestUtils.setField(service, "userStoreService", userStoreService);
        when(userStoreService.hasStorePermission(35L)).thenReturn(true);
    }

    @Test
    void twoChineseCharactersTriggerRoomCandidateFuzzyQuery() {
        when(deviceMapper.selectList(any())).thenReturn(Collections.emptyList());
        assertTrue(service.roomCandidates(35L, null, "网关").isEmpty());
        verify(deviceMapper, times(1)).selectList(any());
    }

    @Test
    void shortOrExcessivelyLongRoomKeywordIsRejectedBeforeDeviceQuery() {
        ServiceException tooShort = assertThrows(ServiceException.class,
                () -> service.roomCandidates(35L, null, "网"));
        assertEquals(HOTEL_ROOM_GATEWAY_552.getCode(), tooShort.getCode());

        ServiceException tooLong = assertThrows(ServiceException.class,
                () -> service.roomCandidates(35L, null, "网".repeat(101)));
        assertEquals(HOTEL_ROOM_GATEWAY_552.getCode(), tooLong.getCode());
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void positionCandidateSearchStillRequiresFourCharacters() {
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.candidates(35L, null, "网关"));
        assertEquals(HOTEL_STORE_GATEWAY_POSITION_MANAGE_186.getCode(), error.getCode());
        verifyNoInteractions(deviceMapper);
    }

    @Test
    void storePermissionIsCheckedBeforeQuery() {
        when(userStoreService.hasStorePermission(35L)).thenReturn(false);
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.roomCandidates(35L, null, "网关"));
        assertEquals(HOTEL_STORE_GATEWAY_POSITION_MANAGE_181.getCode(), error.getCode());
        verifyNoInteractions(deviceMapper);
    }
}
