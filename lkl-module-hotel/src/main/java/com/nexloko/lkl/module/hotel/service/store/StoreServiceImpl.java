package com.nexloko.lkl.module.hotel.service.store;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreBasicInfoRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StorePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 门店 Service 实现类
 *
 * 关闭多租户后的核心规则：
 *
 * 1. 不再从 TenantContextHolder 获取 tenantId；
 * 2. 不再根据 tenantId 查询 h_store；
 * 3. 超级管理员可以访问全部门店；
 * 4. 普通员工只能访问 system_user_store 授权的门店；
 * 5. 所有门店判断都以 h_store.id 为准；
 * 6. system_user_store.id 不能当成 storeId 使用。
 */
@Slf4j
@Service
@Validated
public class StoreServiceImpl implements StoreService {

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private UserStoreMapper userStoreMapper;

    /**
     * 平台超级管理员用户 ID 列表。
     *
     * 配置示例：
     *
     * hotel:
     *   platform-admin-user-ids: 1,156
     *
     * 注意：
     * 关闭多租户后，不再通过 tenant.contact_user_id 判断管理员。
     * 这里直接通过用户 ID 判断平台超级管理员。
     */
    @Value("${hotel.platform-admin-user-ids:1}")
    private String platformAdminUserIds;

    @Override
    public Long createStore(StoreSaveReqVO createReqVO) {
        validateStoreNameUnique(createReqVO.getName(), null);

        buildStoreAddress(createReqVO);

        StoreDO store = BeanUtils.toBean(createReqVO, StoreDO.class);

        //随机生成店标识
        store.setCode(LockUtil2.getStoreId());

        int insertCount = storeMapper.insert(store);
        if (insertCount <= 0 || store.getId() == null) {
            throw exception(STORE_CREATE_FAILED);
        }

        return store.getId();
    }

