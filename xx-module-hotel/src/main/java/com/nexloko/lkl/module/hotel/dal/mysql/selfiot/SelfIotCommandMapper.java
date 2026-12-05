package com.nexloko.lkl.module.hotel.dal.mysql.selfiot;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

@Mapper
public interface SelfIotCommandMapper extends BaseMapperX<SelfIotCommandDO> {
    /**
     * 仅用末尾 FOR UPDATE 锁定进行中的门锁命令。
     * 不写 ORDER BY/LIMIT：现网 MyBatis 查询插件会把带排序的锁查询重写成非法 SQL。
     * 按 ID 倒序以及最大条数限制在 Java 中完成；子设备行锁负责阻止跨网关并发抢锁。
     */
    @Select("SELECT * FROM h_self_iot_command " +
            "WHERE device_id = #{childDeviceId} AND source_type = 'BUSINESS' " +
            "AND action IN ('bind_child', 'unbind_child') AND status IN (0, 1) " +
            "AND (expire_time IS NULL OR expire_time >= #{now}) AND deleted = 0 FOR UPDATE")
    List<SelfIotCommandDO> selectLockedPendingPhysicalRows(
            @Param("childDeviceId") Long childDeviceId, @Param("now") LocalDateTime now);

    /** 锁定该网关待确认的槽位预留，避免后续绑定分配冲突。 */
    @Select("SELECT * FROM h_self_iot_command " +
            "WHERE gateway_mac = #{gatewayMac} AND source_type = 'BUSINESS' " +
            "AND action = 'bind_child' AND status IN (0, 1) " +
            "AND (expire_time IS NULL OR expire_time >= #{now}) AND deleted = 0 FOR UPDATE")
    List<SelfIotCommandDO> selectLockedBindReservationRows(
            @Param("gatewayMac") String gatewayMac, @Param("now") LocalDateTime now);

    /** 跨网关互斥：门锁在其它网关仍有绑定/解绑待回执时不能再次下发。 */
    default List<SelfIotCommandDO> selectPendingPhysicalByChild(Long childDeviceId, LocalDateTime now) {
        return selectPendingPhysicalByChild(childDeviceId, now, false);
    }

    default List<SelfIotCommandDO> selectPendingPhysicalByChildForUpdate(Long childDeviceId, LocalDateTime now) {
        return selectPendingPhysicalByChild(childDeviceId, now, true);
    }

