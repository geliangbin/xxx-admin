package com.nexloko.lkl.module.hotel.service.app.user;

 import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeMultiReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddTokenReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.system.api.social.SocialClientApi;
import com.nexloko.lkl.module.system.api.social.dto.SocialWxPhoneNumberInfoRespDTO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserSaveReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import com.nexloko.lkl.module.system.enums.oauth2.OAuth2ClientConstants;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import com.nexloko.lkl.module.system.service.user.UserAdministrationScope;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.datapermission.core.util.DataPermissionUtils;
import com.nexloko.lkl.framework.security.core.LoginUser;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import java.security.SecureRandom;
import java.util.Collections;
import java.util.HashMap;
import java.util.Arrays;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * B端小程序 - 用户 Service 实现类
 */
@Service
@Slf4j
public class AppUserServiceImpl implements AppUserService {

    /**
     * Redis 中存储扫码添加用户 token 的 key 前缀。
     *
     * value 为 JSON：{ "storeIds": [1,2], "role": "store_admin" }
     */
    private static final String QRCODE_TOKEN_REDIS_PREFIX = "lkl:user:qrcode:token:";

    /**
     * token 在 Redis 中的过期时间（分钟）。
     */
    private static final long QRCODE_TOKEN_EXPIRE_MINUTES = 30L;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private AdminUserService userService;

    @Resource
    private AdminUserMapper userMapper;

    @Resource
    private UserStoreMapper userStoreMapper;

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private StoreService storeService;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private SocialClientApi socialClientApi;

    @Value("${wx.miniapp.app-id}")
    private String wxMiniAppAppId;

    @Value("${wx.miniapp.secret}")
    private String wxMiniAppSecret;

    @Resource
    private OAuth2TokenService oauth2TokenService;

    @Resource
    private PermissionService permissionService;

    @Resource
    private RoleService roleService;

    @Resource
    private UserAdministrationScope administrationScope;

    @Override
    public PageResult<Map<String, Object>> getUserPage(UserPageReqVO pageReqVO) {
        // 按登录用户角色过滤：平台层角色查所有用户，门店层角色查其授权的所有门店下的用户
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();

        if (loginUserId != null && !userStoreService.isPlatformRoleUser(loginUserId)) {
            // 门店层角色：查询其授权的所有门店下的用户
            List<Long> authorizedStoreIds = userStoreService.getLoginAuthorizedStoreIds();
            List<Long> authorizedUserIds = userStoreMapper.selectUserIdsByStoreIds(authorizedStoreIds);

            if (CollUtil.isEmpty(authorizedUserIds)) {
                return new PageResult<>(0L);
            }

            pageReqVO.setUserIds(authorizedUserIds);
        }
        // 平台层角色：不设过滤，查询所有用户

        return userService.getAppUserPage(pageReqVO);
    }

    @Override
    public LiveOrderQrcodeRespVO generateAddUserQrcode(UserQrcodeReqVO reqVO) {
        UserQrcodeMultiReqVO multi = new UserQrcodeMultiReqVO();
        multi.setStoreIds(Collections.singletonList(reqVO.getStoreId()));
        multi.setRole(reqVO.getRole());
        multi.setEnvVersion(reqVO.getEnvVersion());
        return generateMultiAddUserQrcode(multi);
    }

    @Override
    public AppAuthLoginRespVO scanAddUser(UserScanAddReqVO reqVO) {
        // 旧入口只携带可由客户端修改的 storeId/role，不构成管理员的授权凭证。
        throw exception(HOTEL_APP_USER_518);
    }

