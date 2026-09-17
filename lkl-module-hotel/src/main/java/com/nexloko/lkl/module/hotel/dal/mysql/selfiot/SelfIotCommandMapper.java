package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.Collection;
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

    /**
     * 查询同一网关 + protocolCommandId 的最新命令，不限制状态。
     *
     * <p>仅用于 ACK 幂等回读：QoS1 可能让同一 0x51 在多个业务线程并发到达，
     * 第一个线程已把命令从 0/1 更新为 2/3 后，后续重复报文仍需要识别为
     * “同一个已经收敛的 ACK”，而不能错误标记成未匹配。</p>
     */
    default SelfIotCommandDO selectLatestByGatewayMacAndProtocolCommandId(
            String gatewayMac, Long protocolCommandId) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || protocolCommandId == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .eq(SelfIotCommandDO::getProtocolCommandId, protocolCommandId)
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT 1"));
    }

    /**
     * ACK CAS 失败后的“当前读”回查。
     *
     * <p>UplinkEventLogService.write() 在 MySQL REPEATABLE READ 事务中运行。若两个 MQTT business
     * 线程同时消费同一 QoS1/C3-02 回包，线程A可能先把命令推进到 status=2，线程B的
     * markAckResult() 因条件不再满足返回0。此时线程B如果继续使用普通快照读，会仍然看到事务
     * 开始时的 status=1，从而误判为“迟到ACK”，把 event 写成 command_ack_matched=false。
     * SELECT ... FOR UPDATE 属于 locking/current read，会等待并读取最新已提交版本，专门用于该
     * 并发收敛路径；不要用于普通列表查询。</p>
     */
    default SelfIotCommandDO selectLatestForUpdateByGatewayMacAndProtocolCommandId(
            String gatewayMac, Long protocolCommandId) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || protocolCommandId == null) {
            return null;
        }
        return selectLatestForUpdateNormalized(normalizeMac(gatewayMac), protocolCommandId);
    }

    @Select("SELECT * FROM h_self_iot_command "
            + "WHERE gateway_mac = #{gatewayMac} AND protocol_command_id = #{protocolCommandId} "
            + "AND deleted = 0 ORDER BY id DESC LIMIT 1 FOR UPDATE")
    SelfIotCommandDO selectLatestForUpdateNormalized(
            @Param("gatewayMac") String gatewayMac,
            @Param("protocolCommandId") Long protocolCommandId);

    /**
     * 查询同一网关某类仍在等待设备业务结果的命令。
     *
     * <p>F0/04 的最终 C5/01、C5/02 属于异步业务事件，实机日志已经证明其 0x51 logId
     * 不保证等于下行 protocolCommandId。因此最终匹配不能只依赖 logId，而要在
     * gatewayMac + action + childMac + 有效时间窗内做二次语义过滤；绑定事件再额外校验 slot。</p>
     *
     * <p>这里只负责缩小候选集；childMac（绑定时再加 slot）的严格校验仍由 CommandAckPolicyResolver 完成。</p>
     */
    default List<SelfIotCommandDO> selectPendingByGatewayMacAndAction(
            String gatewayMac, String action, LocalDateTime now, int limit) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty()
                || action == null || action.trim().isEmpty()) {
            return Collections.emptyList();
        }
        int safeLimit = limit <= 0 ? 20 : Math.min(limit, 100);
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .eq(SelfIotCommandDO::getAction, action.trim())
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, effectiveNow))
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT " + safeLimit));
    }


    /**
     * 批量查询同网关的协议ID，用于 MQTT 调试台做 commandId/logId 兜底关联。
     *
     * <p>这里不能只查 status IN (0,1)。设备 C3/02 到达后，CommandAckMatcher 会先把命令
     * 原子更新为 status=2，再落库上行事件；随后 /debug/events 查询时若 SQL 仍只认 0/1，
     * 已完成的真实回读就会失去传输层关联。状态是否适合作为调试关联候选，由服务层策略统一判断。</p>
     */
    default List<SelfIotCommandDO> selectByGatewayMacAndProtocolCommandIds(
            String gatewayMac, Collection<Long> protocolCommandIds) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty()
                || protocolCommandIds == null || protocolCommandIds.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                // debug 详情不仅要判断 ACK 状态，还要在 C3/02 len=0 时从同 commandId 的
                // 下发 payload_json 恢复 F0/01、F0/02 的原始配置值。V5 这里漏选 payload_json，
                // 导致 relatedCommand.getPayloadJson() 永远为 null，最终 wifiPassword/f0ValueText
                // 虽然命中了命令却仍然无法补齐。
                .select(SelfIotCommandDO::getId, SelfIotCommandDO::getCommandNo,
                        SelfIotCommandDO::getProtocolCommandId, SelfIotCommandDO::getStatus,
                        SelfIotCommandDO::getResultCode, SelfIotCommandDO::getResultMsg,
                        SelfIotCommandDO::getPayloadJson,
                        SelfIotCommandDO::getSendTime, SelfIotCommandDO::getAckTime)
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .in(SelfIotCommandDO::getProtocolCommandId, protocolCommandIds)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    default boolean existsProtocolCommandId(String gatewayMac, Long protocolCommandId) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || protocolCommandId == null) {
            return false;
        }
        Long count = selectCount(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .eq(SelfIotCommandDO::getProtocolCommandId, protocolCommandId));
        return count != null && count > 0;
    }

    /** 命令表本身作为轻量 outbox，status=0 表示已提交数据库、尚未确认发布到通道。 */
    default List<SelfIotCommandDO> selectPendingDelivery(LocalDateTime now, int limit) {
        int safeLimit = limit <= 0 ? 100 : Math.min(limit, 500);
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getResultCode)
                        .or().ne(SelfIotCommandDO::getResultCode, "DISPATCHING"))
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getExpireTime)
                        .or().gt(SelfIotCommandDO::getExpireTime, now == null ? LocalDateTime.now() : now))
                .orderByAsc(SelfIotCommandDO::getId)
                .last("LIMIT " + safeLimit));
    }

    /**
     * 原子领取待投递命令。多实例/afterCommit与补偿Job同时命中时，只有一个调用方允许执行网络发布。
     * DISPATCHING 发生进程崩溃时不自动重发，最终由超时任务收敛，优先避免非幂等控制重复执行。
     */
    default int claimForDelivery(Long id) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getResultCode, "DISPATCHING")
                .set(SelfIotCommandDO::getResultMsg, "命令已被投递器领取，正在发布")
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getResultCode)
                        .or().in(SelfIotCommandDO::getResultCode, "CREATED", "MQTT_NOT_READY")));
    }

    default int markBrokerAccepted(Long id, LocalDateTime sendTime) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 1)
                .set(SelfIotCommandDO::getSendTime, sendTime == null ? LocalDateTime.now() : sendTime)
                .set(SelfIotCommandDO::getResultCode, "BROKER_ACCEPTED")
                .set(SelfIotCommandDO::getResultMsg, "消息通道已接受，等待设备业务回执")
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    default int markBrokerAcceptedNoDirectAck(Long id, LocalDateTime sendTime, String ackMode) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 1)
                .set(SelfIotCommandDO::getSendTime, sendTime == null ? LocalDateTime.now() : sendTime)
                .set(SelfIotCommandDO::getResultCode, "BROKER_ACCEPTED_NO_DIRECT_ACK")
                .set(SelfIotCommandDO::getResultMsg, "消息通道已接受；该协议不要求直接ACK，ackMode=" + ackMode)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    default int keepPendingForRetry(Long id, String resultCode, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getResultCode, resultCode)
                .set(SelfIotCommandDO::getResultMsg, message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .setSql("retry_count = COALESCE(retry_count, 0) + 1")
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    default int markPublishFailed(Long id, String resultCode, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 3)
                .set(SelfIotCommandDO::getResultCode, resultCode == null ? "PUBLISH_FAILED" : resultCode)
                .set(SelfIotCommandDO::getResultMsg, message == null ? "命令投递失败" : message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, 0)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    /** 设备 ACK 只能从 CREATED/BROKER_ACCEPTED 原子进入终态，迟到 ACK 不覆盖 TIMEOUT。 */
    default int markAckResult(Long id, boolean success, LocalDateTime ackTime,
                              String resultCode, String resultMsg, String resultJson) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, success ? 2 : 3)
                .set(SelfIotCommandDO::getAckTime, ackTime == null ? LocalDateTime.now() : ackTime)
                .set(SelfIotCommandDO::getResultCode, resultCode)
                .set(SelfIotCommandDO::getResultMsg, resultMsg)
                .set(SelfIotCommandDO::getResultJson, resultJson)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getDeleted, false));
    }


    /** OTA过程事件：已匹配命令，但不提前进入终态。 */
    default int markAckProgress(Long id, String resultCode, String resultMsg, String resultJson) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getResultCode, resultCode)
                .set(SelfIotCommandDO::getResultMsg, resultMsg)
                .set(SelfIotCommandDO::getResultJson, resultJson)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    default List<SelfIotCommandDO> selectExpiredPending(LocalDateTime now, int limit) {
        int safeLimit = limit <= 0 ? 200 : Math.min(limit, 1000);
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getAckMode)
                        .or().in(SelfIotCommandDO::getAckMode, "STRICT", "PROGRESS"))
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
