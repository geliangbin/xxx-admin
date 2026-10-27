package com.nexloko.lkl.module.hotel.service.brand;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.brand.vo.BrandSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.brand.BrandDO;
import com.nexloko.lkl.module.hotel.dal.mysql.brand.BrandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 品牌是全局主档，创建时即使旧客户端提供门店ID，也不能产生从属关系。 */
@ExtendWith(MockitoExtension.class)
class BrandGlobalScopeServiceTest {
    @Mock private BrandMapper brandMapper;
    @Mock private StoreMapper storeMapper;
    @InjectMocks private BrandServiceImpl service;

    @Test
    void createBrandMustIgnoreLegacyStoreId() {
        BrandSaveReqVO req = new BrandSaveReqVO();
        req.setName("  新建品牌  ");
        req.setStatus(0);
        req.setStoreId(47L);
        when(brandMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        when(brandMapper.insert(any(BrandDO.class))).thenAnswer(invocation -> {
            BrandDO brand = invocation.getArgument(0);
            assertEquals("新建品牌", brand.getName());
            assertNull(brand.getStoreId());
            brand.setId(777);
            return 1;
        });
        assertEquals(777, service.createBrand(req));
        verifyNoInteractions(storeMapper);
    }

    @Test
    void listBrandsMustNotRequireStoreId() {
        when(brandMapper.selectAllBrands()).thenReturn(Collections.singletonList(
                BrandDO.builder().id(11).name("全局品牌").status(0).build()));
        assertEquals(1, service.getBrandList().size());
        verify(brandMapper).selectAllBrands();
        verifyNoInteractions(storeMapper);
    }
}