    @Override
    public void updateStore(StoreSaveReqVO updateReqVO) {
        validateStoreExists(updateReqVO.getId());

        validateStoreNameUnique(updateReqVO.getName(), updateReqVO.getId());

        buildStoreAddress(updateReqVO);

        StoreDO updateObj = BeanUtils.toBean(updateReqVO, StoreDO.class);

        int updateCount = storeMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(STORE_UPDATE_FAILED);
        }
    }

    @Override
    public void deleteStore(Long id) {
        StoreDO store = validateStoreExists(id);

        validateStoreNotRelatedBuild(id, store.getName());

        int deleteCount = storeMapper.deleteById(id);
        if (deleteCount <= 0) {
            throw exception(STORE_DELETE_FAILED);
        }
    }

    @Override
    public void deleteStoreListByIds(List<Long> ids) {
        if (CollUtil.isEmpty(ids)) {
            return;
        }

        validateStoreListNotRelatedBuild(ids);

        int deleteCount = storeMapper.deleteByIds(ids);
        if (deleteCount <= 0) {
            throw exception(STORE_BATCH_DELETE_FAILED);
        }
    }

    @Override
    public StoreDO getStore(Long id) {
        validateCurrentUserCanAccessStore(id);
        return validateStoreExists(id);
    }

    @Override
    public PageResult<StoreDO> getStorePage(StorePageReqVO pageReqVO) {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        /*
         * visibleStoreIds == null：
         * 平台超级管理员，不追加门店 ID 限制。
         *
         * visibleStoreIds 为空集合：
         * 普通员工没有任何门店授权，直接返回空分页。
         *
         * visibleStoreIds 非空：
         * 普通员工只能查询授权门店。
         */
        if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
            log.info("[getStorePage][当前用户没有任何授权门店，返回空分页][userId={}]",
                    SecurityFrameworkUtils.getLoginUserId());
            return new PageResult<>(Collections.emptyList(), 0L);
        }

        return storeMapper.selectPage(pageReqVO, visibleStoreIds);
    }

    @Override
    public List<StoreDO> getStoreList() {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
            log.info("[getStoreList][当前用户没有任何授权门店，返回空列表][userId={}]",
                    SecurityFrameworkUtils.getLoginUserId());
            return Collections.emptyList();
        }

        if (visibleStoreIds == null) {
            return storeMapper.selectList(
                    new LambdaQueryWrapper<StoreDO>()
                            .orderByDesc(StoreDO::getId)
            );
        }

        return storeMapper.selectList(
                new LambdaQueryWrapper<StoreDO>()
                        .in(StoreDO::getId, visibleStoreIds)
                        .orderByDesc(StoreDO::getId)
        );
    }

    @Override
    public StoreBasicInfoRespVO getStoreBasicInfo(Long storeId) {
        StoreDO store;

        /*
         * 情况一：
         * 前端传了 storeId。
         *
         * 关闭多租户后：
         * 1. 先校验门店是否存在；
         * 2. 再校验当前登录用户是否有权限访问该门店；
         * 3. 不再使用 tenantId。
         */
        if (storeId != null) {
            validateCurrentUserCanAccessStore(storeId);
            store = storeMapper.selectByIdAndDeletedFalse(storeId);
        } else {
            /*
             * 情况二：
             * 前端没有传 storeId。
             *
             * 平台超级管理员：
             * 取系统最新门店。
             *
             * 普通员工：
             * 取自己授权门店里最新的一条。
             */
            List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

            if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
                throw exception(STORE_NOT_EXISTS);
            }

            if (visibleStoreIds == null) {
                store = storeMapper.selectLatest();
            } else {
                store = storeMapper.selectLatestByIds(visibleStoreIds);
            }
        }

        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        return buildStoreBasicInfoRespVO(store);
    }

    @Override
    public List<Long> getCurrentUserVisibleStoreIds() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        log.info("[getCurrentUserVisibleStoreIds][开始获取当前用户可见门店][userId={}]", userId);

        if (userId == null) {
            log.warn("[getCurrentUserVisibleStoreIds][当前登录用户ID为空]");
            return Collections.emptyList();
        }

        /*
         * 平台超级管理员：
         * 返回 null 表示不追加 store_id IN 条件。
         */
        if (isPlatformAdmin(userId)) {
            log.info("[getCurrentUserVisibleStoreIds][当前用户是平台超级管理员，可访问全部门店][userId={}]", userId);
            return null;
        }

        /*
         * 普通员工：
         * 只查询 system_user_store 授权表。
         *
         * 注意：
         * 这里不再拼 tenant_id。
         */
        List<Long> storeIds = userStoreMapper.selectStoreIdsByUserId(userId);

        if (CollUtil.isEmpty(storeIds)) {
            log.warn("[getCurrentUserVisibleStoreIds][普通员工没有授权门店][userId={}]", userId);
            return Collections.emptyList();
        }

        log.info("[getCurrentUserVisibleStoreIds][普通员工授权门店ID][userId={}, storeIds={}]",
                userId, storeIds);

        return storeIds;
    }

    @Override
    public List<StoreSimpleRespVO> getVisitStoreSimpleList() {
        /*
         * 这个方法如果旧页面还在调用，也要保持可用。
         *
         * 关闭多租户后：
         * 直接复用 getStoreList() 的权限逻辑：
         *
         * 1. 平台超级管理员：全部门店；
         * 2. 普通员工：授权门店；
         * 3. 无授权：空列表。
         */
        List<StoreDO> stores = getStoreList();

        log.info("[getVisitStoreSimpleList][最终返回门店][userId={}, storeSize={}]",
                SecurityFrameworkUtils.getLoginUserId(),
                stores == null ? 0 : stores.size());

        if (CollUtil.isEmpty(stores)) {
            return Collections.emptyList();
        }

        return stores.stream()
                .map(this::convertToSimpleRespVO)
                .collect(Collectors.toList());
    }

    /**
     * 校验门店是否存在。
     */
    private StoreDO validateStoreExists(Long id) {
        if (id == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        StoreDO storeDO = storeMapper.selectByIdAndDeletedFalse(id);
        if (storeDO == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        return storeDO;
    }

    /**
     * 校验当前登录用户是否可以访问指定门店。
     *
     * 关闭多租户后：
     * 1. 先判断 h_store 是否存在；
     * 2. 平台超级管理员直接放行；
     * 3. 普通员工必须在 system_user_store 有 user_id + store_id 授权关系。
     */
    public void validateCurrentUserCanAccessStore(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        if (loginUserId == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        if (isPlatformAdmin(loginUserId)) {
            return;
        }

        Long count = userStoreMapper.selectCountByUserIdAndStoreId(loginUserId, storeId);

        if (count == null || count <= 0) {
            log.warn("[validateCurrentUserCanAccessStore][当前用户没有该门店访问权限][userId={}, storeId={}]",
                    loginUserId, storeId);
            throw exception(STORE_NOT_EXISTS);
        }
    }

    /**
     * 判断当前用户是否平台超级管理员。
     *
     * 配置方式：
     *
     * hotel:
     *   platform-admin-user-ids: 1,156
     */
    private boolean isPlatformAdmin(Long userId) {
        if (userId == null) {
            return false;
        }

        if (StrUtil.isBlank(platformAdminUserIds)) {
            return false;
        }

        List<String> idStrList = StrUtil.split(platformAdminUserIds, ",");

        for (String idStr : idStrList) {
            String trimmed = StrUtil.trim(idStr);

            if (StrUtil.isBlank(trimmed)) {
                continue;
            }

            try {
                Long adminUserId = Long.valueOf(trimmed);

                if (Objects.equals(adminUserId, userId)) {
                    return true;
                }
            } catch (NumberFormatException ex) {
                log.warn("[isPlatformAdmin][平台管理员ID配置不合法][value={}]", trimmed);
            }
        }

        return false;
    }

    /**
     * 校验门店名称是否唯一。
     *
     * 关闭多租户后：
     * 门店名称按全局唯一处理。
     */
    private void validateStoreNameUnique(String name, Long excludeId) {
        if (StrUtil.isBlank(name)) {
            return;
        }

        StoreDO storeDO = storeMapper.selectOne(
                Wrappers.<StoreDO>lambdaQuery()
                        .eq(StoreDO::getName, name.trim())
                        .ne(excludeId != null, StoreDO::getId, excludeId)
                        .last("LIMIT 1")
        );

        if (storeDO != null) {
            throw exception(
                    STORE_NAME_EXISTS.getCode(),
                    "门店名称【" + name + "】已存在，请勿重复添加"
            );
        }
    }

    /**
     * 校验门店是否已绑定楼栋。
     */
    private void validateStoreNotRelatedBuild(Long storeId, String storeName) {
        Long count = buildMapper.selectCount(
                Wrappers.<BuildDO>lambdaQuery()
                        .eq(BuildDO::getStoreId, storeId)
        );

        if (count != null && count > 0) {
            throw exception(
                    STORE_HAS_RELATED_BUILD.getCode(),
                    "门店【" + storeName + "】下已绑定 " + count + " 个楼栋，不能删除，请先解除楼栋关联后再删除"
            );
        }
    }

    /**
     * 批量删除前校验门店是否已绑定楼栋。
     */
    private void validateStoreListNotRelatedBuild(List<Long> storeIds) {
        if (CollUtil.isEmpty(storeIds)) {
            return;
        }

        List<BuildDO> relatedBuildList = buildMapper.selectList(
                Wrappers.<BuildDO>lambdaQuery()
                        .select(BuildDO::getStoreId)
                        .in(BuildDO::getStoreId, storeIds)
        );

        if (CollUtil.isEmpty(relatedBuildList)) {
            return;
        }

        Set<Long> relatedStoreIds = relatedBuildList.stream()
                .map(BuildDO::getStoreId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (CollUtil.isEmpty(relatedStoreIds)) {
            return;
        }

        List<StoreDO> storeList = storeMapper.selectBatchIds(relatedStoreIds);

        Map<Long, String> storeNameMap = storeList.stream()
                .collect(Collectors.toMap(StoreDO::getId, StoreDO::getName, (a, b) -> a));

        String storeNames = relatedStoreIds.stream()
                .map(id -> storeNameMap.getOrDefault(id, String.valueOf(id)))
                .collect(Collectors.joining("、"));

        throw exception(
                STORE_HAS_RELATED_BUILD.getCode(),
                "门店【" + storeNames + "】已绑定楼栋，不能删除，请先解除楼栋关联后再删除"
        );
    }

    /**
     * 构建门店基本信息响应。
     */
    private StoreBasicInfoRespVO buildStoreBasicInfoRespVO(StoreDO store) {
        StoreBasicInfoRespVO respVO = new StoreBasicInfoRespVO();

        respVO.setId(store.getId());
        respVO.setBrandId(store.getBrandId());
        respVO.setName(store.getName());
        respVO.setCode(store.getCode());
        respVO.setAddress(store.getAddress());
        respVO.setProvince(store.getProvince());
        respVO.setCity(store.getCity());
        respVO.setEmail(store.getEmail());
        respVO.setStarLevel(store.getStarLevel());
        respVO.setHotelType(store.getHotelType());
        respVO.setRoomCount(store.getRoomCount());
        respVO.setOpenDate(store.getOpenDate());
        respVO.setStatus(store.getStatus());

        respVO.setLogoUrl(store.getLogoUrl());
        respVO.setContactPhone(store.getContactPhone());
        respVO.setContactPerson(store.getContactPerson());
        respVO.setCustomerPhone(store.getCustomerPhone());
        respVO.setDescription(store.getDescription());
        respVO.setWifiName(store.getWifiName());
        respVO.setWifiPWD(store.getWifiPWD());
        respVO.setRemark(store.getRemark());
        respVO.setCardSector(store.getCardSector());
        respVO.setCardSectorPwd(store.getCardSectorPwd());
        respVO.setBaseIdGeneral(store.getBaseIdGeneral());
        respVO.setBaseIdCustomer(store.getBaseIdCustomer());
        respVO.setBaseIdFloor(store.getBaseIdFloor());
        respVO.setBaseIdBuild(store.getBaseIdBuild());
        respVO.setCreateTime(store.getCreateTime());
        respVO.setUpdateTime(store.getUpdateTime());
        respVO.setProvinceCode(store.getProvinceCode());
        respVO.setProvinceName(store.getProvinceName());
        respVO.setCityCode(store.getCityCode());
        respVO.setCityName(store.getCityName());
        respVO.setDistrictCode(store.getDistrictCode());
        respVO.setDistrictName(store.getDistrictName());
        respVO.setFullAddress(store.getFullAddress());

        return respVO;
    }

    /**
     * 转门店简单 VO。
     */
    private StoreSimpleRespVO convertToSimpleRespVO(StoreDO store) {
        StoreSimpleRespVO vo = new StoreSimpleRespVO();

        vo.setId(store.getId());
        vo.setName(store.getName());

        return vo;
    }

    /**
     * 构建门店地址字段。
     */
    private void buildStoreAddress(StoreSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }

        if (StrUtil.isBlank(reqVO.getProvince()) && StrUtil.isNotBlank(reqVO.getProvinceName())) {
            reqVO.setProvince(reqVO.getProvinceName());
        }

        if (StrUtil.isBlank(reqVO.getCity()) && StrUtil.isNotBlank(reqVO.getCityName())) {
            reqVO.setCity(reqVO.getCityName());
        }

        String provinceName = StrUtil.blankToDefault(reqVO.getProvinceName(), "");
        String cityName = StrUtil.blankToDefault(reqVO.getCityName(), "");
        String districtName = StrUtil.blankToDefault(reqVO.getDistrictName(), "");
        String address = StrUtil.blankToDefault(reqVO.getAddress(), "");

        String fullAddress = provinceName + cityName + districtName + address;

        if (StrUtil.isNotBlank(fullAddress)) {
            reqVO.setFullAddress(fullAddress);
        }
    }

}