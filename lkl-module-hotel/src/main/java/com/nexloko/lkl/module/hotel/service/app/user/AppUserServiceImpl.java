package com.nexloko.lkl.module.hotel.service.app.user;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.collection.CollUtil;
import com.alibaba.fastjson.JSONObject;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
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
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * B端小程序 - 用户 Service 实现类
 */
@Service
@Slf4j
public class AppUserServiceImpl implements AppUserService {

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
        // 如果传了 storeId，查询授权该门店的所有用户
        Long storeId = pageReqVO.getStoreId();
        if (storeId != null) {
            List<Long> authorizedUserIds = new ArrayList<>();

            // 1. 查询授权了该门店的普通用户
            List<Long> storeAuthorizedUserIds = userStoreMapper.selectUserIdsByStoreId(storeId);
            if (CollUtil.isNotEmpty(storeAuthorizedUserIds)) {
                authorizedUserIds.addAll(storeAuthorizedUserIds);
            }

            // 2. 查询所有用户，筛选平台端角色的用户（他们默认拥有所有门店权限）
            List<AdminUserDO> allUsers = userMapper.selectList();
            for (AdminUserDO user : allUsers) {
                if (userStoreService.isPlatformRoleUser(user.getId())) {
                    authorizedUserIds.add(user.getId());
                }
            }

            // 3. 去重
            authorizedUserIds = authorizedUserIds.stream().distinct().collect(Collectors.toList());

            if (CollUtil.isEmpty(authorizedUserIds)) {
                return new PageResult<>(0L);
            }

            // 4. 设置 userIds 过滤条件
            pageReqVO.setUserIds(authorizedUserIds);
        }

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

        try {
            String accessToken = getWxAccessToken();
            if (accessToken == null) {
                log.error("[generateQrcode] 获取accessToken失败");
                return respVO;
            }

            log.info("[generateQrcode] 开始生成小程序码，storeId={}, role={}, envVersion={}",
                    reqVO.getStoreId(), reqVO.getRole(), envVersion);

            String url = "https://api.weixin.qq.com/wxa/getwxacodeunlimit?access_token=" + accessToken;

            JSONObject params = new JSONObject();
            params.put("scene", scene);
            params.put("page", pagePath);
            params.put("env_version", envVersion);
            params.put("width", 430);
            params.put("check_path", false);
            params.put("is_hyaline", false);

            String paramsStr = params.toString();
            log.info("[generateQrcode] 请求参数: {}", paramsStr);
            log.info("[generateQrcode] scene长度: {}", scene.length());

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
                        log.error("[generateQrcode] 微信接口返回错误: {}, errcode={}, errmsg={}",
                                result, errorJson.getInteger("errcode"), errorJson.getString("errmsg"));
                    } else {
                        String base64 = Base64.encode(bytes);
                        respVO.setQrcodeBase64("data:image/png;base64," + base64);
                        log.info("[generateQrcode] 小程序码生成成功，base64长度={}", base64.length());
                    }
                }
            }

        } catch (Exception e) {
            log.error("[generateQrcode] 小程序码生成失败", e);
        }

        return respVO;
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

}