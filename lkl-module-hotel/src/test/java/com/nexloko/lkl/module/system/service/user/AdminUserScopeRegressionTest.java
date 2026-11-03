package com.nexloko.lkl.module.system.service.user;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Run from the hotel module, which already provides JUnit/Mockito and depends on system. */
class AdminUserScopeRegressionTest {
    private AdminUserServiceImpl service;
    private UserAdministrationScope scope;
    private AdminUserMapper mapper;
    private PermissionService permissions;
    private com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService tokens;

    @BeforeEach void setup() {
        service = new AdminUserServiceImpl();
        scope = mock(UserAdministrationScope.class);
        mapper = mock(AdminUserMapper.class);
        permissions = mock(PermissionService.class);
        tokens = mock(com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService.class);
        ReflectionTestUtils.setField(service, "oauth2TokenService", tokens);
        ReflectionTestUtils.setField(service, "administrationScope", scope);
        ReflectionTestUtils.setField(service, "userMapper", mapper);
        ReflectionTestUtils.setField(service, "permissionService", permissions);
    }

    @Test void emptyAuthorizedRangeMustNotFallThroughToAllUsers() {
        when(scope.getVisibleUserIds(null)).thenReturn(Collections.emptyList());
        assertEquals(0L, service.getUserPage(new UserPageReqVO()).getTotal());
        verifyNoInteractions(mapper);
    }

    @Test void roleFilterMustIntersectAuthorizedUsers() {
        UserPageReqVO request = new UserPageReqVO(); request.setRoleId(172L);
        when(scope.getVisibleUserIds(null)).thenReturn(Arrays.asList(10L, 11L));
        when(permissions.getUserRoleIdListByRoleId(any())).thenReturn(new HashSet<>(Arrays.asList(11L, 99L)));
        when(mapper.selectPage(eq(request), anyCollection(), anyCollection())).thenReturn(PageResult.empty());
        service.getUserPage(request);
        ArgumentCaptor<Collection<Long>> ids = ArgumentCaptor.forClass(Collection.class);
        verify(mapper).selectPage(eq(request), anyCollection(), ids.capture());
        assertEquals(Collections.singleton(11L), new HashSet<>(ids.getValue()));
    }

    @Test void forgedTargetIsRejectedBeforePasswordOrStatusWrite() {
        doThrow(new IllegalArgumentException("跨门店")).when(scope).assertManageable(99L);
        assertThrows(IllegalArgumentException.class, () -> service.updateUserPassword(99L, "abcd1234"));
        assertThrows(IllegalArgumentException.class, () -> service.updateUserStatus(99L, 1));
        verifyNoInteractions(mapper);
    }

    @Test void wholeBatchIsValidatedBeforeAnyDeletion() {
        doThrow(new IllegalArgumentException("跨门店")).when(scope).assertManageable(99L);
        assertThrows(IllegalArgumentException.class, () -> service.deleteUserList(Arrays.asList(10L, 99L)));
        verifyNoInteractions(mapper);
    }

    @Test void invalidEmployeeGrantsAreRejectedBeforeAccountInsert() {
        UserSaveReqVO request = new UserSaveReqVO();
        doThrow(new IllegalArgumentException("角色必填")).when(scope).validateSave(request);
        assertThrows(IllegalArgumentException.class, () -> service.createUser(request));
        verifyNoInteractions(mapper);
    }
    @Test void verifiedSmsPasswordRecoveryDoesNotRequireEmployeeManagementRole() {
        com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO user =
                new com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO();
        user.setId(99L);
        when(mapper.selectById(99L)).thenReturn(user);
        org.springframework.security.crypto.password.PasswordEncoder encoder =
                mock(org.springframework.security.crypto.password.PasswordEncoder.class);
        when(encoder.encode("newPwd123")).thenReturn("encoded");
        ReflectionTestUtils.setField(service, "passwordEncoder", encoder);
        service.resetUserPasswordAfterSms(99L, "newPwd123");
        verifyNoInteractions(scope);
        verify(mapper).updateById(org.mockito.ArgumentMatchers.<com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO>argThat(row -> "encoded".equals(row.getPassword())));
    }

    @Test void passwordRecoveryRevokesBothLoginFamilies() {
        com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO user =
                new com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO();
        user.setId(99L);
        when(mapper.selectById(99L)).thenReturn(user);
        org.springframework.security.crypto.password.PasswordEncoder encoder =
                mock(org.springframework.security.crypto.password.PasswordEncoder.class);
        when(encoder.encode("newPwd123")).thenReturn("encoded");
        ReflectionTestUtils.setField(service, "passwordEncoder", encoder);
        service.resetUserPasswordAfterSms(99L, "newPwd123");
        verify(tokens).removeAccessToken(99L, com.nexloko.lkl.framework.common.enums.UserTypeEnum.ADMIN.getValue());
        verify(tokens).removeAccessToken(99L, com.nexloko.lkl.framework.common.enums.UserTypeEnum.MEMBER.getValue());
    }

    @Test void unscopedExcelImportRequiresGlobalAdministratorBeforeAnyRowProcessing() {
        doThrow(new org.springframework.security.access.AccessDeniedException("global only"))
                .when(scope).assertSuperAdministrator();
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.importUserList(Collections.emptyList(), true));
        verifyNoInteractions(mapper);
    }

}
