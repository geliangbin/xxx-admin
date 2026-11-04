package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.LocalDateTime;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WxBindQrCodeMapper extends BaseMapperX<WxBindQrCodeDO> {

    default int tryClaim(Long id, LocalDateTime now) {
        if (id == null) return 0;
        LocalDateTime claimTime = now == null ? LocalDateTime.now() : now;
        return update(null, new LambdaUpdateWrapper<WxBindQrCodeDO>()
                .set(WxBindQrCodeDO::getStatus, 1)
                .eq(WxBindQrCodeDO::getId, id)
                .eq(WxBindQrCodeDO::getStatus, 0)
                .gt(WxBindQrCodeDO::getExpireTime, claimTime)
                .eq(WxBindQrCodeDO::getDeleted, false));
    }

    default WxBindQrCodeDO selectBySceneStr(String sceneStr) {
        if (sceneStr == null || sceneStr.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<WxBindQrCodeDO>()
                .eq(WxBindQrCodeDO::getSceneStr, sceneStr.trim())
                .eq(WxBindQrCodeDO::getDeleted, false)
                .last("LIMIT 1"));
    }
}
