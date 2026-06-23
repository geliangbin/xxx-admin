package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindQrCreateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxBindUserRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.WxManualBindReqVO;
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
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.system.dal.dataobject.dept.DeptDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.dept.DeptMapper;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.result.WxMpQrCodeTicket;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;

@Service
@Validated
@Slf4j
public class WxOfficialAccountServiceImpl implements WxOfficialAccountService {

    /** 微信临时二维码最长有效期：30 天。 */
    private static final int QR_EXPIRE_SECONDS = 2592000;

    @Resource
    private WxMpService wxMpService;
    @Resource
    private WxBindQrCodeMapper wxBindQrCodeMapper;
    @Resource
    private WxUserBindMapper wxUserBindMapper;
    @Resource
    private AlertReceiverMapper alertReceiverMapper;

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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WxBindQrCodeDO createBindQrCode(WxBindQrCreateReqVO reqVO) throws WxErrorException {
        WxBindUserRespVO user = validateAndGetBindableUser(reqVO.getStoreId(), reqVO.getUserId(), reqVO.getPhone());
        ensureAlertReceiver(user);

        String sceneStr = buildScene(reqVO.getStoreId(), user.getUserId());
        WxMpQrCodeTicket ticket;
        try {
            ticket = wxMpService.getQrcodeService().qrCodeCreateTmpTicket(sceneStr, QR_EXPIRE_SECONDS);
        } catch (WxErrorException ex) {
            throw new IllegalStateException("生成微信服务号绑定二维码失败：" + ex.getMessage(), ex);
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
        return wxUserBindMapper.selectPage(reqVO);
    }

    @Override
    public List<WxBindUserRespVO> getBindableUsers(Long storeId, String keyword) {
        if (storeId == null) {
            throw exception0(1_002_096_001, "门店ID不能为空");
        }
        return selectBindableUsersByMyBatisPlus(storeId, blankToNull(keyword));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long manualBind(WxManualBindReqVO reqVO) {
        WxBindUserRespVO user = validateAndGetBindableUser(reqVO.getStoreId(), reqVO.getUserId(), reqVO.getPhone());
        ensureAlertReceiver(user);
        WxUserBindDO exists = wxUserBindMapper.selectByOpenidAndStoreId(reqVO.getOpenid(), reqVO.getStoreId());
        if (exists == null) {
            WxUserBindDO bind = WxUserBindDO.builder()
                    .openid(StrUtil.trim(reqVO.getOpenid()))
                    .storeId(reqVO.getStoreId())
                    .userId(user.getUserId())
                    .phone(cleanPhone(user.getPhone()))
                    .nickname(reqVO.getNickname())
                    .subscribeStatus(1)
                    .bindStatus(1)
                    .bindScene("MANUAL")
                    .bindTime(LocalDateTime.now())
                    .build();
            wxUserBindMapper.insert(bind);
            return bind.getId();
        }
        exists.setUserId(user.getUserId());
        exists.setPhone(cleanPhone(user.getPhone()));
        exists.setNickname(reqVO.getNickname());
        exists.setSubscribeStatus(1);
        exists.setBindStatus(1);
        exists.setBindTime(LocalDateTime.now());
        wxUserBindMapper.updateById(exists);
        return exists.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WxUserBindDO simulateScan(WxMockScanReqVO reqVO) {
        return handleSubscribeOrScan(reqVO.getOpenid(), reqVO.getSceneStr());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WxUserBindDO handleSubscribeOrScan(String openid, String eventKey) {
        if (StrUtil.isBlank(openid)) {
            return null;
        }
        String scene = normalizeScene(eventKey);
        if (StrUtil.isBlank(scene)) {
            return null;
        }
        WxBindQrCodeDO qrCode = wxBindQrCodeMapper.selectBySceneStr(scene);
        if (qrCode == null) {
            log.info("[handleSubscribeOrScan][未找到绑定二维码 scene={} openid={}]", scene, openid);
            return null;
        }
        if (qrCode.getExpireTime() != null && qrCode.getExpireTime().isBefore(LocalDateTime.now())) {
            log.warn("[handleSubscribeOrScan][二维码已过期 scene={} openid={}]", scene, openid);
            qrCode.setStatus(2);
            wxBindQrCodeMapper.updateById(qrCode);
            return null;
        }

        WxBindUserRespVO user;
        try {
            user = validateAndGetBindableUser(qrCode.getStoreId(), qrCode.getUserId(), qrCode.getPhone());
        } catch (Exception ex) {
            // 微信平台层面无法阻止用户关注服务号，但业务层面必须禁止写入绑定关系。
            // 这样即使用户关注了，也不会参与飞房告警推送。
            log.warn("[handleSubscribeOrScan][手机号/用户未匹配，不写入绑定 openid={} scene={} storeId={} userId={} phone={} reason={}]",
                    openid, scene, qrCode.getStoreId(), qrCode.getUserId(), qrCode.getPhone(), ex.getMessage());
            return null;
        }
        ensureAlertReceiver(user);

        WxUserBindDO exists = wxUserBindMapper.selectByOpenidAndStoreId(openid, qrCode.getStoreId());
        if (exists == null) {
            WxUserBindDO bind = WxUserBindDO.builder()
                    .openid(openid)
                    .storeId(qrCode.getStoreId())
                    .userId(user.getUserId())
                    .phone(cleanPhone(user.getPhone()))
                    .subscribeStatus(1)
                    .bindStatus(1)
                    .bindScene(scene)
                    .bindTime(LocalDateTime.now())
                    .build();
            wxUserBindMapper.insert(bind);
            qrCode.setStatus(1);
            wxBindQrCodeMapper.updateById(qrCode);
            return bind;
        }
        exists.setUserId(user.getUserId());
        exists.setPhone(cleanPhone(user.getPhone()));
        exists.setSubscribeStatus(1);
        exists.setBindStatus(1);
        exists.setBindScene(scene);
        exists.setBindTime(LocalDateTime.now());
        exists.setUnsubscribeTime(null);
        wxUserBindMapper.updateById(exists);
        qrCode.setStatus(1);
        wxBindQrCodeMapper.updateById(qrCode);
        return exists;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markUnsubscribe(String openid) {
        if (StrUtil.isBlank(openid)) {
            return;
        }
        wxUserBindMapper.update(null, new LambdaUpdateWrapper<WxUserBindDO>()
                .set(WxUserBindDO::getSubscribeStatus, 0)
                .set(WxUserBindDO::getUnsubscribeTime, LocalDateTime.now())
                .eq(WxUserBindDO::getOpenid, openid)
                .eq(WxUserBindDO::getDeleted, false));
    }

    /**
     * 使用 MyBatis-Plus 原始单表查询方式获取当前门店可绑定用户。
     *
     * 说明：
     * 1. 不使用 XML；
     * 2. 不使用 @Select；
     * 3. 不写 JOIN SQL；
     * 4. 通过 h_store、system_dept、system_user_store、system_users 多次单表查询后在 Java 内存中合并。
     *
     * 匹配规则：
     * 1. h_store.id = 当前门店；
     * 2. h_store.dept_id = system_users.dept_id；
     * 3. h_store.name = system_dept.name，并且 system_dept.id = system_users.dept_id；
     * 4. system_user_store.store_id = h_store.id，并且 system_user_store.user_id = system_users.id；
     * 5. system_users.mobile 必须存在，避免生成二维码后扫码无法校验手机号。
     */
    private List<WxBindUserRespVO> selectBindableUsersByMyBatisPlus(Long storeId, String keyword) {
        StoreDO store = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getId, storeId)
                .eq(StoreDO::getDeleted, false));
        if (store == null) {
            return Collections.emptyList();
        }

        DeptDO deptByStoreDeptId = null;
        if (store.getDeptId() != null) {
            deptByStoreDeptId = deptMapper.selectOne(new LambdaQueryWrapper<DeptDO>()
                    .eq(DeptDO::getId, store.getDeptId())
                    .eq(DeptDO::getDeleted, false));
        }

        List<DeptDO> deptByStoreNameList = Collections.emptyList();
        if (StrUtil.isNotBlank(store.getName())) {
            deptByStoreNameList = deptMapper.selectList(new LambdaQueryWrapper<DeptDO>()
                    .eq(DeptDO::getName, store.getName())
                    .eq(DeptDO::getDeleted, false));
        }

        Set<Long> matchDeptIds = new HashSet<>();
        Map<Long, String> deptNameMap = new HashMap<>();
        if (store.getDeptId() != null) {
            matchDeptIds.add(store.getDeptId());
        }
        if (deptByStoreDeptId != null) {
            deptNameMap.put(deptByStoreDeptId.getId(), deptByStoreDeptId.getName());
        }
        for (DeptDO dept : deptByStoreNameList) {
            if (dept == null || dept.getId() == null) {
                continue;
            }
            matchDeptIds.add(dept.getId());
            deptNameMap.putIfAbsent(dept.getId(), dept.getName());
        }

        List<UserStoreDO> userStoreList = userStoreMapper.selectList(new LambdaQueryWrapper<UserStoreDO>()
                .eq(UserStoreDO::getStoreId, storeId)
                .eq(UserStoreDO::getDeleted, false));
        Set<Long> userStoreUserIds = userStoreList == null ? Collections.emptySet() : userStoreList.stream()
                .map(UserStoreDO::getUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        if (matchDeptIds.isEmpty() && userStoreUserIds.isEmpty()) {
            return Collections.emptyList();
        }

        LambdaQueryWrapper<AdminUserDO> userQuery = new LambdaQueryWrapper<AdminUserDO>()
                .eq(AdminUserDO::getDeleted, false)
                .and(wrapper -> wrapper.eq(AdminUserDO::getStatus, 0).or().isNull(AdminUserDO::getStatus))
                .isNotNull(AdminUserDO::getMobile)
                .orderByDesc(AdminUserDO::getId);

        userQuery.and(wrapper -> {
            boolean hasPrevious = false;
            if (!matchDeptIds.isEmpty()) {
                wrapper.in(AdminUserDO::getDeptId, matchDeptIds);
                hasPrevious = true;
            }
            if (!userStoreUserIds.isEmpty()) {
                if (hasPrevious) {
                    wrapper.or();
                }
                wrapper.in(AdminUserDO::getId, userStoreUserIds);
            }
        });

        if (StrUtil.isNotBlank(keyword)) {
            String kw = StrUtil.trim(keyword);
            userQuery.and(wrapper -> wrapper
                    .like(AdminUserDO::getUsername, kw)
                    .or()
                    .like(AdminUserDO::getNickname, kw)
                    .or()
                    .like(AdminUserDO::getMobile, kw));
        }

        Page<AdminUserDO> page = adminUserMapper.selectPage(new Page<>(1, 100, false), userQuery);
        List<AdminUserDO> userList = page == null ? Collections.emptyList() : page.getRecords();
        if (userList == null || userList.isEmpty()) {
            return Collections.emptyList();
        }

        List<WxBindUserRespVO> result = new ArrayList<>();
        for (AdminUserDO user : userList) {
            String phone = cleanPhone(user.getMobile());
            if (StrUtil.isBlank(phone)) {
                continue;
            }
            WxBindUserRespVO vo = new WxBindUserRespVO();
            vo.setUserId(user.getId());
            vo.setUsername(user.getUsername());
            vo.setNickname(user.getNickname());
            vo.setPhone(phone);
            vo.setDeptId(user.getDeptId());
            vo.setDeptName(deptNameMap.get(user.getDeptId()));
            vo.setStoreId(store.getId());
            vo.setStoreName(store.getName());
            vo.setMatchedBy(resolveMatchedBy(store, deptByStoreNameList, userStoreUserIds, user));
            result.add(vo);
        }
        return result;
    }

    private String resolveMatchedBy(StoreDO store,
                                    List<DeptDO> deptByStoreNameList,
                                    Set<Long> userStoreUserIds,
                                    AdminUserDO user) {
        if (store != null && store.getDeptId() != null && store.getDeptId().equals(user.getDeptId())) {
            return "STORE_DEPT_ID";
        }
        if (deptByStoreNameList != null && !deptByStoreNameList.isEmpty()) {
            for (DeptDO dept : deptByStoreNameList) {
                if (dept != null && dept.getId() != null && dept.getId().equals(user.getDeptId())) {
                    return "STORE_DEPT_NAME";
                }
            }
        }
        if (userStoreUserIds != null && userStoreUserIds.contains(user.getId())) {
            return "USER_STORE";
        }
        return "UNKNOWN";
    }

    private WxBindUserRespVO validateAndGetBindableUser(Long storeId, Long userId, String phone) {
        if (storeId == null) {
            throw exception0(1_002_096_001, "门店ID不能为空");
        }
        List<WxBindUserRespVO> users = selectBindableUsersByMyBatisPlus(storeId, null);
        if (users == null || users.isEmpty()) {
            throw exception0(1_002_096_002, "当前门店没有匹配到可绑定后台用户，请检查 h_store.dept_id、system_dept.name、system_users.dept_id/mobile 或 system_user_store 授权关系");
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
            throw exception0(1_002_096_003, "当前用户ID不属于该门店，或该用户没有手机号，不能生成服务号绑定二维码");
        }
        if (StrUtil.isNotBlank(cleanedPhone) && byPhone == null) {
            throw exception0(1_002_096_004, "手机号 {} 没有匹配到当前门店后台用户，不能绑定服务号", cleanedPhone);
        }
        if (byUserId != null && byPhone != null && !byUserId.getUserId().equals(byPhone.getUserId())) {
            throw exception0(1_002_096_005, "后台用户ID与手机号不属于同一个用户，请重新选择接收人");
        }
        WxBindUserRespVO user = byUserId != null ? byUserId : byPhone;
        if (user == null) {
            throw exception0(1_002_096_006, "请先选择后台用户或填写当前门店后台用户的手机号");
        }
        if (StrUtil.isBlank(cleanPhone(user.getPhone()))) {
            throw exception0(1_002_096_007, "后台用户未配置手机号，不能绑定服务号");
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
                .eq(AlertReceiverDO::getPhone, phone)
                .eq(AlertReceiverDO::getDeleted, false)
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
                    .remark("生成微信服务号绑定二维码时自动创建")
                    .build();
            alertReceiverMapper.insert(receiver);
            return;
        }
        boolean needUpdate = false;
        if (user.getUserId() != null && !user.getUserId().equals(receiver.getUserId())) {
            receiver.setUserId(user.getUserId());
            needUpdate = true;
        }
        if (StrUtil.isNotBlank(receiverName) && !receiverName.equals(receiver.getReceiverName())) {
            receiver.setReceiverName(receiverName);
            needUpdate = true;
        }
        if (!Integer.valueOf(1).equals(receiver.getEnableStatus())) {
            receiver.setEnableStatus(1);
            needUpdate = true;
        }
        if (needUpdate) {
            alertReceiverMapper.updateById(receiver);
        }
    }

    private String buildScene(Long storeId, Long userId) {
        return "B" + storeId + "_" + (userId == null ? 0 : userId) + "_" + IdUtil.fastSimpleUUID().substring(0, 8);
    }

    private String normalizeScene(String eventKey) {
        if (StrUtil.isBlank(eventKey)) {
            return null;
        }
        String scene = eventKey.trim();
        if (scene.startsWith("qrscene_")) {
            scene = scene.substring("qrscene_".length());
        }
        return scene;
    }

    private String cleanPhone(String phone) {
        if (phone == null) {
            return null;
        }
        String cleaned = phone.replaceAll("\\D", "");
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
