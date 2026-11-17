package com.nexloko.lkl.module.hotel.service.writecard.pc;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class PcRoomCardIsolationServiceTest {
    PcRoomCardIsolationService service; RoomDeviceBindMapper mapper; StoreDO store;
    static final String P="A40000046AFBED600000006AEB2B2B04", M="020000000063", C="0200000000C1";
    @BeforeEach void setup() {
        service=new PcRoomCardIsolationService();mapper=mock(RoomDeviceBindMapper.class);
        ReflectionTestUtils.setField(service,"roomDeviceBindMapper",mapper);
        store=new StoreDO();store.setId(1L);store.setCode("000000000002");
        rows(bind(10L,M));
    }
    RoomDeviceBindDO bind(Long room,String mac) {
        RoomDeviceBindDO b=new RoomDeviceBindDO();b.setId(room);b.setStoreId(1L);b.setRoomId(room);
        b.setDeviceMac(mac);b.setDeviceType(1);b.setBindRole("MASTER_LOCK");b.setPositionNo(1);b.setDeleted(false);return b;
    }
    void rows(RoomDeviceBindDO...rows) {when(mapper.selectActiveListByStoreId(1L)).thenReturn(Arrays.asList(rows));}
    String cmd(String prefix) throws Exception {String pwd=LockUtil2.secret(prefix+M+store.getCode());return prefix+pwd+String.format("%02X",LockUtil2.calcCrc1("A4",prefix.substring(2)+pwd)&255);}
    String protect(String prefix) throws Exception {return service.protect(store,10L,M,cmd(prefix),()->"000005");}
    @Test void unchangedWhenIsolated() throws Exception {assertEquals(cmd(P),protect(P));}
    @Test void reproducesAndAvoidsActualAlgorithmCollision() throws Exception {
        assertEquals("03E004",LockUtil2.secret(P+M+store.getCode()));
        assertEquals("03E004",LockUtil2.secret(P+C+store.getCode()));rows(bind(10L,M),bind(11L,C));
        String safe=protect(P);assertEquals("000005",safe.substring(2,8));assertEquals(P.substring(8),safe.substring(8,32));
        assertNotEquals(safe.substring(32,38),LockUtil2.secret(safe.substring(0,32)+C+store.getCode()));assertEquals(cmd(safe.substring(0,32)),safe);
    }
    @Test void retryExhaustionFailsClosed() {rows(bind(10L,M),bind(11L,C));assertThrows(ServiceException.class,()->service.protect(store,10L,M,cmd(P),()->"000004"));}
    @Test void duplicateMacAcrossRoomsFails() {rows(bind(10L,M),bind(11L,"02:00:00:00:00:63"));assertThrows(ServiceException.class,()->protect(P));}
    @Test void ambiguousOrStalePrimaryFails() {rows(bind(10L,M),bind(10L,M));assertThrows(ServiceException.class,()->protect(P));rows(bind(10L,C));assertThrows(ServiceException.class,()->protect(P));}
    @Test void unknownInventoryFails() {rows();assertThrows(ServiceException.class,()->protect(P));rows(bind(10L,M),bind(11L,"bad"));assertThrows(ServiceException.class,()->protect(P));}
    @Test void passCardCannotUseRoomEndpoint() {assertThrows(ServiceException.class,()->protect(P.substring(0,30)+"0A"));}
    @Test void onlyRoomModesAreAllowed() {
        PcRoomCardPolicy.requireMode("03"); PcRoomCardPolicy.requireMode("04");
        for (String m : Arrays.asList("05", "06", "07", "08", "09", "0A", "0B", "0C", "FF", null)) {
            assertThrows(ServiceException.class, () -> PcRoomCardPolicy.requireMode(m));
        }
    }
    @Test void strictMacValidation() {assertEquals(M,PcRoomCardPolicy.mac("02:00:00:00:00:63"));for(String m:Arrays.asList("000000000000","FFFFFFFFFFFF","1234","ZZ020000000063"))assertThrows(ServiceException.class,()->PcRoomCardPolicy.mac(m));}
    @Test void screenshotCrcIsCorrect() throws Exception {assertEquals(0x77,LockUtil2.calcCrc1("A4",P.substring(2)+"0B1D04")&255);}
}
