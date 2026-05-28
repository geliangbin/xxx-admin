package com.nexloko.lkl.module.hotel.commont;

import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.github.yulichang.wrapper.MPJLambdaWrapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

/**
 * 门店数据权限统一处理工具
 *
 * 作用：
 * 1. 当前用户没有授权门店时，业务数据查不到。
 * 2. 当前请求传了 storeId 时，校验该 storeId 是否在授权范围内。
 * 3. 当前请求没有传 storeId 时，默认查询当前用户已授权的所有门店。
 */
@Component
public class StorePermissionHelper {

    @Resource
    private UserStoreService userStoreService;

    /**
     * 给普通 MyBatis-Plus LambdaQueryWrapper 追加门店权限。
     *
     * @param wrapper 查询条件
     * @param storeColumn 门店字段，例如 RoomDO::getStoreId
     * @param requestStoreId 请求参数中的门店ID，可以为空
     */
    public <T> void appendStoreScope(LambdaQueryWrapper<T> wrapper,
                                     SFunction<T, Long> storeColumn,
                                     Long requestStoreId) {
        Long finalRequestStoreId = getFinalRequestStoreId(requestStoreId);
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();

        appendToLambdaWrapper(wrapper, storeColumn, finalRequestStoreId, authorizedStoreIds);
    }

    /**
     * 给 MPJLambdaWrapper 追加门店权限。
     *
     * 如果你使用 mybatis-plus-join，这个方法很有用。
     */
    public <T> void appendStoreScope(MPJLambdaWrapper<T> wrapper,
                                     SFunction<T, Long> storeColumn,
                                     Long requestStoreId) {
        Long finalRequestStoreId = getFinalRequestStoreId(requestStoreId);
        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();

        appendToMPJWrapper(wrapper, storeColumn, finalRequestStoreId, authorizedStoreIds);
    }

    /**
     * 校验当前用户是否拥有某个门店权限。
     *
     * 新增、修改、删除时使用。
     */
    public boolean hasStorePermission(Long storeId) {
        if (storeId == null) {
            return false;
        }

        List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();

        if (CollUtil.isEmpty(authorizedStoreIds)) {
            return false;
        }

        return authorizedStoreIds.contains(storeId);
    }

    /**
     * 获取最终请求门店 ID。
     *
     * 优先级：
     * 1. 接口参数里的 storeId
     * 2. 请求头 X-Store-Id
     */
    private Long getFinalRequestStoreId(Long requestStoreId) {
        if (requestStoreId != null) {
            return requestStoreId;
        }
        return StoreRequestUtils.getRequestStoreId();
    }

    private <T> void appendToLambdaWrapper(LambdaQueryWrapper<T> wrapper,
                                           SFunction<T, Long> storeColumn,
                                           Long requestStoreId,
                                           List<Long> authorizedStoreIds) {
        // 没有授权任何门店，强制查不到数据
        if (CollUtil.isEmpty(authorizedStoreIds)) {
            wrapper.eq(storeColumn, -1L);
            return;
        }

        // 请求指定了门店
        if (requestStoreId != null) {
            if (authorizedStoreIds.contains(requestStoreId)) {
                wrapper.eq(storeColumn, requestStoreId);
            } else {
                // 恶意传了无权限门店，强制查不到数据
                wrapper.eq(storeColumn, -1L);
            }
            return;
        }

        // 请求没有指定门店，默认查已授权的所有门店
        wrapper.in(storeColumn, authorizedStoreIds);
    }

    private <T> void appendToMPJWrapper(MPJLambdaWrapper<T> wrapper,
                                        SFunction<T, Long> storeColumn,
                                        Long requestStoreId,
                                        List<Long> authorizedStoreIds) {
        // 没有授权任何门店，强制查不到数据
        if (CollUtil.isEmpty(authorizedStoreIds)) {
            wrapper.eq(storeColumn, -1L);
            return;
        }

        // 请求指定了门店
        if (requestStoreId != null) {
            if (authorizedStoreIds.contains(requestStoreId)) {
                wrapper.eq(storeColumn, requestStoreId);
            } else {
                wrapper.eq(storeColumn, -1L);
            }
            return;
        }

        // 请求没有指定门店，默认查已授权的所有门店
        wrapper.in(storeColumn, authorizedStoreIds);
    }

}