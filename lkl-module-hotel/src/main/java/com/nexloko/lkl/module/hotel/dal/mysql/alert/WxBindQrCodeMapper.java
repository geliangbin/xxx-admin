package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.LocalDateTime;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxBindQrCodeDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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

    default WxBindQrCodeDO lockBySceneStr(String sceneStr) {
        // Keep only the lock clause: the SQL interceptor moves LIMIT after FOR UPDATE on MySQL.
        return selectOne(new LambdaQueryWrapper<WxBindQrCodeDO>()
                .eq(WxBindQrCodeDO::getSceneStr, sceneStr)
                .eq(WxBindQrCodeDO::getDeleted, false)
                .last("FOR UPDATE"));
    }

    // An older invitation cannot restore a previous WeChat identity after a newer QR has been accepted.
    // The event-time comparison also covers out-of-order delivery when QR issuance and scan order differ.
    @Select("""
            SELECT EXISTS(
                SELECT 1 FROM h_wx_user_bind b
                LEFT JOIN h_wx_bind_qrcode q ON q.scene_str=b.bind_scene AND q.deleted=0
                WHERE b.user_id=#{userId} AND b.deleted=0 AND b.bind_status=1
                  AND (b.store_id=#{storeId} OR b.openid<>#{openid})
                  AND ((b.openid<>#{openid} AND q.id>#{qrId}) OR b.bind_time>#{scanTime}
                       OR (b.bind_time=#{scanTime} AND b.openid<>#{openid}))
            )
            """)
    boolean superseded(@Param("userId") long userId, @Param("storeId") long storeId,
                       @Param("openid") String openid, @Param("qrId") long qrId,
                       @Param("scanTime") LocalDateTime scanTime);
}
