package com.nexloko.lkl.module.hotel.dal.mysql.version;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.version.vo.*;

/**
 * 版本升级 Mapper
 *
 * @author jack
 */
@Mapper
public interface VersionMapper extends BaseMapperX<VersionDO> {

    default PageResult<VersionDO> selectPage(VersionPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<VersionDO>()
                // 字符串字段改为模糊查询
                .likeIfPresent(VersionDO::getAlias, reqVO.getAlias())
                .likeIfPresent(VersionDO::getProtocol, reqVO.getProtocol())
                .likeIfPresent(VersionDO::getDeviceModel, reqVO.getDeviceModel())
                .likeIfPresent(VersionDO::getVersion, reqVO.getVersion())
                .likeIfPresent(VersionDO::getFileSize, reqVO.getFileSize())
                .likeIfPresent(VersionDO::getUrl, reqVO.getUrl())
                .likeIfPresent(VersionDO::getOriginal, reqVO.getOriginal())
                .likeIfPresent(VersionDO::getRemark, reqVO.getRemark())

                // 时间范围查询
                .betweenIfPresent(VersionDO::getCreateTime, reqVO.getCreateTime())

                // 状态一般还是精确查询
                .eqIfPresent(VersionDO::getStatus, reqVO.getStatus())

                // 排序
                .orderByDesc(VersionDO::getId));
    }


    /**
     * 查询是否存在重复版本
     * 规则：deviceModel + protocol + version 唯一
     */
    default VersionDO selectByUniqueCondition(String deviceModel, String protocol, String version) {
        return selectOne(new LambdaQueryWrapperX<VersionDO>()
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getProtocol, protocol)
                .eq(VersionDO::getVersion, version)
                .last("LIMIT 1"));
    }

    /**
     * 校验别名是否重复
     * 同一 deviceModel + protocol + alias 不能重复
     */
    default VersionDO selectByAliasUniqueCondition(String deviceModel, String protocol, String alias) {
        return selectOne(new LambdaQueryWrapperX<VersionDO>()
                .eq(VersionDO::getDeviceModel, deviceModel)
                .eq(VersionDO::getProtocol, protocol)
                .eq(VersionDO::getAlias, alias)
                .last("LIMIT 1"));
    }

}