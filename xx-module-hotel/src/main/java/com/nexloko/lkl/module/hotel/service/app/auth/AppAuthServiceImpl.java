package com.nexloko.lkl.module.hotel.service.app.auth;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.common.util.servlet.ServletUtils;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthPasswordLoginReqVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthWeixinLoginReqVO;
import com.nexloko.lkl.module.system.api.logger.dto.LoginLogCreateReqDTO;
import com.nexloko.lkl.module.system.api.social.SocialClientApi;
import com.nexloko.lkl.module.system.api.social.dto.SocialUserBindReqDTO;
import com.nexloko.lkl.module.system.api.social.dto.SocialUserRespDTO;
import com.nexloko.lkl.module.system.api.social.dto.SocialWxPhoneNumberInfoRespDTO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.enums.logger.LoginLogTypeEnum;
import com.nexloko.lkl.module.system.enums.logger.LoginResultEnum;
import com.nexloko.lkl.module.system.enums.oauth2.OAuth2ClientConstants;
import com.nexloko.lkl.module.system.enums.social.SocialTypeEnum;
import com.nexloko.lkl.module.system.service.logger.LoginLogService;
import com.nexloko.lkl.module.system.service.oauth2.OAuth2TokenService;
import com.nexloko.lkl.module.system.service.social.SocialUserService;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.Objects;
import com.nexloko.lkl.module.system.dal.dataobject.permission.RoleDO;
import com.nexloko.lkl.module.system.enums.permission.RoleCodeEnum;
import com.nexloko.lkl.module.system.service.permission.PermissionService;
import com.nexloko.lkl.module.system.service.permission.RoleService;
import cn.hutool.core.collection.CollUtil;
import java.util.Set;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.AUTH_LOGIN_USER_NOT_EXISTS;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.AUTH_LOGIN_BAD_CREDENTIALS;
import static com.nexloko.lkl.module.system.enums.ErrorCodeConstants.AUTH_LOGIN_USER_DISABLED;


/**
 * 小程序认证 Service 实现类
 *
 * @author jack
 */
@Service
@Slf4j
public class AppAuthServiceImpl implements AppAuthService {

    @Resource
    private AdminUserService userService;
    @Resource
    private OAuth2TokenService oauth2TokenService;
    @Resource
    private SocialUserService socialUserService;
    @Resource
    private SocialClientApi socialClientApi;
    @Resource
    private LoginLogService loginLogService;
    @Resource
    private PermissionService permissionService;
    @Resource
    private RoleService roleService;

    private static final String SOURCE_MANAGER = "manager";
    private static final String SOURCE_CUSTOMER = "customer";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AppAuthLoginRespVO weixinLogin(AppAuthWeixinLoginReqVO reqVO) {
        Integer socialType = SocialTypeEnum.WECHAT_MINI_PROGRAM.getType();
        Integer userType = UserTypeEnum.MEMBER.getValue();

        SocialUserRespDTO socialUser = socialUserService.getSocialUserByCode(userType, socialType, reqVO.getLoginCode(), null);
        if (socialUser == null) {
            createLoginLog(null, null, LoginLogTypeEnum.LOGIN_SOCIAL, LoginResultEnum.BAD_CREDENTIALS);
            throw exception(AUTH_LOGIN_BAD_CREDENTIALS);
        }

        SocialWxPhoneNumberInfoRespDTO phoneNumberInfo = socialClientApi.getWxMaPhoneNumberInfo(userType, reqVO.getPhoneCode());
        if (phoneNumberInfo == null || StrUtil.isBlank(phoneNumberInfo.getPhoneNumber())) {
            createLoginLog(null, null, LoginLogTypeEnum.LOGIN_SOCIAL, LoginResultEnum.BAD_CREDENTIALS);
            throw exception(AUTH_LOGIN_BAD_CREDENTIALS);
        }

        String mobile = phoneNumberInfo.getPhoneNumber();
        AdminUserDO user = userService.getUserByMobile(mobile);
        if (user == null) {
            createLoginLog(null, mobile, LoginLogTypeEnum.LOGIN_SOCIAL, LoginResultEnum.BAD_CREDENTIALS);
            throw exception(AUTH_LOGIN_USER_NOT_EXISTS);
        }

        if (CommonStatusEnum.isDisable(user.getStatus())) {
            createLoginLog(user.getId(), mobile, LoginLogTypeEnum.LOGIN_SOCIAL, LoginResultEnum.USER_DISABLED);
            throw exception(AUTH_LOGIN_USER_DISABLED);
        }

        if (socialUser.getUserId() == null) {
            socialUserService.bindSocialUser(new SocialUserBindReqDTO(
                    user.getId(), userType, socialType, reqVO.getLoginCode(), null));
        }

        if (StrUtil.isNotBlank(socialUser.getAvatar()) && StrUtil.isBlank(user.getAvatar())) {
            userService.updateUserAvatar(user.getId(), socialUser.getAvatar());
            user.setAvatar(socialUser.getAvatar());
            log.info("[weixinLogin] 更新用户头像, userId={}, avatar={}", user.getId(), socialUser.getAvatar());
        }

        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.createAccessToken(user.getId(), userType,
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null);

        createLoginLog(user.getId(), mobile, LoginLogTypeEnum.LOGIN_SOCIAL, LoginResultEnum.SUCCESS);

        return buildLoginRespVO(accessTokenDO, user, reqVO.getSource());
    }

