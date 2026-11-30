package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindUserRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxMockScanReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxUserBindPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.userstore.UserStoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertReceiverMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxBindQrCodeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxUserBindMapper;
import com.nexloko.lkl.module.hotel.notice.BusinessNoticeReceiverSync;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.UserRoleDO;
import com.nexloko.lkl.module.system.dal.mysql.permission.UserRoleMapper;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.dal.mysql.dept.DeptMapper;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.result.WxMpQrCodeTicket;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

@Service
@Validated
@Slf4j
public class WxOfficialAccountServiceImpl implements WxOfficialAccountService {

    /** Explicit business requirement: temporary personal invitation valid for 2 hours. */
    private static final int QR_EXPIRE_SECONDS = 2 * 60 * 60;

    @Resource
    private WxMpService wxMpService;
    @Resource
    private WxBindQrCodeMapper wxBindQrCodeMapper;
    @Resource
    private WxUserBindMapper wxUserBindMapper;
    @Resource
    private AlertReceiverMapper alertReceiverMapper;
    @Resource
    private BusinessNoticeReceiverSync businessReceivers;

    /**
     * 以下 Mapper 全部使用 MyBatis-Plus LambdaQueryWrapper 查询。
     * 不再使用 XML，也不再使用 @Select 拼接 SQL。
     */
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private DeptMapper deptMapper;
    @Resource
    private AdminUserMapper adminUserMapper;
    @Resource
    private UserStoreMapper userStoreMapper;
    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;
    @Resource
    private UserRoleMapper userRoleMapper;
    @Resource
    private UserStoreService userStoreService;
    @Resource
    private UserAdministrationScope administrationScope;

    @Resource
    private FlyRoomAccessGuard flyRoomAccessGuard;
    @Resource
    private FlyRoomProperties flyRoomProperties;
    @Resource
    private WxMpCallbackRelay wxMpCallbackRelay;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WxBindQrCodeDO createBindQrCode(WxBindQrCreateReqVO reqVO) throws WxErrorException {
        if (!flyRoomProperties.isWxBindQrcodeEnabled()) {
            throw exception(WX_BIND_QR_CALLBACK_NOT_ACTIVE);
        }
        if (!wxMpCallbackRelay.isReady()) {
            throw exception(WX_BIND_QR_RELAY_NOT_CONFIGURED);
        }
        // Store + target must be explicitly selected and within the issuer's management scope.
        if (reqVO.getUserId() == null) throw FlyRoomAccessGuard.forbidden();
        flyRoomAccessGuard.assertQrIssuer(reqVO.getStoreId(), reqVO.getUserId());
        WxBindUserRespVO user = validateAndGetBindableUser(reqVO.getStoreId(), reqVO.getUserId(), reqVO.getPhone());

        String sceneStr = wxMpCallbackRelay.tagScene(buildScene(reqVO.getStoreId(), user.getUserId()));
        WxMpQrCodeTicket ticket;
        try {
            ticket = wxMpService.getQrcodeService().qrCodeCreateTmpTicket(sceneStr, QR_EXPIRE_SECONDS);
        } catch (WxErrorException ex) {
            log.error("[createBindQrCode][获取微信临时二维码失败 storeId={}, userId={}]",
                    reqVO.getStoreId(), reqVO.getUserId(), ex);
            throw exception(WX_BIND_QR_CREATE_FAILED);
        }

        String qrUrl = wxMpService.getQrcodeService().qrCodePictureUrl(ticket.getTicket());
        WxBindQrCodeDO qrCode = WxBindQrCodeDO.builder()
                .storeId(reqVO.getStoreId())
                .userId(user.getUserId())
                .phone(cleanPhone(user.getPhone()))
                .sceneStr(sceneStr)
                .ticket(ticket.getTicket())
                .qrUrl(qrUrl)
                .expireTime(LocalDateTime.now().plusSeconds(QR_EXPIRE_SECONDS))
                .status(0)
                .build();
        wxBindQrCodeMapper.insert(qrCode);
        return qrCode;
    }

