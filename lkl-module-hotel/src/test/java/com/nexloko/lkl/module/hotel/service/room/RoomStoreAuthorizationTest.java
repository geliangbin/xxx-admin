package com.nexloko.lkl.module.hotel.service.room;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** A caller-supplied storeId must never confer access to that store. */
@ExtendWith(MockitoExtension.class)
class RoomStoreAuthorizationTest {
    @Mock private RoomMapper roomMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private RoomServiceImpl service;

    @TestFactory
    Collection<DynamicTest> foreignStoreRejectedBeforeBusinessDataAccess() {
        RoomPageReqVO page = new RoomPageReqVO();
        page.setStoreId(99L);
        RoomStatusPageReqVO status = new RoomStatusPageReqVO();
        status.setStoreId(99L);
        RoomSaveReqVO save = new RoomSaveReqVO();
        save.setId(7L);
        save.setStoreId(99L);
        RoomBatchSaveReqVO batch = new RoomBatchSaveReqVO();
        batch.setStoreId(99L);
        RoomCheckInReqVO checkIn = new RoomCheckInReqVO();
        checkIn.setStoreId(99L);
        checkIn.setRoomId(7L);
        RoomCleanedReqVO clean = new RoomCleanedReqVO();
        clean.setStoreId(99L);
        clean.setRoomId(7L);
        clean.setCleanState("干净房");
        return Arrays.asList(
                denied("detail", () -> service.getRoom(7L, 99L)),
                denied("page", () -> service.getRoomPage(page)),
                denied("list", () -> service.getRoomListByStoreId(99L)),
                denied("status list", () -> service.getRoomStatusListByStoreId(99L)),
                denied("status page", () -> service.getRoomStatusPage(status)),
                denied("status stats", () -> service.getRoomStatusStats(99L, "today")),
                denied("device stats", () -> service.getDeviceBindStat(99L)),
                denied("change-room candidates", () -> service.getChangeRoomTargetList(99L, null, null)),
                denied("create", () -> service.createRoom(save)),
                denied("batch create", () -> service.batchAddRoom(batch)),
                denied("update", () -> service.updateRoom(save)),
                denied("delete", () -> service.deleteRoom(7L, 99L)),
                denied("batch delete", () -> service.deleteRoomListByIds(Collections.singletonList(7L), 99L)),
                denied("check-in", () -> service.checkInRoom(checkIn)),
                denied("import", () -> service.importRoomList(Collections.singletonList(new RoomImportExcelVO()), 99L, false)),
                denied("clean", () -> service.cleaned(clean)));
    }

    private DynamicTest denied(String name, Executable action) {
        return DynamicTest.dynamicTest(name, () -> {
            ServiceException error = assertThrows(ServiceException.class, action);
            assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), error.getCode());
            verifyNoInteractions(roomMapper, storeMapper, roomDeviceBindMapper);
        });
    }

    @Test
    void roomLookupByDeviceAlsoChecksTheDerivedStore() {
        RoomDO foreignRoom = new RoomDO();
        foreignRoom.setId(7L);
        foreignRoom.setStoreId(99L);
        when(roomMapper.selectByDeviceId("AABBCCDDEEFF")).thenReturn(foreignRoom);
        ServiceException error = assertThrows(ServiceException.class,
                () -> service.getRoomByDeviceId("AABBCCDDEEFF"));
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), error.getCode());
    }

    @Test
    void authorizedStoreDetailStillReturnsTheRoom() {
        when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        RoomDO room = new RoomDO();
        room.setId(7L);
        room.setStoreId(47L);
        when(roomMapper.selectByIdAndStoreId(7L, 47L)).thenReturn(room);
        assertSame(room, service.getRoom(7L, 47L));
    }
}
