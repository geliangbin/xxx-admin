package com.nexloko.lkl.module.hotel.service.store;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.controller.admin.dept.vo.dept.DeptSaveReqVO;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 检查创建门店事务中的写入顺序及权限条件，真实回滚另在集成环境验证。 */
@ExtendWith(MockitoExtension.class)
class StoreCreateGrantOrchestrationTest {
    @Mock private StoreMapper storeMapper;
    @Mock private BrandMapper brandMapper;
    @Mock private DeptService deptService;
    @Mock private PermissionService permissionService;
    @Mock private UserAdministrationScope administrationScope;
    @Mock private UserStoreService userStoreService;
    @InjectMocks private StoreServiceImpl storeService;

    @BeforeEach
    void signIn() {
        LoginUser user = new LoginUser();
        user.setId(101L);
        user.setUsername("platform-admin");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, Collections.emptyList()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    private StoreSaveReqVO validRequest() {
        StoreSaveReqVO req = new StoreSaveReqVO();
        req.setBrandId(10);
        req.setName("自动接管测试酒店");
        req.setStatus(0);
        return req;
    }

    private void setUpSuccessfulInsert(int updatedRows) {
        BrandDO brand = new BrandDO();
        brand.setId(10);
        brand.setStatus(0);
        when(brandMapper.selectById(10)).thenReturn(brand);
        when(storeMapper.insert(any(StoreDO.class))).thenAnswer(call -> {
            StoreDO inserted = call.getArgument(0);
            inserted.setId(500L);
            return 1;
        });
        when(deptService.createDept(any(DeptSaveReqVO.class))).thenReturn(900L);
        when(storeMapper.updateDeptId(500L, 900L)).thenReturn(updatedRows);
    }

    @Test
    void platformAdminCreationCallsAutoGrantAfterDeptSync() {
        when(administrationScope.isStoreScopedPlatformAdministrator()).thenReturn(true);
        setUpSuccessfulInsert(1);
        Long id = storeService.createStore(validRequest());
        assertEquals(500L, id);
        org.mockito.InOrder order = inOrder(storeMapper, deptService, userStoreService);
        order.verify(storeMapper).insert(any(StoreDO.class));
        order.verify(deptService).createDept(any(DeptSaveReqVO.class));
        order.verify(storeMapper).updateDeptId(500L, 900L);
        order.verify(userStoreService).grantCreatedStoreToCreator(500L);
    }

    @Test
    void nonPlatformAndNonSuperIsRejectedBeforeAnyInsert() {
        assertThrows(ServiceException.class, () -> storeService.createStore(validRequest()));
        verifyNoInteractions(storeMapper, brandMapper, deptService, userStoreService);
    }

    @Test
    void departmentSyncFailureNeverCallsAutoGrant() {
        when(administrationScope.isStoreScopedPlatformAdministrator()).thenReturn(true);
        setUpSuccessfulInsert(0);
        assertThrows(ServiceException.class, () -> storeService.createStore(validRequest()));
        verifyNoInteractions(userStoreService);
    }
}
