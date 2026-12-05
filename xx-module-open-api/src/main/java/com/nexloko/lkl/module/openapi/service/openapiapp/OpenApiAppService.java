package com.nexloko.lkl.module.openapi.service.openapiapp;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo.*;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;

import javax.validation.Valid;

public interface OpenApiAppService {

    /**
     * 创建第三方应用
     *
     * @param createReqVO 创建信息
     * @return 应用ID
     */
    Long createApp(@Valid OpenApiAppCreateReqVO createReqVO);

    /**
     * 更新第三方应用
     *
     * @param updateReqVO 更新信息
     */
    void updateApp(@Valid OpenApiAppUpdateReqVO updateReqVO);

    /**
     * 删除第三方应用
     *
     * @param id 应用ID
     */
    void deleteApp(Long id);

    /**
     * 获取应用详情
     *
     * @param id 应用ID
     * @return 应用信息
     */
    OpenApiAppDO getApp(Long id);

    /**
     * 获取应用分页列表
     *
     * @param pageReqVO 分页查询条件
     * @return 应用分页结果
     */
    PageResult<OpenApiAppDO> getAppPage(OpenApiAppPageReqVO pageReqVO);

    /**
     * 重置应用密钥
     *
     * @param id 应用ID
     * @return 新的密钥信息
     */
    OpenApiAppResetSecretRespVO resetAppSecret(Long id);

    /**
     * 更新应用状态（启用/禁用）
     *
     * @param statusReqVO 状态信息
     */
    void updateAppStatus(@Valid OpenApiAppUpdateStatusReqVO statusReqVO);

    /**
     * 根据appId获取应用信息
     *
     * @param appId 应用ID
     * @return 应用信息
     */
    OpenApiAppDO getAppByAppId(String appId);

    /**
     * 验证应用是否有效（存在、已启用、未过期）
     *
     * @param appId 应用ID
     */
    void validateApp(String appId);

    /**
     * 检查门店是否已有应用
     *
     * @param storeId 门店ID
     * @return true-已有应用，false-没有应用
     */
    Boolean checkStoreHasApp(Long storeId);

}