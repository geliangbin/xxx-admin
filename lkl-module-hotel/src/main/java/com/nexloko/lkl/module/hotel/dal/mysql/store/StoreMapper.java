package com.nexloko.lkl.module.hotel.dal.mysql.store;

import java.util.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.*;

/**
 * 门店 Mapper
 *
 * @author 耐克斯
 */
@Mapper
public interface StoreMapper extends BaseMapperX<StoreDO> {


    /**
     * 根据门店 ID 查询未删除门店。
     *
     * 关闭多租户后：
     * 只按 id + deleted 查询。
     */
    default StoreDO selectByIdAndDeletedFalse(Long storeId) {
        return selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getId, storeId)
                .eq(StoreDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 查询系统内最新门店。
     *
     * 超级管理员没有传 storeId 时使用。
     */
    default StoreDO selectLatest() {
        return selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getDeleted, false)
                .orderByDesc(StoreDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * 从指定门店 ID 集合里查询最新门店。
     *
     * 普通员工没有传 storeId 时使用。
     */
    default StoreDO selectLatestByIds(List<Long> storeIds) {
        if (storeIds == null || storeIds.isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<StoreDO>()
                .in(StoreDO::getId, storeIds)
                .eq(StoreDO::getDeleted, false)
                .orderByDesc(StoreDO::getId)
                .last("LIMIT 1"));
    }



    /**
     * 根据门店 ID 查询门店
     *
     * 这里 storeId 就是 h_store.id。
     */
    default StoreDO selectByIdAndStoreId(Long storeId) {
        if (storeId == null) {
            return null;
        }

        return selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getId, storeId)
                .eq(StoreDO::getDeleted, false)
                .last("LIMIT 1"));
    }


