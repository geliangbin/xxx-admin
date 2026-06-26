package com.nexloko.lkl.module.hotel.service.app.store;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusJoinRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.store.vo.StoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.app.store.vo.AppStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.dept.DeptService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.STORE_ID_REQUIRED;

/**
 * 小程序门店 Service 实现
*/
@Slf4j
@Service
public class AppStoreServiceImpl implements AppStoreService {

    @Value("${hotel.platform-admin-user-ids:1}")
    private String platformAdminUserIds;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private UserStoreMapper userStoreMapper;

    @Resource
    private DeptService deptService;

    @Resource
    private AdminUserMapper adminUserMapper;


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

}