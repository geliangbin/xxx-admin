package com.nexloko.lkl.module.hotel.service.userstore;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 用户列表多门店悬停：校验批量查询、空结果、顺序及无效门店过滤。 */
@ExtendWith(MockitoExtension.class)
class UserStoreAssignedStoreMapTest {
    @Mock private UserStoreMapper userStoreMapper;
    @Mock private StoreMapper storeMapper;
    @Mock private UserAdministrationScope userAdministrationScope;
    @InjectMocks private UserStoreServiceImpl service;

    @BeforeEach
    void platformOperator() {
        lenient().when(userAdministrationScope.isPlatformOperator()).thenReturn(true);
    }

    private static UserStoreDO relation(long id, long userId, long storeId) {
        UserStoreDO row = new UserStoreDO();
        row.setId(id);
        row.setUserId(userId);
        row.setStoreId(storeId);
        row.setDeleted(false);
        return row;
    }

    private static StoreDO store(long id, String name) {
        StoreDO row = new StoreDO();
        row.setId(id);
        row.setName(name);
        row.setDeleted(false);
        return row;
    }

    @Test
    void batchLoadsAllValidStoresPerUserWithoutNPlusOne() {
        when(userStoreMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(
                relation(1, 227, 47),
                relation(2, 227, 51),
                relation(3, 227, 51), // 兼容历史重复授权记录
                relation(4, 224, 53), // 门店已删，应忽略
                relation(5, 227, 50)));
        when(storeMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Arrays.asList(
                store(50, "ERP门店"), store(47, "体验店"), store(51, "OpenAPI门店")));

        Map<Long, List<UserStoreSimpleRespVO>> result = service.getAssignedStoreMap(Arrays.asList(227L, 224L, 219L));
        assertEquals(3, result.size());
        assertEquals(Arrays.asList("体验店", "OpenAPI门店", "ERP门店"),
                Arrays.asList(result.get(227L).get(0).getName(), result.get(227L).get(1).getName(),
                        result.get(227L).get(2).getName()));
        assertTrue(result.get(224L).isEmpty());
        assertTrue(result.get(219L).isEmpty());
        verify(userStoreMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
        verify(storeMapper, times(1)).selectList(any(LambdaQueryWrapper.class));
    }

    @Test
    void emptyBatchDoesNotQueryDatabase() {
        assertTrue(service.getAssignedStoreMap(Collections.emptyList()).isEmpty());
        verifyNoInteractions(userStoreMapper, storeMapper);
    }

    @Test
    void noAssignmentsReturnsEmptyListForEveryRequestedUser() {
        when(userStoreMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(Collections.emptyList());
        Map<Long, List<UserStoreSimpleRespVO>> result = service.getAssignedStoreMap(Arrays.asList(227L, 224L));
        assertEquals(2, result.size());
        assertTrue(result.get(227L).isEmpty());
        assertTrue(result.get(224L).isEmpty());
        verifyNoInteractions(storeMapper);
    }
}
