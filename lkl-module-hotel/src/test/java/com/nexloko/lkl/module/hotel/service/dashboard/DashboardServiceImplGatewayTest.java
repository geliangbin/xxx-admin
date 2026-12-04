package com.nexloko.lkl.module.hotel.service.dashboard;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardOverviewRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.evaluate.EvaluateDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.NotifyRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.dashboard.DashboardWorkOrderStatsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.evaluate.EvaluateMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.dal.mysql.permission.MenuMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplGatewayTest {

    private static final long STORE_ID = 47L;
    private static final long ROOM_ID = 101L;
    private static final long LOCK_ID = 11L;
    private static final long GATEWAY_ID = 12L;

    @Mock private StoreMapper storeMapper;
    @Mock private EvaluateMapper evaluateMapper;
    @Mock private UserStoreService userStoreService;
    @Mock private RoomMapper roomMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @Mock private DeviceMapper deviceMapper;
    @Mock private LiveOrderMapper liveOrderMapper;
    @Mock private CardRecordMapper cardRecordMapper;
    @Mock private ChatRecordMapper chatRecordMapper;
    @Mock private MessageMapper messageMapper;
    @Mock private RoomExtensionMapper roomExtensionMapper;
    @Mock private AlertEventMapper alertEventMapper;
    @Mock private NotifyRecordMapper notifyRecordMapper;
    @Mock private SelfIotDeviceStatusMapper selfIotDeviceStatusMapper;
    @Mock private MenuMapper menuMapper;
    @Mock private DashboardWorkOrderStatsMapper dashboardWorkOrderStatsMapper;

    @InjectMocks private DashboardServiceImpl service;

    @BeforeAll
    static void initializeReviewQueryMetadata() {
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "dashboard-gateway-test");
        assistant.setCurrentNamespace(EvaluateMapper.class.getName());
        TableInfoHelper.initTableInfo(assistant, EvaluateDO.class);
    }

    @BeforeEach
    void authorizeStore() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(List.of(STORE_ID));
    }

    @Test
    void withoutGatewayOfflineStatusIsUnknownAndLowPowerStillAppears() {
        RoomDO room = new RoomDO();
        room.setId(ROOM_ID);
        room.setStoreId(STORE_ID);
        when(roomMapper.selectList(any())).thenReturn(List.of(room));
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(lockBind()));
        when(deviceMapper.selectList(any())).thenReturn(List.of(device(LOCK_ID, 0, 10)));

        DashboardOverviewRespVO overview = service.getOverview(STORE_ID);
        DashboardDetailsRespVO offline = service.getDetails(STORE_ID, "OFFLINE", 2, 5, "门锁");
        DashboardDetailsRespVO lowPower = service.getDetails(STORE_ID, "LOW_POWER", 1, 20, null);

        assertAll(
                () -> assertEquals(0L, overview.getDeviceSummary().getGatewayCount()),
                () -> assertEquals(0L, overview.getDeviceSummary().getOfflineDevices()),
                () -> assertEquals(1L, overview.getDeviceSummary().getUnknownDevices()),
                () -> assertEquals(1L, overview.getRoomSummary().getLowPowerRooms()),
                () -> assertEquals(1, overview.getDeviceIssues().size()),
                () -> assertEquals("设备低电量", overview.getDeviceIssues().get(0).getReason()),
                () -> assertNull(overview.getDeviceIssues().get(0).getOnlineStatus()),
                () -> assertEquals(0L, offline.getTotal()),
                () -> assertTrue(offline.getList().isEmpty()),
                () -> assertEquals(2, offline.getPageNo()),
                () -> assertEquals(5, offline.getPageSize()),
                () -> assertEquals(1L, lowPower.getTotal()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = {0L, ROOM_ID})
    void bothPositionAndRoomGatewayBindingsKeepOfflineDevicesVisible(Long gatewayRoomId) {
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(lockBind(), gatewayBind(gatewayRoomId, null)));
        when(deviceMapper.selectList(any())).thenReturn(List.of(device(LOCK_ID, 0, 75), gatewayDevice(0)));

        DashboardOverviewRespVO overview = service.getOverview(STORE_ID);
        DashboardDetailsRespVO offline = service.getDetails(STORE_ID, "OFFLINE", 1, 20, null);

        assertAll(
                () -> assertEquals(1L, overview.getDeviceSummary().getGatewayCount()),
                () -> assertEquals(2L, overview.getDeviceSummary().getOfflineDevices()),
                () -> assertEquals(2, overview.getDeviceIssues().size()),
                () -> assertEquals(2L, offline.getTotal()),
                () -> assertEquals(2, offline.getList().size()));
    }

    @Test
    void beancommGatewayCanBeOnlineWithZeroOfflineDevices() {
        RoomDeviceBindDO gateway = gatewayBind(ROOM_ID, "gateway");
        gateway.setBeancommOnlineStatus("在线");
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(gateway));
        when(deviceMapper.selectList(any())).thenReturn(List.of(gatewayDevice(null)));

        DashboardOverviewRespVO.DeviceSummaryVO summary = service.getOverview(STORE_ID).getDeviceSummary();

        assertEquals(1L, summary.getGatewayCount());
        assertEquals(1L, summary.getOnlineDevices());
        assertEquals(0L, summary.getOfflineDevices());
    }

    @Test
    void historicalBeancommGatewayWithoutLocalDeviceIdRemainsAValidBinding() {
        RoomDeviceBindDO gateway = gatewayBind(ROOM_ID, "gateway");
        gateway.setDeviceId(null);
        gateway.setBeancommMac("001122334455");
        gateway.setBeancommOnlineStatus("离线");
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(gateway));

        DashboardOverviewRespVO.DeviceSummaryVO summary = service.getOverview(STORE_ID).getDeviceSummary();
        DashboardDetailsRespVO offline = service.getDetails(STORE_ID, "OFFLINE", 1, 20, null);

        assertEquals(1L, summary.getGatewayCount());
        assertEquals(1L, summary.getOfflineDevices());
        assertEquals(1L, offline.getTotal());
    }

    @Test
    void legacyBeancommPowerSwitchMisclassifiedAsGatewayCannotEnableOfflineAlerts() {
        RoomDeviceBindDO powerSwitch = gatewayBind(ROOM_ID, " plug_card ");
        powerSwitch.setBeancommOnlineStatus("离线");
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(powerSwitch));
        when(deviceMapper.selectList(any())).thenReturn(List.of(gatewayDevice(null)));

        DashboardOverviewRespVO overview = service.getOverview(STORE_ID);
        DashboardDetailsRespVO offline = service.getDetails(STORE_ID, "OFFLINE", 1, 20, null);

        assertEquals(0L, overview.getDeviceSummary().getGatewayCount());
        assertEquals(0L, overview.getDeviceSummary().getOfflineDevices());
        assertTrue(overview.getDeviceIssues().isEmpty());
        assertEquals(0L, offline.getTotal());
        assertTrue(offline.getList().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void orphanedGatewayBindingCannotEnableOfflineAlerts(boolean deletedDeviceReturned) {
        DeviceDO deletedGateway = gatewayDevice(0);
        deletedGateway.setDeleted(true);
        DeviceDO lock = device(LOCK_ID, 0, 75);
        when(roomDeviceBindMapper.selectList(any())).thenReturn(List.of(lockBind(), gatewayBind(0L, null)));
        when(deviceMapper.selectList(any())).thenReturn(deletedDeviceReturned ? List.of(lock, deletedGateway) : List.of(lock));

        DashboardOverviewRespVO overview = service.getOverview(STORE_ID);
        DashboardDetailsRespVO offline = service.getDetails(STORE_ID, "OFFLINE", 1, 20, null);

        assertEquals(0L, overview.getDeviceSummary().getGatewayCount());
        assertEquals(0L, overview.getDeviceSummary().getOfflineDevices());
        assertTrue(overview.getDeviceIssues().isEmpty());
        assertTrue(offline.getList().isEmpty());
    }

    private RoomDeviceBindDO lockBind() {
        return RoomDeviceBindDO.builder().id(1L).storeId(STORE_ID).roomId(ROOM_ID).deviceId(LOCK_ID)
                .deviceType(DeviceTypeEnum.DOOR_LOCK.getType()).bindRole("MASTER_LOCK").build();
    }

    private RoomDeviceBindDO gatewayBind(Long roomId, String beancommType) {
        return RoomDeviceBindDO.builder().id(2L).storeId(STORE_ID).roomId(roomId).deviceId(GATEWAY_ID)
                .deviceType(DeviceTypeEnum.GATEWAY.getType()).bindRole("GATEWAY")
                .bindSource(beancommType == null ? 1 : 2).beancommDeviceType(beancommType).build();
    }

    private DeviceDO device(Long id, Integer onlineStatus, Integer power) {
        DeviceDO device = new DeviceDO();
        device.setId(id);
        device.setOnlineStatus(onlineStatus);
        device.setPower(power);
        return device;
    }

    private DeviceDO gatewayDevice(Integer onlineStatus) {
        DeviceDO gateway = device(GATEWAY_ID, onlineStatus, null);
        gateway.setDeviceType(DeviceTypeEnum.GATEWAY.getType());
        return gateway;
    }
}
