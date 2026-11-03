package com.nexloko.lkl.module.system.service.permission;

import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.RoleMapper;
import com.nexloko.lkl.module.system.dal.redis.RedisKeyConstants;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RoleBatchDeletionCacheTest {
    @AfterEach
    void clearTransactionContext() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
        TransactionSynchronizationManager.setActualTransactionActive(false);
    }

    @Test
    void batchDeletedRoleIsEvictedAfterCommitWithoutClearingUnrelatedRoles() {
        RoleServiceImpl service = new RoleServiceImpl();
        RoleMapper mapper = mock(RoleMapper.class);
        ConcurrentMapCacheManager manager = new ConcurrentMapCacheManager(RedisKeyConstants.ROLE);
        Cache cache = manager.getCache(RedisKeyConstants.ROLE);
        RoleDO deleted = new RoleDO().setId(71L).setType(2).setStatus(0).setCode("custom_support");
        RoleDO unrelated = new RoleDO().setId(72L).setType(2).setStatus(0).setCode("other_support");
        cache.put(71L, deleted);
        cache.put(72L, unrelated);
        ReflectionTestUtils.setField(service, "roleMapper", mapper);
        ReflectionTestUtils.setField(service, "permissionService", mock(PermissionService.class));
        ReflectionTestUtils.setField(service, "administrationScope", mock(UserAdministrationScope.class));
        ReflectionTestUtils.setField(service, "cacheManager", manager);
        when(mapper.selectById(71L)).thenReturn(deleted);
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager.setActualTransactionActive(true);

        service.deleteRoleList(Collections.singletonList(71L));
        assertSame(deleted, cache.get(71L, RoleDO.class), "do not evict uncommitted role state");
        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCommit());
        assertNull(cache.get(71L), "deleted role must not remain cached after commit");
        assertSame(unrelated, cache.get(72L, RoleDO.class));
    }
}
