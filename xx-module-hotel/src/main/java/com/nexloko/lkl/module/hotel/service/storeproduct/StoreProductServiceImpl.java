package com.nexloko.lkl.module.hotel.service.storeproduct;

import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotProductDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.storeproduct.StoreProductDO;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotProductMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.storeproduct.StoreProductMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_NOT_EXISTS;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.VERSION_PRODUCT_INVALID;

/**
 * 门店-可分配硬件产品 Service 实现
 */
@Service
@Slf4j
public class StoreProductServiceImpl implements StoreProductService {

    @Resource
    private StoreProductMapper storeProductMapper;

    @Resource
    private StoreService storeService;

    @Resource
    private IotProductMapper iotProductMapper;

    @Override
    public List<Long> getAssignedProductIds(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        // 校验门店存在与当前用户可访问（无权访问会在此抛出异常）
        storeService.getStore(storeId);
        return storeProductMapper.selectProductIdsByStoreId(storeId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void assign(Long storeId, List<Long> productIds) {
        // 1. 校验门店存在与当前用户可访问
        storeService.getStore(storeId);

        // 2. 去重 + 校验产品是否存在且启用
        Set<Long> distinctIds = new LinkedHashSet<>();
        if (productIds != null) {
            for (Long productId : productIds) {
                if (productId != null) {
                    distinctIds.add(productId);
                }
            }
        }
        if (!distinctIds.isEmpty()) {
            List<IotProductDO> products = iotProductMapper.selectBatchIds(distinctIds);
            if (products == null || products.size() != distinctIds.size()) {
                throw exception(VERSION_PRODUCT_INVALID);
            }
            for (IotProductDO product : products) {
                if (product.getStatus() == null || product.getStatus() != 1) {
                    throw exception(VERSION_PRODUCT_INVALID);
                }
            }
        }

        // 3. 全量替换：先物理删除旧关系，再插入新关系
        storeProductMapper.deletePhysicalByStoreId(storeId);
        List<StoreProductDO> toInsert = new ArrayList<>();
        for (Long productId : distinctIds) {
            StoreProductDO rel = new StoreProductDO();
            rel.setStoreId(storeId);
            rel.setProductId(productId);
            rel.setDeleted(false);
            toInsert.add(rel);
        }
        if (!toInsert.isEmpty()) {
            storeProductMapper.insertBatch(toInsert);
        }

        log.info("[assign][门店硬件分配已保存, storeId={}, productIds={}]", storeId, distinctIds);
    }

}
