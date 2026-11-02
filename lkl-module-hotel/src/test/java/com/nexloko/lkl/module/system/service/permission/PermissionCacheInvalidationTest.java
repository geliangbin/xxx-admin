package com.nexloko.lkl.module.system.service.permission;

import com.nexloko.lkl.module.system.dal.mysql.permission.UserRoleMapper;
import com.nexloko.lkl.module.system.dal.redis.RedisKeyConstants;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.Collections;
import static org.mockito.Mockito.*;

class PermissionCacheInvalidationTest {
    @AfterEach void clearContext() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }
    @Test void roleCacheIsEvictedOnlyAfterOuterAccountTransactionCommits() {
        PermissionServiceImpl service = new PermissionServiceImpl();
        UserRoleMapper mapper = mock(UserRoleMapper.class);
        CacheManager cacheManager = mock(CacheManager.class);
        Cache cache = mock(Cache.class);
        ReflectionTestUtils.setField(service,"userRoleMapper",mapper);
        ReflectionTestUtils.setField(service,"administrationScope",mock(UserAdministrationScope.class));
        ReflectionTestUtils.setField(service,"cacheManager",cacheManager);
        when(mapper.selectListByUserId(12L)).thenReturn(Collections.emptyList());
        when(cacheManager.getCache(RedisKeyConstants.USER_ROLE_ID_LIST)).thenReturn(cache);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);
        service.assignUserRole(12L, Collections.emptySet());
        verifyNoInteractions(cache);
        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        verify(cache).evict(12L);
    }
}
