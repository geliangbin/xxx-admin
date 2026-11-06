package com.nexloko.lkl.module.hotel.dal.mysql.testrecord;

import java.util.*;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.testrecord.FactoryTestRecordDO;
import org.apache.ibatis.annotations.Mapper;
import com.nexloko.lkl.module.hotel.controller.admin.testrecord.vo.*;

/**
 * 工厂测试记录 Mapper
 *
 * @author 耐客斯
 */
@Mapper
public interface FactoryTestRecordMapper extends BaseMapperX<FactoryTestRecordDO> {

    default PageResult<FactoryTestRecordDO> selectPage(FactoryTestRecordPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<FactoryTestRecordDO>()
                .likeIfPresent(FactoryTestRecordDO::getLockSn, reqVO.getLockSn())
                .eqIfPresent(FactoryTestRecordDO::getTestResult, reqVO.getTestResult())
                .eqIfPresent(FactoryTestRecordDO::getTesterId, reqVO.getTesterId())
                .eqIfPresent(FactoryTestRecordDO::getTesterPhone, reqVO.getTesterPhone())
                .likeIfPresent(FactoryTestRecordDO::getTesterName, reqVO.getTesterName())
                .eqIfPresent(FactoryTestRecordDO::getLastBroadcast, reqVO.getLastBroadcast())
                .eqIfPresent(FactoryTestRecordDO::getDescription, reqVO.getDescription())
                .betweenIfPresent(FactoryTestRecordDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(FactoryTestRecordDO::getId));
    }

}