    default List<SelfIotCommandDO> selectPendingPhysicalByChild(Long childDeviceId, LocalDateTime now, boolean lock) {
        if (childDeviceId == null) return Collections.emptyList();
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        if (lock) {
            List<SelfIotCommandDO> rows = selectLockedPendingPhysicalRows(childDeviceId, current);
            if (rows == null || rows.isEmpty()) return Collections.emptyList();
            rows.sort((a, b) -> Long.compare(b.getId(), a.getId()));
            return new ArrayList<>(rows.subList(0, Math.min(rows.size(), 20)));
        }
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getDeviceId, childDeviceId)
                .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .and(w -> w.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, current))
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByDesc(SelfIotCommandDO::getId).last("LIMIT 20"));
    }

    /** 槽位预留 current read：与网关设备行锁结合，避免不同门锁并发占同一物理槽位。 */
    default List<SelfIotCommandDO> selectPendingBindReservationsForUpdate(String gatewayMac, LocalDateTime now) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty()) return Collections.emptyList();
        LocalDateTime current = now == null ? LocalDateTime.now() : now;
        List<SelfIotCommandDO> rows = selectLockedBindReservationRows(normalizeMac(gatewayMac), current);
        if (rows == null || rows.isEmpty()) return Collections.emptyList();
        rows.sort((a, b) -> Long.compare(b.getId(), a.getId()));
        // 预留校验必须覆盖全部待完成命令，否则第101条可能占用正在分配的槽位。
        return rows;
    }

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
     * <p>仅用于 ACK 幂等回读：QoS1/设备重发可能让同一 0x51 并发或顺序重复到达。
     * 第一个报文已把命令从 0/1 更新为 2/3 后，后续重复报文仍需要识别为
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
     * ACK CAS 失败后的并发幂等确认。
     *
     * <p>这里故意不用 SELECT ... FOR UPDATE。现网曾因为旧 class/JAR 中残留
     * “FOR UPDATE ORDER BY ... LIMIT 1”的非法 SQL，导致重复 ACK 分支持续抛
     * SQLSyntaxErrorException。更关键的是，普通 SELECT 在 MySQL REPEATABLE READ
     * 下还可能继续读取事务快照，无法确认另一个 MQTT business 线程刚刚提交的终态。</p>
     *
     * <p>UPDATE 属于 InnoDB current read：如果另一个线程正在把同一命令从 0/1 推进到
     * 2/3，本 UPDATE 会等待其提交，然后基于最新版本重新判断 status + resultCode。只有
     * “同一个命令、同一个成功/失败终态、同一个 resultCode”才会更新 update_time 并返回1。
     * TIMEOUT、其它结果码以及其它终态都返回0，因此不会把迟到 ACK 错当成成功。</p>
     */
    default int confirmSameTerminalAck(Long id, boolean success, String resultCode, LocalDateTime seenTime) {
        if (id == null || resultCode == null || resultCode.trim().isEmpty()) {
            return 0;
        }
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                // 强制产生一次真实 UPDATE，避免 JDBC changed-rows 语义把“条件命中但值未变”返回0。
                // update_time 同时可作为重复 ACK 最近一次到达时间的轻量观测字段。
                .set(SelfIotCommandDO::getUpdateTime, seenTime == null ? LocalDateTime.now() : seenTime)
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getStatus, success ? 2 : 3)
                .eq(SelfIotCommandDO::getResultCode, resultCode.trim().toUpperCase())
                .eq(SelfIotCommandDO::getDeleted, false));
    }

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
     * A4 B0 回执只查询一次普通/应急命令候选，减少两次同网关索引查询；
     * 严格的 lockMac + BLE sequence + A4 帧签名匹配仍由 Matcher 完成。
     * 结果不按 action 分组，最多100条，且出现多候选时必须 fail-close。
     */
    default List<SelfIotCommandDO> selectPendingRemoteByGatewayAndActions(
            String gatewayMac, Collection<String> actions, LocalDateTime now, int limit) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || actions == null || actions.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .in(SelfIotCommandDO::getAction, actions)
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, effectiveNow))
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100))));
    }

    default List<SelfIotCommandDO> selectRecentTerminalRemoteByGatewayAndActions(
            String gatewayMac, Collection<String> actions, LocalDateTime now, int limit) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty() || actions == null || actions.isEmpty()) {
            return Collections.emptyList();
        }
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .in(SelfIotCommandDO::getAction, actions)
                .in(SelfIotCommandDO::getStatus, 2, 3)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, effectiveNow.minusSeconds(30)))
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT " + Math.max(1, Math.min(limit, 100))));
    }

    /**
     * 查询 F0/04 异步事件可能对应的最近终态命令。
     *
     * <p>C5/01、C5/02 的 event logId 不保证等于下行 commandId。并发消费者中某个实例已经
     * 把命令推进到 2/3 后，后到实例不能再从 pending 集合找到它；如果这里没有终态语义回看，
     * 重复 C5 会变成“未匹配”，调试关系也失去自愈机会。</p>
     *
     * <p>只回看仍处于原命令有效窗口附近的终态，并由 CommandAckPolicyResolver 再严格校验
     * childMac/slot/协议签名/resultCode，因此不会拿历史其它门锁命令兜底。</p>
     */
    default List<SelfIotCommandDO> selectRecentTerminalByGatewayMacAndAction(
            String gatewayMac, String action, LocalDateTime now, int limit) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty()
                || action == null || action.trim().isEmpty()) {
            return Collections.emptyList();
        }
        int safeLimit = limit <= 0 ? 20 : Math.min(limit, 100);
        LocalDateTime effectiveNow = now == null ? LocalDateTime.now() : now;
        // 允许终态提交后短暂晚到/重放。命令原有效期为主要边界，再向后容忍30秒处理事务提交乱序。
        LocalDateTime effectiveExpireFloor = effectiveNow.minusSeconds(30);
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .eq(SelfIotCommandDO::getAction, action.trim())
                .in(SelfIotCommandDO::getStatus, 2, 3)
                .eq(SelfIotCommandDO::getDeleted, false)
                .and(wrapper -> wrapper.isNull(SelfIotCommandDO::getExpireTime)
                        .or().ge(SelfIotCommandDO::getExpireTime, effectiveExpireFloor))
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

    /**
     * 按 commandNo 批量加载调试命令。
     *
     * <p>F0/04 的最终 C5/01、C5/02 是异步业务终态，设备可能使用新的 logId。
     * ACK 匹配器已经把真实归属写进 h_self_iot_device_event.matched_command_no，
     * 因此调试查询必须能够从 matchedCommandNo 反查原下行 commandId，才能让页面
     * 稳定做到“TX commandId ↔ RX 异步 logId”一一对应。</p>
     */
    default List<SelfIotCommandDO> selectByGatewayMacAndCommandNos(
            String gatewayMac, Collection<String> commandNos) {
        if (gatewayMac == null || gatewayMac.trim().isEmpty()
                || commandNos == null || commandNos.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> normalizedCommandNos = commandNos.stream()
                .filter(value -> value != null && !value.trim().isEmpty())
                .map(String::trim)
                .distinct()
                .limit(500)
                .collect(java.util.stream.Collectors.toList());
        if (normalizedCommandNos.isEmpty()) {
            return Collections.emptyList();
        }
        return selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .select(SelfIotCommandDO::getId, SelfIotCommandDO::getCommandNo,
                        SelfIotCommandDO::getProtocolCommandId, SelfIotCommandDO::getStatus,
                        SelfIotCommandDO::getResultCode, SelfIotCommandDO::getResultMsg,
                        SelfIotCommandDO::getPayloadJson,
                        SelfIotCommandDO::getSendTime, SelfIotCommandDO::getAckTime)
                .eq(SelfIotCommandDO::getGatewayMac, normalizeMac(gatewayMac))
                .in(SelfIotCommandDO::getCommandNo, normalizedCommandNos)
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

    /**
     * 新一轮 F0/04 重试开始前，把同一 gateway + child 的旧待回执 DEBUG 命令标记为已被重试取代。
     *
     * <p>F0/04 C5 终态的 logId 不保证等于下行 commandId。如果允许同一门锁同时存在多条 pending，
     * 语义匹配会天然产生歧义。这里采用“最新意图优先”：新请求发起前先关闭旧 pending，
     * 但不修改已确认关系；因此用户可以无限次重试，同时 ACK 匹配始终只有一个当前候选。</p>
     */
    default int supersedePendingDebugF004ByTarget(String gatewayMac, String childMac, String message) {
        String gateway = normalizeMac(gatewayMac);
        String child = normalizeMac(childMac);
        if (gateway == null || gateway.isEmpty() || child == null || child.isEmpty()) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 3)
                .set(SelfIotCommandDO::getResultCode, "DEBUG_F004_SUPERSEDED")
                .set(SelfIotCommandDO::getResultMsg,
                        message == null ? "同一门锁已发起新的F0/04操作，旧待回执命令被重试取代" : message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getGatewayMac, gateway)
                .eq(SelfIotCommandDO::getDeviceMac, child)
                .eq(SelfIotCommandDO::getSourceType, "DEBUG")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    /**
     * 并发重试兜底：某条命令创建完成时，如果 relation.last_protocol_command_id 已经被更新一轮重试覆盖，
     * 说明该命令从出生起就不是“当前意图”，必须立即退出 ACK 候选集。
     */
    default int markDebugF004Superseded(Long id, String message) {
        if (id == null) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 3)
                .set(SelfIotCommandDO::getResultCode, "DEBUG_F004_SUPERSEDED")
                .set(SelfIotCommandDO::getResultMsg,
                        message == null ? "F0/04命令创建后发现已有更新重试，本命令不再参与ACK匹配" : message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getId, id)
                .eq(SelfIotCommandDO::getSourceType, "DEBUG")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    /**
     * 人工清空 F0/04 调试关系前，先把当前网关仍在等待回执的 DEBUG 绑定/解绑命令收敛为失败终态。
     *
     * <p>这样可阻断“清空后旧 C5/01/C5/02 晚到又把关系补建回来”的竞态，同时保留
     * h_self_iot_command / h_self_iot_device_event 历史，方便继续分析真实协议日志。</p>
     */
    default int cancelPendingDebugF004ByGateway(String gatewayMac, String message) {
        String gateway = normalizeMac(gatewayMac);
        if (gateway == null || gateway.isEmpty()) return 0;
        return update(null, new LambdaUpdateWrapper<SelfIotCommandDO>()
                .set(SelfIotCommandDO::getStatus, 3)
                .set(SelfIotCommandDO::getResultCode, "DEBUG_F004_HISTORY_RESET")
                .set(SelfIotCommandDO::getResultMsg, message == null ? "MQTT调试F0/04关系已人工清空" : message)
                .set(SelfIotCommandDO::getUpdateTime, LocalDateTime.now())
                .eq(SelfIotCommandDO::getGatewayMac, gateway)
                .eq(SelfIotCommandDO::getSourceType, "DEBUG")
                .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                .in(SelfIotCommandDO::getStatus, 0, 1)
                .eq(SelfIotCommandDO::getDeleted, false));
    }

    static String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}
