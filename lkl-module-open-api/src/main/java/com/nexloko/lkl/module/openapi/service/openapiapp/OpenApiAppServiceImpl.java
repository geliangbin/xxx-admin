package com.nexloko.lkl.module.openapi.service.openapiapp;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.biz.system.logger.OperateLogCommonApi;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.framework.common.enums.UserTypeEnum;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo.*;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import com.nexloko.lkl.module.openapi.dal.mysql.openapiapp.OpenApiAppMapper;
import com.nexloko.lkl.module.openapi.enums.ErrorCodeConstants;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

/**
 * 第三方应用 Service 实现类
 *
 * @author 耐克斯
 */
@Service
@Validated
public class OpenApiAppServiceImpl implements OpenApiAppService {

    @Resource
    private OpenApiAppMapper openApiAppMapper;

    @Resource
    private OperateLogCommonApi operateLogApi;

    @Override
    public Long createApp(OpenApiAppCreateReqVO createReqVO) {
        // 1. 校验应用名称是否唯一
        validateAppNameUnique(createReqVO.getAppName(), null);

        // 2. 校验门店是否已存在应用（一个门店只能有一个应用）
        validateStoreAppUnique(createReqVO.getStoreId(), null);

        // 3. 转换对象并生成appId和appSecret
        OpenApiAppDO app = BeanUtils.toBean(createReqVO, OpenApiAppDO.class);
        app.setAppId("app_" + IdUtil.fastSimpleUUID().substring(0, 16));
        app.setAppSecret(IdUtil.fastSimpleUUID());
        app.setStatus(0); // 默认启用

        // 4. 插入数据库
        int insertCount = openApiAppMapper.insert(app);
        if (insertCount <= 0 || app.getId() == null) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }

        // 5. 记录操作日志
        operateLogApi.createOperateLogAsync(buildCreateLogDTO(app, createReqVO));

