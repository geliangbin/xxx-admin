package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceAuthDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.iot.IotDeviceSessionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceAuthMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.iot.IotDeviceSessionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckMatcher;
import com.nexloko.lkl.module.hotel.service.iot.command.BleRemoteCommandAckSupport;
import com.nexloko.lkl.module.hotel.service.iot.remote.RemoteUnlockAckRegistry;
import com.nexloko.lkl.module.hotel.service.iot.manage.IotDeviceProjectionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastSnapshotService;
import javax.annotation.Resource;
import com.nexloko.lkl.module.hotel.service.iot.gatewaylog.GatewayLogCaptureService;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * MQTT上行事件落库、ACK匹配和运行状态更新入口。
 */
@Slf4j
@Component
public class UplinkEventLogService {

    @Resource
    private GatewayLogCaptureService gatewayLogCaptureService;

    @Resource
    private CommandAckMatcher commandAckMatcher;

    @Resource
    private RemoteUnlockAckRegistry remoteUnlockAckRegistry;

    @Resource
    private com.nexloko.lkl.module.hotel.service.iot.remote.VerifiedBleClockCache verifiedBleClockCache;

    @Resource
    private UplinkDeferredExecutor deferredExecutor;

    @Resource
    private SelfGatewayLockLogProjectionService lockLogProjectionService;

    @Resource
    private IotDeviceAuthMapper deviceAuthMapper;

    @Resource
    private SelfIotDeviceEventMapper eventMapper;

    @Resource
    private IotDeviceSessionMapper deviceSessionMapper;

    @Resource
    private SelfIotDeviceStatusMapper statusMapper;

    @Resource
    private SelfIotGatewayTopologyMapper topologyMapper;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private IotDeviceProjectionService projectionService;

