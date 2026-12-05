package com.nexloko.lkl.module.hotel.service.app.user;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.userstore.UserStoreSimpleRespVO;
import com.nexloko.lkl.module.hotel.controller.app.auth.vo.AppAuthLoginRespVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeMultiReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddReqVO;
import com.nexloko.lkl.module.hotel.controller.app.user.vo.UserScanAddTokenReqVO;
import com.nexloko.lkl.module.system.controller.admin.user.vo.user.UserPageReqVO;

import java.util.List;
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

    /**
     * 获取当前登录用户可授权的门店列表
     *
     * 规则：
     * 1. 平台层角色（super_admin / platform_admin / platform_staff 等）：返回所有门店；
     * 2. 门店层角色（store_manager / store_admin）：返回当前用户已授权的门店。
     *
     * @return 门店简单列表
     */
    List<UserStoreSimpleRespVO> getAuthorizedStoreList();

    /**
     * 生成多门店添加用户二维码
     *
     * 将 storeIds + role 存入 Redis（token 映射），scene 只放 token，
     * 避免微信 scene 32 字符限制。
     *
     * @param reqVO 多门店二维码请求参数
     * @return 二维码响应对象
     */
    LiveOrderQrcodeRespVO generateMultiAddUserQrcode(UserQrcodeMultiReqVO reqVO);

    /**
     * 扫码添加用户（Token 方式）
     *
     * 通过 token 从 Redis 取出 storeIds + role，完成用户创建、角色分配、门店授权。
     *
     * @param reqVO Token 扫码请求参数
     * @return 登录响应对象
     */
    AppAuthLoginRespVO scanAddUserByToken(UserScanAddTokenReqVO reqVO);

    /**
     * 获取用户详情（含授权门店名称）
     *
     * @param id 用户ID
     * @return 用户详情（含 storeNames 授权门店名称列表）
     */
    Map<String, Object> getUserDetail(Long id);
}