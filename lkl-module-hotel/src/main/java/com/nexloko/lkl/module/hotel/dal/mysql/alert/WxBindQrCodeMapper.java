package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WxBindQrCodeMapper extends BaseMapperX<WxBindQrCodeDO> {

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