    default PageResult<StoreDO> selectPage(StorePageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<StoreDO>()
                .eqIfPresent(StoreDO::getGroupId, reqVO.getGroupId())
                .eqIfPresent(StoreDO::getBrandId, reqVO.getBrandId())
                .likeIfPresent(StoreDO::getName, reqVO.getName())
                .eqIfPresent(StoreDO::getCode, reqVO.getCode())
                .eqIfPresent(StoreDO::getAddress, reqVO.getAddress())
                .eqIfPresent(StoreDO::getProvince, reqVO.getProvince())
                .eqIfPresent(StoreDO::getEmail, reqVO.getEmail())
                .eqIfPresent(StoreDO::getCity, reqVO.getCity())
                .eqIfPresent(StoreDO::getStarLevel, reqVO.getStarLevel())
                .eqIfPresent(StoreDO::getHotelType, reqVO.getHotelType())
                .eqIfPresent(StoreDO::getRoomCount, reqVO.getRoomCount())
                .betweenIfPresent(StoreDO::getOpenDate, reqVO.getOpenDate())
                .eqIfPresent(StoreDO::getStatus, reqVO.getStatus())
                .eqIfPresent(StoreDO::getLongitude, reqVO.getLongitude())
                .eqIfPresent(StoreDO::getLatitude, reqVO.getLatitude())
                .eqIfPresent(StoreDO::getLogoUrl, reqVO.getLogoUrl())
                .eqIfPresent(StoreDO::getContactPhone, reqVO.getContactPhone())
                .eqIfPresent(StoreDO::getContactPerson, reqVO.getContactPerson())
                .eqIfPresent(StoreDO::getCustomerPhone, reqVO.getCustomerPhone())
                .eqIfPresent(StoreDO::getDescription, reqVO.getDescription())
                .likeIfPresent(StoreDO::getWifiName, reqVO.getWifiName())
                .eqIfPresent(StoreDO::getWifiPWD, reqVO.getWifiPWD())
                .eqIfPresent(StoreDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(StoreDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(StoreDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(StoreDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(StoreDO::getRemark, reqVO.getRemark())
                .eqIfPresent(StoreDO::getIsEntranceGuard, reqVO.getIsEntranceGuard())
                .eqIfPresent(StoreDO::getIsElevator, reqVO.getIsElevator())
                .eqIfPresent(StoreDO::getIsFitness, reqVO.getIsFitness())
                .eqIfPresent(StoreDO::getIsLaundry, reqVO.getIsLaundry())
                .eqIfPresent(StoreDO::getCardSector, reqVO.getCardSector())
                .eqIfPresent(StoreDO::getCardSectorPwd, reqVO.getCardSectorPwd())
                .eqIfPresent(StoreDO::getBaseIdGeneral, reqVO.getBaseIdGeneral())
                .eqIfPresent(StoreDO::getBaseIdCustomer, reqVO.getBaseIdCustomer())
                .eqIfPresent(StoreDO::getBaseIdFloor, reqVO.getBaseIdFloor())
                .eqIfPresent(StoreDO::getBaseIdBuild, reqVO.getBaseIdBuild())
                .eqIfPresent(StoreDO::getProvinceCode, reqVO.getProvinceCode())
                .likeIfPresent(StoreDO::getProvinceName, reqVO.getProvinceName())
                .eqIfPresent(StoreDO::getCityCode, reqVO.getCityCode())
                .likeIfPresent(StoreDO::getCityName, reqVO.getCityName())
                .eqIfPresent(StoreDO::getDistrictCode, reqVO.getDistrictCode())
                .likeIfPresent(StoreDO::getDistrictName, reqVO.getDistrictName())
                .likeIfPresent(StoreDO::getFullAddress, reqVO.getFullAddress())
                .orderByDesc(StoreDO::getId));
    }

    default PageResult<StoreDO> selectPage(StorePageReqVO reqVO, Collection<Long> visibleStoreIds) {
        LambdaQueryWrapperX<StoreDO> queryWrapper = new LambdaQueryWrapperX<StoreDO>()
                .eqIfPresent(StoreDO::getGroupId, reqVO.getGroupId())
                .eqIfPresent(StoreDO::getBrandId, reqVO.getBrandId())
                .likeIfPresent(StoreDO::getName, reqVO.getName())
                .eqIfPresent(StoreDO::getCode, reqVO.getCode())
                .eqIfPresent(StoreDO::getAddress, reqVO.getAddress())
                .eqIfPresent(StoreDO::getProvince, reqVO.getProvince())
                .eqIfPresent(StoreDO::getEmail, reqVO.getEmail())
                .eqIfPresent(StoreDO::getCity, reqVO.getCity())
                .eqIfPresent(StoreDO::getStarLevel, reqVO.getStarLevel())
                .eqIfPresent(StoreDO::getHotelType, reqVO.getHotelType())
                .eqIfPresent(StoreDO::getRoomCount, reqVO.getRoomCount())
                .betweenIfPresent(StoreDO::getOpenDate, reqVO.getOpenDate())
                .eqIfPresent(StoreDO::getStatus, reqVO.getStatus())
                .eqIfPresent(StoreDO::getLongitude, reqVO.getLongitude())
                .eqIfPresent(StoreDO::getLatitude, reqVO.getLatitude())
                .eqIfPresent(StoreDO::getLogoUrl, reqVO.getLogoUrl())
                .eqIfPresent(StoreDO::getContactPhone, reqVO.getContactPhone())
                .eqIfPresent(StoreDO::getContactPerson, reqVO.getContactPerson())
                .eqIfPresent(StoreDO::getCustomerPhone, reqVO.getCustomerPhone())
                .eqIfPresent(StoreDO::getDescription, reqVO.getDescription())
                .likeIfPresent(StoreDO::getWifiName, reqVO.getWifiName())
                .eqIfPresent(StoreDO::getWifiPWD, reqVO.getWifiPWD())
                .eqIfPresent(StoreDO::getDelFlag, reqVO.getDelFlag())
                .eqIfPresent(StoreDO::getCreateBy, reqVO.getCreateBy())
                .betweenIfPresent(StoreDO::getCreateTime, reqVO.getCreateTime())
                .eqIfPresent(StoreDO::getUpdateBy, reqVO.getUpdateBy())
                .eqIfPresent(StoreDO::getRemark, reqVO.getRemark())
                .eqIfPresent(StoreDO::getIsEntranceGuard, reqVO.getIsEntranceGuard())
                .eqIfPresent(StoreDO::getIsElevator, reqVO.getIsElevator())
                .eqIfPresent(StoreDO::getIsFitness, reqVO.getIsFitness())
                .eqIfPresent(StoreDO::getIsLaundry, reqVO.getIsLaundry())
                .eqIfPresent(StoreDO::getCardSector, reqVO.getCardSector())
                .eqIfPresent(StoreDO::getCardSectorPwd, reqVO.getCardSectorPwd())
                .eqIfPresent(StoreDO::getBaseIdGeneral, reqVO.getBaseIdGeneral())
                .eqIfPresent(StoreDO::getBaseIdCustomer, reqVO.getBaseIdCustomer())
                .eqIfPresent(StoreDO::getBaseIdFloor, reqVO.getBaseIdFloor())
                .eqIfPresent(StoreDO::getBaseIdBuild, reqVO.getBaseIdBuild())
                .eqIfPresent(StoreDO::getProvinceCode, reqVO.getProvinceCode())
                .likeIfPresent(StoreDO::getProvinceName, reqVO.getProvinceName())
                .eqIfPresent(StoreDO::getCityCode, reqVO.getCityCode())
                .likeIfPresent(StoreDO::getCityName, reqVO.getCityName())
                .eqIfPresent(StoreDO::getDistrictCode, reqVO.getDistrictCode())
                .likeIfPresent(StoreDO::getDistrictName, reqVO.getDistrictName())
                .likeIfPresent(StoreDO::getFullAddress, reqVO.getFullAddress())
                .orderByDesc(StoreDO::getId);

        /*
         * visibleStoreIds == null：管理员，不限制门店
         * visibleStoreIds 非空：普通员工，只查询授权门店
         *
         * 注意：
         * 空集合不要传进来。
         * Service 层已经提前返回空分页，避免 in () SQL 异常。
         */
        if (visibleStoreIds != null) {
            queryWrapper.in(StoreDO::getId, visibleStoreIds);
        }

        return selectPage(reqVO, queryWrapper);
    }


    /**
     * 查询当前租户 + 指定门店ID集合中的最新门店。
     *
     * 用于普通员工没有传 storeId 时，默认取自己授权范围内最新的一家门店。
     *
     * @param tenantId 租户ID
     * @param storeIds 授权门店ID集合
     * @return 门店信息
     */
    default StoreDO selectLatestByTenantIdAndIds(Long tenantId, Collection<Long> storeIds) {
        if (tenantId == null || storeIds == null || storeIds.isEmpty()) {
            return null;
        }

        return selectOne(new LambdaQueryWrapperX<StoreDO>()
                .eq(StoreDO::getTenantId, tenantId)
                .eq(StoreDO::getDeleted, false)
                .in(StoreDO::getId, storeIds)
                .orderByDesc(StoreDO::getCreateTime)
                .orderByDesc(StoreDO::getId)
                .last("LIMIT 1"));
    }


    /**
     * 查询有效门店
     *
     * 说明：
     * 1. 只需要根据 id 查询即可
     * 2. deleted = 0 会由 MyBatis-Plus 逻辑删除插件自动追加
     * 3. tenant_id = 当前租户 也会由多租户插件自动追加
     */
    default StoreDO selectValidStoreById(Long storeId) {
        return selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getId, storeId)
                .last("LIMIT 1"));
    }

    /**
     * 查询当前物业最新的一条门店信息
     *
     * 规则：
     * 1. 按 tenant_id 查询
     * 2. 只查未删除数据
     * 3. 按 createTime 倒序
     * 4. createTime 相同时按 id 倒序
     * 5. 只取一条
     *
     * @param tenantId 物业编号
     * @return 门店信息
     */
    default StoreDO selectLatestByTenantId(Long tenantId) {
        return selectOne(new LambdaQueryWrapperX<StoreDO>()
                .eq(StoreDO::getTenantId, tenantId)
                .eq(StoreDO::getDeleted, false)
                .orderByDesc(StoreDO::getCreateTime)
                .orderByDesc(StoreDO::getId)
                .last("LIMIT 1"));
    }


    default int updateBaseIdGeneral(Long storeId, String baseIdGeneral) {
        return update(null, new LambdaUpdateWrapper<StoreDO>()
                .set(StoreDO::getBaseIdGeneral, baseIdGeneral)
                .eq(StoreDO::getId, storeId));
    }


    default int updateBaseIdFloor(Long storeId, String baseIdFloor) {
        return update(null, new LambdaUpdateWrapper<StoreDO>()
                .set(StoreDO::getBaseIdFloor, baseIdFloor)
                .eq(StoreDO::getId, storeId));
    }

    default int updateBaseIdBuild(Long storeId, String baseIdBuild) {
        return update(null, new LambdaUpdateWrapper<StoreDO>()
                .set(StoreDO::getBaseIdBuild, baseIdBuild)
                .eq(StoreDO::getId, storeId));
    }

    /**
     * 更新客户卡 baseId
     */
    default int updateBaseIdCustomer(Long storeId, String baseIdCustomer) {
        return update(null, new LambdaUpdateWrapper<StoreDO>()
                .set(StoreDO::getBaseIdCustomer, baseIdCustomer)
                .eq(StoreDO::getId, storeId));
    }

    /**
     * 根据门店ID和租户ID查询门店
     *
     * 作用：
     * 1. 防止用户传其它租户的 storeId 越权查询
     * 2. 只查询未删除门店
     *
     * @param storeId 门店ID
     * @param tenantId 租户ID
     * @return 门店信息
     */
    default StoreDO selectByIdAndTenantId(Long storeId, Long tenantId) {
        return selectOne(new LambdaQueryWrapperX<StoreDO>()
                .eq(StoreDO::getId, storeId)
                .eq(StoreDO::getTenantId, tenantId)
                .eq(StoreDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 查询当前租户下所有门店。
     *
     * 多租户过滤通常由租户插件自动追加 tenant_id 条件。
     */
    default List<StoreDO> selectSimpleList() {
        return selectList(new LambdaQueryWrapper<StoreDO>()
                .orderByDesc(StoreDO::getId));
    }

    /**
     * 根据门店 ID 集合查询门店。
     */
    default List<StoreDO> selectListByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapper<StoreDO>()
                .in(StoreDO::getId, ids)
                .orderByDesc(StoreDO::getId));
    }

    /**
     * 统计一批门店 ID 是否都存在。
     */
    default Long selectCountByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }

        return selectCount(new LambdaQueryWrapper<StoreDO>()
                .in(StoreDO::getId, ids));
    }



    /**
     * 根据门店 ID 集合查询门店数量
     *
     * 用于授权时校验门店是否存在。
     */
    default Long selectCountByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }

        return selectCount(new LambdaQueryWrapper<StoreDO>()
                .in(StoreDO::getId, ids)
                .eq(StoreDO::getDeleted, false));
    }

    /**
     * 根据门店 ID 集合查询门店列表
     *
     * 顶部 StoreVisit 下拉框普通员工使用。
     */
    default List<StoreDO> selectListByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        return selectList(new LambdaQueryWrapper<StoreDO>()
                .in(StoreDO::getId, ids)
                .eq(StoreDO::getDeleted, false));
    }

}