    @Transactional(rollbackFor = Exception.class)
    public void write(UplinkEventContext context) {
        if (context == null) return;
        final long writeStartedNanos = System.nanoTime();

        DeviceResolution resolution = resolveDevice(context);
        final long resolutionReadyNanos = System.nanoTime();
        String beforeAckJson = JsonUtils.toJsonString(context.toSafeLogMap());

        if (!Boolean.TRUE.equals(context.getTopicGatewayMacMatched())) {
            context.getWarnings().add("Topic中的gatewayMac与51帧内gatewayMac不一致，已隔离，不进入ACK和状态更新流程");
            persistEvent(context, resolution, "invalid", "TOPIC_MAC_NOT_MATCH_FRAME_MAC");
            log.warn("[LKL网关MQTT上行][MAC不一致已隔离][topic={}, topicGatewayMac={}, frameGatewayMac={}]",
                    context.getTopic(), context.getTopicGatewayMac(), context.getGatewayMac());
            return;
        }
        if (!isAuthorizedGateway(context, resolution)) {
            context.getWarnings().add("productKey + gatewayMac 未通过设备认证关系校验，已隔离");
            persistEvent(context, resolution, "invalid", "DEVICE_AUTH_NOT_MATCH");
            log.warn("[LKL网关MQTT上行][认证关系不匹配已隔离][productKey={}, gatewayMac={}]",
                    context.getProductKey(), context.getGatewayMac());
            return;
        }

        final long authorizedNanos = System.nanoTime();

        // 服务端无法替设备提高 MQTT QoS：识别 QoS0 的关键B0并告警，要求网关固件
        // 将 C4/01 发布改为 QoS1。保留接收与持久化，不因为告警丢弃真实设备结果。
        if (BleRemoteCommandAckSupport.extractB0(context) != null
                && (context.getMqttQos() == null || context.getMqttQos() < 1)) {
            log.warn("[remoteUnlock][B0_UPLINK_QOS0][gatewayMac={}, lockMac={}, logId={}] 关键设备回执存在丢包风险，请升级网关C4/01上行QoS1",
                    context.getGatewayMac(), context.getContentHex().substring(0, 12), context.getLogIdHex());
        }

        // ACK/事务收敛必须先于事件去重。QoS1、网关重发或历史脏数据都可能让事件表命中唯一键；
        // 如果先 return，会出现“设备实际成功，但 command/topology 永远卡在处理中”。
        // CommandAckMatcher 自身按命令状态做幂等，因此重复调用是安全的。
        String matchedCommandNo = commandAckMatcher.match(context, beforeAckJson);
        context.setCommandAckMatched(matchedCommandNo != null);
        context.setMatchedCommandNo(matchedCommandNo);
        final long ackMatchedNanos = System.nanoTime();

        SelfIotDeviceEventDO event = persistEvent(context, resolution, resolveEventType(context),
                context.getLogTypeHex() + "/" + context.getLogSubTypeHex());
        final long eventPersistedNanos = System.nanoTime();
        if (event == null) {
            afterCommit(() -> gatewayLogCaptureService.upResult(context.getAuditIngestId(),
                    context, null, resolution.storeId, resolution.roomId,
                    resolution.deviceMac, resolution.device == null ? null : resolution.device.getId(),
                    resolution.device == null ? null : resolution.device.getDeviceName(), resolution.bindId,
                    resolution.device == null ? null : resolution.device.getDeviceType(), "DUPLICATE"));
            return;
        }
        // Only the committed MySQL Matcher/event outcome can enrich the Mongo ingress fact.
        afterCommit(() -> gatewayLogCaptureService.upResult(context.getAuditIngestId(),
                context, event.getId(), resolution.storeId, resolution.roomId,
                resolution.deviceMac, resolution.device == null ? null : resolution.device.getId(),
                resolution.device == null ? null : resolution.device.getDeviceName(), resolution.bindId,
                resolution.device == null ? null : resolution.device.getDeviceType(), "PROCESSED"));

        // Unlike h_self_iot_device_event, the business lock-log list is backed by MongoDB.
        // This projection is explicitly retried from MySQL if MongoDB is unavailable.
        // Strictly after MySQL commit: Mongo cannot participate in this JDBC transaction.
        // A rollback must never leave a phantom Mongo lock log / fly-room alert.
        boolean lockEvent = "C4".equalsIgnoreCase(context.getLogTypeHex())
                && "01".equalsIgnoreCase(context.getLogSubTypeHex());
        if (lockEvent) {
            // 完成ACK+原始事件事务之后立即唤醒A0，不等待Mongo/属性历史/设备影子写库。
            // B0的电量、固件等遥测仍通过下面的后置任务处理，完整原始帧已持久化。
            afterCommit(() -> {
                remoteUnlockAckRegistry.confirmAfterCommit(matchedCommandNo, context);
                // 仅已匹配、真实成功的 A0/B0 可在后台缓存时钟凭据，下次开锁不重复 A0。
                // 缓存失败不改变命令终态；BLE C5 断连/重连仍按原有逻辑失效。
                com.nexloko.lkl.module.hotel.service.iot.remote.BleLockReplyCodec.B0 clockAck =
                        matchedCommandNo == null ? null : BleRemoteCommandAckSupport.extractB0(context);
                if (clockAck != null && clockAck.getInstruction() == 0xA0 && clockAck.getResultCode() == 1) {
                    deferredExecutor.execute(() -> verifiedBleClockCache.confirmMatchedA0(matchedCommandNo, context));
                }
                long elapsedMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - writeStartedNanos);
                log.info("[remoteUnlock][C4_LATENCY][gatewayMac={}, logId={}, matchedCommandNo={}, ackPersistedMs={}]",
                        context.getGatewayMac(), context.getLogIdHex(), matchedCommandNo, elapsedMs);
                // 计时边界：从 write() 进入到该 afterCommit 回调执行；最后一段还包含
                // JDBC 提交和此前注册的审计回调，不能误当作纯数据库 COMMIT 时间。
                if (BleRemoteCommandAckSupport.extractB0(context) != null) {
                    log.info("[remoteUnlock][B0_UPLINK_STAGE_LATENCY][gatewayMac={}, logId={}, "
                                    + "commandNo={}, resolveMs={}, authPrepareMs={}, matcherMs={}, "
                                    + "eventPersistMs={}, persistToCallbackMs={}, totalMs={}]",
                            context.getGatewayMac(), context.getLogIdHex(), matchedCommandNo,
                            java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(resolutionReadyNanos - writeStartedNanos),
                            java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(authorizedNanos - resolutionReadyNanos),
                            java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(ackMatchedNanos - authorizedNanos),
                            java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(eventPersistedNanos - ackMatchedNanos),
                            java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - eventPersistedNanos),
                            elapsedMs);
                }
                deferredExecutor.execute(() -> lockLogProjectionService.projectSafely(eventMapper.selectById(event.getId())));
                deferredExecutor.execute(() -> projectPeripheralState(context, resolution));
            });
        } else {
            if (SelfGatewayLockLogProjectionService.isBroadcastType(event.getLogType(), event.getLogSubType())
                    && Objects.equals(event.getLockLogSyncStatus(), SelfGatewayLockLogProjectionService.STATUS_PENDING)) {
                afterCommit(() -> deferredExecutor.execute(
                        () -> lockLogProjectionService.projectSafely(eventMapper.selectById(event.getId()))));
            }
            updateRuntimeState(context, resolution);
            // C5/01、C5/02 都是一次新的 BLE 链路代际；不能复用之前的 A0 对时凭据。
            if (context.getLogType() != null && context.getLogType() == 0xC5
                    && context.getLogSubType() != null
                    && (context.getLogSubType() == 0x01 || context.getLogSubType() == 0x02)
                    && resolution.topology != null) {
                afterCommit(() -> verifiedBleClockCache.invalidate(context.getGatewayMac(),
                        resolution.topology.getChildMac()));
            }
            DeviceDO projectedDevice = resolution.device != null ? resolution.device : resolution.gatewayDevice;
            if (projectedDevice != null) {
                projectionService.reportUplink(projectedDevice.getId(), context.getPayload(), resolveReportTime(context),
                        context.getRawPayloadHex(), resolveProjectionMethod(context), context.getLogIdHex());
            }
        }
        log.info("[LKL网关MQTT上行][解析落库完成] gatewayMac={}, eventId={}, type={}/{}, matchedCommandNo={}",
                context.getGatewayMac(), event.getId(), context.getLogTypeHex(), context.getLogSubTypeHex(), matchedCommandNo);
    }

    private void afterCommit(Runnable work) {
        if (TransactionSynchronizationManager.isSynchronizationActive()
                && TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { work.run(); }
            });
        } else {
            work.run();
        }
    }

    /** 附属状态投影不是开锁成功判断条件，异步执行，不阻塞 MQTT B0 终态。 */
    private void projectPeripheralState(UplinkEventContext context, DeviceResolution resolution) {
        updateRuntimeState(context, resolution);
        DeviceDO device = resolution.device != null ? resolution.device : resolution.gatewayDevice;
        if (device != null) {
            projectionService.reportUplink(device.getId(), context.getPayload(), resolveReportTime(context),
                    context.getRawPayloadHex(), resolveProjectionMethod(context), context.getLogIdHex());
        }
    }

    /** @return 首次事件返回已插入记录；重复事件返回null。 */
    private SelfIotDeviceEventDO persistEvent(UplinkEventContext context,
                                               DeviceResolution resolution,
                                               String eventType,
                                               String eventCode) {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(resolution.device == null ? null : resolution.device.getId());
        event.setDeviceMac(firstNonBlank(resolution.deviceMac, context.getGatewayMac()));
        event.setStoreId(resolution.storeId);
        event.setRoomId(resolution.roomId);
        event.setBindId(resolution.bindId);
        event.setGatewayMac(context.getGatewayMac());
        event.setProductKey(context.getProductKey());
        event.setTopic(context.getTopic());
        event.setTopicGatewayMac(context.getTopicGatewayMac());
        event.setTopicGatewayMacMatched(context.getTopicGatewayMacMatched());
        event.setEventType(eventType);
        event.setEventName(context.getEventName());
        event.setEventCode(eventCode);
        event.setEventCategory(context.getCategory());
        event.setLogId(context.getLogId());
        event.setLogIdHex(context.getLogIdHex());
        event.setLogType(context.getLogTypeHex());
        event.setLogSubType(context.getLogSubTypeHex());
        event.setContentHex(context.getContentHex());
        event.setRawPayloadHex(context.getRawPayloadHex());
        event.setCommandAckMatched(Boolean.TRUE.equals(context.getCommandAckMatched()));
        event.setMatchedCommandNo(context.getMatchedCommandNo());
        // 设备端 logId 是“单次 MQTT 连接生命周期内”的流水号，设备重启/重连后会从小值重新开始。
        // 旧唯一键只按 gatewayMac + logId + type + subType 去重，会把新会话的正常 5 分钟 C1/01
        // 误判成历史重复事件。这里把当前 EMQX 连接时间投影成 session epoch，作为数据库幂等作用域。
        // 同一会话内 QoS1 重投仍然命中唯一键；设备重连后则允许相同 logId 再次正常入库。
        long mqttSessionEpoch = resolveMqttSessionEpoch(context);
        context.setMqttSessionEpoch(mqttSessionEpoch);
        event.setMqttSessionEpoch(mqttSessionEpoch);
        event.setPayloadJson(JsonUtils.toJsonString(context.toPersistenceMap()));
        event.setReportTime(resolveReportTime(context));
        event.setReceiveTime(LocalDateTime.now(ZoneId.of("Asia/Shanghai")));
        boolean needsProjection = !"invalid".equals(eventType) && (("C4".equalsIgnoreCase(context.getLogTypeHex())
                && "01".equalsIgnoreCase(context.getLogSubTypeHex())) || isBoundLockBroadcast(context, resolution));
        event.setLockLogSyncStatus(needsProjection ? 0 : 2);
        event.setDeleted(false);
        // 先精准查同会话、同流水号、同原始帧：正常重投不必让数据库抛出 DuplicateKeyException。
        // 必须在 ACK 匹配之后执行，保持命令状态收敛；C1/01 即使去重也继续由 NetworkEventProcessor 回复心跳。
        SelfIotDeviceEventDO existing = findExactEvent(context, mqttSessionEpoch);
        if (existing != null) {
            return reuseExactEvent(context, mqttSessionEpoch, existing);
        }
        try {
            eventMapper.insert(event);
            return event;
        } catch (DuplicateKeyException ex) {
            // 并发: 两个 MQTT 消费线程都完成预检后抢同一唯一键。
            // 注意：write() 是事务方法，默认 MySQL REPEATABLE READ 下之前的 select
            // 已建立一致性读快照，即使竞争事务现已提交，普通 SELECT 依旧可能返回 0。
            // 冲突之后必须执行锁定读 (current read)，否则误报“无法归类的唯一键冲突”。
            // INSERT 的唯一索引冲突已等待对手提交/回滚，SELECT ... FOR UPDATE 可读到其已提交行。
            existing = findExactEventForUpdate(context, mqttSessionEpoch);
            if (existing != null) {
                return reuseExactEvent(context, mqttSessionEpoch, existing);
            }
            // 没有找到相同原始帧，说明不是业务幂等重投，不允许把不同 B0/B1 或心跳吞掉。
            SelfIotDeviceEventDO sameLogId = findSameLogIdForUpdate(context, mqttSessionEpoch);
            if (sameLogId != null) {
                log.error("[自有网关上行][同会话logId复用但报文不同] gateway={}, sessionEpoch={}, logId={}, type={}/{}, "
                                + "existingEventId={}, existingRawHash={}, newRawHash={}; "
                                + "请核查设备logId递增/EMQX connected_at，必要时执行 V2 指纹唯一键迁移",
                        context.getGatewayMac(), mqttSessionEpoch, context.getLogIdHex(),
                        context.getLogTypeHex(), context.getLogSubTypeHex(), sameLogId.getId(),
                        Integer.toHexString(Objects.hashCode(sameLogId.getRawPayloadHex())),
                        Integer.toHexString(Objects.hashCode(context.getRawPayloadHex())));
                throw exceptionWithCause(HOTEL_UPLINK_EVENT_LOG_235, ex);
            }
            // 同一原始帧不存在、五元组也不存在：可能还有其他旧版唯一索引、软删除历史行或不相关唯一键。
            log.error("[自有网关上行][无法归类的唯一键冲突] gateway={}, sessionEpoch={}, logId={}, type={}/{}, "
                            + "rawHash={}; 请核查 SHOW INDEX 与已软删除记录",
                    context.getGatewayMac(), mqttSessionEpoch, context.getLogIdHex(),
                    context.getLogTypeHex(), context.getLogSubTypeHex(),
                    Integer.toHexString(Objects.hashCode(context.getRawPayloadHex())), ex);
            throw exceptionWithCause(HOTEL_UPLINK_EVENT_LOG_236, ex);
        }
    }

    /**
     * 必须精确匹配原始 0x51 帧。允许数据库在扩展后的指纹索引下存储同一 logId 的不同事件。
     * 注意不使用 payload_json，因为服务器接收时间和 ACK 匹配结果每次可能不同。
     */
    private SelfIotDeviceEventDO findExactEvent(UplinkEventContext context, long sessionEpoch) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotDeviceEventDO> q = eventIdentityQuery(context, sessionEpoch);
        if (context.getRawPayloadHex() == null) {
            q.isNull(SelfIotDeviceEventDO::getRawPayloadHex);
        } else {
            q.eq(SelfIotDeviceEventDO::getRawPayloadHex, context.getRawPayloadHex());
        }
        q.last("LIMIT 1");
        SelfIotDeviceEventDO existing = eventMapper.selectOne(q);
        return sameEventContent(existing, context) ? existing : null;
    }

    /**
     * DuplicateKeyException 后只使用当前读；锁定读跳过 REPEATABLE READ 旧快照。
     * 不在 INSERT 前加锁，防止两个新流水号事务因 gap lock 互相阻塞。
     */
    private SelfIotDeviceEventDO findExactEventForUpdate(UplinkEventContext context, long sessionEpoch) {
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotDeviceEventDO> q =
                eventIdentityQuery(context, sessionEpoch);
        if (context.getRawPayloadHex() == null) {
            q.isNull(SelfIotDeviceEventDO::getRawPayloadHex);
        } else {
            q.eq(SelfIotDeviceEventDO::getRawPayloadHex, context.getRawPayloadHex());
        }
        SelfIotDeviceEventDO existing = selectFirstForUpdate(q);
        return sameEventContent(existing, context) ? existing : null;
    }

    /** 辅助诊断，不用于去重：同一流水号下可能有不同原始帧；也必须是当前读。 */
    private SelfIotDeviceEventDO findSameLogIdForUpdate(UplinkEventContext context, long sessionEpoch) {
        return selectFirstForUpdate(eventIdentityQuery(context, sessionEpoch));
    }

    /**
     * 修复 MyBatis-Plus selectOne() 自动追加 LIMIT 1 的语法冲突。
     * 本项目 selectOne(wrapper.last("LIMIT 1 FOR UPDATE")) 实际生成
     *     ... FOR UPDATE LIMIT 1
     * 导致 MySQL SQLSyntaxErrorException，重复 C1/01 心跳的事务恢复失败。
     * 改用 selectList + 末尾 FOR UPDATE；selectList 不会额外添加 LIMIT 1，
     * 仍保留 InnoDB 当前读能力，避免 REPEATABLE READ 旧快照误判。
     * 该查询仅运行于 DuplicateKeyException 分支，预期扫描同一会话/流水号的少量行。
     */
    private SelfIotDeviceEventDO selectFirstForUpdate(
            com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotDeviceEventDO> query) {
        List<SelfIotDeviceEventDO> events = eventMapper.selectList(query.last("FOR UPDATE"));
        return events == null || events.isEmpty() ? null : events.get(0);
    }

    private com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotDeviceEventDO> eventIdentityQuery(
            UplinkEventContext context, long sessionEpoch) {
        return new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getGatewayMac, context.getGatewayMac())
                .eq(SelfIotDeviceEventDO::getMqttSessionEpoch, sessionEpoch)
                .eq(SelfIotDeviceEventDO::getLogId, context.getLogId())
                .eq(SelfIotDeviceEventDO::getLogType, context.getLogTypeHex())
                .eq(SelfIotDeviceEventDO::getLogSubType, context.getLogSubTypeHex())
                .eq(SelfIotDeviceEventDO::getDeleted, false);
    }

    /** 幂等命中后只做必要补偿：B0/B1 恢复 Mongo 投影，ACK 只升不降，C1 心跳继续发 ACK。 */
    private SelfIotDeviceEventDO reuseExactEvent(UplinkEventContext context, long sessionEpoch,
                                                   SelfIotDeviceEventDO existing) {
        int promoted = 0;
        if (Boolean.TRUE.equals(context.getCommandAckMatched()) && context.getMatchedCommandNo() != null) {
            promoted = eventMapper.promoteCommandAckMatch(
                    context.getGatewayMac(), sessionEpoch, context.getLogId(),
                    context.getLogTypeHex(), context.getLogSubTypeHex(),
                    context.getMatchedCommandNo(), JsonUtils.toJsonString(context.toPersistenceMap()),
                    context.getContentHex(), context.getRawPayloadHex());
        }
        log.info("[LKL网关MQTT上行][精准幂等命中] gatewayMac={}, sessionEpoch={}, logId={}, "
                        + "type={}/{}, existingEventId={}, ackPromoted={}",
                context.getGatewayMac(), sessionEpoch, context.getLogIdHex(),
                context.getLogTypeHex(), context.getLogSubTypeHex(), existing.getId(), promoted);
        if ("C4".equalsIgnoreCase(context.getLogTypeHex())
                && "01".equalsIgnoreCase(context.getLogSubTypeHex())) {
            return existing; // MySQL 事务提交后补偿 MongoDB lock_log
        }
        return null;
    }

    /** 只有同一条原始内容才视为MQTT重投，防止复用logId误吞新门锁日志。 */
    static boolean sameEventContent(SelfIotDeviceEventDO existing, UplinkEventContext context) {
        return existing != null && context != null
                && Objects.equals(existing.getContentHex(), context.getContentHex())
                && Objects.equals(existing.getRawPayloadHex(), context.getRawPayloadHex());
    }

    /**
     * 当前上行事件的 MQTT 会话代号。
     *
     * <p>优先使用 iot_device_session.connected_at 的 epochMillis；EMQX 每次真实设备重连都会推进 connected_at，
     * 因而可以把设备端会重置的 logId 限定在“本次连接”内做幂等。历史数据统一为 0，新版本第一次收到
     * 已建立会话的上行时会写入大于 0 的 epoch，从而不会继续与历史小流水号冲突。</p>
     *
     * <p>如果会话尚未建立或 connected_at 暂时为空，使用“服务器当前分钟起点”作为临时作用域，
     * 避免再次退化成跨天永久去重。正常情况下 client.connected 会早于设备 publish 到达。
     * 这里不使用设备 UTC，避免硬件时间异常破坏幂等作用域。</p>
     */
    private long resolveMqttSessionEpoch(UplinkEventContext context) {
        if (context == null || StrUtil.isBlank(context.getProductKey()) || StrUtil.isBlank(context.getGatewayMac())) {
            return 0L;
        }
        IotDeviceSessionDO session = deviceSessionMapper.selectByProductKeyAndDeviceMac(
                context.getProductKey(), context.getGatewayMac());
        if (session == null || session.getConnectedAt() == null) {
            long fallbackEpoch = (System.currentTimeMillis() / 60_000L) * 60_000L;
            log.warn("[LKL网关MQTT上行][会话作用域缺失][productKey={}, gatewayMac={}, logId={}]，本条按服务器分钟窗口幂等 sessionEpoch={}",
                    context.getProductKey(), context.getGatewayMac(), context.getLogIdHex(), fallbackEpoch);
            return fallbackEpoch;
        }
        return session.getConnectedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private boolean isAuthorizedGateway(UplinkEventContext context, DeviceResolution resolution) {
        if (context.getProductKey() == null || context.getGatewayMac() == null) return false;
        IotDeviceAuthDO auth = deviceAuthMapper.selectByProductKeyAndDeviceMac(context.getProductKey(), context.getGatewayMac());
        if (auth == null || auth.getAuthStatus() == null
                || (auth.getAuthStatus() != 1 && auth.getAuthStatus() != 3)) {
            return false;
        }
        return resolution.gatewayDevice == null || auth.getDeviceDbId() == null
                || Objects.equals(auth.getDeviceDbId(), resolution.gatewayDevice.getId());
    }

    private boolean isBoundLockBroadcast(UplinkEventContext context, DeviceResolution resolution) {
        if (!SelfGatewayLockLogProjectionService.isBroadcastType(context.getLogTypeHex(), context.getLogSubTypeHex())
                || Boolean.TRUE.equals(context.getSimulated()) || Boolean.TRUE.equals(context.getMqttRetained())
                || resolution.topology == null || resolution.device == null || resolution.roomId == null
                || resolution.storeId == null || resolution.bind == null
                || !Objects.equals(resolution.roomId, resolution.bind.getRoomId())
                || !Objects.equals(resolution.storeId, resolution.bind.getStoreId())
                || !DeviceTypeEnum.isDoorLock(resolution.device.getDeviceType())) return false;
        Map<String, Object> data = context.getPayload();
        return Boolean.TRUE.equals(data.get("found")) && !Boolean.FALSE.equals(data.get("configMarkerMatched"))
                && LockBroadcastSnapshotService.isVerifiedBroadcast(
                        textFromPayload(data, "broadcastHex"), resolution.deviceMac);
    }

    private void updateRuntimeState(UplinkEventContext context, DeviceResolution resolution) {
        String json = JsonUtils.toJsonString(context.toSafeLogMap());
        LocalDateTime reportTime = resolveReportTime(context);
        int logType = context.getLogType() == null ? -1 : context.getLogType();
        int logSubType = context.getLogSubType() == null ? -1 : context.getLogSubType();

        if (logType == 0xC1 && logSubType == 0x01) {
            // C1/01 的网关在线融合、3周期超时判离线由 GatewayHeartbeatService/Watchdog 负责；
            // 这里保留设备运行快照与 BLE 子设备 bitmask 投影，避免把通用 lastSeen 当作“心跳专用时间”。
            updateDeviceAndStatus(resolution.gatewayDevice, resolution.gatewayBind, null,
                    null, "heartbeat", null, json, true, reportTime);
            updateGatewayChildrenByStateMask(context, json, reportTime);
            return;
        }

        if (logType == 0xC5 && (logSubType == 0x01 || logSubType == 0x02)) {
            boolean connected = logSubType == 0x01;
            updateTopology(context, resolution, connected ? 1 : 0, connected ? 1 : 0, null, json, reportTime);
            updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                    connected ? 1 : 0, connected ? "ble_connected" : "ble_disconnected", null, json, false, reportTime);
            return;
        }

        if (logType == 0xC4 && logSubType == 0x01) {
            updateTopology(context, resolution, 1, 1, null, json, reportTime);
            updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                    1, "ble_lock_log", null, json, false, reportTime);
            return;
        }

        Integer power = numberFromPayload(context.getPayload(), "powerState");
        // 除C4/C5等明确BLE在线语义外，普通事件只更新lastSeen/workStatus，不把设备强行改ONLINE。
        updateDeviceAndStatus(resolution.device, resolution.bind, resolution.topology,
                null, resolveEventType(context), power, json, false, reportTime);
    }

    private void updateGatewayChildrenByStateMask(UplinkEventContext context, String json, LocalDateTime reportTime) {
        Integer stateMask = numberFromPayload(context.getPayload(), "bleDirectStateMask");
        if (stateMask == null) {
            return;
        }
        List<SelfIotGatewayTopologyDO> children = topologyMapper.selectActiveChildrenByGatewayMac(context.getGatewayMac());
        for (SelfIotGatewayTopologyDO child : children) {
            if (child == null || child.getDirectIndex() == null) {
                continue;
            }
            int bit = child.getDirectIndex();
            if (bit < 0 || bit > 7) {
                continue;
            }
            int online = (stateMask & (1 << bit)) != 0 ? 1 : 0;
            if (online == 0) {
                afterCommit(() -> verifiedBleClockCache.invalidate(context.getGatewayMac(), child.getChildMac()));
            }
            topologyMapper.updateRuntimeStatus(child.getId(), online, online, null, null,
                    context.getLogTypeHex() + "/" + context.getLogSubTypeHex(), context.getEventName(), json, reportTime);
            DeviceDO childDevice = deviceMapper.selectById(child.getChildDeviceId());
            RoomDeviceBindDO childBind = roomDeviceBindMapper.selectActiveByDeviceId(child.getChildDeviceId());
            updateDeviceAndStatus(childDevice, childBind, child, online,
                    online == 1 ? "ble_connected" : "ble_disconnected", null, json, false, reportTime);
        }
    }

    private void updateTopology(UplinkEventContext context,
                                DeviceResolution resolution,
                                Integer onlineStatus,
                                Integer directConnectStatus,
                                Integer signalStrength,
                                String json,
                                LocalDateTime reportTime) {
        if (resolution.topology == null) {
            return;
        }
        String broadcastHex = textFromPayload(context.getPayload(), "broadcastHex");
        topologyMapper.updateRuntimeStatus(resolution.topology.getId(), onlineStatus, directConnectStatus,
                signalStrength, broadcastHex, context.getLogTypeHex() + "/" + context.getLogSubTypeHex(),
                context.getEventName(), json, reportTime);
    }

    private void updateDeviceAndStatus(DeviceDO device,
                                       RoomDeviceBindDO bind,
                                       SelfIotGatewayTopologyDO topology,
                                       Integer onlineStatus,
                                       String workStatus,
                                       Integer power,
                                       String json,
                                       boolean property,
                                       LocalDateTime reportTime) {
        if (device == null) return;
        LocalDateTime effectiveReportTime = reportTime == null ? LocalDateTime.now() : reportTime;
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        boolean applied;
        if (status == null) {
            status = buildNewStatus(device, bind, topology, onlineStatus, workStatus, power, json, property, effectiveReportTime);
            try {
                statusMapper.insert(status);
                applied = true;
            } catch (DuplicateKeyException ex) {
                status = statusMapper.selectByDeviceId(device.getId());
                applied = status != null && updateExistingStatus(status, device, bind, topology, onlineStatus,
                        workStatus, power, json, property, effectiveReportTime) > 0;
            }
        } else {
            applied = updateExistingStatus(status, device, bind, topology, onlineStatus,
                    workStatus, power, json, property, effectiveReportTime) > 0;
        }
        if (!applied) {
            log.debug("[LKL网关MQTT上行][旧事件不覆盖新状态][deviceId={}, reportTime={}]", device.getId(), effectiveReportTime);
            return;
        }

        // h_device 没有事件版本字段，因此只有 status CAS 成功后才同步展示字段。
        deviceMapper.update(null, new LambdaUpdateWrapper<DeviceDO>()
                .set(onlineStatus != null, DeviceDO::getOnlineStatus, onlineStatus)
                .set(power != null, DeviceDO::getPower, power)
                .set(DeviceDO::getUpdater, "mqtt")
                .set(DeviceDO::getUpdateTime, LocalDateTime.now())
                .eq(DeviceDO::getId, device.getId())
                .eq(DeviceDO::getDeleted, false));

        if (power != null && bind != null && bind.getStoreId() != null) {
            try {
                roomMapper.updateRoomPowerByStoreIdAndDeviceId(bind.getStoreId(), String.valueOf(power), device.getDeviceMac());
            } catch (Exception ex) {
                log.warn("[LKL网关MQTT上行][同步房间电量失败][storeId={}, mac={}, power={}]",
                        bind.getStoreId(), device.getDeviceMac(), power, ex);
            }
        }
    }

    private SelfIotDeviceStatusDO buildNewStatus(DeviceDO device, RoomDeviceBindDO bind,
                                                  SelfIotGatewayTopologyDO topology, Integer onlineStatus,
                                                  String workStatus, Integer power, String json, boolean property,
                                                  LocalDateTime reportTime) {
        SelfIotDeviceStatusDO status = new SelfIotDeviceStatusDO();
        status.setDeviceId(device.getId());
        status.setDeviceMac(device.getDeviceMac());
        status.setDeleted(false);
        fillStatusRelation(status, bind, topology);
        if (onlineStatus != null) status.setOnlineStatus(onlineStatus);
        if (workStatus != null) status.setWorkStatus(workStatus);
        if (power != null) status.setPower(power);
        status.setFirmwareVersion(device.getFirmwareVersion());
        status.setHardwareVersion(device.getHardwareVersion());
        status.setProtocolVersion(device.getProtocolVersion());
        if (property) status.setLastPropertyJson(json); else status.setLastEventJson(json);
        status.setLastReportTime(reportTime);
        status.setLastSeenTime(LocalDateTime.now());
        return status;
    }

    private int updateExistingStatus(SelfIotDeviceStatusDO status, DeviceDO device, RoomDeviceBindDO bind,
                                     SelfIotGatewayTopologyDO topology, Integer onlineStatus, String workStatus,
                                     Integer power, String json, boolean property, LocalDateTime reportTime) {
        LambdaUpdateWrapper<SelfIotDeviceStatusDO> wrapper = new LambdaUpdateWrapper<SelfIotDeviceStatusDO>()
                .set(onlineStatus != null, SelfIotDeviceStatusDO::getOnlineStatus, onlineStatus)
                .set(workStatus != null, SelfIotDeviceStatusDO::getWorkStatus, workStatus)
                .set(power != null, SelfIotDeviceStatusDO::getPower, power)
                .set(StrUtil.isNotBlank(device.getFirmwareVersion()), SelfIotDeviceStatusDO::getFirmwareVersion, device.getFirmwareVersion())
                .set(StrUtil.isNotBlank(device.getHardwareVersion()), SelfIotDeviceStatusDO::getHardwareVersion, device.getHardwareVersion())
                .set(StrUtil.isNotBlank(device.getProtocolVersion()), SelfIotDeviceStatusDO::getProtocolVersion, device.getProtocolVersion())
                .set(property, SelfIotDeviceStatusDO::getLastPropertyJson, json)
                .set(!property, SelfIotDeviceStatusDO::getLastEventJson, json)
                .set(SelfIotDeviceStatusDO::getLastReportTime, reportTime)
                .set(SelfIotDeviceStatusDO::getLastSeenTime, LocalDateTime.now())
                .eq(SelfIotDeviceStatusDO::getId, status.getId())
                .eq(SelfIotDeviceStatusDO::getDeleted, false)
                .and(w -> w.isNull(SelfIotDeviceStatusDO::getLastReportTime)
                        .or().le(SelfIotDeviceStatusDO::getLastReportTime, reportTime));
        if (bind != null) {
            wrapper.set(SelfIotDeviceStatusDO::getStoreId, bind.getStoreId())
                    .set(SelfIotDeviceStatusDO::getRoomId, bind.getRoomId())
                    .set(SelfIotDeviceStatusDO::getBindId, bind.getId())
                    .set(SelfIotDeviceStatusDO::getGatewayDeviceId, bind.getGatewayDeviceId())
                    .set(SelfIotDeviceStatusDO::getGatewayMac, bind.getGatewayMac());
        } else if (topology != null) {
            wrapper.set(SelfIotDeviceStatusDO::getStoreId, topology.getStoreId())
                    .set(SelfIotDeviceStatusDO::getRoomId, topology.getRoomId())
                    .set(SelfIotDeviceStatusDO::getBindId, topology.getChildBindId())
                    .set(SelfIotDeviceStatusDO::getGatewayDeviceId, topology.getGatewayDeviceId())
                    .set(SelfIotDeviceStatusDO::getGatewayMac, topology.getGatewayMac());
        }
        return statusMapper.update(null, wrapper);
    }

    private void fillStatusRelation(SelfIotDeviceStatusDO status, RoomDeviceBindDO bind, SelfIotGatewayTopologyDO topology) {
        if (bind != null) {
            status.setStoreId(bind.getStoreId());
            status.setRoomId(bind.getRoomId());
            status.setBindId(bind.getId());
            status.setGatewayDeviceId(bind.getGatewayDeviceId());
            status.setGatewayMac(bind.getGatewayMac());
        } else if (topology != null) {
            status.setStoreId(topology.getStoreId());
            status.setRoomId(topology.getRoomId());
            status.setBindId(topology.getChildBindId());
            status.setGatewayDeviceId(topology.getGatewayDeviceId());
            status.setGatewayMac(topology.getGatewayMac());
        }
    }

    private DeviceResolution resolveDevice(UplinkEventContext context) {
        DeviceResolution result = new DeviceResolution();
        result.gatewayDevice = deviceMapper.selectByDeviceMac(context.getGatewayMac());
        // BLE子设备上行在命中真实拓扑时不需要网关房间绑定查询，降低B0热路径SQL次数。
        // 网关本身事件仍在下面按原逻辑查询gatewayBind，不改变认证或房间归属。

        String childMac = resolveChildMac(context);
        if (childMac != null && !Objects.equals(childMac, context.getGatewayMac())) {
            result.topology = topologyMapper.selectActiveByGatewayChildMac(context.getGatewayMac(), childMac);
            if (result.topology != null) {
                result.device = deviceMapper.selectById(result.topology.getChildDeviceId());
                result.bind = roomDeviceBindMapper.selectActiveByDeviceId(result.topology.getChildDeviceId());
                result.deviceMac = result.topology.getChildMac();
                result.storeId = result.topology.getStoreId();
                result.roomId = result.topology.getRoomId();
                result.bindId = result.topology.getChildBindId();
                return result;
            }
            result.device = deviceMapper.selectByDeviceMac(childMac);
            result.bind = roomDeviceBindMapper.selectActiveByDeviceMac(childMac);
            result.deviceMac = childMac;
            fillRoom(result, result.bind);
            return result;
        }

        result.gatewayBind = roomDeviceBindMapper.selectActiveByDeviceMac(context.getGatewayMac());
        result.device = result.gatewayDevice;
        result.bind = result.gatewayBind;
        result.deviceMac = context.getGatewayMac();
        fillRoom(result, result.gatewayBind);
        return result;
    }

    private void fillRoom(DeviceResolution result, RoomDeviceBindDO bind) {
        if (bind == null) {
            return;
        }
        result.storeId = bind.getStoreId();
        result.roomId = bind.getRoomId();
        result.bindId = bind.getId();
    }

    private String resolveChildMac(UplinkEventContext context) {
        Map<String, Object> payload = context.getPayload();
        if (payload == null || payload.isEmpty()) {
            return null;
        }
        return normalizeMac(firstNonBlank(
                textFromPayload(payload, "childMac"),
                textFromPayload(payload, "lockMac"),
                textFromPayload(payload, "targetMac"),
                textFromPayload(payload, "deviceMac")));
    }

    private String resolveProjectionMethod(UplinkEventContext context) {
        if (context.getLogType() != null && context.getLogType() == 0xC1) return "thing.property.post";
        if (context.getLogType() != null && context.getLogType() == 0xC5) return "thing.state.update";
        return "thing.event.post";
    }

    private String resolveEventType(UplinkEventContext context) {
        if (context.getLogType() == null) return "event";
        switch (context.getLogType()) {
            case 0xC1: return "heartbeat";
            case 0xC2: return "ack";
            case 0xC3: return "config";
            case 0xC4: return "ble_lock";
            case 0xC5: return "ble_status";
            case 0xCF: return "batch";
            default: return "event";
        }
    }

    private LocalDateTime resolveReportTime(UplinkEventContext context) {
        LocalDateTime receiveTime = context.getReportTime() == null
                ? LocalDateTime.now(ZoneId.of("Asia/Shanghai")) : context.getReportTime();
        if (context.getUtcSeconds() == null) {
            return receiveTime;
        }
        try {
            LocalDateTime deviceTime = LocalDateTime.ofInstant(
                    Instant.ofEpochSecond(context.getUtcSeconds()), ZoneId.of("Asia/Shanghai"));
            long driftSeconds = Math.abs(Duration.between(receiveTime, deviceTime).getSeconds());
            if (driftSeconds > 300) {
                String warning = "设备UTC与服务端接收时间偏差超过5分钟，状态排序改用服务端时间，driftSeconds=" + driftSeconds;
                if (!context.getWarnings().contains(warning)) context.getWarnings().add(warning);
                return receiveTime;
            }
            return deviceTime;
        } catch (Exception ex) {
            String warning = "设备UTC解析失败，状态排序改用服务端时间";
            if (!context.getWarnings().contains(warning)) context.getWarnings().add(warning);
            return receiveTime;
        }
    }

    private Integer numberFromPayload(Map<String, Object> payload, String key) {
        if (payload == null || key == null) return null;
        Object value = payload.get(key);
        if (value instanceof Number) return ((Number) value).intValue();
        if (value == null) return null;
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception ignored) {
            return null;
        }
    }

    private String textFromPayload(Map<String, Object> payload, String key) {
        if (payload == null || key == null) return null;
        Object value = payload.get(key);
        if (value == null) return null;
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    private String firstNonBlank(String... values) {
        if (values == null) return null;
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private String normalizeMac(String mac) {
        if (mac == null) return null;
        String value = mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
        return value.isEmpty() ? null : value;
    }

    private static class DeviceResolution {
        private DeviceDO gatewayDevice;
        private RoomDeviceBindDO gatewayBind;
        private DeviceDO device;
        private RoomDeviceBindDO bind;
        private SelfIotGatewayTopologyDO topology;
        private String deviceMac;
        private Long storeId;
        private Long roomId;
        private Long bindId;
    }
}
