package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotOtaTaskDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotOtaTaskMapper extends BaseMapperX<SelfIotOtaTaskDO> {
    default SelfIotOtaTaskDO selectByTaskNo(String taskNo) {
        if (taskNo == null || taskNo.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getTaskNo, taskNo.trim())
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .last("LIMIT 1"));
    }
}
