package com.nexloko.lkl.module.openapi.dal.mysql.openapiapp;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.openapi.controller.admin.openapiapp.vo.OpenApiAppPageReqVO;
import com.nexloko.lkl.module.openapi.dal.dataobject.openapiapp.OpenApiAppDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface OpenApiAppMapper extends BaseMapperX<OpenApiAppDO> {

    default PageResult<OpenApiAppDO> selectPage(OpenApiAppPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<OpenApiAppDO>()
                .eq(OpenApiAppDO::getDeleted, false)
                .eqIfPresent(OpenApiAppDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(OpenApiAppDO::getAppName, reqVO.getAppName())
                .eqIfPresent(OpenApiAppDO::getAppId, reqVO.getAppId())
                .eqIfPresent(OpenApiAppDO::getStatus, reqVO.getStatus())
                .eqIfPresent(OpenApiAppDO::getApiScope, reqVO.getApiScope())
                .betweenIfPresent(OpenApiAppDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(OpenApiAppDO::getId));
    }

    default OpenApiAppDO selectByAppId(String appId) {
        return selectOne(OpenApiAppDO::getAppId, appId);
    }

    default List<OpenApiAppDO> selectListByStatus(Integer status) {
        return selectList(OpenApiAppDO::getStatus, status);
    }

}