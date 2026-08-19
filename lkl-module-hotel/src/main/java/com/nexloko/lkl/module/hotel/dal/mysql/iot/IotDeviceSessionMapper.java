package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

/**
 * MQTT 设备在线会话 Mapper。
 */
@Mapper
public interface IotDeviceSessionMapper extends BaseMapperX<IotDeviceSessionDO> {

    default IotDeviceSessionDO selectByClientId(String clientId) {
        if (clientId == null || clientId.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceSessionDO>()
                .eq(IotDeviceSessionDO::getClientId, clientId.trim())
                .eq(IotDeviceSessionDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default IotDeviceSessionDO selectByProductKeyAndDeviceMac(String productKey, String deviceMac) {
        if (productKey == null || productKey.trim().isEmpty()
                || deviceMac == null || deviceMac.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<IotDeviceSessionDO>()
                .eq(IotDeviceSessionDO::getProductKey, productKey.trim())
                .eq(IotDeviceSessionDO::getDeviceMac, deviceMac.trim())
                .eq(IotDeviceSessionDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    /**
     * 上线更新，带乱序保护。
     *
     * <p>允许更新的情况：</p>
     * <ul>
     *     <li>库中 connected_at 为空；</li>
     *     <li>新 connected_at 晚于库中 connected_at；</li>
     *     <li>connected_at 相同，但新事件时间不早于 last_seen_at。</li>
     * </ul>
     *
     * <p>第三条用于避免同一次连接的 disconnected 先落库后，迟到的 connected 又把状态改回在线。</p>
     */
    default int updateConnectedGuarded(IotDeviceSessionDO session, LocalDateTime eventTime) {
        if (session == null || isBlank(session.getClientId()) || session.getConnectedAt() == null) {
            return 0;
        }
        LambdaUpdateWrapper<IotDeviceSessionDO> wrapper = new LambdaUpdateWrapper<IotDeviceSessionDO>()
                .set(IotDeviceSessionDO::getTenantId, session.getTenantId())
                .set(IotDeviceSessionDO::getAuthId, session.getAuthId())
                .set(IotDeviceSessionDO::getProductKey, session.getProductKey())
                .set(IotDeviceSessionDO::getDeviceDbId, session.getDeviceDbId())
                .set(IotDeviceSessionDO::getDeviceMac, session.getDeviceMac())
                .set(IotDeviceSessionDO::getUsername, session.getUsername())
                .set(IotDeviceSessionDO::getOnlineStatus, 1)
                .set(IotDeviceSessionDO::getConnectedAt, session.getConnectedAt())
                .set(IotDeviceSessionDO::getDisconnectedAt, null)
                .set(IotDeviceSessionDO::getLastSeenAt, eventTime)
                .set(IotDeviceSessionDO::getNodeName, session.getNodeName())
                .set(IotDeviceSessionDO::getPeerHost, session.getPeerHost())
                .set(IotDeviceSessionDO::getSockHost, session.getSockHost())
                .set(IotDeviceSessionDO::getProtoName, session.getProtoName())
                .set(IotDeviceSessionDO::getProtoVer, session.getProtoVer())
                .set(IotDeviceSessionDO::getKeepalive, session.getKeepalive())
                .set(IotDeviceSessionDO::getCleanStart, session.getCleanStart())
                .set(IotDeviceSessionDO::getDisconnectReason, null)
                .set(IotDeviceSessionDO::getUpdater, session.getUpdater())
                .eq(IotDeviceSessionDO::getClientId, session.getClientId().trim())
                .eq(IotDeviceSessionDO::getDeleted, false)
                .and(w -> w.isNull(IotDeviceSessionDO::getConnectedAt)
                        .or().lt(IotDeviceSessionDO::getConnectedAt, session.getConnectedAt())
                        .or(n -> n.eq(IotDeviceSessionDO::getConnectedAt, session.getConnectedAt())
                                .and(t -> t.isNull(IotDeviceSessionDO::getLastSeenAt)
                                        .or().le(IotDeviceSessionDO::getLastSeenAt, eventTime))));
        return update(null, wrapper);
    }

    /**
     * 离线更新，带 connected_at 版本保护。
     *
     * <p>只有离线事件中的 connected_at 等于库中当前 connected_at 时，才允许改为离线；
     * 这可以避免旧连接的 disconnected 事件覆盖新连接的在线状态。</p>
     */
    default int updateDisconnectedGuarded(IotDeviceSessionDO session, LocalDateTime eventTime) {
        if (session == null || isBlank(session.getClientId()) || session.getConnectedAt() == null) {
            return 0;
        }
        LambdaUpdateWrapper<IotDeviceSessionDO> wrapper = baseDisconnectedUpdateWrapper(session, eventTime)
                .eq(IotDeviceSessionDO::getConnectedAt, session.getConnectedAt())
                .and(w -> w.isNull(IotDeviceSessionDO::getLastSeenAt)
                        .or().le(IotDeviceSessionDO::getLastSeenAt, eventTime));
        return update(null, wrapper);
    }

    /**
     * disconnected 事件没有 connected_at 时的兜底更新。
     *
     * <p>正常 EMQX $events/client/disconnected 应该有 connected_at。
     * 如果缺失，只允许当前记录本来就是离线，或者当前没有 connected_at，避免把新在线连接误改为离线。</p>
     */
    default int updateDisconnectedWithoutConnectedAtGuard(IotDeviceSessionDO session, LocalDateTime eventTime) {
        if (session == null || isBlank(session.getClientId())) {
            return 0;
        }
        LambdaUpdateWrapper<IotDeviceSessionDO> wrapper = baseDisconnectedUpdateWrapper(session, eventTime)
                .and(w -> w.isNull(IotDeviceSessionDO::getConnectedAt)
                        .or().eq(IotDeviceSessionDO::getOnlineStatus, 0))
                .and(w -> w.isNull(IotDeviceSessionDO::getLastSeenAt)
                        .or().le(IotDeviceSessionDO::getLastSeenAt, eventTime));
        return update(null, wrapper);
    }

    private LambdaUpdateWrapper<IotDeviceSessionDO> baseDisconnectedUpdateWrapper(IotDeviceSessionDO session,
                                                                                 LocalDateTime eventTime) {
        return new LambdaUpdateWrapper<IotDeviceSessionDO>()
                .set(IotDeviceSessionDO::getTenantId, session.getTenantId())
                .set(IotDeviceSessionDO::getAuthId, session.getAuthId())
                .set(IotDeviceSessionDO::getProductKey, session.getProductKey())
                .set(IotDeviceSessionDO::getDeviceDbId, session.getDeviceDbId())
                .set(IotDeviceSessionDO::getDeviceMac, session.getDeviceMac())
                .set(IotDeviceSessionDO::getUsername, session.getUsername())
                .set(IotDeviceSessionDO::getOnlineStatus, 0)
                .set(IotDeviceSessionDO::getDisconnectedAt, session.getDisconnectedAt())
                .set(IotDeviceSessionDO::getLastSeenAt, eventTime)
                .set(IotDeviceSessionDO::getNodeName, session.getNodeName())
                .set(IotDeviceSessionDO::getPeerHost, session.getPeerHost())
                .set(IotDeviceSessionDO::getSockHost, session.getSockHost())
                .set(IotDeviceSessionDO::getDisconnectReason, session.getDisconnectReason())
                .set(IotDeviceSessionDO::getUpdater, session.getUpdater())
                .eq(IotDeviceSessionDO::getClientId, session.getClientId().trim())
                .eq(IotDeviceSessionDO::getDeleted, false);
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

}
