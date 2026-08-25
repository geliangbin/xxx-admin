package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

@Mapper
public interface SelfIotCommandMapper extends BaseMapperX<SelfIotCommandDO> {
    default SelfIotCommandDO selectByCommandNo(String commandNo) {
        if (commandNo == null || commandNo.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getCommandNo, commandNo.trim())
                .eq(SelfIotCommandDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 根据0x51日志ID匹配待回执命令。最多取两条，调用方发现歧义时不得误更新。
     */
    default List<SelfIotCommandDO> selectPendingByGatewayMacAndProtocolCommandId(
            String gatewayMac, Long protocolCommandId) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || protocolCommandId == null) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, gatewayMac.trim().toUpperCase())
                .eq(SelfIotCommandDO::getProtocolCommandId, protocolCommandId)
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT 2"));
    }
}
