package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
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
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .eq(SelfIotCommandDO::getProtocolCommandId, protocolCommandId)
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT 2"));
    }

    default List<SelfIotCommandDO> selectExpiredPending(LocalDateTime now, int limit) {
        int safeLimit = limit <= 0 ? 200 : Math.min(limit, 1000);
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .isNotNull(SelfIotCommandDO::getExpireTime)
                .le(SelfIotCommandDO::getExpireTime, now == null ? LocalDateTime.now() : now)
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByAsc(SelfIotCommandDO::getExpireTime)
                .last("LIMIT " + safeLimit));
    }

    default int markTimeout(Long id, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 4)
                .set(SelfIotCommandDO::getResultCode, "TIMEOUT")
                .set(SelfIotCommandDO::getResultMsg, message == null ? "MQTT命令等待设备回执超时" : message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    static String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
