package com.nexloko.lkl.module.hotel.controller.admin.userstore;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 不允许通过传入用户 ID 获取本次用户分页查询未返回的其它用户授权关系。 */
@ExtendWith(MockitoExtension.class)
class UserStoreAssignedStoreMapControllerTest {
    @Mock private UserStoreService userStoreService;
    @Mock private AdminUserService adminUserService;
    @InjectMocks private UserStoreController controller;

    @Test
    void onlyPassesVisibleUserIdsToBatchService() {
        AdminUserDO visible = new AdminUserDO();
        visible.setId(227L);
        when(adminUserService.getUserPage(any(UserPageReqVO.class)))
                .thenReturn(new PageResult<>(Collections.singletonList(visible), 1L));
        when(userStoreService.getAssignedStoreMap(any())).thenReturn(Collections.emptyMap());

        controller.getAssignedStoreMap(Arrays.asList(227L, 99999L, 227L));

        ArgumentCaptor<UserPageReqVO> pageCaptor = ArgumentCaptor.forClass(UserPageReqVO.class);
        verify(adminUserService).getUserPage(pageCaptor.capture());
        assertEquals(Arrays.asList(227L, 99999L), pageCaptor.getValue().getUserIds());
        assertEquals(2, pageCaptor.getValue().getPageSize());
        verify(userStoreService).getAssignedStoreMap(Collections.singletonList(227L));
    }

    @Test
    void noValidIdsSkipsDatabaseQueries() {
        assertTrue(controller.getAssignedStoreMap(Arrays.asList(-1L, 0L)).getData().isEmpty());
        verifyNoInteractions(adminUserService, userStoreService);
    }
}
