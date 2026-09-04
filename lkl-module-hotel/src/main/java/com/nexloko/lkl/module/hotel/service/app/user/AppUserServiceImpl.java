package com.nexloko.lkl.module.hotel.service.app.user;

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
        return generateQrcode(reqVO);
    }

    @Override
    public AppAuthLoginRespVO scanAddUser(UserScanAddReqVO reqVO) {
        String phoneCode = reqVO.getPhoneCode();
        if (cn.hutool.core.util.StrUtil.isBlank(phoneCode)) {
            throw new IllegalArgumentException("授权code不能为空");
        }

        SocialWxPhoneNumberInfoRespDTO phoneInfo = socialClientApi.getWxMaPhoneNumberInfo(2, phoneCode);
        if (phoneInfo == null || cn.hutool.core.util.StrUtil.isBlank(phoneInfo.getPhoneNumber())) {
            throw new IllegalArgumentException("获取手机号失败");
        }

        String phone = phoneInfo.getPhoneNumber();
        String last4Digits = phone.substring(phone.length() - 4);

        log.info("[scanAddUser][扫码添加用户，storeId={}, role={}, phone={}]",
                reqVO.getStoreId(),
                reqVO.getRole(),
                maskPhone(phone));

        StoreDO store = storeMapper.selectByIdAndDeletedFalse(reqVO.getStoreId());
        if (store == null) {
            throw new IllegalArgumentException("门店不存在");
        }

        UserSaveReqVO userReqVO = new UserSaveReqVO();
        userReqVO.setUsername(phone);
        userReqVO.setMobile(phone);
        userReqVO.setPassword(last4Digits);
        userReqVO.setNickname(last4Digits);
        userReqVO.setDeptId(store.getDeptId());

        Long userId = userService.createUser(userReqVO);

        userService.assignUserRole(userId, reqVO.getRole());

        //门店管理员授权全部门店，门店员工只授权当前门店
        if (RoleCodeEnum.STORE_ADMIN.getCode().equals(reqVO.getRole())) {
            // 门店管理员：授权全部门店
            List<StoreDO> allStores = storeMapper.selectSimpleList();
            if (CollUtil.isNotEmpty(allStores)) {
                for (StoreDO s : allStores) {
                    userStoreMapper.insertUserStore(userId, s.getId(), store.getTenantId().longValue());
                }
            }
        } else {
            // 门店员工：只授权当前门店
            userStoreMapper.insertUserStore(userId, reqVO.getStoreId(), store.getTenantId().longValue());
        }

        // 创建token，实现自动登录
        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.createAccessToken(
                userId, UserTypeEnum.MEMBER.getValue(),
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null);

        // 构建登录响应
        return buildLoginRespVO(accessTokenDO, userId);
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

    private LiveOrderQrcodeRespVO generateQrcode(UserQrcodeReqVO reqVO) {
        LiveOrderQrcodeRespVO respVO = new LiveOrderQrcodeRespVO();
        String pagePath = "subpackages/more/pages/accountManagement/scanAdd/scanAdd";

        String scene = reqVO.getStoreId() + "," + reqVO.getRole();
        log.info("[generateQrcode] scene内容: {}, 长度: {}", scene, scene.length());

        respVO.setContent(pagePath + "?s=" + reqVO.getStoreId() + "&r=" + reqVO.getRole());

        String envVersion = reqVO.getEnvVersion();
        if (envVersion == null || envVersion.isEmpty()) {
            envVersion = "release";
        }

        String base64 = fetchWxQrcodeBase64(scene, pagePath, envVersion);
        if (StrUtil.isNotBlank(base64)) {
            respVO.setQrcodeBase64("data:image/png;base64," + base64);
        }

        return respVO;
    }

    /**
     * 调用微信 getwxacodeunlimit 接口生成小程序码，返回 base64 字符串。
     *
     * @param scene       scene 参数（最大 32 字符）
     * @param pagePath    小程序页面路径
     * @param envVersion  小程序版本环境
     * @return base64 字符串（不含 data:image 前缀），失败返回 null
     */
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
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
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
                    .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
                    .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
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
        userMapper.deleteById(id);
    }

    @Override
    public List<UserStoreSimpleRespVO> getAuthorizedStoreList() {
        return userStoreService.getLoginAuthorizedStoreList();
    }

    @Override
    public LiveOrderQrcodeRespVO generateMultiAddUserQrcode(UserQrcodeMultiReqVO reqVO) {
        LiveOrderQrcodeRespVO respVO = new LiveOrderQrcodeRespVO();
        String pagePath = "subpackages/more/pages/accountManagement/scanAdd/scanAdd";

        List<Long> storeIds = reqVO.getStoreIds();
        if (CollUtil.isEmpty(storeIds)) {
            throw new IllegalArgumentException("门店ID列表不能为空");
        }

        storeIds = storeIds.stream().filter(java.util.Objects::nonNull).distinct()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(storeIds)) {
            throw new IllegalArgumentException("门店ID列表不能为空");
        }

        String role = reqVO.getRole();

        String token = IdUtil.fastSimpleUUID().substring(0, 8);

        JSONObject sceneData = new JSONObject();
        sceneData.put("storeIds", storeIds);
        sceneData.put("role", role);

        String redisKey = QRCODE_TOKEN_REDIS_PREFIX + token;
        stringRedisTemplate.opsForValue().set(redisKey, sceneData.toJSONString(),
                QRCODE_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

        log.info("[generateMultiAddUserQrcode] token已存入Redis, token={}, storeIds={}, role={}",
                token, storeIds, role);

        String envVersion = reqVO.getEnvVersion();
        if (envVersion == null || envVersion.isEmpty()) {
            envVersion = "release";
        }

        respVO.setContent(pagePath + "?t=" + token);

        String scene = token + "-" + role;
        String base64 = fetchWxQrcodeBase64(scene, pagePath, envVersion);
       if (StrUtil.isNotBlank(base64)) {
            respVO.setQrcodeBase64("data:image/png;base64," + base64);
        }

        return respVO;
    }

    @Override
    public AppAuthLoginRespVO scanAddUserByToken(UserScanAddTokenReqVO reqVO) {
        String token = reqVO.getToken();
        String phoneCode = reqVO.getPhoneCode();
        if (StrUtil.isBlank(phoneCode)) {
            throw exception(1_002_000_101, "授权code不能为空");
        }

        String redisKey = QRCODE_TOKEN_REDIS_PREFIX + token;
        String sceneJson = stringRedisTemplate.opsForValue().get(redisKey);
        if (StrUtil.isBlank(sceneJson)) {
            throw exception(1_002_000_102, "二维码已过期或不存在，请重新生成");
        }

        JSONObject sceneData = JSONObject.parseObject(sceneJson);
        List<Long> storeIds = sceneData.getJSONArray("storeIds").toJavaList(Long.class);
        String role = sceneData.getString("role");

        if (CollUtil.isEmpty(storeIds)) {
            throw exception(1_002_000_103, "门店ID列表不能为空");
        }
        if (StrUtil.isBlank(role)) {
            throw exception(1_002_000_104, "角色标识不能为空");
        }

        SocialWxPhoneNumberInfoRespDTO phoneInfo = socialClientApi.getWxMaPhoneNumberInfo(2, phoneCode);
        if (phoneInfo == null || StrUtil.isBlank(phoneInfo.getPhoneNumber())) {
            throw exception(1_002_000_105, "获取手机号失败");
        }

        String phone = phoneInfo.getPhoneNumber();
        String last4Digits = phone.substring(phone.length() - 4);

        log.info("[scanAddUserByToken][扫码添加用户，storeIds={}, role={}, phone={}]",
                storeIds, role, maskPhone(phone));

        List<StoreDO> stores = storeMapper.selectListByIds(storeIds);
        if (CollUtil.isEmpty(stores)) {
            throw exception(1_002_000_106, "门店不存在");
        }

        java.util.Map<Long, StoreDO> storeMap = new java.util.HashMap<>();
        for (StoreDO s : stores) {
            storeMap.put(s.getId(), s);
        }

        StoreDO firstStore = storeMap.get(storeIds.get(0));
        if (firstStore == null) {
            throw new IllegalArgumentException("门店不存在");
        }

        UserSaveReqVO userReqVO = new UserSaveReqVO();
        userReqVO.setUsername(phone);
        userReqVO.setMobile(phone);
        userReqVO.setPassword(last4Digits);
        userReqVO.setNickname(last4Digits);
        userReqVO.setDeptId(firstStore.getDeptId());

        Long userId = userService.createUser(userReqVO);

        userService.assignUserRole(userId, role);

        for (Long storeId : storeIds) {
            StoreDO store = storeMap.get(storeId);
            if (store == null) {
                continue;
            }
            userStoreMapper.insertUserStore(userId, storeId,
                    store.getTenantId() != null ? store.getTenantId().longValue() : 1L);
        }

        log.info("[scanAddUserByToken][用户授权门店完成，userId={}, storeIds={}]", userId, storeIds);

        stringRedisTemplate.delete(redisKey);

        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.createAccessToken(
                userId, UserTypeEnum.MEMBER.getValue(),
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null);

        return buildLoginRespVO(accessTokenDO, userId);
    }

        @Override
    public Map<String, Object> getUserDetail(Long id) {
        // 1. 获取基础用户信息（复用 system 模块的方法）
        Map<String, Object> result = userService.getAppUserDetail(id, null);
        if (result == null) {
            result = new java.util.HashMap<>();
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