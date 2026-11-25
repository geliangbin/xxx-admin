package com.nexloko.lkl.module.hotel.service.app.store;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo.IotProductRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.storeproduct.StoreProductMapper;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotProductManagementService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 小程序门店 Service 实现
*/
@Slf4j
@Service
public class AppStoreServiceImpl implements AppStoreService {

    @Resource
    private StoreMapper storeMapper;

    /**
     * 统一复用后台端的用户门店权限判断，避免后台、App/小程序各自维护一套
     * “平台管理员”识别规则。
     */
    @Resource
    private UserStoreService userStoreService;

    @Resource
    private StoreProductMapper storeProductMapper;

    @Resource
    private IotProductManagementService iotProductManagementService;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;


    @Override
    public List<StoreDO> getStoreList(String name) {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        if (CollUtil.isEmpty(visibleStoreIds)) {
            log.info("[getStoreList][当前用户没有任何授权门店，返回空列表][userId={}]",
                    SecurityFrameworkUtils.getLoginUserId());
            return Collections.emptyList();
        }

        LambdaQueryWrapper<StoreDO> queryWrapper = new LambdaQueryWrapper<>();

        // 名称模糊搜索
        if (StrUtil.isNotBlank(name)) {
            queryWrapper.like(StoreDO::getName, name);
        }

        // 根据可见门店过滤
        queryWrapper.in(StoreDO::getId, visibleStoreIds);

        queryWrapper.orderByDesc(StoreDO::getId);

        return storeMapper.selectList(queryWrapper);
    }

    @Override
    public List<IotProductRespVO> getStoreProducts(Long storeId, Long roomId) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        // app 端门店级数据权限：当前用户必须被授权访问该门店
        if (!userStoreService.hasStorePermission(storeId)) {
            log.warn("[getStoreProducts][用户无权访问该门店][userId={}, storeId={}]",
                    SecurityFrameworkUtils.getLoginUserId(), storeId);
            return Collections.emptyList();
        }
        // 查门店已分配的产品 ID，再取其中启用的产品详情
        List<Long> productIds = storeProductMapper.selectProductIdsByStoreId(storeId);
        if (CollUtil.isEmpty(productIds)) {
            return Collections.emptyList();
        }
        List<IotProductRespVO> products = iotProductManagementService.listEnabledByIds(productIds);
        if (roomId != null && products != null && !products.isEmpty()) {
            fillBoundMac(storeId, roomId, products);
        }
        return products;
    }

    /**
     * 按房间当前有效绑定记录给产品回填 MAC。
     * 同一型号可能有多条绑定（如多个网关），只取排序最靠前的一条；
     * 优先按 modelId 精确匹配，历史绑定没有 modelId 时按 deviceType 兜底。
     */
    private void fillBoundMac(Long storeId, Long roomId, List<IotProductRespVO> products) {
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
        if (CollUtil.isEmpty(binds)) {
            return;
        }
        Map<Long, String> macByModelId = new HashMap<>();
        Map<Integer, String> macByDeviceType = new HashMap<>();
        for (RoomDeviceBindDO bind : binds) {
            String mac = normalizeBoundMac(bind.getDeviceMac());
            if (StrUtil.isBlank(mac)) {
                continue;
            }
            if (bind.getModelId() != null && !macByModelId.containsKey(bind.getModelId())) {
                macByModelId.put(bind.getModelId(), mac);
            }
            if (bind.getDeviceType() != null && !macByDeviceType.containsKey(bind.getDeviceType())) {
                macByDeviceType.put(bind.getDeviceType(), mac);
            }
        }
        for (IotProductRespVO product : products) {
            String mac = product.getModelId() == null ? null : macByModelId.get(product.getModelId());
            if (StrUtil.isBlank(mac) && product.getBusinessDeviceType() != null) {
                mac = macByDeviceType.get(product.getBusinessDeviceType());
            }
            if (StrUtil.isNotBlank(mac)) {
                product.setBoundMac(mac);
            }
        }
    }

    private String normalizeBoundMac(String mac) {
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    public List<Long> getCurrentUserVisibleStoreIds() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        log.info("[getCurrentUserVisibleStoreIds][开始获取当前用户可见门店][userId={}]", userId);

        if (userId == null) {
            log.warn("[getCurrentUserVisibleStoreIds][当前登录用户ID为空]");
            return Collections.emptyList();
        }

        // Effective IDs include all existing stores only for an enabled super administrator.
        // A null/empty scope never represents global visibility.
        List<Long> storeIds = userStoreService.getLoginAuthorizedStoreIds();
        return CollUtil.isEmpty(storeIds) ? Collections.emptyList() : storeIds;
    }
}
