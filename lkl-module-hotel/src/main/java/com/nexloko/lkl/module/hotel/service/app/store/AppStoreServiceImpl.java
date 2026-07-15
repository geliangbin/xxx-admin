package com.nexloko.lkl.module.hotel.service.app.store;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.List;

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


    @Override
    public List<StoreDO> getStoreList(String name) {
        List<Long> visibleStoreIds = getCurrentUserVisibleStoreIds();

        if (visibleStoreIds != null && CollUtil.isEmpty(visibleStoreIds)) {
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
        if (visibleStoreIds != null) {
            queryWrapper.in(StoreDO::getId, visibleStoreIds);
        }

        queryWrapper.orderByDesc(StoreDO::getId);

        return storeMapper.selectList(queryWrapper);
    }

    public List<Long> getCurrentUserVisibleStoreIds() {
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        log.info("[getCurrentUserVisibleStoreIds][开始获取当前用户可见门店][userId={}]", userId);

        if (userId == null) {
            log.warn("[getCurrentUserVisibleStoreIds][当前登录用户ID为空]");
            return Collections.emptyList();
        }

        /*
         * 平台层角色：返回 null 表示不追加 store_id IN 条件。
         * 统一按角色判断，不能再通过配置中的固定用户 ID 判断。
         */
        if (userStoreService.isPlatformRoleUser(userId)) {
            log.info("[getCurrentUserVisibleStoreIds][当前用户是平台层角色，可访问全部门店][userId={}]", userId);
            return null;
        }

        /*
         * 普通员工：
         * 只查询 system_user_store 授权表。
         *
         * 注意：
         * 这里不再拼 tenant_id。
         */
        List<Long> storeIds = userStoreService.getAuthorizedStoreIds(userId);

        if (CollUtil.isEmpty(storeIds)) {
            log.warn("[getCurrentUserVisibleStoreIds][普通员工没有授权门店][userId={}]", userId);
            return Collections.emptyList();
        }

        log.info("[getCurrentUserVisibleStoreIds][普通员工授权门店ID][userId={}, storeIds={}]",
                userId, storeIds);

        return storeIds;
    }
}
