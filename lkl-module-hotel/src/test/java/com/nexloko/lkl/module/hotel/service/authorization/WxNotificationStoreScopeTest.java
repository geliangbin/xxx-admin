package com.nexloko.lkl.module.hotel.service.authorization;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxManualBindReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertReceiverMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxUserBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.WxOfficialAccountServiceImpl;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.dept.DeptMapper;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Exercises persisted async target grants; the calling thread has no authenticated actor. */
@ExtendWith(MockitoExtension.class)
class WxNotificationStoreScopeTest {
    @Mock private WxUserBindMapper wxUserBindMapper;
    @Mock private AlertReceiverMapper alertReceiverMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private DeptMapper deptMapper;
    @Mock private AdminUserMapper adminUserMapper;
    @Mock private UserStoreMapper userStoreMapper;
    @Mock private PermissionService permissionService;
    @Mock private RoleService roleService;
    @Mock private UserStoreService userStoreService;
    @Mock private UserAdministrationScope administrationScope;
    @InjectMocks private WxOfficialAccountServiceImpl service;
    private AdminUserDO user;
    private RoleDO role;
    private StoreDO own, foreign;
    private List<WxUserBindDO> written;

    @BeforeEach void fixtures() {
        for (Class<?> type : Arrays.asList(StoreDO.class, AdminUserDO.class, DeptDO.class,
                UserStoreDO.class, AlertReceiverDO.class)) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), type);
        }
        user = new AdminUserDO(); user.setId(100L); user.setMobile("13800000000"); user.setStatus(0);
        role = new RoleDO(); role.setId(1L); role.setCode("platform_admin"); role.setStatus(0);
        own = StoreDO.builder().id(47L).name("Own").build();
        foreign = StoreDO.builder().id(99L).name("Other").deptId(9L).build();
        written = new ArrayList<>();
        WxUserBindDO seed = WxUserBindDO.builder().id(1L).userId(100L).storeId(47L)
                .phone(user.getMobile()).openid("current-openid").bindStatus(1).subscribeStatus(1).build();
        lenient().when(adminUserMapper.selectById(100L)).thenReturn(user);
        lenient().when(wxUserBindMapper.selectListByUserId(100L)).thenReturn(Collections.singletonList(seed));
        lenient().when(permissionService.getUserRoleIdListByUserId(100L)).thenReturn(Collections.singleton(1L));
        lenient().when(roleService.getRoleList(anyCollection())).thenReturn(Collections.singletonList(role));
        lenient().when(roleService.getRoleList()).thenReturn(Collections.singletonList(role));
        lenient().when(permissionService.getUserRoleIdListByRoleId(anyCollection())).thenReturn(Collections.singleton(100L));
        lenient().when(storeMapper.selectSimpleList()).thenReturn(Arrays.asList(own, foreign));
        lenient().when(storeMapper.selectByDeptId(9L)).thenReturn(foreign);
        lenient().when(storeMapper.selectByIdAndDeletedFalse(anyLong())).thenAnswer(call ->
                Objects.equals(call.getArgument(0), 47L) ? own : foreign);
        lenient().when(storeMapper.selectListByIds(anyList())).thenAnswer(call -> {
            Collection<Long> ids = call.getArgument(0);
            return Arrays.asList(own, foreign).stream().filter(store -> ids.contains(store.getId())).collect(Collectors.toList());
        });
        lenient().doAnswer(call -> {
            WxUserBindDO record = call.getArgument(0); record.setId(1000L + written.size()); written.add(record); return 1;
        }).when(wxUserBindMapper).insert(any(WxUserBindDO.class));
    }
    private List<Long> writtenStores() {
        return written.stream().map(WxUserBindDO::getStoreId).collect(Collectors.toList());
    }
    @Test void platformNotificationSyncUsesOnlyExplicitGrant() {
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));
        assertEquals(1, service.syncUserStoreBindings(100L));
        assertEquals(Collections.singletonList(47L), writtenStores());
    }
    @Test void departmentCannotAddAStoreOutsideExplicitGrants() {
        role.setCode("store_staff"); user.setDeptId(9L);
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));
        assertEquals(1, service.syncUserStoreBindings(100L));
        assertEquals(Collections.singletonList(47L), writtenStores());
    }
    @Test void zeroGrantPlatformUserHasNoNotificationStores() {
        lenient().when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.emptyList());
        assertEquals(0, service.syncUserStoreBindings(100L));
        assertTrue(written.isEmpty());
        verify(wxUserBindMapper).disableOutsideStores("current-openid", Collections.emptyList());
    }
    @Test void enabledTargetSuperRetainsGlobalNotificationStores() {
        role.setCode("super_admin");
        assertEquals(2, service.syncUserStoreBindings(100L));
        assertEquals(Arrays.asList(47L, 99L), writtenStores());
    }
    @Test void disabledSuperRoleCannotExpandNotificationScope() {
        role.setCode("super_admin"); role.setStatus(1);
        assertEquals(0, service.syncUserStoreBindings(100L));
        assertTrue(written.isEmpty());
    }
    @Test void foreignDepartmentAnchorCannotCreateNotificationBinding() {
        actor(200L);
        lenient().when(userStoreService.hasStorePermission(99L)).thenReturn(true);
        user.setDeptId(9L);
        lenient().when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));
        when(storeMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(foreign);
        DeptDO dept = new DeptDO(); dept.setId(9L); dept.setName("Other");
        lenient().when(deptMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(dept);
        lenient().when(adminUserMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(new Page<AdminUserDO>().setRecords(Collections.singletonList(user)));
        WxManualBindReqVO request = new WxManualBindReqVO();
        request.setOpenid("current-openid"); request.setStoreId(99L); request.setUserId(100L); request.setPhone(user.getMobile());
        assertThrows(ServiceException.class, () -> service.manualBind(request));
        assertTrue(written.isEmpty());
    }
    @AfterEach void clearActor() { SecurityContextHolder.clearContext(); }
    private void actor(long id) {
        LoginUser actor = new LoginUser(); actor.setId(id);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(actor, null, Collections.emptyList()));
    }
    @Test void adminCandidateListRejectsAnUnauthorizedRequestStore() {
        actor(200L);
        ServiceException denied = assertThrows(ServiceException.class, () -> service.getBindableUsers(99L, null));
        assertEquals(com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN.getCode(), denied.getCode());
        verifyNoInteractions(storeMapper);
    }
    @Test void unauthenticatedAdminCandidateListCannotProbeStores() {
        SecurityContextHolder.clearContext();
        assertThrows(ServiceException.class, () -> service.getBindableUsers(99L, null));
        verifyNoInteractions(storeMapper);
    }
    private WxManualBindReqVO ownBindingRequest() {
        WxManualBindReqVO request = new WxManualBindReqVO();
        request.setOpenid("current-openid"); request.setStoreId(47L); request.setUserId(100L); request.setPhone(user.getMobile());
        lenient().when(storeMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(own);
        lenient().when(adminUserMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class)))
                .thenReturn(new Page<AdminUserDO>().setRecords(Collections.singletonList(user)));
        lenient().when(userStoreService.hasStorePermission(47L)).thenReturn(true);
        return request;
    }
    @Test void scopedAdminCannotBindAnOutsideSuperTargetThroughAnOwnedStore() {
        actor(200L); role.setCode("super_admin");
        lenient().doThrow(new AccessDeniedException("target outside complete account scope"))
                .when(administrationScope).assertManageable(100L);
        WxManualBindReqVO request = ownBindingRequest();
        assertThrows(AccessDeniedException.class, () -> service.manualBind(request));
        assertTrue(written.isEmpty());
    }
    @Test void authorizedSelfBindingDoesNotRequireManagingOtherUsers() {
        actor(100L); role.setCode("store_staff");
        UserStoreDO grant = new UserStoreDO(); grant.setUserId(100L); grant.setStoreId(47L);
        when(userStoreMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.singletonList(grant));
        when(userStoreMapper.selectStoreIdsByUserId(100L)).thenReturn(Collections.singletonList(47L));
        assertEquals(1000L, service.manualBind(ownBindingRequest()));
        assertEquals(Collections.singletonList(47L), writtenStores());
        verify(administrationScope, never()).assertManageable(anyLong());
    }

}
