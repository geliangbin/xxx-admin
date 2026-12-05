package com.nexloko.lkl.module.hotel.service.app.auth;

import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthPasswordLoginReqVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthWeixinLoginReqVO;

import javax.validation.Valid;

/**
 * 小程序认证 Service 接口
 *
 * @author jack
 */
public interface AppAuthService {

    /**
     * 微信授权登录
     *
     * @param reqVO 登录请求
     * @return 登录结果
     */
    AppAuthLoginRespVO weixinLogin(@Valid AppAuthWeixinLoginReqVO reqVO);

    /**
     * 账号密码登录
     *
     * @param reqVO 登录请求
     * @return 登录结果
     */
    AppAuthLoginRespVO passwordLogin(@Valid AppAuthPasswordLoginReqVO reqVO);

    /**
     * 刷新令牌
     *
     * @param refreshToken 刷新令牌
     * @return 登录结果
     */
    AppAuthLoginRespVO refreshToken(String refreshToken);

    /**
     * 登出
     *
     * @param token 访问令牌
     */
    void logout(String token);

    /**
     * 踢出用户（使该用户的所有token失效）
     *
     * @param userId 用户ID
     */
    void kickOutUser(Long userId);

}