    @Override
    public PageResult<WxUserBindDO> getUserBindPage(WxUserBindPageReqVO reqVO) {
        flyRoomAccessGuard.scopedStoreIds(reqVO.getStoreId());
        Long actor = SecurityFrameworkUtils.getLoginUserId();
        if (actor == null) {
            throw exception(WX_BIND_ACCESS_FORBIDDEN);
        }
        if (reqVO.getStoreId() != null) {
            assertActorStorePermission(reqVO.getStoreId());
        }
        if (reqVO.getUserId() != null) {
            administrationScope.assertReadable(reqVO.getUserId());
        }
        if (userStoreService.hasGlobalStoreAccess()) {
            return wxUserBindMapper.selectPage(reqVO);
        }
        List<Long> stores = userStoreService.getLoginAuthorizedStoreIds();
        if (stores == null || stores.isEmpty()) {
            return PageResult.empty();
        }
        List<Long> visible = administrationScope.getVisibleUserIds(reqVO.getStoreId());
        Set<Long> users = new HashSet<>(visible == null ? Collections.emptyList() : visible);
        users.add(actor);
        return wxUserBindMapper.selectPage(reqVO, new LambdaQueryWrapperX<WxUserBindDO>()
                .in(WxUserBindDO::getStoreId, stores)
                .in(WxUserBindDO::getUserId, users)
                .eqIfPresent(WxUserBindDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(WxUserBindDO::getUserId, reqVO.getUserId())
                .eqIfPresent(WxUserBindDO::getPhone, reqVO.getPhone())
                .eqIfPresent(WxUserBindDO::getOpenid, reqVO.getOpenid())
                .eqIfPresent(WxUserBindDO::getSubscribeStatus, reqVO.getSubscribeStatus())
                .eqIfPresent(WxUserBindDO::getBindStatus, reqVO.getBindStatus())
                .betweenIfPresent(WxUserBindDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(WxUserBindDO::getId));
    }

    @Override
    public List<WxBindUserRespVO> getBindableUsers(Long storeId, String keyword) {
        if (storeId == null) {
            throw exception(WX_BIND_STORE_REQUIRED);
        }
        flyRoomAccessGuard.assertStore(storeId);
        // Batch the visibility boundary once; the old per-candidate assertReadable() caused N+1 queries.
        // Only the sole enabled super_admin has global visibility. All other users are store-scoped.
        Set<Long> visibleUserIds = null;
        if (!administrationScope.isSuperAdministrator()) {
            List<Long> visible = administrationScope.getVisibleUserIds(storeId);
            visibleUserIds = new HashSet<>(visible == null ? Collections.emptyList() : visible);
            // The operator may always see their own eligible account; store eligibility is checked below.
            Long actor = SecurityFrameworkUtils.getLoginUserId();
            if (actor != null) visibleUserIds.add(actor);
        }
        return selectBindableUsersByMyBatisPlus(storeId, blankToNull(keyword), visibleUserIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    public WxUserBindDO simulateScan(WxMockScanReqVO reqVO) {
        if (!flyRoomProperties.isMockScanEnabled()) throw FlyRoomAccessGuard.forbidden();
        if (SecurityFrameworkUtils.getLoginUserId() == null) {
            throw exception(WX_BIND_ACCESS_FORBIDDEN);
        }
        WxBindQrCodeDO qr = wxBindQrCodeMapper.selectBySceneStr(WxMpCallbackRelay.normalizeScene(reqVO.getSceneStr()));
        if (qr != null) {
            assertActorStorePermission(qr.getStoreId());
            WxBindUserRespVO target = validateAndGetBindableUser(qr.getStoreId(), qr.getUserId(), qr.getPhone());
            assertBindingTarget(target.getUserId());
        }
        return handleSubscribeOrScan(reqVO.getOpenid(), reqVO.getSceneStr(), Instant.now().getEpochSecond());
    }

    private void assertActorStorePermission(Long storeId) {
        if (SecurityFrameworkUtils.getLoginUserId() == null || storeId == null
                || !userStoreService.hasStorePermission(storeId)) {
            throw com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception(
                    com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private void assertBindingTarget(Long userId) {
        if (Objects.equals(SecurityFrameworkUtils.getLoginUserId(), userId)) {
            administrationScope.assertReadable(userId);
        } else {
            administrationScope.assertManageable(userId);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataPermission(enable = false)
    public WxUserBindDO handleSubscribeOrScan(String openid, String eventKey) {
        return handleSubscribeOrScan(openid, eventKey, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class, isolation = Isolation.READ_COMMITTED)
    @DataPermission(enable = false)
    public WxUserBindDO handleSubscribeOrScan(String openid, String eventKey, Long eventEpochSecond) {
        if (StrUtil.isBlank(openid)) {
            return null;
        }
        openid = StrUtil.trim(openid);
        String scene = WxMpCallbackRelay.normalizeScene(eventKey);

        /*
         * 直接搜索公众号并关注时，微信只会给出 openid，不会给出手机号。
         * 因此：
         * 1. 从未绑定过的新用户，不能凭关注事件自动猜出手机号；
         * 2. 已经绑定过的用户重新关注时，可以根据历史 openid 恢复全部门店绑定；
         * 3. 首次绑定仍应使用后台生成的专属二维码，或后续增加 H5/小程序手机号授权页。
         */
        if (StrUtil.isBlank(scene)) {
            return handleDirectSubscribe(openid);
        }

        WxBindQrCodeDO qrCode = wxBindQrCodeMapper.lockBySceneStr(scene);
        if (qrCode == null) {
            log.info("[handleSubscribeOrScan][未找到绑定二维码 scene={} openid={}]", scene, openid);
            return null;
        }
        if (qrCode.getExpireTime() == null || !qrCode.getExpireTime().isAfter(LocalDateTime.now())) {
            log.warn("[handleSubscribeOrScan][二维码已过期 scene={} openid={}]", scene, openid);
            qrCode.setStatus(2);
            wxBindQrCodeMapper.updateById(qrCode);
            return null;
        }

        boolean claimed = Integer.valueOf(1).equals(qrCode.getStatus());
        if (!claimed && !Integer.valueOf(0).equals(qrCode.getStatus())) return null;
        if (qrCode.getUserId() != null && !businessReceivers.lockUser(qrCode.getUserId())) return null;
        LocalDateTime scanTime = eventEpochSecond != null && eventEpochSecond > 0
                ? LocalDateTime.ofInstant(Instant.ofEpochSecond(eventEpochSecond), ZoneId.systemDefault()) : null;
        if (claimed) {
            WxUserBindDO usedBind = wxUserBindMapper.selectByOpenidAndStoreId(openid, qrCode.getStoreId());
            if (usedBind == null || !Integer.valueOf(1).equals(usedBind.getBindStatus())
                    || (qrCode.getUserId() != null && !Objects.equals(qrCode.getUserId(), usedBind.getUserId()))
                    || !scene.equals(usedBind.getBindScene())) {
                log.warn("[handleSubscribeOrScan][二维码已被其他微信使用 scene={} openid={}]", scene, openid);
                return null;
            }
            // WeChat retries carry the same CreateTime. Older relays without it remain idempotent.
            if (scanTime == null || (usedBind.getBindTime() != null && !scanTime.isAfter(usedBind.getBindTime()))) {
                return usedBind;
            }
        }

        WxBindUserRespVO user;
        try {
            user = validateAndGetBindableUser(qrCode.getStoreId(), qrCode.getUserId(), qrCode.getPhone());
        } catch (ServiceException ex) {
            log.warn("[handleSubscribeOrScan][手机号/用户未匹配，不写入绑定 openid={} scene={} storeId={} userId={} phone={} reason={}]",
                    openid, scene, qrCode.getStoreId(), qrCode.getUserId(), qrCode.getPhone(), ex.getMessage());
            return null;
        }

        if (qrCode.getUserId() == null && !businessReceivers.lockUser(user.getUserId())) return null;
        LocalDateTime boundAt = scanTime == null ? LocalDateTime.now() : scanTime;
        if (wxBindQrCodeMapper.superseded(user.getUserId(), qrCode.getStoreId(), openid, qrCode.getId(), boundAt)) {
            return null;
        }
        if (!claimed && wxBindQrCodeMapper.tryClaim(qrCode.getId(), LocalDateTime.now()) != 1) return null;
        List<WxUserBindDO> binds = syncAllAuthorizedStores(openid, user, scene, true, null, qrCode.getStoreId(),
                boundAt);

        WxUserBindDO anchor = findBindByStoreId(binds, qrCode.getStoreId());
        return anchor != null ? anchor : (binds.isEmpty() ? null : binds.get(0));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataPermission(enable = false)
    public void markUnsubscribe(String openid) {
        if (StrUtil.isBlank(openid)) {
            return;
        }
        wxUserBindMapper.updateSubscribeStatusByOpenid(
                StrUtil.trim(openid), 0, LocalDateTime.now());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @DataPermission(enable = false)
    public int syncUserStoreBindings(Long userId) {
        if (userId == null) {
            return 0;
        }
        businessReceivers.lockUser(userId);
        AdminUserDO adminUser = adminUserMapper.selectById(userId);
        if (!isAdminUserEnabled(adminUser)) {
            disableAllBindsByUserId(userId);
            return 0;
        }
        String phone = cleanPhone(adminUser.getMobile());
        List<WxUserBindDO> oldBinds = wxUserBindMapper.selectListByUserId(userId);
        // Do not recover a different user's old OpenID from a recycled telephone number.
        if (oldBinds == null || oldBinds.isEmpty()) {
            return 0;
        }

        WxUserBindDO seed = selectCurrentBindSeed(oldBinds);
        if (seed == null || StrUtil.isBlank(seed.getOpenid())) {
            return 0;
        }
        WxBindUserRespVO user = buildBindUser(adminUser);
        List<WxUserBindDO> synced = syncAllAuthorizedStores(
                StrUtil.trim(seed.getOpenid()), user, "AUTH_SYNC",
                Integer.valueOf(1).equals(seed.getSubscribeStatus()), seed.getNickname(), null, null);
        return (int) synced.stream()
                .filter(Objects::nonNull)
                .map(WxUserBindDO::getStoreId)
                .filter(Objects::nonNull)
                .distinct()
                .count();
    }

    /**
     * 下拉候选：一次批量范围判定 + 按门店授权过滤 + 限量查询 + 批量角色/部门补齐。
     * 仅 system_user_store 显式授权或唯一有效超级管理员可以入选；部门名称绝不授予权限。
     * visibleUserIds=null 只可由超级管理员前台查询或内部服务端校验使用。
     */
    private List<WxBindUserRespVO> selectBindableUsersByMyBatisPlus(
            Long storeId, String keyword, Set<Long> visibleUserIds) {
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) return Collections.emptyList();

        // Query only grants of the requested store; no scans of all departments or all employees.
        Set<Long> userStoreUserIds = new HashSet<>(userStoreMapper.selectUserIdsByStoreId(storeId));
        Set<Long> globalUserIds = visibleUserIds == null ? getGlobalStoreUserIds() : Collections.emptySet();
        Set<Long> eligibleUserIds = new LinkedHashSet<>(userStoreUserIds);
        eligibleUserIds.addAll(globalUserIds);
        if (visibleUserIds != null) eligibleUserIds.retainAll(visibleUserIds);
        if (eligibleUserIds.isEmpty()) return Collections.emptyList();

        LambdaQueryWrapper<AdminUserDO> query = new LambdaQueryWrapper<AdminUserDO>()
                .eq(AdminUserDO::getDeleted, false)
                .and(wrapper -> wrapper.eq(AdminUserDO::getStatus, 0).or().isNull(AdminUserDO::getStatus))
                .isNotNull(AdminUserDO::getMobile)
                .in(AdminUserDO::getId, eligibleUserIds)
                .orderByDesc(AdminUserDO::getId);
        if (StrUtil.isNotBlank(keyword)) {
            String kw = StrUtil.trim(keyword);
            query.and(wrapper -> wrapper.like(AdminUserDO::getUsername, kw)
                    .or().like(AdminUserDO::getNickname, kw)
                    .or().like(AdminUserDO::getMobile, kw));
        }

        // Bound initial load; remote search can find additional matches beyond the first 100.
        Page<AdminUserDO> page = adminUserMapper.selectPage(new Page<>(1, 100, false), query);
        List<AdminUserDO> users = page == null ? Collections.emptyList() : page.getRecords();
        if (users == null || users.isEmpty()) return Collections.emptyList();

        Map<Long, String> roleNames = loadRoleNamesForUsers(users);
        Set<Long> deptIds = users.stream().map(AdminUserDO::getDeptId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, DeptDO> depts = deptIds.isEmpty() ? Collections.emptyMap()
                : deptMapper.selectList(new LambdaQueryWrapper<DeptDO>()
                        .in(DeptDO::getId, deptIds).eq(DeptDO::getDeleted, false)).stream()
                    .collect(Collectors.toMap(DeptDO::getId, dept -> dept, (a, b) -> a));
        List<WxBindUserRespVO> result = new ArrayList<>(users.size());
        for (AdminUserDO user : users) {
            if (user == null || !eligibleUserIds.contains(user.getId())) continue;
            String phone = cleanPhone(user.getMobile());
            if (StrUtil.isBlank(phone)) continue;
            WxBindUserRespVO vo = new WxBindUserRespVO();
            vo.setUserId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setPhone(phone);
            vo.setDeptId(user.getDeptId());
            DeptDO dept = depts.get(user.getDeptId());
            vo.setDeptName(dept == null ? null : dept.getName());
            vo.setStoreId(store.getId());
            vo.setStoreName(store.getName());
            vo.setRoleName(roleNames.getOrDefault(user.getId(), "未分配角色"));
            if (store.getDeptId() != null && store.getDeptId().equals(user.getDeptId())) {
                vo.setMatchedBy("STORE_DEPT_ID");
            } else if (dept != null && StrUtil.equals(dept.getName(), store.getName())) {
                vo.setMatchedBy("STORE_DEPT_NAME");
            } else if (userStoreUserIds.contains(user.getId())) {
                vo.setMatchedBy("USER_STORE");
            } else {
                vo.setMatchedBy("SUPER_ADMIN");
            }
            result.add(vo);
        }
        return result;
    }

    /**
     * 角色名称来自 system_role + system_user_role，按当前租户有效角色汇总。
     * 使用批量查询，避免每个下拉候选用户再发起一次角色查询。
     */
    private Map<Long, String> loadRoleNamesForUsers(List<AdminUserDO> users) {
        Set<Long> userIds = users.stream()
                .filter(Objects::nonNull)
                .map(AdminUserDO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (userIds.isEmpty()) return Collections.emptyMap();

        List<RoleDO> roles = roleService.getRoleList();
        if (roles == null || roles.isEmpty()) return Collections.emptyMap();
        Map<Long, String> enabledRoleNames = roles.stream()
                .filter(Objects::nonNull)
                .filter(role -> Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus()))
                .filter(role -> role.getId() != null && StrUtil.isNotBlank(role.getName()))
                .collect(Collectors.toMap(RoleDO::getId, RoleDO::getName, (oldValue, newValue) -> oldValue));
        if (enabledRoleNames.isEmpty()) return Collections.emptyMap();

        List<UserRoleDO> userRoles = userRoleMapper.selectList(new LambdaQueryWrapper<UserRoleDO>()
                .in(UserRoleDO::getUserId, userIds));
        if (userRoles == null || userRoles.isEmpty()) return Collections.emptyMap();
        Map<Long, Set<String>> labels = new HashMap<>();
        for (UserRoleDO userRole : userRoles) {
            if (userRole == null || !userIds.contains(userRole.getUserId())) continue;
            String roleName = enabledRoleNames.get(userRole.getRoleId());
            if (roleName == null) continue;
            labels.computeIfAbsent(userRole.getUserId(), id -> new TreeSet<>()).add(roleName);
        }
        Map<Long, String> result = new HashMap<>();
        labels.forEach((userId, names) -> result.put(userId, String.join("、", names)));
        return result;
    }

    private WxBindUserRespVO validateAndGetBindableUser(Long storeId, Long userId, String phone) {
        if (storeId == null) {
            throw exception(WX_BIND_STORE_REQUIRED);
        }
        // QR callbacks are keyed by immutable userId. Never validate them through the
        // UI's top-100 search page; stores with >100 employees would otherwise fail.
        if (userId != null) {
            flyRoomAccessGuard.assertBindableUser(userId, storeId);
            AdminUserDO target = adminUserMapper.selectById(userId);
            if (!isAdminUserEnabled(target) || StrUtil.isBlank(cleanPhone(target.getMobile()))) {
                throw exception(WX_BIND_USER_INVALID);
            }
            String actualPhone = cleanPhone(target.getMobile());
            if (StrUtil.isNotBlank(cleanPhone(phone)) && !Objects.equals(actualPhone, cleanPhone(phone))) {
                throw exception(WX_BIND_USER_PHONE_MISMATCH);
            }
            StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
            if (store == null) throw FlyRoomAccessGuard.forbidden();
            WxBindUserRespVO matched = buildBindUser(target);
            matched.setStoreId(storeId);
            matched.setStoreName(store.getName());
            return matched;
        }
        List<WxBindUserRespVO> users = selectBindableUsersByMyBatisPlus(storeId, null, null);
        if (users == null || users.isEmpty()) {
            throw exception(WX_BIND_USER_NOT_FOUND);
        }
        String cleanedPhone = cleanPhone(phone);
        WxBindUserRespVO byUserId = null;
        WxBindUserRespVO byPhone = null;
        for (WxBindUserRespVO user : users) {
            if (userId != null && userId.equals(user.getUserId())) {
                byUserId = user;
            }
            if (StrUtil.isNotBlank(cleanedPhone) && cleanedPhone.equals(cleanPhone(user.getPhone()))) {
                byPhone = user;
            }
        }
        if (userId != null && byUserId == null) {
            throw exception(WX_BIND_USER_NOT_IN_STORE);
        }
        if (StrUtil.isNotBlank(cleanedPhone) && byPhone == null) {
            throw exception(WX_BIND_PHONE_NOT_IN_STORE, cleanedPhone);
        }
        if (byUserId != null && byPhone != null && !byUserId.getUserId().equals(byPhone.getUserId())) {
            throw exception(WX_BIND_USER_PHONE_MISMATCH);
        }
        WxBindUserRespVO user = byUserId != null ? byUserId : byPhone;
        if (user == null) {
            throw exception(WX_BIND_USER_REQUIRED);
        }
        if (StrUtil.isBlank(cleanPhone(user.getPhone()))) {
            throw exception(WX_BIND_USER_INVALID);
        }
        return user;
    }

    private void ensureAlertReceiver(WxBindUserRespVO user) {
        if (user == null || user.getStoreId() == null || StrUtil.isBlank(user.getPhone())) {
            return;
        }
        String phone = cleanPhone(user.getPhone());
        AlertReceiverDO receiver = alertReceiverMapper.selectOne(new LambdaQueryWrapper<AlertReceiverDO>()
                .eq(AlertReceiverDO::getStoreId, user.getStoreId())
                .and(item -> {
                    if (user.getUserId() != null) {
                        item.eq(AlertReceiverDO::getUserId, user.getUserId()).or();
                    }
                    item.eq(AlertReceiverDO::getPhone, phone);
                })
                .eq(AlertReceiverDO::getDeleted, false)
                .orderByDesc(AlertReceiverDO::getId)
                .last("LIMIT 1"));
        String receiverName = StrUtil.blankToDefault(user.getNickname(), user.getUsername());
        if (receiver == null) {
            receiver = AlertReceiverDO.builder()
                    .storeId(user.getStoreId())
                    .userId(user.getUserId())
                    .receiverName(StrUtil.blankToDefault(receiverName, phone))
                    .phone(phone)
                    .roleName("后台用户")
                    .enableStatus(1)
                    .receiveEventTypes(null)
                    .receiveLevels(null)
                    .remark("微信服务号多店绑定时自动创建")
                    .build();
            alertReceiverMapper.insert(receiver);
            return;
        }
        boolean needUpdate = false;
        if (user.getUserId() != null && !user.getUserId().equals(receiver.getUserId())) {
            receiver.setUserId(user.getUserId());
            needUpdate = true;
        }
        if (StrUtil.isNotBlank(phone) && !phone.equals(cleanPhone(receiver.getPhone()))) {
            receiver.setPhone(phone);
            needUpdate = true;
        }
        if (StrUtil.isNotBlank(receiverName) && !receiverName.equals(receiver.getReceiverName())) {
            receiver.setReceiverName(receiverName);
            needUpdate = true;
        }
        /*
         * 已存在接收人可能是管理员手工禁用的，自动同步不能擅自重新启用。
         */
        if (needUpdate) {
            alertReceiverMapper.updateById(receiver);
        }
    }

    /**
     * 从历史记录中确定该人员当前使用的微信：
     * 有效绑定优先，其次已关注优先，最后按绑定时间/创建时间/id 取最新。
     * 同步授权时只同步这一条 OpenID，不能把历史旧微信重新激活。
     */
    private WxUserBindDO selectCurrentBindSeed(List<WxUserBindDO> binds) {
        if (binds == null || binds.isEmpty()) {
            return null;
        }
        Comparator<WxUserBindDO> comparator = Comparator
                .comparing((WxUserBindDO item) -> Integer.valueOf(1).equals(item.getBindStatus()))
                .thenComparing(item -> Integer.valueOf(1).equals(item.getSubscribeStatus()))
                .thenComparing(WxUserBindDO::getBindTime, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(WxUserBindDO::getCreateTime, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(WxUserBindDO::getId, Comparator.nullsFirst(Comparator.naturalOrder()));
        return binds.stream()
                .filter(Objects::nonNull)
                .filter(item -> StrUtil.isNotBlank(item.getOpenid()))
                .max(comparator)
                .orElse(null);
    }

    private WxUserBindDO handleDirectSubscribe(String openid) {
        List<WxUserBindDO> oldBinds = wxUserBindMapper.selectListByOpenid(openid);
        if (oldBinds == null || oldBinds.isEmpty()) {
            log.info("[handleDirectSubscribe][首次直接关注只有 openid，无法自动获取手机号，等待专属二维码/H5绑定 openid={}]", openid);
            return null;
        }
        WxUserBindDO seed = oldBinds.stream()
                .filter(Objects::nonNull)
                .filter(item -> item.getUserId() != null)
                .findFirst()
                .orElse(oldBinds.get(0));
        if (seed.getUserId() != null) {
            businessReceivers.lockUser(seed.getUserId());
        }
        wxUserBindMapper.updateSubscribeStatusByOpenid(openid, 1, null);
        if (seed.getUserId() == null) {
            seed.setSubscribeStatus(1);
            seed.setUnsubscribeTime(null);
            wxUserBindMapper.updateById(seed);
            return seed;
        }
        AdminUserDO adminUser = adminUserMapper.selectById(seed.getUserId());
        if (!isAdminUserEnabled(adminUser)) {
            wxUserBindMapper.disableOutsideStores(openid, Collections.emptyList());
            return seed;
        }
        List<WxUserBindDO> synced = syncAllAuthorizedStores(
                openid, buildBindUser(adminUser), "DIRECT_SUBSCRIBE", true,
                seed.getNickname(), null, null);
        WxUserBindDO anchor = findBindByStoreId(synced, seed.getStoreId());
        return anchor != null ? anchor : (synced.isEmpty() ? seed : synced.get(0));
    }

    /**
     * 将一个公众号用户同步到该后台用户的全部授权门店。
     */
    private List<WxUserBindDO> syncAllAuthorizedStores(String openid,
                                                        WxBindUserRespVO user,
                                                        String bindScene,
                                                        boolean subscribed,
                                                        String nickname,
                                                        Long anchorStoreId,
                                                        LocalDateTime scanTime) {
        if (StrUtil.isBlank(openid) || user == null || user.getUserId() == null || StrUtil.isBlank(user.getPhone())) {
            return Collections.emptyList();
        }
        openid = StrUtil.trim(openid);
        assertOpenidIdentityCompatible(openid, user);
        // 一个后台人员只保留一个当前接收微信。新扫码会停用该人员历史上的其它 OpenID，避免重复通知。
        if (scanTime != null) {
            wxUserBindMapper.disableOtherOpenids(user.getUserId(), null, openid);
        }
        List<Long> authorized = resolveAuthorizedStoreIds(user, anchorStoreId);
        List<Long> storeIds;
        if (anchorStoreId != null) {
            // A QR is for exactly one selected store, never auto-subscribe all other stores.
            storeIds = authorized.contains(anchorStoreId) ? Collections.singletonList(anchorStoreId) : Collections.emptyList();
        } else {
            // Permission sync and direct re-follow may only refresh stores already bound before.
            Set<Long> existing = wxUserBindMapper.selectListByOpenid(openid).stream()
                    .filter(item -> Objects.equals(item.getUserId(), user.getUserId()))
                    .filter(item -> Integer.valueOf(1).equals(item.getBindStatus()))
                    .map(WxUserBindDO::getStoreId).filter(Objects::nonNull).collect(Collectors.toSet());
            storeIds = authorized.stream().filter(existing::contains).collect(Collectors.toList());
        }
        if (storeIds.isEmpty()) {
            wxUserBindMapper.disableOutsideStores(openid, Collections.emptyList());
            return Collections.emptyList();
        }

        if (subscribed) {
            wxUserBindMapper.updateSubscribeStatusByOpenid(openid, 1, null);
        }

        List<WxUserBindDO> result = new ArrayList<>();
        for (Long storeId : storeIds) {
            StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
            if (store == null) {
                continue;
            }
            WxBindUserRespVO storeUser = copyUserForStore(user, store);
            ensureAlertReceiver(storeUser);
            result.add(upsertStoreBind(openid, storeUser, bindScene, subscribed, nickname, scanTime));
            if (scanTime != null) {
                businessReceivers.recordScan(store, user.getUserId(), scanTime);
            }
        }
        // Revoked stores are disabled, but a single-store QR must not deactivate previously
        // scanned and still-authorized stores for the same person.
        wxUserBindMapper.disableOutsideStores(openid, authorized);
        log.info("[syncAllAuthorizedStores][公众号多店绑定完成 openid={} userId={} phone={} storeIds={} subscribed={}]",
                openid, user.getUserId(), cleanPhone(user.getPhone()), storeIds, subscribed);
        return result;
    }

    private WxUserBindDO upsertStoreBind(String openid,
                                          WxBindUserRespVO user,
                                          String bindScene,
                                          boolean subscribed,
                                          String nickname,
                                          LocalDateTime scanTime) {
        WxUserBindDO exists = wxUserBindMapper.selectByOpenidAndStoreId(openid, user.getStoreId());
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime operationTime = scanTime == null ? now : scanTime;
        if (exists == null) {
            WxUserBindDO bind = WxUserBindDO.builder()
                    .openid(openid)
                    .storeId(user.getStoreId())
                    .userId(user.getUserId())
                    .phone(cleanPhone(user.getPhone()))
                    .nickname(nickname)
                    .subscribeStatus(subscribed ? 1 : 0)
                    .bindStatus(1)
                    .bindScene(bindScene)
                    .bindTime(operationTime)
                    .lastOperationTime(operationTime)
                    .unsubscribeTime(subscribed ? null : now)
                    .build();
            try {
                wxUserBindMapper.insert(bind);
                return bind;
            } catch (DuplicateKeyException duplicate) {
                // 微信可能重复推送 subscribe/SCAN 回调；由唯一键兜底后，重新读取并转入更新逻辑。
                exists = wxUserBindMapper.selectByOpenidAndStoreId(openid, user.getStoreId());
                if (exists == null) {
                    throw duplicate;
                }
                log.info("[upsertStoreBind][并发绑定已由唯一键合并 openid={} storeId={}]", openid, user.getStoreId());
            }
        }
        if (exists.getUserId() != null && !Objects.equals(exists.getUserId(), user.getUserId())) {
            throw exception(WX_BIND_OPENID_CONFLICT);
        }
        boolean wasDisabled = !Integer.valueOf(1).equals(exists.getBindStatus());
        exists.setUserId(user.getUserId());
        exists.setPhone(cleanPhone(user.getPhone()));
        if (StrUtil.isNotBlank(nickname)) {
            exists.setNickname(nickname);
        }
        exists.setSubscribeStatus(subscribed ? 1 : 0);
        exists.setBindStatus(1);
        if (scanTime != null) {
            exists.setBindScene(bindScene);
        }
        if (scanTime != null || exists.getBindTime() == null || wasDisabled) {
            exists.setBindTime(operationTime);
        }
        if (scanTime != null || wasDisabled) exists.setLastOperationTime(operationTime);
        exists.setUpdateTime(now);
        exists.setUnsubscribeTime(subscribed ? null : now);
        wxUserBindMapper.updateById(exists);
        return exists;
    }

    private List<Long> resolveAuthorizedStoreIds(WxBindUserRespVO user, Long anchorStoreId) {
        LinkedHashSet<Long> storeIds = new LinkedHashSet<>();
        if (user != null && user.getUserId() != null) {
            if (isSuperAdministrator(user.getUserId())) {
                List<StoreDO> allStores = storeMapper.selectSimpleList();
                if (allStores != null) {
                    allStores.stream()
                            .filter(Objects::nonNull)
                            .map(StoreDO::getId)
                            .filter(Objects::nonNull)
                            .forEach(storeIds::add);
                }
            } else {
                List<Long> granted = userStoreMapper.selectStoreIdsByUserId(user.getUserId());
                if (granted != null) {
                    storeIds.addAll(granted);
                }
            }
        }
        // A scan anchor or legacy department cannot add a store outside persisted grants.
        if (storeIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<StoreDO> validStores = storeMapper.selectListByIds(new ArrayList<>(storeIds));
        if (validStores == null || validStores.isEmpty()) {
            return Collections.emptyList();
        }
        Set<Long> validStoreIds = validStores.stream()
                .filter(Objects::nonNull)
                .map(StoreDO::getId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return storeIds.stream().filter(validStoreIds::contains).collect(Collectors.toList());
    }

    /**
     * 一个公众号 OpenID 在同一个公众号内代表同一个微信用户，不能同时绑定到两个不同人员。
     *
     * <p>允许“后台账号迁移”：旧 userId 与新 userId 不同，但手机号相同，视为同一个人；
     * 后续 upsert 会把有效门店记录更新到新 userId。其它身份冲突直接拒绝，避免串号。</p>
     */
    private void assertOpenidIdentityCompatible(String openid, WxBindUserRespVO targetUser) {
        List<WxUserBindDO> oldBinds = wxUserBindMapper.selectListByOpenid(openid);
        if (oldBinds == null || oldBinds.isEmpty()) {
            return;
        }
        for (WxUserBindDO oldBind : oldBinds) {
            if (oldBind == null || !Integer.valueOf(1).equals(oldBind.getBindStatus())) {
                continue;
            }
            boolean sameUser = targetUser.getUserId() != null && targetUser.getUserId().equals(oldBind.getUserId());
            if (!sameUser) {
                throw exception(WX_BIND_OPENID_CONFLICT);
            }
        }
    }

    private boolean isAdminUserEnabled(AdminUserDO user) {
        return user != null
                && !Boolean.TRUE.equals(user.getDeleted())
                && (user.getStatus() == null || Objects.equals(CommonStatusEnum.ENABLE.getStatus(), user.getStatus()));
    }

    private void disableAllBindsByUserId(Long userId) {
        List<WxUserBindDO> binds = wxUserBindMapper.selectListByUserId(userId);
        if (binds == null || binds.isEmpty()) {
            return;
        }
        binds.stream()
                .filter(Objects::nonNull)
                .map(WxUserBindDO::getOpenid)
                .filter(StrUtil::isNotBlank)
                .map(StrUtil::trim)
                .distinct()
                .forEach(openid -> wxUserBindMapper.disableOutsideStores(openid, Collections.emptyList()));
    }

    private Set<Long> getGlobalStoreUserIds() {
        List<RoleDO> roles = roleService.getRoleList();
        if (roles == null || roles.isEmpty()) return Collections.emptySet();
        Set<Long> superRoleIds = roles.stream().filter(Objects::nonNull)
                .filter(role -> Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus()))
                .filter(role -> RoleCodeEnum.SUPER_ADMIN.getCode().equals(StrUtil.trim(role.getCode())))
                .map(RoleDO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (superRoleIds.isEmpty()) return Collections.emptySet();
        Set<Long> candidates = permissionService.getUserRoleIdListByRoleId(superRoleIds);
        if (candidates == null || candidates.isEmpty()) return Collections.emptySet();

        // Batch all assignments, fail closed for accounts with multiple enabled roles.
        Set<Long> enabledRoleIds = roles.stream().filter(Objects::nonNull)
                .filter(role -> Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus()))
                .map(RoleDO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Set<Long>> activeRoles = new HashMap<>();
        userRoleMapper.selectList(new LambdaQueryWrapper<UserRoleDO>()
                .in(UserRoleDO::getUserId, candidates)).forEach(binding -> {
            if (binding.getUserId() != null && enabledRoleIds.contains(binding.getRoleId())) {
                activeRoles.computeIfAbsent(binding.getUserId(), id -> new HashSet<>()).add(binding.getRoleId());
            }
        });
        return activeRoles.entrySet().stream()
                .filter(e -> e.getValue().size() == 1 && superRoleIds.contains(e.getValue().iterator().next()))
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    private boolean isSuperAdministrator(Long userId) {
        if (userId == null) {
            return false;
        }
        Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);
        if (roleIds == null || roleIds.isEmpty()) {
            return false;
        }
        List<RoleDO> roles = roleService.getRoleList(roleIds);
        if (roles == null || roles.isEmpty()) {
            return false;
        }
        List<RoleDO> enabled = roles.stream()
                .filter(Objects::nonNull)
                .filter(role -> Objects.equals(CommonStatusEnum.ENABLE.getStatus(), role.getStatus()))
                .collect(Collectors.toList());
        return enabled.size() == 1 && RoleCodeEnum.SUPER_ADMIN.getCode().equals(StrUtil.trim(enabled.get(0).getCode()));
    }

    private WxBindUserRespVO buildBindUser(AdminUserDO adminUser) {
        WxBindUserRespVO user = new WxBindUserRespVO();
        user.setUserId(adminUser.getId());
        user.setUsername(adminUser.getUsername());
        user.setNickname(adminUser.getNickname());
        user.setPhone(cleanPhone(adminUser.getMobile()));
        user.setDeptId(adminUser.getDeptId());
        return user;
    }

    private WxBindUserRespVO copyUserForStore(WxBindUserRespVO source, StoreDO store) {
        WxBindUserRespVO target = new WxBindUserRespVO();
        target.setUserId(source.getUserId());
        target.setUsername(source.getUsername());
        target.setNickname(source.getNickname());
        target.setPhone(cleanPhone(source.getPhone()));
        target.setDeptId(source.getDeptId());
        target.setDeptName(source.getDeptName());
        target.setStoreId(store.getId());
        target.setStoreName(store.getName());
        target.setMatchedBy(source.getMatchedBy());
        return target;
    }

    private WxUserBindDO findBindByStoreId(List<WxUserBindDO> binds, Long storeId) {
        if (binds == null || binds.isEmpty() || storeId == null) {
            return null;
        }
        for (WxUserBindDO bind : binds) {
            if (bind != null && storeId.equals(bind.getStoreId())) {
                return bind;
            }
        }
        return null;
    }

    private String buildScene(Long storeId, Long userId) {
        return "B" + storeId + "_" + (userId == null ? 0 : userId) + "_" + IdUtil.fastSimpleUUID().substring(0, 8);
    }

    private String cleanPhone(String phone) {
        if (phone == null) {
            return null;
        }
        String cleaned = phone.replaceAll("\\D", "");
        if (cleaned.length() == 13 && cleaned.startsWith("86") && cleaned.charAt(2) == '1') {
            cleaned = cleaned.substring(2);
        } else if (cleaned.length() == 15 && cleaned.startsWith("0086") && cleaned.charAt(4) == '1') {
            cleaned = cleaned.substring(4);
        }
        return blankToNull(cleaned);
    }

    /**
     * 空白字符串转 null，避免依赖不同 Hutool 版本的 StrUtil.blankToNull。
     */
    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() == 0 ? null : trimmed;
    }

}
