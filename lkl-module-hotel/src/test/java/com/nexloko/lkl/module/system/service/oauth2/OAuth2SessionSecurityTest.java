package com.nexloko.lkl.module.system.service.oauth2;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2ClientDO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2RefreshTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.oauth2.OAuth2AccessTokenMapper;
import com.nexloko.lkl.module.system.dal.mysql.oauth2.OAuth2RefreshTokenMapper;
import com.nexloko.lkl.module.system.dal.redis.oauth2.OAuth2AccessTokenRedisDAO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Exercises the actual token service with in-memory storage at the SQL/Redis boundaries. */
class OAuth2SessionSecurityTest {
    private static final Long USER_ID = 7L;
    private static final Long TENANT_ID = 3L;
    private static final Integer ADMIN = UserTypeEnum.ADMIN.getValue();
    private static final Integer MEMBER = UserTypeEnum.MEMBER.getValue();
    private OAuth2TokenServiceImpl service;
    private AdminUserDO account;
    private final Map<String, OAuth2AccessTokenDO> accessRows = new HashMap<>();
    private final Map<String, OAuth2RefreshTokenDO> refreshRows = new HashMap<>();
    private final Map<String, OAuth2AccessTokenDO> cache = new HashMap<>();

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        TenantContextHolder.setTenantId(TENANT_ID);
        account = new AdminUserDO().setId(USER_ID).setUsername("employee").setNickname("Employee")
                .setStatus(CommonStatusEnum.ENABLE.getStatus());
        account.setTenantId(TENANT_ID);
        service = new OAuth2TokenServiceImpl();
        OAuth2AccessTokenMapper accessMapper = mock(OAuth2AccessTokenMapper.class);
        OAuth2RefreshTokenMapper refreshMapper = mock(OAuth2RefreshTokenMapper.class);
        OAuth2AccessTokenRedisDAO redis = mock(OAuth2AccessTokenRedisDAO.class);
        AdminUserService users = mock(AdminUserService.class);
        OAuth2ClientService clients = mock(OAuth2ClientService.class);
        ReflectionTestUtils.setField(service, "oauth2AccessTokenMapper", accessMapper);
        ReflectionTestUtils.setField(service, "oauth2RefreshTokenMapper", refreshMapper);
        ReflectionTestUtils.setField(service, "oauth2AccessTokenRedisDAO", redis);
        ReflectionTestUtils.setField(service, "adminUserService", users);
        ReflectionTestUtils.setField(service, "oauth2ClientService", clients);
        when(users.getUser(USER_ID)).thenAnswer(invocation ->
                Objects.equals(TenantContextHolder.getTenantId(), TENANT_ID) ? account : null);
        when(clients.validOAuthClientFromCache("default")).thenReturn(new OAuth2ClientDO()
                .setClientId("default").setAccessTokenValiditySeconds(600).setRefreshTokenValiditySeconds(3600));
        when(accessMapper.selectByAccessToken(anyString())).thenAnswer(i -> accessRows.get(i.getArgument(0)));
        when(accessMapper.selectListByUserIdAndUserType(anyLong(), anyInt())).thenAnswer(i -> accessRows.values().stream()
                .filter(row -> Objects.equals(row.getUserId(), i.getArgument(0)) && Objects.equals(row.getUserType(), i.getArgument(1)))
                .collect(Collectors.toList()));
        when(accessMapper.selectListByRefreshToken(anyString())).thenAnswer(i -> accessRows.values().stream()
                .filter(row -> Objects.equals(row.getRefreshToken(), i.getArgument(0))).collect(Collectors.toList()));
        when(accessMapper.deleteById(any(Serializable.class))).thenAnswer(i -> {
            accessRows.values().removeIf(row -> Objects.equals(row.getId(), i.getArgument(0))); return 1;
        });
        when(accessMapper.deleteByIds(anyCollection())).thenAnswer(i -> {
            Collection<?> ids = i.getArgument(0);
            accessRows.values().removeIf(row -> ids.contains(row.getId())); return ids.size();
        });
        when(accessMapper.insert(any(OAuth2AccessTokenDO.class))).thenAnswer(i -> {
            OAuth2AccessTokenDO row = i.getArgument(0); row.setId(1000L + accessRows.size());
            accessRows.put(row.getAccessToken(), row); return 1;
        });
        when(refreshMapper.selectByRefreshToken(anyString())).thenAnswer(i -> refreshRows.get(i.getArgument(0)));
        when(refreshMapper.selectList(any(SFunction.class), any(), any(SFunction.class), any())).thenAnswer(i ->
                refreshRows.values().stream().filter(row -> Objects.equals(row.getUserId(), i.getArgument(1))
                        && Objects.equals(row.getUserType(), i.getArgument(3))).collect(Collectors.toList()));
        when(refreshMapper.deleteByRefreshToken(anyString())).thenAnswer(i -> refreshRows.remove(i.getArgument(0)) == null ? 0 : 1);
        when(refreshMapper.deleteById(any(Serializable.class))).thenAnswer(i -> {
            refreshRows.values().removeIf(row -> Objects.equals(row.getId(), i.getArgument(0))); return 1;
        });
        when(refreshMapper.insert(any(OAuth2RefreshTokenDO.class))).thenAnswer(i -> {
            OAuth2RefreshTokenDO row = i.getArgument(0); row.setId(2000L + refreshRows.size()); row.setTenantId(TENANT_ID);
            refreshRows.put(row.getRefreshToken(), row); return 1;
        });
        when(redis.get(anyString())).thenAnswer(i -> cache.get(i.getArgument(0)));
        doAnswer(i -> { OAuth2AccessTokenDO row = i.getArgument(0); cache.put(row.getAccessToken(), row); return null; })
                .when(redis).set(any(OAuth2AccessTokenDO.class));
        doAnswer(i -> { cache.remove(i.getArgument(0)); return null; }).when(redis).delete(anyString());
        doAnswer(i -> { ((Collection<String>) i.getArgument(0)).forEach(cache::remove); return null; })
                .when(redis).deleteList(anyCollection());
    }

    @AfterEach void clearTenant() { TenantContextHolder.clear(); }

    @Test void refreshTokenCannotAuthenticateAsBearerOnCacheMiss() {
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        assertUnauthorized(() -> service.checkAccessToken("refresh-1"));
        assertFalse(cache.containsKey("refresh-1"));
    }

    @Test void refreshTokenPreviouslyCachedAsAccessTokenCannotAuthenticate() {
        cache.put("refresh-1", access("refresh-1", "refresh-1", ADMIN));
        assertUnauthorized(() -> service.checkAccessToken("refresh-1"));
        assertFalse(cache.containsKey("refresh-1"));
    }

    @Test void logoutRemovesBothAccessAndLegacyRefreshCacheKeys() {
        accessRows.put("access-1", access("access-1", "refresh-1", ADMIN));
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        cache.put("access-1", accessRows.get("access-1"));
        cache.put("refresh-1", access("refresh-1", "refresh-1", ADMIN));
        assertNotNull(service.removeAccessToken("access-1"));
        assertTrue(accessRows.isEmpty());
        assertTrue(refreshRows.isEmpty());
        assertTrue(cache.isEmpty());
        assertUnauthorized(() -> service.checkAccessToken("access-1"));
    }

    @Test void logoutRevokesConcurrentAccessTokensInTheSameRefreshFamily() {
        accessRows.put("access-1", access("access-1", "refresh-1", ADMIN));
        accessRows.put("access-2", access("access-2", "refresh-1", ADMIN));
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        cache.putAll(accessRows);
        service.removeAccessToken("access-1");
        assertTrue(accessRows.isEmpty());
        assertTrue(refreshRows.isEmpty());
        assertTrue(cache.isEmpty());
        assertUnauthorized(() -> service.checkAccessToken("access-2"));
    }

    @Test void logoutClearsStaleCacheWhenTheAccessRowHasAlreadyDisappeared() {
        cache.put("access-1", access("access-1", "refresh-1", ADMIN));
        assertNull(service.removeAccessToken("access-1"));
        assertFalse(cache.containsKey("access-1"));
        assertUnauthorized(() -> service.checkAccessToken("access-1"));
    }

    @Test void accountRevocationRemovesOrphanRefreshTokensWhenAccessRowsAreAbsent() {
        refreshRows.put("orphan-refresh", refresh("orphan-refresh", ADMIN));
        cache.put("orphan-refresh", access("orphan-refresh", "orphan-refresh", ADMIN));
        service.removeAccessToken(USER_ID, ADMIN);
        assertTrue(refreshRows.isEmpty());
        assertTrue(cache.isEmpty());
        assertThrows(ServiceException.class, () -> service.refreshAccessToken("orphan-refresh", "default"));
    }

    @Test void accountRevocationDeletesEverySessionAndPreservesAnotherUserType() {
        accessRows.put("access-1", access("access-1", "refresh-1", ADMIN));
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        refreshRows.put("orphan-refresh", refresh("orphan-refresh", ADMIN));
        refreshRows.put("member-refresh", refresh("member-refresh", MEMBER));
        cache.put("access-1", accessRows.get("access-1"));
        cache.put("refresh-1", access("refresh-1", "refresh-1", ADMIN));
        cache.put("orphan-refresh", access("orphan-refresh", "orphan-refresh", ADMIN));
        service.removeAccessToken(USER_ID, ADMIN);
        assertTrue(accessRows.isEmpty());
        assertEquals(Collections.singleton("member-refresh"), refreshRows.keySet());
        assertTrue(cache.isEmpty());
    }

    @Test void cachedTokenForDisabledAccountCannotAuthenticateEvenWithCompleteUserInfo() {
        account.setStatus(CommonStatusEnum.DISABLE.getStatus());
        cache.put("access-1", access("access-1", "refresh-1", ADMIN));
        assertUnauthorized(() -> service.checkAccessToken("access-1"));
    }

    @Test void cachedMemberTokenForDeletedSharedAccountCannotAuthenticate() {
        account = null;
        cache.put("access-1", access("access-1", "refresh-1", MEMBER));
        assertUnauthorized(() -> service.checkAccessToken("access-1"));
    }

    @Test void disabledAccountCannotCreateSession() {
        account.setStatus(CommonStatusEnum.DISABLE.getStatus());
        assertUnauthorized(() -> service.createAccessToken(USER_ID, ADMIN, "default", Collections.emptyList()));
        assertTrue(accessRows.isEmpty());
        assertTrue(refreshRows.isEmpty());
        assertTrue(cache.isEmpty());
    }

    @Test void disabledAccountCannotRefreshSession() {
        account.setStatus(CommonStatusEnum.DISABLE.getStatus());
        refreshRows.put("refresh-1", refresh("refresh-1", MEMBER));
        assertUnauthorized(() -> service.refreshAccessToken("refresh-1", "default"));
        assertTrue(accessRows.isEmpty());
        assertTrue(cache.isEmpty());
    }

    @Test void deletedAccountCannotRefreshSession() {
        account = null;
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        assertUnauthorized(() -> service.refreshAccessToken("refresh-1", "default"));
        assertTrue(accessRows.isEmpty());
    }

    @Test void activeAccountIsCheckedUnderStoredTenantAndCallerTenantIsRestored() {
        cache.put("access-1", access("access-1", "refresh-1", ADMIN));
        TenantContextHolder.setTenantId(999L);
        assertEquals(USER_ID, service.checkAccessToken("access-1").getUserId());
        assertEquals(999L, TenantContextHolder.getTenantId());
    }

    @Test void activeAccountCanRefreshWithoutTenantHeader() {
        refreshRows.put("refresh-1", refresh("refresh-1", ADMIN));
        TenantContextHolder.clear();
        OAuth2AccessTokenDO renewed = service.refreshAccessToken("refresh-1", "default");
        assertEquals(USER_ID, renewed.getUserId());
        assertEquals("employee", renewed.getUserInfo().get(LoginUser.INFO_KEY_USERNAME));
        assertNull(TenantContextHolder.getTenantId());
    }

    @Test void clientCredentialsUserZeroRemainsSupported() {
        OAuth2AccessTokenDO issued = service.createAccessToken(0L, ADMIN, "default", Collections.emptyList());
        assertEquals(0L, service.checkAccessToken(issued.getAccessToken()).getUserId());
        assertTrue(issued.getUserInfo().isEmpty());
    }

    private OAuth2RefreshTokenDO refresh(String token, Integer type) {
        OAuth2RefreshTokenDO row = new OAuth2RefreshTokenDO().setId((long) token.hashCode()).setRefreshToken(token)
                .setUserId(USER_ID).setUserType(type).setClientId("default").setScopes(Collections.emptyList())
                .setExpiresTime(LocalDateTime.now().plusHours(1));
        row.setTenantId(TENANT_ID); return row;
    }

    private OAuth2AccessTokenDO access(String token, String refreshToken, Integer type) {
        OAuth2AccessTokenDO row = new OAuth2AccessTokenDO().setId((long) token.hashCode()).setAccessToken(token)
                .setRefreshToken(refreshToken).setUserId(USER_ID).setUserType(type).setClientId("default")
                .setScopes(Collections.emptyList()).setExpiresTime(LocalDateTime.now().plusMinutes(10))
                .setUserInfo(Collections.singletonMap(LoginUser.INFO_KEY_USERNAME, "employee"));
        row.setTenantId(TENANT_ID); return row;
    }

    private void assertUnauthorized(org.junit.jupiter.api.function.Executable action) {
        assertEquals(401, assertThrows(ServiceException.class, action).getCode());
    }
}