    private AppAuthLoginRespVO buildLoginRespVO(OAuth2AccessTokenDO accessTokenDO, Long userId) {
        AppAuthLoginRespVO respVO = new AppAuthLoginRespVO();
        respVO.setAccessToken(accessTokenDO.getAccessToken());
        respVO.setRefreshToken(accessTokenDO.getRefreshToken());
        respVO.setExpiresTime(accessTokenDO.getExpiresTime());
        respVO.setUserId(userId);

        AdminUserDO user = userMapper.selectById(userId);
        if (user != null) {
            respVO.setNickname(user.getNickname());
            respVO.setAvatar(user.getAvatar());
            respVO.setMobile(user.getMobile());

            Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(userId);
            if (CollUtil.isNotEmpty(roleIds)) {
                List<RoleDO> roles = roleService.getRoleList(roleIds);
                if (CollUtil.isNotEmpty(roles)) {
                    RoleDO role = roles.get(0);
                    String roleCode = role.getCode();
                    respVO.setRoleCode(roleCode);
                    respVO.setRoleName(role.getName());

                    boolean isAdmin = !RoleCodeEnum.isStoreStaff(roleCode)
                        && !RoleCodeEnum.isPlatformStaff(roleCode);
                    respVO.setIsAdmin(isAdmin);
                }
            }
        }

        return respVO;
    }


    private String fetchWxQrcodeBase64(String scene, String pagePath, String envVersion) {
        try {
            String accessToken = getWxAccessToken();
            if (accessToken == null) {
                log.error("[fetchWxQrcodeBase64] 获取accessToken失败");
                return null;
            }

            log.info("[fetchWxQrcodeBase64] 开始生成小程序码，scene={}, pagePath={}, envVersion={}",
                    scene, pagePath, envVersion);

            String url = "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + accessToken;

            JSONObject params = new JSONObject();
            params.put("scene", scene);
            params.put("page", pagePath);
            params.put("env_version", envVersion);
            params.put("width", 430);
            params.put("check_path", false);
            params.put("is_hyaline", false);

            String paramsStr = params.toString();
            log.info("[fetchWxQrcodeBase64] 请求参数: {}", paramsStr);
            log.info("[fetchWxQrcodeBase64] scene长度: {}", scene.length());

            okhttp3.RequestBody body = okhttp3.RequestBody.create(
                    okhttp3.MediaType.parse("application/json; charset=utf-8"),
                    paramsStr
            );

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .build();

            try (okhttp3.Response response = client.newCall(request).execute()) {
                if (response.body() != null) {
                    byte[] bytes = response.body().bytes();
                    if (bytes != null && bytes.length > 0 && bytes[0] == '{') {
                        String result = new String(bytes, StandardCharsets.UTF_8);
                        JSONObject errorJson = JSONObject.parseObject(result);
                        log.error("[fetchWxQrcodeBase64] 微信接口返回错误: {}, errcode={}, errmsg={}",
                                result, errorJson.getInteger("errcode"), errorJson.getString("errmsg"));
                    } else {
                        String base64 = Base64.encode(bytes);
                        log.info("[fetchWxQrcodeBase64] 小程序码生成成功，base64长度={}", base64.length());
                        return base64;
                    }
                }
            }

        } catch (Exception e) {
            log.error("[fetchWxQrcodeBase64] 小程序码生成失败", e);
        }

        return null;
    }

