package com.nexloko.lkl.module.hotel.service.device;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.device.vo.DeviceSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Arrays;
import java.util.Collections;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DeviceMutationAuthorizationTest {
    @Mock private DeviceMapper deviceMapper;
    @Mock private RoomDeviceBindMapper roomDeviceBindMapper;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private DeviceServiceImpl service;

    @BeforeEach
    void login() {
        LoginUser actor = new LoginUser();
        actor.setId(100L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
        lenient().when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Arrays.asList(47L, 51L));
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), DeviceDO.class);
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RoomDeviceBindDO.class);
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private DeviceDO device(long id) {
        DeviceDO device = new DeviceDO();
        device.setId(id);
        device.setDeviceMac("AABBCCDDEE0" + id);
        return device;
    }

    private DeviceSaveReqVO save(long id) {
        DeviceSaveReqVO save = new DeviceSaveReqVO();
        save.setId(id);
        save.setDeviceName("Updated device");
        return save;
    }

    private RoomDeviceBindDO bind(long deviceId, long storeId) {
        return RoomDeviceBindDO.builder().deviceId(deviceId).storeId(storeId).build();
    }

    @Test
    void storeUserCannotCreateGlobalUnownedInventory() {
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), assertThrows(ServiceException.class,
                () -> service.createDevice(new DeviceSaveReqVO())).getCode());
        verifyNoInteractions(deviceMapper, roomDeviceBindMapper);
    }

    @Test
    void unboundInventoryCannotBeUpdatedByStoreUser() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), assertThrows(ServiceException.class,
                () -> service.updateDevice(save(1))).getCode());
        verify(deviceMapper, never()).updateById(any(DeviceDO.class));
    }

    @Test
    void oneAuthorizedBindingDoesNotAllowMutationOfMixedScopeDevice() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Arrays.asList(bind(1, 47), bind(1, 99)));
        assertEquals(SELF_IOT_STORE_FORBIDDEN.getCode(), assertThrows(ServiceException.class,
                () -> service.updateDevice(save(1))).getCode());
        verify(deviceMapper, never()).updateById(any(DeviceDO.class));
    }

    @Test
    void foreignDeviceCannotBeDeleted() {
        when(deviceMapper.selectById(2L)).thenReturn(device(2));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(bind(2, 99)));
        assertThrows(ServiceException.class, () -> service.deleteDevice(2L));
        verify(deviceMapper, never()).deleteById(anyLong());
    }

    @Test
    void fullyAuthorizedMultiStoreDeviceCanBeUpdated() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Arrays.asList(bind(1, 47), bind(1, 51)));
        service.updateDevice(save(1));
        verify(deviceMapper).updateById(argThat((DeviceDO row) -> row.getId().equals(1L)
                && "Updated device".equals(row.getDeviceName())));
    }

    @Test
    void batchAuthorizesEveryDeviceBeforeAnyDelete() {
        when(deviceMapper.selectById(1L)).thenReturn(device(1));
        when(deviceMapper.selectById(2L)).thenReturn(device(2));
        when(roomDeviceBindMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(Collections.singletonList(bind(1, 47)), Arrays.asList(bind(2, 47), bind(2, 99)));
        assertThrows(ServiceException.class, () -> service.deleteDeviceListByIds(Arrays.asList(1L, 2L)));
        verify(deviceMapper, never()).deleteByIds(anyCollection());
        verify(deviceMapper, never()).deleteById(anyLong());
    }

    @Test
    void superAdministratorCanManageUnboundInventory() {
        when(userStoreService.hasGlobalStoreAccess()).thenReturn(true);
        when(deviceMapper.selectById(1L)).thenReturn(device(1));
        service.updateDevice(save(1));
        service.deleteDevice(1L);
        verify(deviceMapper).updateById(any(DeviceDO.class));
        verify(deviceMapper).deleteById(1L);
        verifyNoInteractions(roomDeviceBindMapper);
    }

    @Test
    void macLookupQueriesOnlyAuthorizedActiveBindings() {
        when(deviceMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(device(1));
        assertEquals(1L, service.getDeviceByMac("aa:bb:cc:dd:ee:01").getId());
        verify(deviceMapper).selectOne(argThat((LambdaQueryWrapper<DeviceDO> wrapper) -> {
            String sql = wrapper.getSqlSegment();
            return sql.contains("scope_bind.deleted = 0") && sql.contains("store_id IN (47,51)")
                    && wrapper.getParamNameValuePairs().containsValue("AABBCCDDEE01");
        }));
        verify(deviceMapper, never()).selectByDeviceMac(anyString());
    }

    @Test
    void noGrantMacLookupCannotProbeGlobalInventory() {
        when(userStoreService.getLoginAuthorizedStoreIds()).thenReturn(Collections.emptyList());
        assertNull(service.getDeviceByMac("AABBCCDDEE99"));
        verifyNoInteractions(deviceMapper, roomDeviceBindMapper);
    }
}
