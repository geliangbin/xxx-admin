package com.nexloko.lkl.module.hotel.dal.mysql.iot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;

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
                .set(IotDeviceSessionDO::getHeartbeatDeadlineAt, session.getHeartbeatDeadlineAt())
                .set(IotDeviceSessionDO::getOnlineSource, session.getOnlineSource())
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
                .set(IotDeviceSessionDO::getHeartbeatDeadlineAt, null)
                .set(IotDeviceSessionDO::getOnlineSource, session.getOnlineSource())
                .set(IotDeviceSessionDO::getNodeName, session.getNodeName())
                .set(IotDeviceSessionDO::getPeerHost, session.getPeerHost())
                .set(IotDeviceSessionDO::getSockHost, session.getSockHost())
                .set(IotDeviceSessionDO::getDisconnectReason, session.getDisconnectReason())
                .set(IotDeviceSessionDO::getUpdater, session.getUpdater())
                .eq(IotDeviceSessionDO::getClientId, session.getClientId().trim())
                .eq(IotDeviceSessionDO::getDeleted, false);
    }

    /**
     * 收到有效 C1/01 心跳后原子刷新会话。
     *
     * <p>不伪造 connected_at：心跳只能证明应用层活着，不能代替 EMQX 的真实连接建立时间。</p>
     */
    default int updateHeartbeatAlive(Long sessionId, LocalDateTime receivedAt, LocalDateTime deadlineAt,
                                     String onlineSource, String updater) {
        if (sessionId == null || receivedAt == null || deadlineAt == null) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<IotDeviceSessionDO>()
                .set(IotDeviceSessionDO::getOnlineStatus, 1)
                .set(IotDeviceSessionDO::getDisconnectedAt, null)
                .set(IotDeviceSessionDO::getDisconnectReason, null)
                .set(IotDeviceSessionDO::getLastSeenAt, receivedAt)
                .set(IotDeviceSessionDO::getHeartbeatLastSeenAt, receivedAt)
                .set(IotDeviceSessionDO::getHeartbeatDeadlineAt, deadlineAt)
                .set(IotDeviceSessionDO::getOnlineSource, onlineSource)
                .set(IotDeviceSessionDO::getUpdater, updater)
                .eq(IotDeviceSessionDO::getId, sessionId)
                .eq(IotDeviceSessionDO::getDeleted, false));
    }

    /**
     * 分页抓取已经超过 3 个心跳周期的在线网关会话。
     *
     * <p>heartbeat_deadline_at 为新版本字段；升级前已有在线会话没有该值时，
     * 以 last_seen_at 作为一次性兼容兜底，避免部署后永久保持“在线”。</p>
     */
    default List<IotDeviceSessionDO> selectHeartbeatTimeoutCandidates(LocalDateTime now,
                                                                       LocalDateTime fallbackCutoff,
                                                                       int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 5000));
        return selectList(new LambdaQueryWrapper<IotDeviceSessionDO>()
                .eq(IotDeviceSessionDO::getOnlineStatus, 1)
                .eq(IotDeviceSessionDO::getDeleted, false)
                .inSql(IotDeviceSessionDO::getDeviceDbId,
                        "SELECT id FROM h_device WHERE deleted = 0 AND device_type = 7")
                .and(w -> w.le(IotDeviceSessionDO::getHeartbeatDeadlineAt, now)
                        .or(n -> n.isNull(IotDeviceSessionDO::getHeartbeatDeadlineAt)
                                .isNotNull(IotDeviceSessionDO::getLastSeenAt)
                                .le(IotDeviceSessionDO::getLastSeenAt, fallbackCutoff)))
                .orderByAsc(IotDeviceSessionDO::getHeartbeatDeadlineAt)
                .last("LIMIT " + safeLimit));
    }

    /**
     * 心跳超时离线 CAS。只有记录在执行瞬间仍在线且仍然超时才允许改离线，
     * 多实例 expired 监听或“心跳与超时事件同时发生”时最多一个实例成功。
     */
    default int markOfflineByHeartbeatTimeout(Long sessionId, LocalDateTime now, LocalDateTime fallbackCutoff,
                                              String reason, String onlineSource, String updater) {
        if (sessionId == null || now == null || fallbackCutoff == null) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<IotDeviceSessionDO>()
                .set(IotDeviceSessionDO::getOnlineStatus, 0)
                .set(IotDeviceSessionDO::getDisconnectedAt, now)
                .set(IotDeviceSessionDO::getHeartbeatDeadlineAt, null)
                .set(IotDeviceSessionDO::getDisconnectReason, reason)
                .set(IotDeviceSessionDO::getOnlineSource, onlineSource)
                .set(IotDeviceSessionDO::getUpdater, updater)
                .eq(IotDeviceSessionDO::getId, sessionId)
                .eq(IotDeviceSessionDO::getOnlineStatus, 1)
                .eq(IotDeviceSessionDO::getDeleted, false)
                .and(w -> w.le(IotDeviceSessionDO::getHeartbeatDeadlineAt, now)
                        .or(n -> n.isNull(IotDeviceSessionDO::getHeartbeatDeadlineAt)
                                .isNotNull(IotDeviceSessionDO::getLastSeenAt)
                                .le(IotDeviceSessionDO::getLastSeenAt, fallbackCutoff))));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

}
