package com.nexloko.lkl.module.system.service.oauth2;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.ObjectUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.enums.CommonStatusEnum;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.exception.enums.GlobalErrorCodeConstants;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.date.DateUtils;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import com.nexloko.lkl.module.system.controller.admin.oauth2.vo.token.OAuth2AccessTokenPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2AccessTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2ClientDO;
import com.nexloko.lkl.module.system.dal.dataobject.oauth2.OAuth2RefreshTokenDO;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.oauth2.OAuth2AccessTokenMapper;
import com.nexloko.lkl.module.system.dal.mysql.oauth2.OAuth2RefreshTokenMapper;
import com.nexloko.lkl.module.system.dal.redis.oauth2.OAuth2AccessTokenRedisDAO;
import com.nexloko.lkl.module.system.service.user.AdminUserService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertSet;

/**
 * OAuth2.0 Token Service 实现类
 *
 * @author jack
 */
@Service
public class OAuth2TokenServiceImpl implements OAuth2TokenService {

    @Resource
    private OAuth2AccessTokenMapper oauth2AccessTokenMapper;
    @Resource
    private OAuth2RefreshTokenMapper oauth2RefreshTokenMapper;

    @Resource
    private OAuth2AccessTokenRedisDAO oauth2AccessTokenRedisDAO;

    @Resource
    private OAuth2ClientService oauth2ClientService;
    @Resource
    @Lazy // 懒加载，避免循环依赖
    private AdminUserService adminUserService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OAuth2AccessTokenDO createAccessToken(Long userId, Integer userType, String clientId, List<String> scopes) {
        validateTokenUser(userId, userType);
        OAuth2ClientDO clientDO = oauth2ClientService.validOAuthClientFromCache(clientId);
        // 创建刷新令牌
        OAuth2RefreshTokenDO refreshTokenDO = createOAuth2RefreshToken(userId, userType, clientDO, scopes);
        // 创建访问令牌
        return createOAuth2AccessToken(refreshTokenDO, clientDO);
    }

    @Override
    @Transactional(noRollbackFor = ServiceException.class)
    public OAuth2AccessTokenDO refreshAccessToken(String refreshToken, String clientId) {
        // 查询访问令牌
        OAuth2RefreshTokenDO refreshTokenDO = oauth2RefreshTokenMapper.selectByRefreshToken(refreshToken);
        if (refreshTokenDO == null) {
            throw exception0(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "无效的刷新令牌");
        }

        // 校验 Client 匹配
        OAuth2ClientDO clientDO = oauth2ClientService.validOAuthClientFromCache(clientId);
        if (ObjectUtil.notEqual(clientId, refreshTokenDO.getClientId())) {
            throw exception0(GlobalErrorCodeConstants.BAD_REQUEST.getCode(), "刷新令牌的客户端编号不正确");
        }

        // Token 查询忽略请求中的物业头，用户状态和令牌写入必须使用令牌自身的物业。
        TenantUtils.execute(refreshTokenDO.getTenantId(), () -> {
            validateTokenUser(refreshTokenDO.getUserId(), refreshTokenDO.getUserType());
            removeAccessTokensByRefreshToken(refreshToken);

            // 已过期的情况下，删除刷新令牌
            if (DateUtils.isExpired(refreshTokenDO.getExpiresTime())) {
                oauth2RefreshTokenMapper.deleteById(refreshTokenDO.getId());
                throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "刷新令牌已过期");
            }
        });

