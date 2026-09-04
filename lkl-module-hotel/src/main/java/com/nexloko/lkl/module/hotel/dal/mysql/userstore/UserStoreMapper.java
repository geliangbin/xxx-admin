package com.nexloko.lkl.module.hotel.dal.mysql.userstore;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 用户门店授权 Mapper
 *
 * 关闭多租户后：
 * 1. 查询授权不再加 tenant_id；
 * 2. 删除授权不再加 tenant_id；
 * 3. 权限判断只按 user_id + store_id。
 */
@Mapper
public interface UserStoreMapper extends BaseMapperX<UserStoreDO> {


    /**
     * 查询用户是否拥有某个门店权限。
     */
    default Long selectCountByUserIdAndStoreId(Long userId, Long storeId) {
        return selectCount(new LambdaQueryWrapper<UserStoreDO>()
                .eq(UserStoreDO::getUserId, userId)
                .eq(UserStoreDO::getStoreId, storeId)
                .eq(UserStoreDO::getDeleted, false));
    }

    /**
     * 根据用户 ID 查询已授权门店 ID
     *
     * 注意：
     * 关闭多租户后，不再追加 tenant_id 条件。
     */
    default List<Long> selectStoreIdsByUserId(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }

        List<UserStoreDO> list = selectList(new LambdaQueryWrapper<UserStoreDO>()
                .eq(UserStoreDO::getUserId, userId)
                .eq(UserStoreDO::getDeleted, false)
                .orderByAsc(UserStoreDO::getId));

        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        return list.stream()
                .map(UserStoreDO::getStoreId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 根据门店 ID 查询已授权的用户 ID 列表
     */
    default List<Long> selectUserIdsByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        List<UserStoreDO> list = selectList(new LambdaQueryWrapper<UserStoreDO>()
                .eq(UserStoreDO::getStoreId, storeId)
                .eq(UserStoreDO::getDeleted, false)
                .orderByAsc(UserStoreDO::getId));

        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        return list.stream()
                .map(UserStoreDO::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

        /**
     * 根据多个门店 ID 查询已授权的用户 ID 列表
     *
     * 用于管理员查看员工列表时，按其授权的所有门店过滤用户。
     */
    default List<Long> selectUserIdsByStoreIds(Collection<Long> storeIds) {
        if (storeIds == null || storeIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<UserStoreDO> list = selectList(new LambdaQueryWrapper<UserStoreDO>()
                .in(UserStoreDO::getStoreId, storeIds)
                .eq(UserStoreDO::getDeleted, false)
                .orderByAsc(UserStoreDO::getId));

        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        return list.stream()
                .map(UserStoreDO::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    /**
     * 判断用户是否拥有某个门店权限
     *
     * 注意：
     * 关闭多租户后，不再追加 tenant_id 条件。
     */
    default boolean existsByUserIdAndStoreId(Long userId, Long storeId) {
        if (userId == null || storeId == null) {
            return false;
        }

        Long count = selectCount(new LambdaQueryWrapper<UserStoreDO>()
                .eq(UserStoreDO::getUserId, userId)
                .eq(UserStoreDO::getStoreId, storeId)
                .eq(UserStoreDO::getDeleted, false));

        return count != null && count > 0;
    }

    /**
     * 物理删除指定用户旧授权
     *
     * 为什么用物理删除？
     * 1. 授权表属于关系表；
     * 2. 用户重新授权时，先删旧授权，再插新授权；
     * 3. 如果逻辑删除，容易和唯一索引冲突；
     * 4. 所以这里继续使用物理删除。
     *
     * 关闭多租户后：
     * 原来按 tenant_id + user_id 删除；
     * 现在直接按 user_id 删除。
     */
    @Delete("DELETE FROM system_user_store WHERE user_id = #{userId}")
    void deletePhysicalByUserId(@Param("userId") Long userId);

    /**
     * 物理删除指定门店的所有用户授权。
     *
     * 使用场景：
     * 1. 删除门店时，需要同步清理 system_user_store 的门店授权关系；
     * 2. 避免后续用户仍然拿到已经删除的门店 ID；
     * 3. 授权关系表本身是中间表，删除门店后对应授权关系没有保留价值。
     */
    default void deletePhysicalByStoreIds(Collection<Long> storeIds) {
        if (storeIds == null || storeIds.isEmpty()) {
            return;
        }
        delete(new LambdaQueryWrapper<UserStoreDO>()
                .in(UserStoreDO::getStoreId, storeIds));
    }

    /**
     * 插入用户门店授权记录
     *
     * @param userId 用户ID
     * @param storeId 门店ID
     * @param tenantId 租户ID
     */
    default void insertUserStore(Long userId, Long storeId, Long tenantId) {
        UserStoreDO userStore = new UserStoreDO();
        userStore.setUserId(userId);
        userStore.setStoreId(storeId);
        userStore.setTenantId(tenantId);
        userStore.setDeleted(false);
        insert(userStore);
    }

}