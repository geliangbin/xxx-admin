package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotOtaTaskDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface SelfIotOtaTaskMapper extends BaseMapperX<SelfIotOtaTaskDO> {

    default SelfIotOtaTaskDO selectByTaskNo(String taskNo) {
        if (taskNo == null || taskNo.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getTaskNo, taskNo.trim())
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default SelfIotOtaTaskDO selectByCommandNo(String commandNo) {
        if (commandNo == null || commandNo.trim().isEmpty()) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getCommandNo, commandNo.trim())
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .orderByDesc(SelfIotOtaTaskDO::getId)
                .last("LIMIT 1"));
    }

    /** 查询设备最近一个仍在执行的 OTA；用于设备版本重新上报时事件驱动收敛。 */
    default SelfIotOtaTaskDO selectLatestInFlightByDeviceId(Long deviceId) {
        if (deviceId == null) return null;
        return selectOne(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getDeviceId, deviceId)
                .in(SelfIotOtaTaskDO::getStatus, 1, 2, 3)
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .orderByDesc(SelfIotOtaTaskDO::getId)
                .last("LIMIT 1"));
    }

    default SelfIotOtaTaskDO selectLatestActiveByDeviceMac(String deviceMac) {
        if (deviceMac == null || deviceMac.trim().isEmpty()) return null;
        String mac = deviceMac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return selectOne(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getDeviceMac, mac)
                .in(SelfIotOtaTaskDO::getStatus, 1, 2, 3)
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .orderByDesc(SelfIotOtaTaskDO::getId)
                .last("LIMIT 1"));
    }

    default List<SelfIotOtaTaskDO> selectRecentByBindId(Long bindId, int limit) {
        if (bindId == null) return java.util.Collections.emptyList();
        int safeLimit = Math.max(1, Math.min(limit <= 0 ? 10 : limit, 100));
        return selectList(new LambdaQueryWrapper<SelfIotOtaTaskDO>()
                .eq(SelfIotOtaTaskDO::getBindId, bindId)
                .eq(SelfIotOtaTaskDO::getDeleted, false)
                .orderByDesc(SelfIotOtaTaskDO::getId)
                .last("LIMIT " + safeLimit));
    }

    default int updateProgress(Long id, Integer status, Integer progress, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotOtaTaskDO>()
                .set(status != null, SelfIotOtaTaskDO::getStatus, status)
                .set(progress != null, SelfIotOtaTaskDO::getProgress, progress)
                .set(SelfIotOtaTaskDO::getResultMsg, message)
                .set(SelfIotOtaTaskDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotOtaTaskDO::getId, id)
                .in(SelfIotOtaTaskDO::getStatus, 1, 2, 3)
                .eq(SelfIotOtaTaskDO::getDeleted, false));
    }

    default int markTerminal(Long id, Integer status, Integer progress, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotOtaTaskDO>()
                .set(SelfIotOtaTaskDO::getStatus, status)
                .set(progress != null, SelfIotOtaTaskDO::getProgress, progress)
                .set(SelfIotOtaTaskDO::getResultMsg, message)
                .set(SelfIotOtaTaskDO::getFinishTime, LocalDateTime.now())
                .set(SelfIotOtaTaskDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotOtaTaskDO::getId, id)
                .in(SelfIotOtaTaskDO::getStatus, 1, 2, 3)
                .eq(SelfIotOtaTaskDO::getDeleted, false));
    }
}