    private String getWxAccessToken() {
        String url = String.format(
                "https://api.weixin.qq.com/cgi-bin/token?grant_type=client_credential&appid=%s&secret=%s",
                wxMiniAppAppId, wxMiniAppSecret
        );

        try {
            okhttp3.OkHttpClient client = new okhttp3.OkHttpClient.Builder()
                    .connectTimeout(10, TimeUnit.SECONDS)
                    .readTimeout(10, TimeUnit.SECONDS)
                    .writeTimeout(10, TimeUnit.SECONDS)
                    .build();

            okhttp3.Request request = new okhttp3.Request.Builder()
                    .url(url)
                    .get()
                    .build();

            try (okhttp3.Response response = client.newCall(request).execute()) {
                if (response.body() != null) {
                    String body = response.body().string();
                    JSONObject json = JSONObject.parseObject(body);
                    if (json.containsKey("access_token")) {
                        return json.getString("access_token");
                    } else {
                        log.error("[getWxAccessToken] 获取失败: {}", body);
                    }
                }
            }
        } catch (Exception e) {
            log.error("[getWxAccessToken] 获取accessToken异常", e);
        }

        return null;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    @Override
    public void deleteUser(Long id) {
        userService.deleteUser(id);
    }

    @Override
    public List<UserStoreSimpleRespVO> getAuthorizedStoreList() {
        return userStoreService.getLoginAuthorizedStoreList();
    }

    @Override
    public LiveOrderQrcodeRespVO generateMultiAddUserQrcode(UserQrcodeMultiReqVO reqVO) {
        if (!administrationScope.isPlatformOperator() && !administrationScope.isStoreAdministrator()) {
            throw exception(HOTEL_APP_USER_519);
        }
        Long issuerId = SecurityFrameworkUtils.getLoginUserId();
        AdminUserDO issuer = userMapper.selectById(issuerId);
        if (issuer == null || !CommonStatusEnum.ENABLE.getStatus().equals(issuer.getStatus())) {
            throw exception(HOTEL_APP_USER_520);
        }
        UserSaveReqVO grants = invitationGrants(reqVO.getStoreIds(), reqVO.getRole());
        administrationScope.validateSave(grants);

        byte[] random = new byte[16];
        new SecureRandom().nextBytes(random);
        StringBuilder tokenBuilder = new StringBuilder(32);
        for (byte value : random) {
            tokenBuilder.append(String.format("%02x", value & 0xff));
        }
        String token = tokenBuilder.toString();
        JSONObject sceneData = new JSONObject();
        sceneData.put("version", 2);
        sceneData.put("issuerId", issuerId);
        sceneData.put("storeIds", grants.getStoreIds());
        sceneData.put("role", reqVO.getRole());
        stringRedisTemplate.opsForValue().set(QRCODE_TOKEN_REDIS_PREFIX + token, sceneData.toJSONString(),
                QRCODE_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

        String pagePath = "subpackages/more/pages/accountManagement/scanAdd/scanAdd";
        String envVersion = StrUtil.blankToDefault(reqVO.getEnvVersion(), "release");
        LiveOrderQrcodeRespVO respVO = new LiveOrderQrcodeRespVO();
        respVO.setContent(pagePath + "?t=" + token);
        // 32个十六进制字符正好落在微信 scene 长度上限内，角色只信任 Redis 中的值。
        String base64 = fetchWxQrcodeBase64(token, pagePath, envVersion);
        if (StrUtil.isNotBlank(base64)) {
            respVO.setQrcodeBase64("data:image/png;base64," + base64);
        }
        return respVO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppAuthLoginRespVO scanAddUserByToken(UserScanAddTokenReqVO reqVO) {
        if (reqVO.getToken() == null || !reqVO.getToken().matches("[a-f0-9]{32}")) {
            throw exception(HOTEL_APP_USER_521);
        }
        if (StrUtil.isBlank(reqVO.getPhoneCode())) {
            throw exception(HOTEL_APP_USER_522);
        }
        // 一次性兑换：原子读取并删除，两个请求不能复用同一邀请。
        String sceneJson = stringRedisTemplate.execute(new DefaultRedisScript<>(
                "local v=redis.call('GET',KEYS[1]); if v then redis.call('DEL',KEYS[1]); end; return v",
                String.class), Collections.singletonList(QRCODE_TOKEN_REDIS_PREFIX + reqVO.getToken()));
        if (StrUtil.isBlank(sceneJson)) {
            throw exception(HOTEL_APP_USER_523);
        }
        JSONObject scene = JSONObject.parseObject(sceneJson);
        Long issuerId = scene.getLong("issuerId");
        if (!Integer.valueOf(2).equals(scene.getInteger("version")) || issuerId == null
                || scene.getJSONArray("storeIds") == null) {
            throw exception(HOTEL_APP_USER_524);
        }
        AdminUserDO issuer = DataPermissionUtils.executeIgnore(() -> userMapper.selectById(issuerId));
        if (issuer == null || Boolean.TRUE.equals(issuer.getDeleted())
                || !CommonStatusEnum.ENABLE.getStatus().equals(issuer.getStatus())) {
            throw exception(HOTEL_APP_USER_525);
        }
        SecurityContext previous = SecurityContextHolder.getContext();
        SecurityContext invitationContext = SecurityContextHolder.createEmptyContext();
        LoginUser inviter = new LoginUser();
        inviter.setId(issuerId);
        inviter.setUsername(issuer.getUsername());
        inviter.setUserType(UserTypeEnum.ADMIN.getValue());
        inviter.setInfo(new HashMap<>());
        inviter.getInfo().put(LoginUser.INFO_KEY_NICKNAME, issuer.getNickname());
        if (issuer.getDeptId() != null) {
            inviter.getInfo().put(LoginUser.INFO_KEY_DEPT_ID, String.valueOf(issuer.getDeptId()));
        }
        invitationContext.setAuthentication(new UsernamePasswordAuthenticationToken(inviter, null,
                Collections.emptyList()));
        try {
            // 只对服务端保存的一次性邀请使用签发人的实时权限；客户端不能指定签发人或授权内容。
            SecurityContextHolder.setContext(invitationContext);
            UserSaveReqVO user = invitationGrants(scene.getJSONArray("storeIds").toJavaList(Long.class),
                    scene.getString("role"));
            administrationScope.validateSave(user); // 签发后角色/门店被回收时，也拒绝兑换。
            SocialWxPhoneNumberInfoRespDTO phoneInfo = socialClientApi.getWxMaPhoneNumberInfo(2, reqVO.getPhoneCode());
            if (phoneInfo == null || StrUtil.isBlank(phoneInfo.getPhoneNumber())) {
                throw exception(HOTEL_APP_USER_526);
            }
            String phone = phoneInfo.getPhoneNumber();
            user.setUsername(phone);
            user.setMobile(phone);
            // 账号通过扫码获得登录态，初始密码使用随机值，避免手机尾号可猜测。
            user.setPassword(java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16));
            user.setNickname(phone.substring(Math.max(0, phone.length() - 4)));
            Long userId = userService.createUser(user);
            OAuth2AccessTokenDO accessToken = oauth2TokenService.createAccessToken(userId,
                    UserTypeEnum.MEMBER.getValue(), OAuth2ClientConstants.CLIENT_ID_DEFAULT, null);
            return buildLoginRespVO(accessToken, userId);
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }

    private UserSaveReqVO invitationGrants(List<Long> requestedStores, String roleCode) {
        if (!RoleCodeEnum.STORE_ADMIN.getCode().equals(roleCode)
                && !RoleCodeEnum.STORE_STAFF.getCode().equals(roleCode)) {
            throw exception(HOTEL_APP_USER_527);
        }
        if (requestedStores == null || requestedStores.isEmpty() || requestedStores.contains(null)) {
            throw exception(HOTEL_APP_USER_528);
        }
        RoleDO role = roleService.getRoleList().stream().filter(item -> roleCode.equals(item.getCode())
                && CommonStatusEnum.ENABLE.getStatus().equals(item.getStatus())).findFirst()
                .orElseThrow(() -> exception(HOTEL_APP_USER_529));
        UserSaveReqVO grants = new UserSaveReqVO();
        grants.setRoleIds(Collections.singleton(role.getId()));
        grants.setStoreIds(requestedStores.stream().distinct().collect(Collectors.toList()));
        grants.setBelongStoreId(grants.getStoreIds().get(0));
        return grants;
    }

        @Override
    public Map<String, Object> getUserDetail(Long id) {
        // 1. 获取基础用户信息（复用 system 模块的方法）
        Map<String, Object> result = userService.getAppUserDetail(id, null);
        if (result == null) {
            result = new HashMap<>();
        }

        // 2. 查询该用户授权的门店 ID
        List<Long> storeIds = userStoreMapper.selectStoreIdsByUserId(id);

        // 3. 查询门店名称
        List<String> storeNames = new ArrayList<>();
        if (CollUtil.isNotEmpty(storeIds)) {
            List<StoreDO> stores = storeMapper.selectListByIds(storeIds);
            if (CollUtil.isNotEmpty(stores)) {
                storeNames = stores.stream()
                        .map(StoreDO::getName)
                        .filter(StrUtil::isNotBlank)
                        .collect(Collectors.toList());
            }
        }

        // 4. 放入结果
        result.put("storeNames", storeNames);
        return result;
    }

}