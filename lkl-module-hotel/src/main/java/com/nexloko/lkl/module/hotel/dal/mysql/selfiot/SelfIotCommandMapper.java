package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SelfIotCommandMapper extends BaseMapperX<SelfIotCommandDO> {
    default SelfIotCommandDO selectByCommandNo(String commandNo) {
        if (commandNo == null || commandNo.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getCommandNo, commandNo.trim())
                .eq(SelfIotCommandDO::getDeleted, false)
                .last("LIMIT 1"));
    }
}
