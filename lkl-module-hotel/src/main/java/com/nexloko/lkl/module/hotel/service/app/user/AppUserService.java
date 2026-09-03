package com.nexloko.lkl.module.hotel.service.app.user;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;

import java.util.Map;

/**
 * B端小程序 - 用户 Service 接口
 */
public interface AppUserService {

    /**
     * 获得用户分页列表
     *
     * @param pageReqVO 分页条件
     * @return 分页列表
     */
    PageResult<Map<String, Object>> getUserPage(UserPageReqVO pageReqVO);

    /**
     * 生成添加用户二维码
     *
     * @param reqVO 二维码请求参数
     * @return 二维码响应对象
     */
    LiveOrderQrcodeRespVO generateAddUserQrcode(UserQrcodeReqVO reqVO);

    /**
     * 扫码添加用户
     *
     * @param reqVO 扫码添加用户请求参数
     * @return 登录响应对象
     */
    AppAuthLoginRespVO scanAddUser(UserScanAddReqVO reqVO);

    /**
     * 删除用户
     *
     * @param id 用户ID
     */
    void deleteUser(Long id);
}