        return app.getId();
    }

    @Override
    public void updateApp(OpenApiAppUpdateReqVO updateReqVO) {
        // 1. 校验应用是否存在
        OpenApiAppDO oldApp = validateAppExists(updateReqVO.getId());

        // 2. 校验应用名称是否唯一（排除自己）
        validateAppNameUnique(updateReqVO.getAppName(), updateReqVO.getId());

        // 3. 更新应用信息（保留原有的appId和appSecret）
        OpenApiAppDO updateObj = BeanUtils.toBean(updateReqVO, OpenApiAppDO.class);
        updateObj.setAppId(oldApp.getAppId());
        updateObj.setAppSecret(oldApp.getAppSecret());

        int updateCount = openApiAppMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }

        // 4. 记录操作日志
        operateLogApi.createOperateLogAsync(buildUpdateLogDTO(updateObj, oldApp));
    }

    /**
     * 删除第三方应用（逻辑删除）
     *
     * @param id 应用ID
     */
    @Override
    public void deleteApp(Long id) {
        // 1. 校验应用是否存在
        OpenApiAppDO app = validateAppExists(id);

        // 2. 逻辑删除应用
        int deleteCount = openApiAppMapper.deleteById(id);
        if (deleteCount <= 0) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }

        // 3. 记录操作日志
        operateLogApi.createOperateLogAsync(buildDeleteLogDTO(app));
    }

    @Override
    public OpenApiAppDO getApp(Long id) {
        return validateAppExists(id);
    }

    @Override
    public PageResult<OpenApiAppDO> getAppPage(OpenApiAppPageReqVO pageReqVO) {
        return openApiAppMapper.selectPage(pageReqVO);
    }

    @Override
    public OpenApiAppResetSecretRespVO resetAppSecret(Long id) {
        // 1. 校验应用是否存在
        OpenApiAppDO app = validateAppExists(id);

        // 2. 生成新的appSecret
        String newSecret = IdUtil.fastSimpleUUID();
        OpenApiAppDO updateObj = new OpenApiAppDO();
        updateObj.setId(id);
        updateObj.setAppSecret(newSecret);

        // 3. 更新密钥
        int updateCount = openApiAppMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }

        // 4. 返回新的密钥信息
        OpenApiAppResetSecretRespVO respVO = new OpenApiAppResetSecretRespVO();
        respVO.setAppId(app.getAppId());
        respVO.setNewAppSecret(newSecret);
        return respVO;
    }

    @Override
    public void updateAppStatus(OpenApiAppUpdateStatusReqVO statusReqVO) {
        // 1. 校验应用是否存在
        validateAppExists(statusReqVO.getId());

        // 2. 更新应用状态
        OpenApiAppDO updateObj = new OpenApiAppDO();
        updateObj.setId(statusReqVO.getId());
        updateObj.setStatus(statusReqVO.getStatus());

        int updateCount = openApiAppMapper.updateById(updateObj);
        if (updateCount <= 0) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }
    }

    @Override
    public OpenApiAppDO getAppByAppId(String appId) {
        return openApiAppMapper.selectByAppId(appId);
    }

    @Override
    public void validateApp(String appId) {
        // 1. 查询应用信息
        OpenApiAppDO app = getAppByAppId(appId);
        if (app == null) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }

        // 2. 校验应用状态
        if (app.getStatus() == null || app.getStatus() == 0) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_DISABLED);
        }

        // 3. 校验应用是否过期
        if (app.getExpireTime() != null && app.getExpireTime().isBefore(LocalDateTime.now())) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_EXPIRED);
        }
    }

    @Override
    public Boolean checkStoreHasApp(Long storeId) {
        if (storeId == null) {
            return false;
        }
        OpenApiAppDO appDO = openApiAppMapper.selectOne(
                Wrappers.<OpenApiAppDO>lambdaQuery()
                        .eq(OpenApiAppDO::getStoreId, storeId)
                        .eq(OpenApiAppDO::getDeleted, false)
                        .last("LIMIT 1")
        );
        return appDO != null;
    }

    /**
     * 校验门店是否已存在应用（一个门店只能有一个应用）
     *
     * @param storeId   门店ID
     * @param excludeId 排除的应用ID（修改时传入）
     */
    private void validateStoreAppUnique(Long storeId, Long excludeId) {
        if (storeId == null) {
            return;
        }

        OpenApiAppDO appDO = openApiAppMapper.selectOne(
                Wrappers.<OpenApiAppDO>lambdaQuery()
                        .eq(OpenApiAppDO::getStoreId, storeId)
                        .eq(OpenApiAppDO::getDeleted, false)
                        .ne(excludeId != null, OpenApiAppDO::getId, excludeId)
                        .last("LIMIT 1")
        );
        if (appDO != null) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_STORE_EXISTS);
        }
    }

    /**
     * 校验应用是否存在
     *
     * @param id 应用ID
     * @return 应用信息
     */
    private OpenApiAppDO validateAppExists(Long id) {
        OpenApiAppDO appDO = openApiAppMapper.selectById(id);
        if (appDO == null) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NOT_EXISTS);
        }
        return appDO;
    }

    /**
     * 校验应用名称是否唯一
     *
     * @param appName   应用名称
     * @param excludeId 排除的应用ID（修改时传入）
     */
    private void validateAppNameUnique(String appName, Long excludeId) {
        if (StrUtil.isBlank(appName)) {
            return;
        }

        OpenApiAppDO appDO = openApiAppMapper.selectOne(
                Wrappers.<OpenApiAppDO>lambdaQuery()
                        .eq(OpenApiAppDO::getAppName, appName.trim())
                        .ne(excludeId != null, OpenApiAppDO::getId, excludeId)
                        .last("LIMIT 1")
        );
        if (appDO != null) {
            throw exception(ErrorCodeConstants.OPEN_API_APP_NAME_EXISTS);
        }
    }

    /**
     * 构建创建日志DTO
     */
    private OperateLogCreateReqDTO buildCreateLogDTO(OpenApiAppDO app, OpenApiAppCreateReqVO createReqVO) {
        OperateLogCreateReqDTO logDTO = new OperateLogCreateReqDTO();
        logDTO.setType("第三方应用");
        logDTO.setSubType("创建应用");
        logDTO.setBizId(app.getId());
        logDTO.setAction(String.format("创建应用[%s]，appId: %s，权限范围: %s",
                app.getAppName(), app.getAppId(), app.getApiScope()));
        logDTO.setUserType(UserTypeEnum.ADMIN.getValue());
        logDTO.setRequestMethod("POST");
        logDTO.setRequestUrl("/open-api/app/create");
        logDTO.setUserIp("");
        logDTO.setUserAgent("");
        logDTO.setTraceId("");
        return logDTO;
    }

    /**
     * 构建更新日志DTO
     */
    private OperateLogCreateReqDTO buildUpdateLogDTO(OpenApiAppDO updateObj, OpenApiAppDO oldApp) {
        OperateLogCreateReqDTO logDTO = new OperateLogCreateReqDTO();
        logDTO.setType("第三方应用");
        logDTO.setSubType("更新应用");
        logDTO.setBizId(updateObj.getId());
        logDTO.setAction(String.format("更新应用[%s]，名称: %s -> %s",
                oldApp.getAppName(), oldApp.getAppName(), updateObj.getAppName()));
        logDTO.setUserType(UserTypeEnum.ADMIN.getValue());
        logDTO.setRequestMethod("PUT");
        logDTO.setRequestUrl("/open-api/app/update");
        logDTO.setUserIp("");
        logDTO.setUserAgent("");
        logDTO.setTraceId("");
        return logDTO;
    }

    /**
     * 构建删除日志DTO
     */
    private OperateLogCreateReqDTO buildDeleteLogDTO(OpenApiAppDO app) {
        OperateLogCreateReqDTO logDTO = new OperateLogCreateReqDTO();
        logDTO.setType("第三方应用");
        logDTO.setSubType("删除应用");
        logDTO.setBizId(app.getId());
        logDTO.setAction(String.format("删除应用[%s]，appId: %s", app.getAppName(), app.getAppId()));
        logDTO.setUserType(UserTypeEnum.ADMIN.getValue());
        logDTO.setRequestMethod("DELETE");
        logDTO.setRequestUrl("/open-api/app/delete");
        logDTO.setUserIp("");
        logDTO.setUserAgent("");
        logDTO.setTraceId("");
        return logDTO;
    }

}