        // 创建访问令牌
        return createOAuth2AccessToken(refreshTokenDO, clientDO);
    }

    @Override
    public OAuth2AccessTokenDO getAccessToken(String accessToken) {
        // 优先从 Redis 中获取
        OAuth2AccessTokenDO accessTokenDO = oauth2AccessTokenRedisDAO.get(accessToken);
        if (accessTokenDO != null) {
            // 旧版本曾把 refresh_token 转为 access_token 缓存；升级后也必须拒绝这些缓存。
            if (ObjectUtil.equal(accessToken, accessTokenDO.getRefreshToken())) {
                oauth2AccessTokenRedisDAO.delete(accessToken);
                return null;
            }
            return accessTokenDO;
        }

        // 获取不到，从 MySQL 中获取访问令牌
        accessTokenDO = oauth2AccessTokenMapper.selectByAccessToken(accessToken);

        // 如果在 MySQL 存在，则往 Redis 中写入
        if (accessTokenDO != null && !DateUtils.isExpired(accessTokenDO.getExpiresTime())) {
            oauth2AccessTokenRedisDAO.set(accessTokenDO);
        }
        return accessTokenDO;
    }

    @Override
    public OAuth2AccessTokenDO checkAccessToken(String accessToken) {
        OAuth2AccessTokenDO accessTokenDO = getAccessToken(accessToken);
        if (accessTokenDO == null) {
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "访问令牌不存在");
        }
        if (DateUtils.isExpired(accessTokenDO.getExpiresTime())) {
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "访问令牌已过期");
        }

        // 兼容历史 token：旧 token 的 userInfo 里只有 nickname / deptId，没有 username。
        // 这里在校验 token 时自动补齐，避免用户不重新登录时自动填充仍然拿不到 username。
        TenantUtils.execute(accessTokenDO.getTenantId(), () -> {
            validateTokenUser(accessTokenDO.getUserId(), accessTokenDO.getUserType());
            fillAccessTokenUserInfoIfNecessary(accessTokenDO);
        });
        return accessTokenDO;
    }

    /** ADMIN 和 MEMBER 当前共用 system_users；客户端凭据的 userId=0 不对应真人账号。 */
    private void validateTokenUser(Long userId, Integer userType) {
        if (userId == null || userId <= 0
                || (!UserTypeEnum.ADMIN.getValue().equals(userType)
                && !UserTypeEnum.MEMBER.getValue().equals(userType))) {
            return;
        }
        AdminUserDO user = adminUserService.getUser(userId);
        if (user == null || Boolean.TRUE.equals(user.getDeleted()) || !CommonStatusEnum.isEnable(user.getStatus())) {
            throw exception0(GlobalErrorCodeConstants.UNAUTHORIZED.getCode(), "用户不存在或已停用");
        }
    }

    /**
     * 补齐访问令牌中的用户信息。
     *
     * <p>历史数据里 access_token.user_info 可能没有 username，导致
     * {@link com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils#getLoginUsername()}
     * 返回空，从而 creator / updater 无法按 username 自动填充。</p>
     */
    private void fillAccessTokenUserInfoIfNecessary(OAuth2AccessTokenDO accessTokenDO) {
        if (accessTokenDO == null || accessTokenDO.getUserId() == null || accessTokenDO.getUserType() == null) {
            return;
        }
        if (!accessTokenDO.getUserType().equals(UserTypeEnum.ADMIN.getValue())
                && !accessTokenDO.getUserType().equals(UserTypeEnum.MEMBER.getValue())) {
            return;
        }
        if (StrUtil.isNotBlank(MapUtil.getStr(accessTokenDO.getUserInfo(), LoginUser.INFO_KEY_USERNAME))) {
            return;
        }

        Map<String, String> userInfo = buildUserInfo(accessTokenDO.getUserId(), accessTokenDO.getUserType());
        if (MapUtil.isEmpty(userInfo)) {
            return;
        }

        accessTokenDO.setUserInfo(userInfo);
        oauth2AccessTokenMapper.updateById(accessTokenDO);
        oauth2AccessTokenRedisDAO.set(accessTokenDO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OAuth2AccessTokenDO removeAccessToken(String accessToken) {
        // 删除访问令牌
        OAuth2AccessTokenDO accessTokenDO = oauth2AccessTokenMapper.selectByAccessToken(accessToken);
        if (accessTokenDO == null) {
            oauth2AccessTokenRedisDAO.delete(accessToken);
            return null;
        }
        TenantUtils.execute(accessTokenDO.getTenantId(), () -> {
            oauth2AccessTokenMapper.deleteById(accessTokenDO.getId());
            oauth2AccessTokenRedisDAO.delete(accessToken);
            // 同一刷新令牌可能因并发续期产生多个访问令牌，退出时一并撤销。
            removeAccessTokensByRefreshToken(accessTokenDO.getRefreshToken());
            oauth2RefreshTokenMapper.deleteByRefreshToken(accessTokenDO.getRefreshToken());
        });
        return accessTokenDO;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeAccessToken(Long userId, Integer userType) {
        List<OAuth2AccessTokenDO> accessTokens = oauth2AccessTokenMapper.selectListByUserIdAndUserType(userId, userType);
        accessTokens.forEach(accessToken -> {
            // 删除访问令牌
            oauth2AccessTokenMapper.deleteById(accessToken.getId());
            oauth2AccessTokenRedisDAO.delete(accessToken.getAccessToken());
            // 删除刷新令牌
            oauth2RefreshTokenMapper.deleteByRefreshToken(accessToken.getRefreshToken());
            oauth2AccessTokenRedisDAO.delete(accessToken.getRefreshToken());
        });
        // 访问令牌已被清理或过期时，仍须撤销剩余的刷新令牌。
        List<OAuth2RefreshTokenDO> refreshTokens = oauth2RefreshTokenMapper.selectList(
                OAuth2RefreshTokenDO::getUserId, userId, OAuth2RefreshTokenDO::getUserType, userType);
        refreshTokens.forEach(refreshToken -> {
            oauth2RefreshTokenMapper.deleteByRefreshToken(refreshToken.getRefreshToken());
            oauth2AccessTokenRedisDAO.delete(refreshToken.getRefreshToken());
        });
    }

    private void removeAccessTokensByRefreshToken(String refreshToken) {
        List<OAuth2AccessTokenDO> accessTokens = oauth2AccessTokenMapper.selectListByRefreshToken(refreshToken);
        if (CollUtil.isNotEmpty(accessTokens)) {
            oauth2AccessTokenMapper.deleteByIds(convertSet(accessTokens, OAuth2AccessTokenDO::getId));
            oauth2AccessTokenRedisDAO.deleteList(convertSet(accessTokens, OAuth2AccessTokenDO::getAccessToken));
        }
        oauth2AccessTokenRedisDAO.delete(refreshToken);
    }

    @Override
    public PageResult<OAuth2AccessTokenDO> getAccessTokenPage(OAuth2AccessTokenPageReqVO reqVO) {
        return oauth2AccessTokenMapper.selectPage(reqVO);
    }

    private OAuth2AccessTokenDO createOAuth2AccessToken(OAuth2RefreshTokenDO refreshTokenDO, OAuth2ClientDO clientDO) {
        OAuth2AccessTokenDO accessTokenDO = new OAuth2AccessTokenDO().setAccessToken(generateAccessToken())
                .setUserId(refreshTokenDO.getUserId()).setUserType(refreshTokenDO.getUserType())
                .setClientId(clientDO.getClientId()).setScopes(refreshTokenDO.getScopes())
                .setRefreshToken(refreshTokenDO.getRefreshToken())
                .setExpiresTime(LocalDateTime.now().plusSeconds(
                        UserTypeEnum.MEMBER.getValue().equals(refreshTokenDO.getUserType()) ? 31536000L : clientDO.getAccessTokenValiditySeconds()));
        // 优先从 refreshToken 获取物业编号，避免 ThreadLocal 被污染时导致 tenantId 为 null
        // 可能关联的 issue：https://t.zsxq.com/JIi5G
        Long tenantId = refreshTokenDO.getTenantId();
        if (tenantId == null) {
            tenantId = TenantContextHolder.getTenantId();
        }
        accessTokenDO.setTenantId(tenantId);
        TenantUtils.execute(tenantId, () -> {
            accessTokenDO.setUserInfo(buildUserInfo(refreshTokenDO.getUserId(), refreshTokenDO.getUserType()));
            oauth2AccessTokenMapper.insert(accessTokenDO);
            // 记录到 Redis 中
            oauth2AccessTokenRedisDAO.set(accessTokenDO);
        });
        return accessTokenDO;
    }

    private OAuth2RefreshTokenDO createOAuth2RefreshToken(Long userId, Integer userType, OAuth2ClientDO clientDO, List<String> scopes) {
        OAuth2RefreshTokenDO refreshToken = new OAuth2RefreshTokenDO().setRefreshToken(generateRefreshToken())
                .setUserId(userId).setUserType(userType)
                .setClientId(clientDO.getClientId()).setScopes(scopes)
                .setExpiresTime(LocalDateTime.now().plusSeconds(
                        UserTypeEnum.MEMBER.getValue().equals(userType) ? 31536000L : clientDO.getRefreshTokenValiditySeconds()));
        oauth2RefreshTokenMapper.insert(refreshToken);
        return refreshToken;
    }

    /**
     * 加载用户信息，方便 {@link LoginUser} 获取到昵称、部门等信息
     *
     * @param userId 用户编号
     * @param userType 用户类型
     * @return 用户信息
     */
    private Map<String, String> buildUserInfo(Long userId, Integer userType) {
        if (userId == null || userId <= 0) {
            return Collections.emptyMap();
        }
        if (userType.equals(UserTypeEnum.ADMIN.getValue()) || userType.equals(UserTypeEnum.MEMBER.getValue())) {
            AdminUserDO user = adminUserService.getUser(userId);
            if (user == null) {
                return Collections.emptyMap();
            }
            return MapUtil.builder(LoginUser.INFO_KEY_USERNAME, user.getUsername())
                    .put(LoginUser.INFO_KEY_NICKNAME, user.getNickname())
                    .put(LoginUser.INFO_KEY_DEPT_ID, StrUtil.toStringOrNull(user.getDeptId())).build();
        } else if (userType.equals(UserTypeEnum.MEMBER.getValue())) {
            // 注意：目前 Member 暂时不读取，可以按需实现
            return Collections.emptyMap();
        }
        throw new IllegalArgumentException("未知用户类型：" + userType);
    }

    private static String generateAccessToken() {
        return IdUtil.fastSimpleUUID();
    }

    private static String generateRefreshToken() {
        return IdUtil.fastSimpleUUID();
    }

}
