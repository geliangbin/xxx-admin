package com.nexloko.lkl.module.system.service.auth;

import com.nexloko.lkl.module.system.service.auth.dto.LoginPlatformRespDTO;

/**
 * 登录平台识别 Service。
 */
public interface LoginPlatformService {

    /**
     * 根据登录用户 ID 判断当前账号应该进入哪个平台。
     *
     * @param userId 登录用户 ID
     * @return 平台识别结果
     */
    LoginPlatformRespDTO getLoginPlatform(Long userId);

}
