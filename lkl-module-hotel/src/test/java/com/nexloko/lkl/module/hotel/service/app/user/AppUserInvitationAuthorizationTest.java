package com.nexloko.lkl.module.hotel.service.app.user;

import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddTokenReqVO;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.Collections;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AppUserInvitationAuthorizationTest {
    @AfterEach void cleanup() { SecurityContextHolder.clearContext(); }

    @Test void unsignedLegacyQrCannotCreateAnyUserOrGrantAllStores() {
        AppUserServiceImpl service = new AppUserServiceImpl();
        AdminUserService users = mock(AdminUserService.class);
        ReflectionTestUtils.setField(service,"userService",users);
        assertThrows(RuntimeException.class,() -> service.scanAddUser(new UserScanAddReqVO()));
        verifyNoInteractions(users);
    }

    @Test void oldShortTokenIsRejectedWithoutRedisLookup() {
        AppUserServiceImpl service = new AppUserServiceImpl();
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ReflectionTestUtils.setField(service,"stringRedisTemplate",redis);
        UserScanAddTokenReqVO req = new UserScanAddTokenReqVO(); req.setToken("a1b2c3d4"); req.setPhoneCode("code");
        assertThrows(RuntimeException.class,() -> service.scanAddUserByToken(req));
        verifyNoInteractions(redis);
    }

    @Test void issuerScopeIsRevalidatedAndOriginalAuthenticationRestoredOnFailure() {
        AppUserServiceImpl service = new AppUserServiceImpl();
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        AdminUserMapper mapper = mock(AdminUserMapper.class);
        AdminUserService users = mock(AdminUserService.class);
        RoleService roles = mock(RoleService.class);
        UserAdministrationScope scope = mock(UserAdministrationScope.class);
        ReflectionTestUtils.setField(service,"stringRedisTemplate",redis);
        ReflectionTestUtils.setField(service,"userMapper",mapper);
        ReflectionTestUtils.setField(service,"userService",users);
        ReflectionTestUtils.setField(service,"roleService",roles);
        ReflectionTestUtils.setField(service,"administrationScope",scope);
        String token = "00000000000000000000000000000000";
        when(redis.execute(any(DefaultRedisScript.class),anyList())).thenReturn(
                "{\"version\":2,\"issuerId\":100,\"role\":\"store_staff\",\"storeIds\":[47]}");
        AdminUserDO issuer = new AdminUserDO(); issuer.setId(100L); issuer.setStatus(0);
        when(mapper.selectById(100L)).thenReturn(issuer);
        RoleDO role = new RoleDO(); role.setId(172L); role.setCode("store_staff"); role.setStatus(0);
        when(roles.getRoleList()).thenReturn(Collections.singletonList(role));
        doThrow(new IllegalArgumentException("签发人门店权限已回收")).when(scope).validateSave(any());
        SecurityContext original = SecurityContextHolder.getContext();
        UserScanAddTokenReqVO req = new UserScanAddTokenReqVO(); req.setToken(token); req.setPhoneCode("code");
        assertThrows(IllegalArgumentException.class,() -> service.scanAddUserByToken(req));
        assertSame(original,SecurityContextHolder.getContext());
        verifyNoInteractions(users);
    }

    @Test void miniappDeleteUsesTheSameGuardedEmployeeService() {
        AppUserServiceImpl service = new AppUserServiceImpl();
        AdminUserService users = mock(AdminUserService.class);
        ReflectionTestUtils.setField(service,"userService",users);
        doThrow(new IllegalArgumentException("跨店")).when(users).deleteUser(999L);
        assertThrows(IllegalArgumentException.class,() -> service.deleteUser(999L));
        verify(users).deleteUser(999L);
    }
}
