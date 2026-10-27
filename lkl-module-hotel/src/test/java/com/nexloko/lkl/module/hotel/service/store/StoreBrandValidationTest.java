package com.nexloko.lkl.module.hotel.service.store;

import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** 防止绕过前端：无效品牌不得写入 h_store.brand_id。 */
@ExtendWith(MockitoExtension.class)
class StoreBrandValidationTest {
    @Mock private StoreMapper storeMapper;
    @Mock private BrandMapper brandMapper;
    @InjectMocks private StoreServiceImpl service;

    @Test
    void brandRequiredOnCreate() {
        StoreSaveReqVO req = new StoreSaveReqVO();
        ServiceException error = assertThrows(ServiceException.class, () -> service.createStore(req));
        assertEquals(STORE_BRAND_REQUIRED.getCode(), error.getCode());
        verifyNoInteractions(brandMapper, storeMapper);
    }

    @Test
    void missingBrandRejectedOnCreate() {
        StoreSaveReqVO req = new StoreSaveReqVO();
        req.setBrandId(999);
        ServiceException error = assertThrows(ServiceException.class, () -> service.createStore(req));
        assertEquals(STORE_BRAND_NOT_EXISTS.getCode(), error.getCode());
        verify(brandMapper).selectById(999);
        verifyNoInteractions(storeMapper);
    }

    @Test
    void inactiveBrandRejectedOnCreate() {
        when(brandMapper.selectById(4)).thenReturn(BrandDO.builder().id(4).name("旧品牌").status(1).build());
        StoreSaveReqVO req = new StoreSaveReqVO();
        req.setBrandId(4);
        ServiceException error = assertThrows(ServiceException.class, () -> service.createStore(req));
        assertEquals(STORE_BRAND_DISABLED.getCode(), error.getCode());
        verifyNoInteractions(storeMapper);
    }

    @Test
    void unchangedInactiveBrandCanRemainDuringOtherEdits() {
        when(brandMapper.selectById(4)).thenReturn(BrandDO.builder().id(4).name("旧品牌").status(1).build());
        assertDoesNotThrow(() -> ReflectionTestUtils.invokeMethod(service, "validateStoreBrand", 4, true));
    }
}
