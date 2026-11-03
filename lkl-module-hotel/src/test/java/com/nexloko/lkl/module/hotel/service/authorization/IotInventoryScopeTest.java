package com.nexloko.lkl.module.hotel.service.authorization;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDevicePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotDeviceMessagePageReqVO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceMessageLogMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceManagementService;
import com.nexloko.lkl.module.hotel.service.selfiot.impl.SelfIotDeviceServiceImpl;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IotInventoryScopeTest {
    @Mock UserStoreService stores;
    @Mock DeviceMapper devices;
    @Mock RoomDeviceBindMapper bindings;
    @Mock IotDeviceAuthMapper auth;
    @Mock SelfIotGatewayTopologyMapper topology;
    @Mock IotDeviceMessageLogMapper messages;

    @BeforeEach void login() {
        LoginUser actor = new LoginUser(); actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DeviceDO.class);
        lenient().when(stores.isPlatformRoleUser(100L)).thenReturn(true);
    }
    @AfterEach void logout() { SecurityContextHolder.clearContext(); }

    private String managementQuery(boolean global, java.util.List<Long> ids) {
        IotDeviceManagementService service = new IotDeviceManagementService();
        ReflectionTestUtils.setField(service, "userStoreService", stores);
        ReflectionTestUtils.setField(service, "deviceMapper", devices);
        lenient().when(stores.hasGlobalStoreAccess()).thenReturn(global);
        lenient().when(stores.getLoginAuthorizedStoreIds()).thenReturn(ids);
        IotDevicePageReqVO request = new IotDevicePageReqVO();
        when(devices.selectPage(same(request), any(LambdaQueryWrapperX.class))).thenReturn(PageResult.empty());
        assertEquals(0L, service.managementPage(request).getTotal());
        ArgumentCaptor<LambdaQueryWrapperX<DeviceDO>> capture = ArgumentCaptor.forClass(LambdaQueryWrapperX.class);
        verify(devices).selectPage(same(request), capture.capture());
        return capture.getValue().getSqlSegment();
    }

    @Test void scopedPlatformManagementListHasExplicitStorePredicate() {
        assertTrue(managementQuery(false, Collections.singletonList(47L)).contains("store_id IN (47)"));
    }
    @Test void zeroGrantPlatformManagementListCannotBecomeGlobal() {
        String sql = managementQuery(false, Collections.emptyList());
        assertTrue(sql.contains("id ="));
    }
    @Test void superManagementListCanIncludeUnownedInventory() {
        assertFalse(managementQuery(true, Collections.emptyList()).contains("management_store_bind"));
    }

    private IotDeviceManagementService management() {
        IotDeviceManagementService service = new IotDeviceManagementService();
        ReflectionTestUtils.setField(service, "userStoreService", stores);
        ReflectionTestUtils.setField(service, "deviceMapper", devices);
        ReflectionTestUtils.setField(service, "bindMapper", bindings);
        ReflectionTestUtils.setField(service, "authMapper", auth);
        ReflectionTestUtils.setField(service, "topologyMapper", topology);
        ReflectionTestUtils.setField(service, "iotDeviceMessageLogMapper", messages);
        lenient().when(stores.getLoginAuthorizedStoreIds()).thenReturn(Collections.singletonList(47L));
        return service;
    }
    @Test void scopedPlatformCannotReadForeignDeviceCredentialsByRawId() {
        DeviceDO device = new DeviceDO(); device.setId(1L); device.setDeviceMac("AABBCCDDEE01");
        when(devices.selectById(1L)).thenReturn(device);
        ServiceException denied = assertThrows(ServiceException.class, () -> management().authInfo(1L));
        assertEquals(com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_STORE_PERMISSION_DENIED.getCode(), denied.getCode());
        verifyNoInteractions(auth);
    }
    @Test void scopedPlatformCannotCreateUnownedInventoryThroughIotManagement() {
        ServiceException denied = assertThrows(ServiceException.class, () -> management().create(new IotDeviceSaveReqVO()));
        assertEquals(com.nexloko.lkl.module.hotel.enums.IotMqttErrorCodeConstants.IOT_MANAGE_STORE_PERMISSION_DENIED.getCode(), denied.getCode());
        verifyNoInteractions(devices);
    }
    @Test void scopedPlatformCannotImportUnownedInventory() {
        assertThrows(ServiceException.class, () -> management().importDevices(Collections.emptyList(), true));
        verifyNoInteractions(devices);
    }
    @Test void simpleDeviceListRequiresAnExplicitStorePredicate() {
        IotDeviceManagementService service = management();
        when(devices.selectList(any(LambdaQueryWrapperX.class))).thenReturn(Collections.emptyList());
        assertEquals(Collections.emptyList(), service.simple(null, null));
        ArgumentCaptor<LambdaQueryWrapperX<DeviceDO>> capture = ArgumentCaptor.forClass(LambdaQueryWrapperX.class);
        verify(devices).selectList(capture.capture());
        assertTrue(capture.getValue().getSqlSegment().contains("store_id IN (47)"));
    }

    @Test void ownBoundDeviceCanUseTheExistingCredentialQuery() {
        DeviceDO device = new DeviceDO(); device.setId(1L); device.setDeviceMac("AABBCCDDEE01");
        when(devices.selectById(1L)).thenReturn(device);
        when(bindings.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                RoomDeviceBindDO.builder().deviceId(1L).storeId(47L).build()));
        assertNull(management().authInfo(1L));
    }
    @Test void oneOwnBindingCannotAuthorizeADeviceWithAnotherForeignOwner() {
        DeviceDO device = new DeviceDO(); device.setId(1L);
        when(devices.selectById(1L)).thenReturn(device);
        when(bindings.selectList(any(LambdaQueryWrapper.class))).thenReturn(java.util.Arrays.asList(
                RoomDeviceBindDO.builder().deviceId(1L).storeId(47L).build(),
                RoomDeviceBindDO.builder().deviceId(1L).storeId(99L).build()));
        assertThrows(ServiceException.class, () -> management().authInfo(1L));
        verifyNoInteractions(auth);
    }
    @Test void ownBindingCannotAuthorizeForeignGatewayTopology() {
        DeviceDO device = new DeviceDO(); device.setId(1L);
        when(devices.selectById(1L)).thenReturn(device);
        when(bindings.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(
                RoomDeviceBindDO.builder().deviceId(1L).storeId(47L).build()));
        SelfIotGatewayTopologyDO link = new SelfIotGatewayTopologyDO(); link.setStoreId(99L);
        when(topology.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(link));
        assertThrows(ServiceException.class, () -> management().authInfo(1L));
        verifyNoInteractions(auth);
    }

    @Test void scopedMessageQueryCannotSpecifyAForeignDevice() {
        DeviceDO foreign = new DeviceDO(); foreign.setId(9L);
        lenient().when(devices.selectById(9L)).thenReturn(foreign);
        lenient().when(messages.selectPage(any(), any(), any(), any())).thenReturn(PageResult.empty());
        IotDeviceMessagePageReqVO request = new IotDeviceMessagePageReqVO(); request.setDeviceId(9L);
        assertThrows(ServiceException.class, () -> management().messages(request));
        verifyNoInteractions(messages);
    }
    @Test void scopedMessageQueryCannotOmitDeviceFilter() {
        lenient().when(messages.selectPage(any(), any(), any(), any())).thenReturn(PageResult.empty());
        assertThrows(ServiceException.class, () -> management().messages(new IotDeviceMessagePageReqVO()));
        verifyNoInteractions(messages);
    }
    @Test void superMessageQueryCanOmitDeviceFilter() {
        lenient().when(stores.hasGlobalStoreAccess()).thenReturn(true);
        when(messages.selectPage(any(), any(), any(), any())).thenReturn(PageResult.empty());
        assertEquals(0L, management().messages(new IotDeviceMessagePageReqVO()).getTotal());
    }

    private SelfIotDeviceServiceImpl upgrades() {
        SelfIotDeviceServiceImpl service = new SelfIotDeviceServiceImpl();
        ReflectionTestUtils.setField(service, "userStoreService", stores);
        ReflectionTestUtils.setField(service, "deviceMapper", devices);
        ReflectionTestUtils.setField(service, "roomDeviceBindMapper", bindings);
        DeviceDO gateway = new DeviceDO(); gateway.setId(1L); gateway.setDeviceType(7);
        when(devices.selectById(1L)).thenReturn(gateway);
        return service;
    }
    @Test void scopedPlatformCannotReadFirmwareForUnownedGateway() {
        ServiceException denied = assertThrows(ServiceException.class, () -> upgrades().listUpgradeFirmwareOptions(1L));
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), denied.getCode());
    }
    @Test void superCanReadFirmwareForUnownedGateway() {
        lenient().when(stores.hasGlobalStoreAccess()).thenReturn(true);
        assertEquals(Collections.emptyList(), upgrades().listUpgradeFirmwareOptions(1L));
    }
}