    @Override
    public AppAuthLoginRespVO passwordLogin(AppAuthPasswordLoginReqVO reqVO) {
        AdminUserDO user = authenticate(reqVO.getUsername(), reqVO.getPassword());

        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.createAccessToken(user.getId(), UserTypeEnum.MEMBER.getValue(),
                OAuth2ClientConstants.CLIENT_ID_DEFAULT, null);

        createLoginLog(user.getId(), reqVO.getUsername(), LoginLogTypeEnum.LOGIN_USERNAME, LoginResultEnum.SUCCESS);

        return buildLoginRespVO(accessTokenDO, user, reqVO.getSource());
    }

    @Override
    public AppAuthLoginRespVO refreshToken(String refreshToken) {
        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.refreshAccessToken(refreshToken, OAuth2ClientConstants.CLIENT_ID_DEFAULT);
        AdminUserDO user = userService.getUser(accessTokenDO.getUserId());
        return buildLoginRespVO(accessTokenDO, user, null);
    }

    @Override
    public void logout(String token) {
        OAuth2AccessTokenDO accessTokenDO = oauth2TokenService.removeAccessToken(token);
        if (accessTokenDO == null) {
            return;
        }
        createLogoutLog(accessTokenDO.getUserId(), LoginLogTypeEnum.LOGOUT_SELF.getType());
    }

    @Override
    public void kickOutUser(Long userId) {
        if (userId == null) {
            return;
        }
        oauth2TokenService.removeAccessToken(userId, UserTypeEnum.MEMBER.getValue());
    }

    private AdminUserDO authenticate(String username, String password) {
        final LoginLogTypeEnum logTypeEnum = LoginLogTypeEnum.LOGIN_USERNAME;
        AdminUserDO user = userService.getUserByUsername(username);
        if (user == null) {
            createLoginLog(null, username, logTypeEnum, LoginResultEnum.BAD_CREDENTIALS);
            throw exception(AUTH_LOGIN_BAD_CREDENTIALS);
        }
        if (!userService.isPasswordMatch(password, user.getPassword())) {
            createLoginLog(user.getId(), username, logTypeEnum, LoginResultEnum.BAD_CREDENTIALS);
            throw exception(AUTH_LOGIN_BAD_CREDENTIALS);
        }
        if (CommonStatusEnum.isDisable(user.getStatus())) {
            createLoginLog(user.getId(), username, logTypeEnum, LoginResultEnum.USER_DISABLED);
            throw exception(AUTH_LOGIN_USER_DISABLED);
        }
        return user;
    }

    private AppAuthLoginRespVO buildLoginRespVO(OAuth2AccessTokenDO accessTokenDO, AdminUserDO user, String source) {
        AppAuthLoginRespVO respVO = BeanUtils.toBean(accessTokenDO, AppAuthLoginRespVO.class);
        if (user != null) {
            respVO.setNickname(user.getNickname());
            respVO.setAvatar(user.getAvatar());
            respVO.setMobile(user.getMobile());

            // 获取用户角色信息
            Set<Long> roleIds = permissionService.getUserRoleIdListByUserId(user.getId());
            if (CollUtil.isNotEmpty(roleIds)) {
                List<RoleDO> roles = roleService.getRoleList(roleIds);
                if (CollUtil.isNotEmpty(roles)) {
                    // 取第一个角色（通常用户只有一个角色）
                    RoleDO role = roles.get(0);
                    String roleCode = role.getCode();
                    respVO.setRoleCode(roleCode);
                    respVO.setRoleName(role.getName());

                    // 判断是否管理员角色（员工角色返回 false）
                    boolean isAdmin = !RoleCodeEnum.isStoreStaff(roleCode) 
                        && !RoleCodeEnum.isPlatformStaff(roleCode);
                    respVO.setIsAdmin(isAdmin);
                }
            }
        }
        respVO.setType(getUserType(source));
        return respVO;
    }

    private Integer getUserType(String source) {
        if (SOURCE_MANAGER.equals(source)) {
            return 1;
        } else if (SOURCE_CUSTOMER.equals(source)) {
            return 2;
        }
        return 1;
    }

    private void createLoginLog(Long userId, String username, LoginLogTypeEnum logTypeEnum, LoginResultEnum loginResult) {
        LoginLogCreateReqDTO reqDTO = new LoginLogCreateReqDTO();
        reqDTO.setLogType(logTypeEnum.getType());
        reqDTO.setUserId(userId);
        reqDTO.setUserType(UserTypeEnum.ADMIN.getValue());
        reqDTO.setUsername(username);
        reqDTO.setUserAgent(ServletUtils.getUserAgent());
        reqDTO.setUserIp(ServletUtils.getClientIP());
        reqDTO.setResult(loginResult.getResult());
        loginLogService.createLoginLog(reqDTO);
        if (userId != null && Objects.equals(LoginResultEnum.SUCCESS.getResult(), loginResult.getResult())) {
            userService.updateUserLogin(userId, ServletUtils.getClientIP());
        }
    }

    private void createLogoutLog(Long userId, Integer logType) {
        LoginLogCreateReqDTO reqDTO = new LoginLogCreateReqDTO();
        reqDTO.setLogType(logType);
        reqDTO.setUserId(userId);
        reqDTO.setUserType(UserTypeEnum.ADMIN.getValue());
        reqDTO.setUsername(getUsername(userId));
        reqDTO.setUserAgent(ServletUtils.getUserAgent());
        reqDTO.setUserIp(ServletUtils.getClientIP());
        reqDTO.setResult(LoginResultEnum.SUCCESS.getResult());
        loginLogService.createLoginLog(reqDTO);
    }

    private String getUsername(Long userId) {
        if (userId == null) {
            return null;
        }
        AdminUserDO user = userService.getUser(userId);
        return user != null ? user.getUsername() : null;
    }

}