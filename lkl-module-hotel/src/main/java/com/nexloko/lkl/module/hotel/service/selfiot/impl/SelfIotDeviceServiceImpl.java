package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.iot.core.LklMqttTopicBuilder;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrame;
import com.nexloko.lkl.framework.iot.core.protocol.LklGatewayMqttFrameCodec;
import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicebindrecord.DeviceBindRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.devicemodel.DeviceModelDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.version.VersionDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.*;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicebindrecord.DeviceBindRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.devicemodel.DeviceModelMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.version.VersionMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.*;
import com.nexloko.lkl.module.hotel.service.iot.command.CommandAckPolicyResolver;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayCommandService;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandRequest;
import com.nexloko.lkl.module.hotel.service.iot.command.GatewayDynamicCommandResult;
import com.nexloko.lkl.module.hotel.service.iot.mqtt.LklGatewayUplinkContentParser;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotDeviceService;
import com.nexloko.lkl.module.hotel.service.selfiot.SelfIotGatewayTopologyService;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.LklGatewayBleProtocol;
import com.nexloko.lkl.module.hotel.service.selfiot.protocol.GatewayFirmwareVersionCodec;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.env.Environment;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 自有IoT设备服务。
 *
 * 关键原则：
 * 1. h_device 是设备主数据，MAC 全局唯一；
 * 2. h_device_model 是型号白名单，绑定时必须按 deviceType + protocolVersion + hardwareVersion 命中；
 * 3. h_room_device_bind 是当前有效绑定关系，同房间同角色槽位只允许一个；
 * 4. 网关是一类设备，也是父设备；多把门锁通过 positionNo/F004 槽位挂到同一网关；
 * 5. 外部系统同步来的绑定不覆盖、不重复同步；本系统只处理本系统创建的绑定和控制。
 */
@Slf4j
@Service
@Validated
public class SelfIotDeviceServiceImpl implements SelfIotDeviceService {

    private static final int DEVICE_TYPE_LOCK = 1;
    private static final int DEVICE_TYPE_DRY_CONTACT = 2;
    private static final int DEVICE_TYPE_LOCK_MODULE = 3;
    private static final int DEVICE_TYPE_POWER_SWITCH = 4;
    private static final int DEVICE_TYPE_BLE_485 = 5;
    private static final int DEVICE_TYPE_CARD_READER = 6;
    private static final int DEVICE_TYPE_GATEWAY = 7;
    private static final int DEVICE_TYPE_ELEVATOR = 8;
    private static final int DEVICE_TYPE_ACCESS_CONTROL = 9;

    private static final int BIND_SOURCE_SELF = 1;
    private static final int MAX_GATEWAY_DIRECT_LOCKS = LklGatewayBleProtocol.MAX_F004_DIRECT_LOCK_SLOTS;
    private static final String CHANNEL_SELF_GATEWAY = "SELF_GATEWAY";

    @Resource private DeviceMapper deviceMapper;
    @Resource private DeviceModelMapper deviceModelMapper;
    @Resource private RoomMapper roomMapper;
    @Resource private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource private DeviceBindRecordMapper deviceBindRecordMapper;
    @Resource private UserStoreService userStoreService;
    @Resource private SelfIotDeviceStatusMapper statusMapper;
    @Resource private SelfIotDeviceEventMapper eventMapper;
    @Resource private SelfIotCommandMapper commandMapper;
    @Resource private SelfIotGatewayTopologyMapper topologyMapper;
    @Resource private SelfIotDeviceConfigMapper selfIotDeviceConfigMapper;
    @Resource private VersionMapper versionMapper;
    @Resource private SelfIotOtaTaskMapper otaTaskMapper;
    @Resource private SelfIotOtaManager otaManager;
    @Resource private SelfIotOtaDirectService otaDirectService;
    @Resource private GatewayCommandService gatewayCommandService;
    @Resource private SelfIotGatewayTopologyService topologyService;
    @Resource private SelfIotGatewayDispatchProperties gatewayDispatchProperties;
    @Resource private Environment environment;

    /**
     * 查询房间设备列表。
     *
     * 展示顺序由 RoomDeviceBindMapper 保证：网关/主设备排在最前面，
     * 子设备跟在网关下面，前端不需要再猜哪个设备是主设备。
     */
    @Override
    public List<SelfIotRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId) {
        requireStorePermission(storeId);
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
        List<SelfIotRoomDeviceRespVO> list = new ArrayList<>();
        for (RoomDeviceBindDO bind : binds) {
            list.add(buildRoomDeviceResp(bind, statusMapper.selectByDeviceId(bind.getDeviceId())));
        }
        return list;
    }


    /**
     * 查询后台已经真实消费并落库的 MQTT 0x51 上行事件。
     *
     * <p>storeId 兼容保留但不再要求前端选择。传入 storeId 时按指定门店校验权限；
     * 未传时先按 gatewayMac 精确查询，再逐条按当前账号门店权限过滤，避免联调页暴露门店选择。
     * limit 限制 1~200；无 storeId 时最多预取 5 倍（上限 1000）用于权限过滤。</p>
     */
    @Override
    public List<SelfIotMqttEventRespVO> listRecentMqttEvents(
            Long storeId, String gatewayMac, Long logId, Long afterId, Integer limit) {
        return listRecentMqttEventsInternal(storeId, gatewayMac, logId, afterId, limit, false);
    }

    @Override
    public List<SelfIotMqttEventRespVO> listRecentMqttEventsForDebug(
            String gatewayMac, Long logId, Long afterId, Integer limit) {
        return listRecentMqttEventsInternal(null, gatewayMac, logId, afterId, limit, true);
    }

    @Override
    public List<SelfIotMqttEventRespVO> listRecentMqttReportsForDebug(
            String gatewayMac, Long afterId, Integer limit) {
        String mac = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(mac)) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }

        int safeLimit = limit == null ? 50 : Math.max(1, Math.min(limit, 200));
        // 主动上报列表首先在 SQL 层排除“已经明确匹配到下行命令”的事件，避免每次轮询先捞
        // 500~1000 条命令回复再在 Java 中丢弃。剩余候选仍会通过 buildMqttEventResp 做一次
        // commandId/logId 关联校验，因此不会把“未写 matchedCommandNo 但实际属于命令终态”的事件误当上报。
        // 候选窗口保留 3 倍用于兼容历史数据，但硬上限收紧到 300。
        int candidateLimit = Math.min(300, Math.max(safeLimit * 3, safeLimit));
        LambdaQueryWrapper<SelfIotDeviceEventDO> reportQuery = new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getGatewayMac, mac)
                .gt(afterId != null, SelfIotDeviceEventDO::getId, afterId)
                .eq(SelfIotDeviceEventDO::getDeleted, false)
                .and(wrapper -> wrapper
                        .and(report -> report
                                .and(ack -> ack.isNull(SelfIotDeviceEventDO::getCommandAckMatched)
                                        .or().eq(SelfIotDeviceEventDO::getCommandAckMatched, false))
                                .and(no -> no.isNull(SelfIotDeviceEventDO::getMatchedCommandNo)
                                        .or().eq(SelfIotDeviceEventDO::getMatchedCommandNo, "")))
                        // 历史C4曾被写入matchedCommandNo也要保留在MAC日志流，不再误认为唯一回复。
                        .or(ble -> ble.eq(SelfIotDeviceEventDO::getLogType, "C4")
                                .eq(SelfIotDeviceEventDO::getLogSubType, "01")))
                .orderByDesc(SelfIotDeviceEventDO::getId)
                .last("LIMIT " + candidateLimit);
        List<SelfIotDeviceEventDO> events = eventMapper.selectList(reportQuery);

        if (events.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> eventLogIds = new HashSet<>();
        Set<String> matchedCommandNos = new LinkedHashSet<>();
        for (SelfIotDeviceEventDO event : events) {
            if (event.getLogId() != null) {
                eventLogIds.add(event.getLogId());
            }
            if (StrUtil.isNotBlank(event.getMatchedCommandNo())) {
                matchedCommandNos.add(event.getMatchedCommandNo().trim());
            }
        }

        Map<Long, SelfIotCommandDO> relatedCommands = eventLogIds.isEmpty()
                ? Collections.emptyMap()
                : loadDebugCommandMap(mac, eventLogIds);
        Map<String, SelfIotCommandDO> relatedCommandsByNo = matchedCommandNos.isEmpty()
                ? Collections.emptyMap()
                : loadDebugCommandNoMap(mac, matchedCommandNos);

        List<SelfIotMqttEventRespVO> reports = new ArrayList<>(safeLimit);
        for (SelfIotDeviceEventDO event : events) {
            SelfIotMqttEventRespVO vo = buildMqttEventResp(
                    event, true, relatedCommands, relatedCommandsByNo);
            if (!"DEVICE_REPORT".equals(vo.getSourceType())) {
                continue;
            }
            reports.add(vo);
            if (reports.size() >= safeLimit) {
                break;
            }
        }
        return reports;
    }

    @Override
    public List<SelfIotMqttEventRespVO> listMqttRepliesForDebug(
            String gatewayMac, List<Long> commandIds, Integer limit) {
        String mac = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(mac)) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }
        if (commandIds == null || commandIds.isEmpty()) {
            return Collections.emptyList();
        }

        // 去空、去重并限制数量，避免调试接口被超大 IN 查询拖垮。
        List<Long> ids = commandIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .limit(100)
                .collect(Collectors.toList());
        if (ids.isEmpty()) return Collections.emptyList();

        // 关键修复：F0/04 最终 C5/01、C5/02 的 event.log_id 可能不是原下行 commandId。
        // CommandAckMatcher 已经通过语义匹配把真实归属写入 matched_command_no，
        // 因此“精确补偿查询”必须同时按 log_id 和 matched_command_no 查询，不能只查 log_id。
        Map<Long, SelfIotCommandDO> commandsByProtocolId = loadDebugCommandMap(mac, ids);
        Set<String> commandNos = commandsByProtocolId.values().stream()
                .map(SelfIotCommandDO::getCommandNo)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        int safeLimit = limit == null ? 200 : Math.max(1, Math.min(limit, 500));
        LambdaQueryWrapper<SelfIotDeviceEventDO> query = new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(SelfIotDeviceEventDO::getGatewayMac, mac)
                .eq(SelfIotDeviceEventDO::getDeleted, false);
        query.and(wrapper -> {
            wrapper.in(SelfIotDeviceEventDO::getLogId, ids);
            if (!commandNos.isEmpty()) {
                wrapper.or().in(SelfIotDeviceEventDO::getMatchedCommandNo, commandNos);
            }
        });
        List<SelfIotDeviceEventDO> events = eventMapper.selectList(query
                .orderByDesc(SelfIotDeviceEventDO::getId)
                .last("LIMIT " + safeLimit));

        // 再按事件上的 matchedCommandNo 批量加载一次，兼容：
        // 1) commandId 精确命令查询刚好未返回完整字段；
        // 2) 异步 C5 只保留 matchedCommandNo，logId 与 commandId 完全不同。
        Set<String> matchedCommandNos = events.stream()
                .map(SelfIotDeviceEventDO::getMatchedCommandNo)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, SelfIotCommandDO> commandsByCommandNo = loadDebugCommandNoMap(mac, matchedCommandNos);
        for (SelfIotCommandDO command : commandsByProtocolId.values()) {
            if (command != null && StrUtil.isNotBlank(command.getCommandNo())) {
                commandsByCommandNo.putIfAbsent(command.getCommandNo(), command);
            }
        }

        List<SelfIotMqttEventRespVO> result = new ArrayList<>(events.size());
        for (SelfIotDeviceEventDO event : events) {
            SelfIotMqttEventRespVO vo = buildMqttEventResp(
                    event, true, commandsByProtocolId, commandsByCommandNo);

            // /events/replies 的契约必须严格：这里只允许“当前 commandIds 的真实命令回复”。
            // 即使某条主动上报碰巧复用了同一个 logId，也不能因为 SQL 候选命中就混进当前指令回复区。
            Long relatedCommandId = vo.getMatchedProtocolCommandId();
            if (relatedCommandId == null && vo.getLogId() != null && ids.contains(vo.getLogId())) {
                relatedCommandId = vo.getLogId();
            }
            if (!"COMMAND_RESPONSE".equals(vo.getSourceType())
                    || relatedCommandId == null
                    || !ids.contains(relatedCommandId)) {
                continue;
            }
            result.add(vo);
        }
        return result;
    }

    private List<SelfIotMqttEventRespVO> listRecentMqttEventsInternal(
            Long storeId, String gatewayMac, Long logId, Long afterId, Integer limit, boolean debugQuery) {
        if (!debugQuery && storeId != null) {
            requireStorePermission(storeId);
        }
        String mac = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(mac)) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }
        int safeLimit = limit == null ? 50 : Math.max(1, Math.min(limit, 200));
        int queryLimit = (!debugQuery && storeId == null) ? Math.min(1000, safeLimit * 5) : safeLimit;
        List<SelfIotDeviceEventDO> events = eventMapper.selectList(new LambdaQueryWrapper<SelfIotDeviceEventDO>()
                .eq(!debugQuery && storeId != null, SelfIotDeviceEventDO::getStoreId, storeId)
                .eq(SelfIotDeviceEventDO::getGatewayMac, mac)
                .eq(logId != null, SelfIotDeviceEventDO::getLogId, logId)
                .gt(afterId != null, SelfIotDeviceEventDO::getId, afterId)
                .eq(SelfIotDeviceEventDO::getDeleted, false)
                .orderByDesc(SelfIotDeviceEventDO::getId)
                .last("LIMIT " + queryLimit));
        Map<Long, SelfIotCommandDO> relatedDebugCommands = Collections.emptyMap();
        Map<String, SelfIotCommandDO> relatedDebugCommandsByNo = Collections.emptyMap();
        if (debugQuery && !events.isEmpty()) {
            Set<Long> eventLogIds = new HashSet<>();
            Set<String> matchedCommandNos = new LinkedHashSet<>();
            for (SelfIotDeviceEventDO event : events) {
                if (event.getLogId() != null) eventLogIds.add(event.getLogId());
                if (StrUtil.isNotBlank(event.getMatchedCommandNo())) {
                    matchedCommandNos.add(event.getMatchedCommandNo().trim());
                }
            }
            if (!eventLogIds.isEmpty()) {
                relatedDebugCommands = loadDebugCommandMap(mac, eventLogIds);
            }
            if (!matchedCommandNos.isEmpty()) {
                relatedDebugCommandsByNo = loadDebugCommandNoMap(mac, matchedCommandNos);
            }
        }

        List<SelfIotMqttEventRespVO> result = new ArrayList<>(Math.min(events.size(), safeLimit));
        for (SelfIotDeviceEventDO event : events) {
            if (!debugQuery && storeId == null && !hasStorePermission(event.getStoreId())) {
                continue;
            }
            SelfIotMqttEventRespVO vo = buildMqttEventResp(
                    event, debugQuery, relatedDebugCommands, relatedDebugCommandsByNo);
            result.add(vo);
            if (result.size() >= safeLimit) {
                break;
            }
        }
        return result;
    }

    private Map<Long, SelfIotCommandDO> loadDebugCommandMap(String gatewayMac, Collection<Long> protocolCommandIds) {
        if (protocolCommandIds == null || protocolCommandIds.isEmpty()) return Collections.emptyMap();
        Map<Long, SelfIotCommandDO> result = new HashMap<>();
        for (SelfIotCommandDO command : commandMapper.selectByGatewayMacAndProtocolCommandIds(gatewayMac, protocolCommandIds)) {
            if (command == null || command.getProtocolCommandId() == null) continue;
            SelfIotCommandDO existing = result.get(command.getProtocolCommandId());
            if (existing == null || (command.getId() != null && (existing.getId() == null || command.getId() > existing.getId()))) {
                result.put(command.getProtocolCommandId(), command);
            }
        }
        return result;
    }

    private Map<String, SelfIotCommandDO> loadDebugCommandNoMap(
            String gatewayMac, Collection<String> commandNos) {
        if (commandNos == null || commandNos.isEmpty()) return new HashMap<>();
        Map<String, SelfIotCommandDO> result = new HashMap<>();
        for (SelfIotCommandDO command : commandMapper.selectByGatewayMacAndCommandNos(gatewayMac, commandNos)) {
            if (command == null || StrUtil.isBlank(command.getCommandNo())) continue;
            String commandNo = command.getCommandNo().trim();
            SelfIotCommandDO existing = result.get(commandNo);
            if (existing == null || (command.getId() != null && (existing.getId() == null || command.getId() > existing.getId()))) {
                result.put(commandNo, command);
            }
        }
        return result;
    }

    private SelfIotMqttEventRespVO buildMqttEventResp(
            SelfIotDeviceEventDO event,
            boolean debugQuery,
            Map<Long, SelfIotCommandDO> relatedDebugCommands,
            Map<String, SelfIotCommandDO> relatedDebugCommandsByNo) {
        SelfIotMqttEventRespVO vo = new SelfIotMqttEventRespVO();
        vo.setId(event.getId());
        vo.setDeviceId(event.getDeviceId());
        vo.setDeviceMac(event.getDeviceMac());
        vo.setStoreId(event.getStoreId());
        vo.setRoomId(event.getRoomId());
        vo.setBindId(event.getBindId());
        vo.setGatewayMac(event.getGatewayMac());
        vo.setProductKey(event.getProductKey());
        vo.setTopic(event.getTopic());
        vo.setEventType(event.getEventType());
        // 兼容修复之前落库的历史C2/04：数据库event_name可能仍是“准备成功”，
        // 但上传日志协议第1页已明确C2/04代表“升级成功”。不批量覆盖历史原始日志。
        vo.setEventName("C2".equalsIgnoreCase(event.getLogType())
                && "04".equalsIgnoreCase(event.getLogSubType())
                ? "升级事件-升级成功" : event.getEventName());
        vo.setEventCode(event.getEventCode());
        vo.setEventCategory(event.getEventCategory());
        vo.setLogId(event.getLogId());
        vo.setLogIdHex(event.getLogIdHex());
        vo.setLogType(event.getLogType());
        vo.setLogSubType(event.getLogSubType());

        // 兼容历史/并发首副本：协议原始字段优先读独立列；独立列为空时再从 payload_json
        // 的持久化视图补回。这样详情弹窗不会因为某个旧副本先占唯一键而只剩“(空)”。
        Map<String, Object> persisted = safeParseMap(event.getPayloadJson());
        vo.setContentHex(firstUsableProtocolHex(event.getContentHex(), persisted == null ? null : persisted.get("contentHex")));
        vo.setRawPayloadHex(firstUsableProtocolHex(event.getRawPayloadHex(), persisted == null ? null : persisted.get("rawPayloadHex")));

        SelfIotCommandDO relatedCommand = null;
        if (debugQuery) {
            // 一一对应优先级：matchedCommandNo 是 ACK 匹配器写入的权威业务关联；
            // 只有没有 matchedCommandNo 时，才退回普通协议的 commandId == logId 关联。
            if (StrUtil.isNotBlank(event.getMatchedCommandNo()) && relatedDebugCommandsByNo != null) {
                relatedCommand = relatedDebugCommandsByNo.get(event.getMatchedCommandNo().trim());
            }
            if (relatedCommand == null && StrUtil.isBlank(event.getMatchedCommandNo())
                    && event.getLogId() != null && relatedDebugCommands != null) {
                relatedCommand = relatedDebugCommands.get(event.getLogId());
            }
        }
        // 查询层不能仅凭相同logId把心跳/别的指令/别的门锁归入本条下发。
        // 持久化matchedCommandNo必须指向实际命令；无持久化证据时再要求服务器接收时间窗。
        boolean verifiedDebugRelation = false;
        if (debugQuery && relatedCommand != null) {
            MqttCommandFrameView signature = resolveMqttCommandFrame(
                    relatedCommand, safeParseMap(relatedCommand.getPayloadJson()));
            boolean durableRelation = StrUtil.isNotBlank(event.getMatchedCommandNo())
                    && Objects.equals(event.getMatchedCommandNo().trim(), relatedCommand.getCommandNo());
            boolean sameTransportId = Objects.equals(event.getLogId(), relatedCommand.getProtocolCommandId())
                    && MqttDebugReplyGuard.inWindow(relatedCommand.getSendTime(), event.getReceiveTime(), relatedCommand.getExpireTime());
            verifiedDebugRelation = MqttDebugReplyGuard.matches(signature.cmdType, signature.cmdSubType,
                    signature.contentHex, event.getLogType(), event.getLogSubType(), vo.getContentHex())
                    && (durableRelation || sameTransportId);
            if (!verifiedDebugRelation) {
                relatedCommand = null;
            } else {
                // F1/01~08 的上传日志协议没有定义唯一 C2 子类。若某个固件借用现有 C2 子类回显命令，
                // 调试视图按“完整命令回显 + 本次 commandId”识别，但不能沿用该 C2 子类原有业务名称
                // （例如 C2/07 的 OTA 失败名称），否则会误导联调人员。
                int debugSub = Integer.parseInt(signature.cmdSubType, 16);
                if ("F1".equalsIgnoreCase(signature.cmdType) && debugSub >= 0x01 && debugSub <= 0x08) {
                    vo.setEventName(String.format(Locale.ROOT, "F1/%02X 指令执行日志", debugSub));
                } else if ("F3".equalsIgnoreCase(signature.cmdType) && debugSub == 0x02) {
                    vo.setEventName("F3/02 完整命令回显（仅证明设备上报，非MESH执行成功）");
                }
            }
        }
        boolean inferredTerminalAck = verifiedDebugRelation && isSameTerminalDebugAck(relatedCommand, event);
        boolean effectiveAckMatched = (Boolean.TRUE.equals(event.getCommandAckMatched()) && (!debugQuery || verifiedDebugRelation)) || inferredTerminalAck;
        String effectiveCommandNo = (!debugQuery || verifiedDebugRelation) && StrUtil.isNotBlank(event.getMatchedCommandNo())
                ? event.getMatchedCommandNo()
                : inferredTerminalAck && relatedCommand != null ? relatedCommand.getCommandNo() : null;
        vo.setCommandAckMatched(effectiveAckMatched);
        vo.setMatchedCommandNo(effectiveCommandNo);
        vo.setAckMatchedByCommandState(inferredTerminalAck && !Boolean.TRUE.equals(event.getCommandAckMatched()));

        if (relatedCommand != null) {
            vo.setMatchedProtocolCommandId(relatedCommand.getProtocolCommandId());
            vo.setMatchedCommandStatus(relatedCommand.getStatus());
            vo.setMatchedCommandResultCode(relatedCommand.getResultCode());
            vo.setMatchedCommandResultMsg(relatedCommand.getResultMsg());
            vo.setMatchedCommandSendTime(relatedCommand.getSendTime());
            vo.setMatchedCommandAckTime(relatedCommand.getAckTime());
        }

        boolean transportCommandMatched = debugQuery
                && verifiedDebugRelation && relatedCommand != null
                && MqttDebugEventSourcePolicy.isDebugRelatedCommandStatus(relatedCommand.getStatus());
        boolean commandResponse = MqttDebugEventSourcePolicy.isCommandResponse(
                effectiveAckMatched, effectiveCommandNo, transportCommandMatched);
        vo.setSourceType(commandResponse ? "COMMAND_RESPONSE" : "DEVICE_REPORT");
        String sourceName;
        if (!commandResponse) {
            sourceName = "网关主动上报";
        } else if (Boolean.TRUE.equals(event.getCommandAckMatched())) {
            sourceName = "下发响应（ACK已匹配）";
        } else if (inferredTerminalAck) {
            sourceName = "下发响应（命令终态补偿关联）";
        } else if (StrUtil.isNotBlank(event.getMatchedCommandNo())) {
            sourceName = "下发响应（commandNo已匹配）";
        } else {
            sourceName = "下发响应（指令ID、类型、内容及接收时间已核对）";
        }
        vo.setSourceName(sourceName);
        String responsePayloadJson = event.getPayloadJson();
        if (debugQuery) {
            enrichDebugF0ConfigurationChain(vo, event, persisted);
            recoverDebugC301ProtocolPayload(vo, event, persisted);
            enrichDebugF0Reply(vo, event, persisted, relatedCommand);
            // 只改 debug API 的响应视图，不回写 h_self_iot_device_event.payload_json。
            // 这样详情 JSON 中 decoded.configuration.decodedValue/wifiPassword 也能直接看到真实值，
            // 而普通业务状态、数据库持久化和服务端安全日志仍可继续保持脱敏。
            responsePayloadJson = buildDebugF0PayloadJson(responsePayloadJson, vo);
        }
        vo.setPayloadJson(responsePayloadJson);
        vo.setReportTime(event.getReportTime());
        vo.setReceiveTime(event.getReceiveTime());
        return vo;
    }

    /**
     * C3/01 “上传全部F0配置”直接展开成有序数组，供调试台逐条展示。
     *
     * <p>优先读取入库时的 decoded.configurations；历史数据如果 payload_json 缺少该数组，
     * 但 content_hex 仍存在，则仅在读侧重新按 C3/01 解析一次。不会回写事件表，也不会伪造
     * 设备没有上报的配置项。</p>
     */
    @SuppressWarnings("unchecked")
    private void enrichDebugF0ConfigurationChain(SelfIotMqttEventRespVO vo,
                                                  SelfIotDeviceEventDO event,
                                                  Map<String, Object> persisted) {
        if (vo == null || event == null
                || !"C3".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogType(), ""))
                || !"01".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogSubType(), ""))) {
            return;
        }

        List<Map<String, Object>> configurations = new ArrayList<>();
        if (persisted != null) {
            Object decodedObj = persisted.get("decoded");
            if (decodedObj instanceof Map) {
                Object configurationsObj = ((Map<String, Object>) decodedObj).get("configurations");
                if (configurationsObj instanceof List) {
                    for (Object item : (List<?>) configurationsObj) {
                        if (item instanceof Map) {
                            configurations.add(new LinkedHashMap<>((Map<String, Object>) item));
                        }
                    }
                }
            }
        }

        if (configurations.isEmpty()) {
            String contentHex = firstUsableProtocolHex(
                    event.getContentHex(), persisted == null ? null : persisted.get("contentHex"));
            if (StrUtil.isNotBlank(contentHex)) {
                try {
                    LklGatewayUplinkContentParser.DecodedContent decoded = LklGatewayUplinkContentParser.parse(
                            0xC3, 0x01, LklHexUtils.fromHex(contentHex));
                    Object reparsed = decoded.getFields().get("configurations");
                    if (reparsed instanceof List) {
                        for (Object item : (List<?>) reparsed) {
                            if (item instanceof Map) {
                                configurations.add(new LinkedHashMap<>((Map<String, Object>) item));
                            }
                        }
                    }
                } catch (Exception ignore) {
                    // 调试读侧兜底失败不影响原事件返回；详情仍可查看原始0x51。
                }
            }
        }

        vo.setF0ConfigurationCount(configurations.size());
        vo.setF0Configurations(configurations);
    }


    /**
     * C3/01 调试视图兜底恢复完整协议 HEX。
     *
     * <p>历史版本/并发首副本可能已经保存 decoded.configurations，却没有保存 content_hex/raw_payload_hex，
     * 前端过去只能用空 content 重建出 C3/01 + 00。这里仅在 debug 查询读侧，根据“设备已经落库的结构化配置”
     * 逐条恢复 F0 + subType + len + value，并在 UTC/logId/gatewayMac 等固定字段都可靠时恢复完整 0x51。
     * 该逻辑不回写数据库；一旦包含 F0/09 读卡 A 密钥，绝不恢复原始 HEX。</p>
     */
    private void recoverDebugC301ProtocolPayload(SelfIotMqttEventRespVO vo,
                                                 SelfIotDeviceEventDO event,
                                                 Map<String, Object> persisted) {
        if (vo == null || event == null
                || !"C3".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogType(), ""))
                || !"01".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogSubType(), ""))) {
            return;
        }

        String contentHex = normalizeStoredHex(vo.getContentHex());
        if (contentHex == null) {
            contentHex = buildF0ConfigurationChainHex(vo.getF0Configurations());
            if (contentHex != null) {
                vo.setContentHex(contentHex);
            }
        }
        if (contentHex == null || normalizeStoredHex(vo.getRawPayloadHex()) != null) {
            return;
        }

        // 仅凭标准化UTC不能保证重建出历史设备原始HEX：缺少原始wireSeconds时留空。
        Long wireSeconds = longValue(persisted == null ? null : persisted.get("wireSeconds"));
        Long logId = event.getLogId();
        Integer logType = protocolByteValue(event.getLogType());
        Integer logSubType = protocolByteValue(event.getLogSubType());
        String gatewayMac = normalizeMac(event.getGatewayMac());
        if (wireSeconds == null || logId == null || logType == null || logSubType == null
                || StrUtil.isBlank(gatewayMac)) {
            return;
        }
        try {
            vo.setRawPayloadHex(LklGatewayMqttFrameCodec.payloadHexForUplink(
                    gatewayMac, wireSeconds, logId, logType, logSubType, LklHexUtils.fromHex(contentHex)));
        } catch (Exception ex) {
            log.debug("[MQTT调试][C3/01原始帧恢复失败][eventId={}][gatewayMac={}]", event.getId(), gatewayMac, ex);
        }
    }

    private String buildF0ConfigurationChainHex(List<Map<String, Object>> configurations) {
        if (configurations == null || configurations.isEmpty()) return null;
        StringBuilder chain = new StringBuilder();
        for (Map<String, Object> configuration : configurations) {
            if (configuration == null) return null;
            String type = normalizeProtocolByte(valueString(configuration, "configType", "configTypeHex"));
            String subType = normalizeProtocolByte(valueString(configuration, "configSubType", "configSubTypeHex"));
            if (!"F0".equals(type) || subType == null || "09".equals(subType)) {
                return null;
            }

            String recordHex = normalizeStoredHex(valueString(configuration, "recordHex"));
            if (recordHex != null && recordHex.startsWith("F0" + subType) && recordHex.length() >= 6) {
                chain.append(recordHex);
                continue;
            }

            String valueHex = normalizeStoredHex(valueString(configuration, "valueHex"));
            if (valueHex == null) {
                valueHex = deriveF0ValueHex(configuration, subType);
            }
            if (valueHex == null || valueHex.length() / 2 > 0xFF) {
                return null;
            }
            String canonicalRecord = "F0" + subType + String.format("%02X", valueHex.length() / 2) + valueHex;
            configuration.put("recordHex", canonicalRecord);
            configuration.put("recordLength", valueHex.length() / 2 + 3);
            chain.append(canonicalRecord);
        }
        return chain.toString();
    }

    private String deriveF0ValueHex(Map<String, Object> configuration, String subType) {
        if ("01".equals(subType) || "02".equals(subType)) {
            String text = "01".equals(subType)
                    ? valueString(configuration, "wifiName", "decodedValue")
                    : valueString(configuration, "wifiPassword", "decodedValue");
            if (StrUtil.isBlank(text) || text.toUpperCase(Locale.ROOT).contains("REDACTED")
                    || text.contains("已隐藏") || text.contains("已脱敏")) {
                return null;
            }
            return LklHexUtils.toHex(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        if ("04".equals(subType)) {
            Integer marker = integerValue(configuration.get("f004Marker"));
            if (marker == null) marker = integerValue(configuration.get("slotIndex"));
            String mac = normalizeMac(valueString(configuration, "childMac"));
            if (marker == null || marker < 0 || marker > 0xFF || StrUtil.isBlank(mac)) return null;
            return String.format("%02X", marker) + mac;
        }
        if ("05".equals(subType)) {
            Integer index = integerValue(configuration.get("searchIndex"));
            String mac = normalizeMac(valueString(configuration, "deviceMac"));
            if (index == null || index < 0 || index > 0xFF || StrUtil.isBlank(mac)) return null;
            return String.format("%02X", index) + mac;
        }
        return null;
    }

    private Long longValue(Object value) {
        if (value instanceof Number) return ((Number) value).longValue();
        if (value == null) return null;
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException ignore) {
            return null;
        }
    }

    private Integer protocolByteValue(String value) {
        String normalized = normalizeProtocolByte(value);
        if (normalized == null) return null;
        try {
            return Integer.valueOf(normalized, 16);
        } catch (NumberFormatException ignore) {
            return null;
        }
    }

    /**
     * 把 F0/01(WiFi名称) 与 F0/02(WiFi密码) 的回复详情统一成同一数据结构。
     *
     * <p>优先使用设备 C3/02 真正回传的配置值；如果网关只回复 C3/02 + len=0，
     * 则严格使用同 gatewayMac + logId(commandId) 命中的下发命令补齐值。补齐只用于
     * MQTT debug 接口展示，不会伪造 rawPayloadHex/contentHex，也不会写回事件表。</p>
     */
    @SuppressWarnings("unchecked")
    private void enrichDebugF0Reply(SelfIotMqttEventRespVO vo,
                                    SelfIotDeviceEventDO event,
                                    Map<String, Object> persisted,
                                    SelfIotCommandDO relatedCommand) {
        if (vo == null || event == null
                || !"C3".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogType(), ""))
                || !"02".equalsIgnoreCase(StrUtil.blankToDefault(event.getLogSubType(), ""))) {
            return;
        }

        String configType = null;
        String configSubType = null;
        Integer declaredLength = null;
        String valueHex = null;
        String valueText = null;
        boolean deviceReturnedValue = false;

        Map<String, Object> configuration = null;
        if (persisted != null) {
            Object decodedObj = persisted.get("decoded");
            if (decodedObj instanceof Map) {
                Object configurationObj = ((Map<String, Object>) decodedObj).get("configuration");
                if (configurationObj instanceof Map) {
                    configuration = (Map<String, Object>) configurationObj;
                }
            }
        }

        if (configuration != null) {
            configType = normalizeProtocolByte(valueString(configuration, "configType"));
            configSubType = normalizeProtocolByte(valueString(configuration, "configSubType"));
            declaredLength = integerValue(configuration.get("declaredLength"));
            valueHex = normalizeStoredHex(valueString(configuration, "valueHex"));
            valueText = firstVisibleDebugValue(configuration);
            deviceReturnedValue = valueHex != null || StrUtil.isNotBlank(valueText);
        }

        // 兼容历史事件：payloadJson 可能没有 configuration，但 content_hex 仍保存了
        // F0 + subType + len + value。这里只做展示层恢复，不修改事件原始数据。
        if (!deviceReturnedValue) {
            DebugF0ValueView fromEvent = parseF0RecordHex(firstUsableProtocolHex(
                    event.getContentHex(), persisted == null ? null : persisted.get("contentHex")));
            if (fromEvent != null) {
                configType = fromEvent.configType;
                configSubType = fromEvent.configSubType;
                declaredLength = fromEvent.declaredLength;
                valueHex = fromEvent.valueHex;
                valueText = fromEvent.valueText;
                deviceReturnedValue = true;
            }
        }

        String source = deviceReturnedValue ? "DEVICE_READBACK" : null;

        // C3/02 + len=0：按同 commandId 的下发命令补齐，确保 F0/02 详情与 F0/01 一样可读。
        if (!deviceReturnedValue && relatedCommand != null) {
            MqttCommandFrameView commandFrame = resolveMqttCommandFrame(
                    relatedCommand, safeParseMap(relatedCommand.getPayloadJson()));
            if ("F0".equals(commandFrame.cmdType)
                    && ("01".equals(commandFrame.cmdSubType) || "02".equals(commandFrame.cmdSubType))) {
                String commandValueHex = normalizeStoredHex(commandFrame.contentHex);
                if (commandValueHex != null) {
                    configType = "F0";
                    configSubType = commandFrame.cmdSubType;
                    valueHex = commandValueHex;
                    declaredLength = commandValueHex.length() / 2;
                    valueText = utf8FromHex(commandValueHex);
                    source = "MATCHED_DOWNLINK";
                }
            }
        }

        if (!"F0".equals(configType)
                || !("01".equals(configSubType) || "02".equals(configSubType))) {
            return;
        }

        int valueLength = valueHex == null ? 0 : valueHex.length() / 2;
        vo.setF0ConfigType(configType);
        vo.setF0ConfigSubType(configSubType);
        vo.setF0DeclaredLength(declaredLength != null ? declaredLength : valueLength);
        vo.setF0ValueLength(valueLength);
        vo.setF0ValueHex(valueHex);
        vo.setF0ValueText(valueText);
        vo.setF0ValueSource(source);
        vo.setDeviceReturnedF0Value(deviceReturnedValue);
        if ("02".equals(configSubType)) {
            vo.setWifiPassword(valueText);
        }
    }

    /**
     * 构造 MQTT 调试接口专用 payloadJson 视图。
     *
     * <p>数据库中的历史 payload_json 可能为了安全保存为“WIFI密码已隐藏”，但 debug 页面已经
     * 通过同 commandId 的下发命令恢复出真实 F0/02 值。这里把恢复结果仅注入 HTTP 响应 JSON，
     * 让“语义解析 / 完整后台 Event”与上方 WIFI 密码详情保持一致；绝不回写数据库，也不改变
     * rawPayloadHex/contentHex，因此不会把下发值伪装成设备原始回包。</p>
     */
    @SuppressWarnings("unchecked")
    private String buildDebugF0PayloadJson(String originalJson, SelfIotMqttEventRespVO vo) {
        if (vo == null
                || !"F0".equalsIgnoreCase(StrUtil.blankToDefault(vo.getF0ConfigType(), ""))
                || !("01".equalsIgnoreCase(StrUtil.blankToDefault(vo.getF0ConfigSubType(), ""))
                || "02".equalsIgnoreCase(StrUtil.blankToDefault(vo.getF0ConfigSubType(), "")))
                || StrUtil.isBlank(vo.getF0ValueText())) {
            return originalJson;
        }

        Map<String, Object> root = safeParseMap(originalJson);
        if (root == null) {
            root = new LinkedHashMap<>();
        } else {
            root = new LinkedHashMap<>(root);
        }

        Map<String, Object> decoded = new LinkedHashMap<>();
        Object decodedObj = root.get("decoded");
        if (decodedObj instanceof Map) {
            decoded.putAll((Map<String, Object>) decodedObj);
        }

        Map<String, Object> configuration = new LinkedHashMap<>();
        Object configurationObj = decoded.get("configuration");
        if (configurationObj instanceof Map) {
            configuration.putAll((Map<String, Object>) configurationObj);
        }

        configuration.put("configType", vo.getF0ConfigType());
        configuration.put("configSubType", vo.getF0ConfigSubType());
        configuration.put("declaredLength", vo.getF0DeclaredLength());
        configuration.put("valueLength", vo.getF0ValueLength());
        configuration.put("valueHex", vo.getF0ValueHex());
        configuration.put("decodedValue", vo.getF0ValueText());
        configuration.put("valueSource", vo.getF0ValueSource());
        configuration.put("deviceReturnedValue", vo.getDeviceReturnedF0Value());

        if ("01".equalsIgnoreCase(vo.getF0ConfigSubType())) {
            configuration.put("wifiName", vo.getF0ValueText());
        }
        if ("02".equalsIgnoreCase(vo.getF0ConfigSubType())) {
            configuration.put("wifiPassword", vo.getWifiPassword());
            configuration.put("sensitive", true);
            decoded.put("sensitive", true);
        }

        decoded.put("recognized", true);
        decoded.put("configuration", configuration);
        root.put("decoded", decoded);
        root.put("debugF0ValueSource", vo.getF0ValueSource());
        root.put("debugDeviceReturnedF0Value", vo.getDeviceReturnedF0Value());
        return JsonUtils.toJsonString(root);
    }

    private String firstVisibleDebugValue(Map<String, Object> configuration) {
        String value = valueString(configuration, "wifiName", "wifiPassword", "decodedValue");
        if (StrUtil.isBlank(value)) return null;
        String upper = value.toUpperCase(Locale.ROOT);
        if (upper.contains("REDACTED") || value.contains("已隐藏") || value.contains("已脱敏")) {
            return null;
        }
        return value;
    }

    private Integer integerValue(Object value) {
        if (value instanceof Number) return ((Number) value).intValue();
        if (value == null) return null;
        try {
            return Integer.valueOf(String.valueOf(value));
        } catch (NumberFormatException ignore) {
            return null;
        }
    }

    private DebugF0ValueView parseF0RecordHex(String contentHex) {
        String hex = normalizeStoredHex(contentHex);
        if (hex == null || hex.length() < 6 || !hex.startsWith("F0")) return null;
        String subType = normalizeProtocolByte(hex.substring(2, 4));
        if (!("01".equals(subType) || "02".equals(subType))) return null;
        int declared;
        try {
            declared = Integer.parseInt(hex.substring(4, 6), 16);
        } catch (NumberFormatException ex) {
            return null;
        }
        int expectedChars = 6 + declared * 2;
        if (hex.length() < expectedChars) return null;
        String valueHex = hex.substring(6, expectedChars);
        return new DebugF0ValueView("F0", subType, declared, valueHex, utf8FromHex(valueHex));
    }

    private String utf8FromHex(String valueHex) {
        String hex = normalizeStoredHex(valueHex);
        if (hex == null) return null;
        try {
            return new String(LklHexUtils.fromHex(hex), java.nio.charset.StandardCharsets.UTF_8);
        } catch (Exception ignore) {
            return null;
        }
    }

    private static final class DebugF0ValueView {
        private final String configType;
        private final String configSubType;
        private final Integer declaredLength;
        private final String valueHex;
        private final String valueText;

        private DebugF0ValueView(String configType, String configSubType, Integer declaredLength,
                                 String valueHex, String valueText) {
            this.configType = configType;
            this.configSubType = configSubType;
            this.declaredLength = declaredLength;
            this.valueHex = valueHex;
            this.valueText = valueText;
        }
    }

    private boolean isSameTerminalDebugAck(SelfIotCommandDO command, SelfIotDeviceEventDO event) {
        if (command == null || event == null || command.getStatus() == null) return false;
        if (command.getStatus() != 2 && command.getStatus() != 3) return false;
        String resultCode = normalizeProtocolCode(command.getResultCode());
        String eventCode = normalizeProtocolCode(event.getLogType() + "/" + event.getLogSubType());
        return resultCode != null && resultCode.equals(eventCode);
    }

    private String normalizeProtocolCode(String value) {
        if (StrUtil.isBlank(value)) return null;
        return value.trim().toUpperCase(Locale.ROOT);
    }

    private String firstUsableProtocolHex(String primary, Object fallback) {
        String first = normalizeStoredHex(primary);
        if (first != null) return first;
        return normalizeStoredHex(fallback == null ? null : String.valueOf(fallback));
    }

    private String normalizeStoredHex(String value) {
        if (StrUtil.isBlank(value) || value.toUpperCase(Locale.ROOT).contains("REDACTED")) return null;
        String normalized = value.replace("0x", "").replace("0X", "")
                .replace(" ", "").replace(":", "").replace("-", "").trim().toUpperCase(Locale.ROOT);
        return !normalized.isEmpty() && normalized.length() % 2 == 0 && normalized.matches("[0-9A-F]+")
                ? normalized : null;
    }

    /**
     * 查询 MQTT 调试台当前协议指令的正式下行历史。
     *
     * <p>只读取 h_self_iot_command，不使用前端会话内存，因此刷新页面后历史仍然存在。
     * cmdType/cmdSubType 从 payloadJson/frameHex 中解析；DEBUG 与动态 MQTT 业务接口使用同一命令表，
     * 页面可以按当前选择的 F0/F1/F2/F3 指令稳定切换。</p>
     */
    @Override
    public List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommands(
            Long storeId, String gatewayMac, String cmdType, String cmdSubType, Integer limit) {
        return listRecentMqttCommandsInternal(storeId, gatewayMac, cmdType, cmdSubType, limit, false);
    }

    @Override
    public List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommandsForDebug(
            String gatewayMac, String cmdType, String cmdSubType, Integer limit) {
        return listRecentMqttCommandsInternal(null, gatewayMac, cmdType, cmdSubType, limit, true);
    }

    private List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommandsInternal(
            Long storeId, String gatewayMac, String cmdType, String cmdSubType, Integer limit, boolean debugQuery) {
        if (!debugQuery && storeId != null) {
            requireStorePermission(storeId);
        }
        String mac = normalizeMac(gatewayMac);
        if (StrUtil.isBlank(mac)) {
            throw new IllegalArgumentException("gatewayMac不能为空");
        }
        String expectedType = normalizeProtocolByte(cmdType);
        String expectedSubType = normalizeProtocolByte(cmdSubType);
        int safeLimit = limit == null ? 50 : Math.max(1, Math.min(limit, 200));

        // 调试指令共享同一 gatewayMac，cmdType/cmdSubType 当前仍保存在 payloadJson 中。
        // 为了兼容历史数据暂不强依赖 MySQL JSON_EXTRACT，但将候选窗口从最高 1000 条收紧到 300，
        // 配合前端“仅切换指令/下发后/手工刷新时查询”，避免历史查询成为常驻热点。
        int queryLimit = Math.min(300, Math.max(100, safeLimit * 3));
        List<SelfIotCommandDO> commands = commandMapper.selectList(new LambdaQueryWrapper<SelfIotCommandDO>()
                .eq(!debugQuery && storeId != null, SelfIotCommandDO::getStoreId, storeId)
                .eq(SelfIotCommandDO::getGatewayMac, mac)
                .eq(SelfIotCommandDO::getCommandType, "mqtt_dynamic")
                .eq(SelfIotCommandDO::getDeleted, false)
                .orderByDesc(SelfIotCommandDO::getId)
                .last("LIMIT " + queryLimit));

        RoomDeviceBindDO gatewayBind = (!debugQuery && storeId == null)
                ? roomDeviceBindMapper.selectActiveByDeviceMac(mac) : null;
        Long fallbackStoreId = gatewayBind == null ? null : gatewayBind.getStoreId();
        List<SelfIotMqttCommandHistoryRespVO> result = new ArrayList<>(Math.min(commands.size(), safeLimit));
        for (SelfIotCommandDO command : commands) {
            if (!debugQuery && storeId == null && !canReadMqttCommand(command, fallbackStoreId)) {
                continue;
            }
            Map<String, Object> payload = safeParseMap(command.getPayloadJson());
            MqttCommandFrameView frameView = resolveMqttCommandFrame(command, payload);
            if (expectedType != null && !Objects.equals(expectedType, frameView.cmdType)) {
                continue;
            }
            if (expectedSubType != null && !Objects.equals(expectedSubType, frameView.cmdSubType)) {
                continue;
            }
            result.add(buildMqttCommandHistoryResp(command, frameView));
            if (result.size() >= safeLimit) {
                break;
            }
        }
        return result;
    }

    private boolean canReadMqttCommand(SelfIotCommandDO command, Long fallbackStoreId) {
        if (command == null) {
            return false;
        }
        if (command.getStoreId() != null) {
            return hasStorePermission(command.getStoreId());
        }
        // Debug 命令可能在早期版本中未写 storeId；仅当该网关当前已绑定到有权限门店时兼容展示。
        return fallbackStoreId != null && hasStorePermission(fallbackStoreId);
    }

    private SelfIotMqttCommandHistoryRespVO buildMqttCommandHistoryResp(
            SelfIotCommandDO command, MqttCommandFrameView frameView) {
        SelfIotMqttCommandHistoryRespVO vo = new SelfIotMqttCommandHistoryRespVO();
        vo.setId(command.getId());
        vo.setCommandNo(command.getCommandNo());
        vo.setProtocolCommandId(command.getProtocolCommandId());
        vo.setProtocolCommandIdHex(command.getProtocolCommandId() == null ? null
                : String.format("%08X", command.getProtocolCommandId() & 0xFFFFFFFFL));
        vo.setStoreId(command.getStoreId());
        vo.setRoomId(command.getRoomId());
        vo.setBindId(command.getBindId());
        vo.setDeviceId(command.getDeviceId());
        vo.setDeviceMac(command.getDeviceMac());
        vo.setGatewayDeviceId(command.getGatewayDeviceId());
        vo.setGatewayMac(command.getGatewayMac());
        vo.setCommandType(command.getCommandType());
        vo.setCommandName(command.getCommandName());
        vo.setAction(command.getAction());
        vo.setAckMode(command.getAckMode());
        vo.setSourceType(command.getSourceType());
        vo.setStatus(command.getStatus());
        vo.setStatusName(mqttCommandStatusName(command.getStatus()));
        vo.setCmdType(frameView.cmdType);
        vo.setCmdSubType(frameView.cmdSubType);
        vo.setContentHex(frameView.contentHex);
        vo.setContentLength(frameView.contentLength);
        vo.setPayloadHex(frameView.payloadHex);
        vo.setPayloadBytes(frameView.payloadBytes);
        vo.setTopic(LklMqttTopicBuilder.service(
                StrUtil.blankToDefault(gatewayDispatchProperties.getProductKey(), "GATEWAY_BASIC"),
                normalizeMac(command.getGatewayMac())));
        vo.setPayloadJson(command.getPayloadJson());
        vo.setResultCode(command.getResultCode());
        vo.setResultMsg(command.getResultMsg());
        vo.setResultJson(command.getResultJson());
        vo.setCreateTime(command.getCreateTime());
        vo.setSendTime(command.getSendTime());
        vo.setAckTime(command.getAckTime());
        vo.setExpireTime(command.getExpireTime());
        vo.setUpdateTime(command.getUpdateTime());
        return vo;
    }

    private MqttCommandFrameView resolveMqttCommandFrame(SelfIotCommandDO command, Map<String, Object> payload) {
        MqttCommandFrameView view = new MqttCommandFrameView();
        if (payload != null) {
            view.cmdType = normalizeProtocolByte(valueString(payload, "cmdType", "cmdTypeHex"));
            view.cmdSubType = normalizeProtocolByte(valueString(payload, "cmdSubType", "cmdSubTypeHex"));
            view.contentHex = normalizeOptionalHex(valueString(payload, "contentHex"));
            view.payloadHex = normalizeOptionalHex(valueString(payload, "frameHex", "payloadHex"));
            Object contentLength = payload.get("contentLength");
            if (contentLength instanceof Number) {
                view.contentLength = ((Number) contentLength).intValue();
            }
        }
        if (StrUtil.isNotBlank(view.payloadHex)) {
            try {
                LklGatewayMqttFrame frame = LklGatewayMqttFrameCodec.parseDownlink(LklHexUtils.fromHex(view.payloadHex));
                view.cmdType = frame.getCommandTypeHex();
                view.cmdSubType = frame.getCommandSubTypeHex();
                view.contentHex = frame.getContentHex();
                view.contentLength = frame.getContentLength();
                view.payloadBytes = LklHexUtils.fromHex(view.payloadHex).length;
            } catch (Exception ex) {
                log.debug("[MQTT下行历史][frameHex解析失败][commandNo={}, payloadHex={}]",
                        command.getCommandNo(), view.payloadHex, ex);
            }
        }
        if (view.contentLength == null && StrUtil.isNotBlank(view.contentHex)) {
            view.contentLength = view.contentHex.length() / 2;
        }
        if (view.payloadBytes == null && StrUtil.isNotBlank(view.payloadHex)) {
            view.payloadBytes = view.payloadHex.length() / 2;
        }
        return view;
    }

    private String valueString(Map<String, Object> payload, String... keys) {
        if (payload == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            Object value = payload.get(key);
            if (value != null && StrUtil.isNotBlank(String.valueOf(value))) {
                return String.valueOf(value);
            }
        }
        return null;
    }

    private String normalizeProtocolByte(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String hex = value.trim().replace("0x", "").replace("0X", "").toUpperCase(Locale.ROOT);
        if (!hex.matches("[0-9A-F]{1,2}")) {
            return null;
        }
        return hex.length() == 1 ? "0" + hex : hex;
    }

    private String normalizeOptionalHex(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        String hex = value.replace("0x", "").replace("0X", "")
                .replace(" ", "").replace(":", "").replace("-", "").toUpperCase(Locale.ROOT);
        return hex.matches("[0-9A-F]*") && (hex.length() & 1) == 0 ? hex : value;
    }

    private String mqttCommandStatusName(Integer status) {
        if (status == null) return "未知";
        switch (status) {
            case 0: return "待投递";
            case 1: return "已发送/待回执";
            case 2: return "回执成功";
            case 3: return "失败";
            case 4: return "超时";
            default: return "状态" + status;
        }
    }

    private static final class MqttCommandFrameView {
        private String cmdType;
        private String cmdSubType;
        private String contentHex;
        private Integer contentLength;
        private String payloadHex;
        private Integer payloadBytes;
    }

    /**
     * 绑定或换绑设备。
     *
     * 关键校验：
     * 1. 先校验当前门店权限；
     * 2. 设备必须已经存在于 h_device，并且必须命中 h_device_model 型号白名单；
     * 3. 子设备必须挂到当前房间的本系统网关下面；
     * 4. 设备已绑定其它房间时，只有同时拥有原门店权限并传 forceRebind=true，才允许换绑；
     * 5. 外部同步设备只展示，不允许在本页绑定、解绑、换绑。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotBindRespVO bindDevice(SelfIotBindReqVO reqVO) {
        if (reqVO == null) {
            throw exception(SELF_IOT_BIND_REQ_EMPTY);
        }
        requireStorePermission(reqVO.getStoreId());

        String mac = normalizeMac(reqVO.getDeviceMac());
        if (StrUtil.isBlank(mac)) {
            throw exception(SELF_IOT_DEVICE_MAC_EMPTY);
        }

        RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw exception(SELF_IOT_ROOM_NOT_EXISTS_OR_STORE_NOT_MATCH);
        }

        RoomDeviceBindDO roomBeancommBind = roomDeviceBindMapper.selectActiveBeancommByRoom(reqVO.getStoreId(), reqVO.getRoomId());
        if (roomBeancommBind != null) {
            throw exception0(SELF_IOT_EXTERNAL_ROOM_LOCKED.getCode(), "当前房间存在外部同步设备，本页仅展示设备信息和在线状态，不能继续绑定或换绑设备");
        }

        Integer deviceType = reqVO.getDeviceType();
        String protocolVersion = normalizeVersion(reqVO.getProtocolVersion());
        String hardwareVersion = normalizeVersion(reqVO.getHardwareVersion());
        DeviceModelDO model = deviceModelMapper.selectByTypeProtocolHardware(deviceType, protocolVersion, hardwareVersion);
        if (model == null) {
            throw exception0(SELF_IOT_MODEL_NOT_MAINTAINED.getCode(), "设备型号未维护或已停用，请先在设备型号表维护：deviceType={}，protocol={}，hardware={}", deviceType, protocolVersion, hardwareVersion);
        }
        if (reqVO.getModelId() != null && !Objects.equals(reqVO.getModelId(), model.getId())) {
            throw exception(SELF_IOT_MODEL_ID_NOT_MATCH);
        }
        validateModelForRoomBind(model);

        String expectedRole = resolveBindRole(deviceType);
        String bindRole = StrUtil.blankToDefault(reqVO.getBindRole(), expectedRole);
        if (!Objects.equals(bindRole, expectedRole) && deviceType != 99) {
            throw exception0(SELF_IOT_BIND_ROLE_NOT_MATCH.getCode(), "设备类型与绑定角色不匹配：{} 应绑定为 {}", typeName(deviceType), roleName(expectedRole));
        }
        validateBindSlot(reqVO, model, bindRole, mac);

        RoomDeviceBindDO oldDeviceBind = roomDeviceBindMapper.selectActiveByDeviceMac(mac);
        if (oldDeviceBind != null
                && Objects.equals(oldDeviceBind.getStoreId(), reqVO.getStoreId())
                && Objects.equals(oldDeviceBind.getRoomId(), reqVO.getRoomId())
                && Objects.equals(oldDeviceBind.getDeviceType(), deviceType)) {
            SelfIotBindRespVO resp = new SelfIotBindRespVO();
            resp.setBindId(oldDeviceBind.getId());
            resp.setDeviceId(oldDeviceBind.getDeviceId());
            resp.setDeviceMac(oldDeviceBind.getDeviceMac());
            resp.setMessage("设备已经绑定在当前房间，无需重复绑定");
            return resp;
        }
        if (oldDeviceBind != null) {
            if (!hasStorePermission(oldDeviceBind.getStoreId())) {
                throw exception(SELF_IOT_OTHER_STORE_BIND_FORBIDDEN);
            }
            if (isBeancommBind(oldDeviceBind)) {
                throw exception0(SELF_IOT_EXTERNAL_DEVICE_OPERATION_DENIED.getCode(), "该设备由外部系统同步，本页仅展示设备信息和在线状态，不能换绑");
            }
            if (Objects.equals(oldDeviceBind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
                Long childCount = roomDeviceBindMapper.countActiveChildrenByGatewayBindId(oldDeviceBind.getId());
                if (childCount != null && childCount > 0) {
                    throw exception0(SELF_IOT_GATEWAY_HAS_CHILDREN.getCode(), "该网关原房间下面还有 {} 个子设备，请先解绑子设备后再换绑网关", childCount);
                }
            }
            if (!Boolean.TRUE.equals(reqVO.getForceRebind())) {
                throw exception0(SELF_IOT_DEVICE_ALREADY_BIND.getCode(), "该设备已绑定到其它房间，请确认是否换绑：bindId={}", oldDeviceBind.getId());
            }
            roomDeviceBindMapper.logicDeleteById(oldDeviceBind.getId(), operatorName());
            deviceMapper.updateBindStatus(oldDeviceBind.getDeviceId(), 0, operatorName());
            saveRecord(oldDeviceBind, null, 2, "换绑前自动解绑旧绑定");
        }

        RoomDeviceBindDO gatewayBind = null;
        boolean gatewayDevice = isGatewayModel(model);
        if (!gatewayDevice) {
            gatewayBind = resolveGatewayBind(reqVO);
            if (isBeancommBind(gatewayBind)) {
                throw exception(SELF_IOT_GATEWAY_EXTERNAL_LOCKED);
            }
        }

        DeviceDO device = loadAndValidateDevice(reqVO, model, mac);
        RoomDeviceBindDO bind = buildBind(reqVO, room, model, device, bindRole, gatewayBind);
        roomDeviceBindMapper.insert(bind);
        deviceMapper.updateBindStatus(device.getId(), 1, operatorName());
        if (!gatewayDevice) {
            topologyService.ensureTopologyForBind(bind, gatewayBind);
        }

        upsertStatus(device, bind, gatewayBind, Collections.emptyMap(), "bind");
        insertEvent(device, bind, gatewayBind == null ? null : gatewayBind.getDeviceMac(), "bind", "后台绑定设备", JsonUtils.toJsonString(reqVO), LocalDateTime.now());
        saveRecord(null, bind, oldDeviceBind == null ? 1 : 3, reqVO.getRemark());

        SelfIotBindRespVO resp = new SelfIotBindRespVO();
        resp.setBindId(bind.getId());
        resp.setDeviceId(device.getId());
        resp.setDeviceMac(device.getDeviceMac());
        if (!gatewayDevice && Boolean.TRUE.equals(reqVO.getSendConfigCommand())) {
            if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_LOCK)) {
                try {
                    createAndDispatchCommand(bind, "config", "配置网关BLE直连门锁", "bind_child", defaultChildConfigPayload(bind), 60);
                    resp.setMessage("绑定成功，已向网关下发门锁BLE直连配置");
                } catch (Exception ex) {
                    log.warn("[SelfIotDevice][bindDevice][门锁直连配置命令下发失败但绑定已完成][bindId={}, deviceMac={}]", bind.getId(), bind.getDeviceMac(), ex);
                    resp.setMessage("绑定成功，但门锁BLE直连配置命令下发失败，请稍后在配置页重新下发");
                }
            } else {
                // F004 是门锁 BLE 直连配置。其它子设备必须走各自已确认协议，不能把 MAC 强行拼成 F004。
                resp.setMessage("绑定成功；当前设备类型未配置已确认的自动下发协议，仅建立平台拓扑");
            }
        } else {
            resp.setMessage("绑定成功");
        }
        return resp;
    }

    /**
     * 解绑设备。
     *
     * 网关是主设备：解绑网关前必须先清空网关下面的子设备，避免留下孤儿子设备。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean unbindDevice(SelfIotUnbindReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        if (reqVO.getStoreId() != null && !Objects.equals(reqVO.getStoreId(), bind.getStoreId())) {
            throw exception(SELF_IOT_UNBIND_STORE_NOT_MATCH);
        }
        assertSelfManaged(bind, "解绑");

        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            Long childCount = roomDeviceBindMapper.countActiveChildrenByGatewayBindId(bind.getId());
            if (childCount != null && childCount > 0) {
                throw exception0(SELF_IOT_GATEWAY_HAS_CHILDREN.getCode(), "该网关下面还有 {} 个子设备，请先解绑子设备，子设备清空后才能解绑主设备", childCount);
            }
        }

        if (Boolean.TRUE.equals(reqVO.getSendCommand())) {
            // 当前上传协议没有定义正式解绑指令。旧代码自创 F00400 会造成协议风险，
            // 因此在任何数据库删除发生之前 fail-closed，避免“库已解绑、设备未解绑”的半状态。
            throw new UnsupportedOperationException(Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)
                    ? "协议文档未定义网关解绑控制指令，请关闭sendCommand后仅解除平台绑定"
                    : "协议文档未定义F004子设备解绑指令，已禁止自动发送F00400；请先通过已确认的固件指令解除设备侧关系，再关闭sendCommand解除平台绑定");
        }

        if (!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            topologyService.deleteTopologyByChildBindId(bind.getId(), operatorName());
        }
        roomDeviceBindMapper.logicDeleteById(bind.getId(), operatorName());
        deviceMapper.updateBindStatus(bind.getDeviceId(), 0, operatorName());
        saveRecord(bind, null, 2, reqVO.getRemark());
        insertEvent(null, bind, bind.getGatewayMac(), "unbind", "后台解绑设备", JsonUtils.toJsonString(reqVO), LocalDateTime.now());

        return true;
    }

    /**
     * 远程控制。
     *
     * 业务约束：控制命令仍由房间网关承接；
     * 目标可以是网关，也可以是已挂载到该网关的门锁/取电开关等子设备。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO control(SelfIotControlReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "控制");
        if (!Objects.equals(bind.getStoreId(), reqVO.getStoreId()) || !Objects.equals(bind.getRoomId(), reqVO.getRoomId())) {
            throw exception(SELF_IOT_BIND_NOT_BELONG_ROOM);
        }
        validateAction(bind.getDeviceType(), reqVO.getAction());
        return createAndDispatchCommand(bind, "control", "后台控制设备", reqVO.getAction(), reqVO.getPayload(), reqVO.getExpireSeconds());
    }

    @Override
    public SelfIotRoomDeviceRespVO getStatus(Long bindId) {
        RoomDeviceBindDO bind = requireBind(bindId);
        requireStorePermission(bind.getStoreId());
        return buildRoomDeviceResp(bind, statusMapper.selectByBindId(bindId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO requestGatewayBind(Long childBindId, Long gatewayDeviceId,
                                                    Map<String, Object> payload, Integer expireSeconds) {
        RoomDeviceBindDO bind = requireBind(childBindId);
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "绑定网关");

        DeviceDO gatewayDevice = deviceMapper.selectById(gatewayDeviceId);
        if (gatewayDevice == null || Boolean.TRUE.equals(gatewayDevice.getDeleted())
                || !Objects.equals(gatewayDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw exception(SELF_IOT_COMMAND_GATEWAY_NOT_EXISTS);
        }

        // 网关的酒店/房间归属不再是 F004 下发前置条件。若网关已有门店归属，仍必须与子设备同门店；
        // 若网关尚未归属，则直接使用设备主表中的 gatewayDeviceId/deviceMac 作为 MQTT 路由上下文。
        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceId(gatewayDeviceId);
        if (gatewayBind != null && gatewayBind.getStoreId() != null
                && !Objects.equals(bind.getStoreId(), gatewayBind.getStoreId())) {
            throw new IllegalArgumentException("已归属门店的网关与子设备必须属于同一门店");
        }

        // 网关指令最终通过 MQTT 下发，在线状态必须以设备主表 h_device.online_status 为准。
        // h_self_iot_device_status 是属性/事件侧运行快照，只有收到业务上报时才会刷新，
        // 不能用于判断网关与 EMQX 的实时 MQTT 会话，否则会出现“EMQX/设备列表在线，但绑定提示离线”。
        assertGatewayMqttOnline(gatewayDevice);

        RoomDeviceBindDO gatewayContext = gatewayBind;
        if (gatewayContext == null) {
            gatewayContext = new RoomDeviceBindDO();
            gatewayContext.setDeviceId(gatewayDevice.getId());
            gatewayContext.setDeviceMac(gatewayDevice.getDeviceMac());
            gatewayContext.setDeviceType(DEVICE_TYPE_GATEWAY);
            // 仅作为命令上下文，不落库；storeId 继承 child，便于命令记录保持业务可追踪性。
            gatewayContext.setStoreId(bind.getStoreId());
        }

        return createAndDispatchCommandWithGateway(bind, gatewayContext, "config",
                "请求网关搜索并绑定BLE子设备", "bind_child", payload,
                expireSeconds == null ? 60 : expireSeconds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO requestGatewayUnbind(Long childBindId, Long gatewayDeviceId,
                                                      Map<String, Object> payload, Integer expireSeconds) {
        RoomDeviceBindDO bind = requireBind(childBindId);
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "解绑网关");

        DeviceDO gatewayDevice = deviceMapper.selectById(gatewayDeviceId);
        if (gatewayDevice == null || Boolean.TRUE.equals(gatewayDevice.getDeleted())
                || !Objects.equals(gatewayDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw exception(SELF_IOT_COMMAND_GATEWAY_NOT_EXISTS);
        }

        RoomDeviceBindDO gatewayBind = roomDeviceBindMapper.selectActiveByDeviceId(gatewayDeviceId);
        if (gatewayBind != null && gatewayBind.getStoreId() != null
                && !Objects.equals(bind.getStoreId(), gatewayBind.getStoreId())) {
            throw new IllegalArgumentException("已归属门店的网关与子设备必须属于同一门店");
        }
        assertGatewayMqttOnline(gatewayDevice);

        // 防止用户连续点击“解绑”产生重复 F0/04 解绑命令。
        // 同一网关 + 同一子设备只允许存在一个等待 C5/02 的 unbind_child。
        List<SelfIotCommandDO> pending = commandMapper.selectPendingByGatewayMacAndAction(
                gatewayDevice.getDeviceMac(), "unbind_child", LocalDateTime.now(), 50);
        for (SelfIotCommandDO item : pending) {
            if (Objects.equals(normalizeMac(item.getDeviceMac()), normalizeMac(bind.getDeviceMac()))) {
                throw new IllegalStateException("该门锁已有解绑请求正在等待网关C5/02回执，请勿重复下发：commandNo="
                        + item.getCommandNo());
            }
        }

        RoomDeviceBindDO gatewayContext = gatewayBind;
        if (gatewayContext == null) {
            gatewayContext = new RoomDeviceBindDO();
            gatewayContext.setDeviceId(gatewayDevice.getId());
            gatewayContext.setDeviceMac(gatewayDevice.getDeviceMac());
            gatewayContext.setDeviceType(DEVICE_TYPE_GATEWAY);
            gatewayContext.setStoreId(bind.getStoreId());
        }

        return createAndDispatchCommandWithGateway(bind, gatewayContext, "config",
                "请求网关解绑BLE直连子设备", "unbind_child", payload,
                expireSeconds == null ? 60 : expireSeconds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotCommandRespVO applyConfig(SelfIotConfigApplyReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "配置");
        SelfIotDeviceConfigDO config = selfIotDeviceConfigMapper.selectByDeviceAndType(bind.getDeviceId(), reqVO.getConfigType());
        if (config == null) {
            config = new SelfIotDeviceConfigDO();
            config.setDeviceId(bind.getDeviceId());
            config.setDeviceMac(bind.getDeviceMac());
            config.setStoreId(bind.getStoreId());
            config.setRoomId(bind.getRoomId());
            config.setConfigType(reqVO.getConfigType());
            config.setConfigVersion(1);
            config.setDeleted(false);
        } else {
            config.setConfigVersion(config.getConfigVersion() == null ? 1 : config.getConfigVersion() + 1);
        }
        config.setConfigJson(JsonUtils.toJsonString(reqVO.getConfig()));
        config.setApplyStatus(Boolean.TRUE.equals(reqVO.getSendNow()) ? 1 : 0);
        if (config.getId() == null) {
            selfIotDeviceConfigMapper.insert(config);
        } else {
            selfIotDeviceConfigMapper.updateById(config);
        }

        if (!Boolean.TRUE.equals(reqVO.getSendNow())) {
            SelfIotCommandRespVO resp = new SelfIotCommandRespVO();
            resp.setStatus(0);
            resp.setMessage("配置已保存，未下发");
            return resp;
        }
        SelfIotCommandRespVO resp = createAndDispatchCommand(bind, "config", "下发设备配置", "apply_config", reqVO.getConfig(), 60);
        config.setLastCommandNo(resp.getCommandNo());
        config.setLastApplyTime(LocalDateTime.now());
        selfIotDeviceConfigMapper.updateById(config);
        return resp;
    }

    /**
     * 动态 MQTT 指令下发。
     *
     * <p>前端提交commandId（可空）+ cmdType/cmdSubType/content，后台统一计算len、
     * 组装50帧并校验网关MAC。指令写入h_self_iot_command，0x51回执通过
     * gatewayMac + 4B logId + 期望回执签名严格关联。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotMqttCommandRespVO sendMqttCommand(SelfIotMqttCommandReqVO reqVO) {
        RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
        requireStorePermission(bind.getStoreId());
        assertSelfManaged(bind, "动态下发MQTT指令");

        RoomDeviceBindDO gateway = resolveCommandGateway(bind);
        String gatewayMac = normalizeMac(gateway.getDeviceMac());
        int cmdType = LklGatewayMqttFrameCodec.oneByteFromHex(reqVO.getCmdType(), "cmdType");
        int cmdSubType = LklGatewayMqttFrameCodec.oneByteFromHex(reqVO.getCmdSubType(), "cmdSubType");
        if (StrUtil.isNotBlank(reqVO.getContentHex()) && reqVO.getContentText() != null) {
            throw new IllegalArgumentException("contentHex与contentText只能填写一个");
        }
        byte[] content = StrUtil.isNotBlank(reqVO.getContentHex())
                ? LklHexUtils.fromHex(reqVO.getContentHex())
                : reqVO.getContentText() == null
                ? new byte[0]
                : reqVO.getContentText().getBytes(java.nio.charset.StandardCharsets.UTF_8);
        validateBlePassthroughTarget(gatewayMac, cmdType, cmdSubType, content);
        if (StrUtil.isNotBlank(reqVO.getCheckPasswordHex()) || StrUtil.isNotBlank(reqVO.getChecksumHex())) {
            throw new IllegalArgumentException("新版MQTT下行协议已确认不需要checkPassword/checksum，请删除这两个字段后再下发");
        }

        GatewayDynamicCommandRequest commandRequest = new GatewayDynamicCommandRequest();
        fillCommonCommandContext(commandRequest, bind, gateway);
        commandRequest.setCommandType("mqtt_dynamic");
        commandRequest.setCommandName("动态MQTT指令 " + String.format("%02X", cmdType)
                + "/" + String.format("%02X", cmdSubType));
        commandRequest.setAction("mqtt_dynamic");
        commandRequest.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        commandRequest.setExpireSeconds(reqVO.getExpireSeconds());
        commandRequest.setResultMsg("正式动态指令已进入公共GatewayCommandService");
        commandRequest.setCommandId(reqVO.getCommandId());
        commandRequest.setCmdTypeHex(reqVO.getCmdType());
        commandRequest.setCmdSubTypeHex(reqVO.getCmdSubType());
        commandRequest.setContentHex(reqVO.getContentHex());
        commandRequest.setContentText(reqVO.getContentText());

        GatewayDynamicCommandResult submitted = gatewayCommandService.submitDynamic(commandRequest);
        SelfIotCommandDO command = submitted.getPersistedCommand();
        LklGatewayMqttFrame parsedFrame = submitted.getFrame();
        byte[] frame = parsedFrame.getRawPayload();
        String cmdTypeHex = parsedFrame.getCommandTypeHex();
        String cmdSubTypeHex = parsedFrame.getCommandSubTypeHex();
        String contentHex = parsedFrame.getContentHex();
        String payloadHex = parsedFrame.getRawPayloadHex();

        String productKey = StrUtil.blankToDefault(gatewayDispatchProperties.getProductKey(), "GATEWAY_BASIC");
        SelfIotMqttCommandRespVO resp = new SelfIotMqttCommandRespVO();
        resp.setCommandId(command.getId());
        resp.setCommandNo(command.getCommandNo());
        resp.setProtocolCommandId(command.getProtocolCommandId());
        resp.setProtocolCommandIdHex(String.format("%08X", command.getProtocolCommandId() & 0xFFFFFFFFL));
        resp.setStatus(command.getStatus());
        resp.setMessage(command.getResultMsg());
        resp.setProductKey(productKey);
        resp.setGatewayMac(gatewayMac);
        resp.setTargetMac(normalizeMac(bind.getDeviceMac()));
        resp.setTopic(LklMqttTopicBuilder.service(productKey, gatewayMac));
        resp.setCmdType(cmdTypeHex);
        resp.setCmdSubType(cmdSubTypeHex);
        resp.setContentHex(contentHex);
        resp.setContentLength(parsedFrame.getContentLength());
        resp.setDownlinkTrailerPresent(false);
        resp.setCheckPasswordHex(null);
        resp.setChecksumHex(null);
        resp.setPayloadHex(payloadHex);
        resp.setPayloadBytes(frame.length);
        return resp;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SelfIotUpgradeRespVO upgrade(SelfIotUpgradeReqVO reqVO) {
        DeviceDO device = resolveUpgradeDevice(reqVO);
        SelfIotGatewayTopologyDO topology = Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)
                ? null : topologyMapper.selectActiveByChildDeviceId(device.getId());
        RoomDeviceBindDO activeBind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());

        // OTA 属于“设备管理”能力，不应把房间绑定当作前置条件。
        // 已归属门店按门店权限校验；完全未归属的库存设备仅平台角色可操作。
        requireUpgradePermission(device, activeBind, topology);
        if (activeBind != null) {
            assertSelfManaged(activeBind, "升级");
        }

        VersionDO firmware = resolveUpgradeFirmware(device, reqVO.getVersionId());

        if (Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            // 不再依赖 version.otaVersionCode；F1/09 的 1B 值由目标固件 version.version 转换得到（例如 v2.3 -> 0x23）。
            // 列表层面所有网关都展示“升级”；真正下发时仍必须保证 MQTT 网关在线，
            // 避免把离线设备误报成“已触发升级”。
            assertGatewayMqttOnline(device);
            return otaDirectService.publishGateway(device, firmware);
        }

        // 当前只开放“门锁子设备”透传 OTA；其它子设备协议尚未确认，避免误发。
        if (!Objects.equals(device.getDeviceType(), DEVICE_TYPE_LOCK)) {
            throw new UnsupportedOperationException("当前仅支持网关和门锁子设备OTA，deviceType=" + device.getDeviceType());
        }

        // 子设备必须存在真实有效的“网关 -> 子设备”拓扑，不能仅凭同房间猜父网关。
        if (topology == null || topology.getGatewayDeviceId() == null || StrUtil.isBlank(topology.getGatewayMac())) {
            throw new IllegalArgumentException("门锁未绑定网关，不能升级；请先完成网关与门锁绑定");
        }
        if (topology.getConfiguredFlag() != null && !Integer.valueOf(1).equals(topology.getConfiguredFlag())) {
            throw new IllegalArgumentException("门锁与网关关系尚未被硬件确认(configuredFlag!=1)，不能执行 OTA");
        }
        DeviceDO gateway = deviceMapper.selectById(topology.getGatewayDeviceId());
        if (gateway == null || !Objects.equals(gateway.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw new IllegalArgumentException("绑定网关设备不存在或类型错误: gatewayDeviceId=" + topology.getGatewayDeviceId());
        }
        assertGatewayMqttOnline(gateway);
        return otaDirectService.publishSubdevice(device, firmware, topology);
    }

    /**
     * 按运行环境选择并校验 OTA 目标固件。
     * prod：只允许当前硬件型号最终 release；versionId 可省略。
     * 非 prod：只允许 test，且必须显式传 versionId，便于开发/测试从多个测试包中选择。
     */
    private VersionDO resolveUpgradeFirmware(DeviceDO device, Long requestedVersionId) {
        String hardwareVersion = normalizeVersion(device.getHardwareVersion());
        String protocolVersion = normalizeVersion(device.getProtocolVersion());

        // modelId 是当前设备主数据的首选兼容键；只有 modelId 为空时才要求协议+硬件型号兜底。
        if (device.getModelId() == null
                && (StrUtil.isBlank(hardwareVersion)
                || (!Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY) && StrUtil.isBlank(protocolVersion)))) {
            throw new IllegalArgumentException("设备缺少 modelId，且 OTA 兼容匹配字段不完整，无法安全匹配固件");
        }

        if (isProdRuntime()) {
            VersionDO release = null;
            for (VersionDO candidate : selectUpgradeFirmwareCandidates(device, protocolVersion, hardwareVersion)) {
                if (!"release".equalsIgnoreCase(StrUtil.blankToDefault(candidate.getReleaseType(), ""))) continue;
                if (!isUpgradeFirmwareCompatible(candidate, device)) continue;
                release = candidate;
                break; // Mapper 已按 id 倒序，第一条就是当前最终 release 候选。
            }
            if (release == null) {
                throw new IllegalArgumentException("prod 环境未找到与当前设备兼容的启用 release 固件");
            }
            if (requestedVersionId != null && !Objects.equals(requestedVersionId, release.getId())) {
                throw new IllegalArgumentException("prod 环境只能升级最终 release 固件，当前 release versionId=" + release.getId());
            }
            validateUpgradeFirmwareCommon(release, device);
            return release;
        }

        if (requestedVersionId == null) {
            throw new IllegalArgumentException("当前为非 prod 环境，请从可选 test 固件中选择一个版本后再升级");
        }
        VersionDO testFirmware = versionMapper.selectEnabledById(requestedVersionId);
        if (testFirmware == null) {
            throw new IllegalArgumentException("目标固件不存在、已禁用或不是产品固件: versionId=" + requestedVersionId);
        }
        if (!"test".equalsIgnoreCase(StrUtil.blankToDefault(testFirmware.getReleaseType(), ""))) {
            throw new IllegalArgumentException("当前为非 prod 环境，只允许升级 test 固件，禁止选择 release: versionId=" + requestedVersionId);
        }
        validateUpgradeFirmwareCommon(testFirmware, device);
        return testFirmware;
    }

    private void validateUpgradeFirmwareCommon(VersionDO firmware, DeviceDO device) {
        if (!isUpgradeFirmwareCompatible(firmware, device)) {
            throw new IllegalArgumentException("固件与当前设备不兼容: versionId=" + (firmware == null ? null : firmware.getId()));
        }
        if (StrUtil.isBlank(firmware.getUrl())) {
            throw new IllegalArgumentException("固件未配置下载地址: versionId=" + firmware.getId());
        }
        if (StrUtil.isBlank(firmware.getVersion())) {
            throw new IllegalArgumentException("固件未配置固件版本: versionId=" + firmware.getId());
        }
        if (Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            try {
                GatewayFirmwareVersionCodec.toFirmwareVersionByte(firmware.getVersion());
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("网关固件版本无法转换为F1/09的1Byte HEX: versionId="
                        + firmware.getId() + ", version=" + firmware.getVersion() + "; " + ex.getMessage(), ex);
            }
        }
    }

    private boolean isUpgradeFirmwareCompatible(VersionDO firmware, DeviceDO device) {
        if (firmware == null || device == null) return false;
        if (firmware.getDeviceType() != null && device.getDeviceType() != null
                && !Objects.equals(firmware.getDeviceType(), device.getDeviceType())) return false;
        if (firmware.getModelId() != null && device.getModelId() != null
                && !Objects.equals(firmware.getModelId(), device.getModelId())) return false;
        if (StrUtil.isNotBlank(firmware.getDeviceModel()) && StrUtil.isNotBlank(device.getHardwareVersion())
                && !Objects.equals(normalizeVersion(firmware.getDeviceModel()), normalizeVersion(device.getHardwareVersion()))) return false;
        // 网关 F1/09 已改为使用 version.version 的固件版本编码；version.protocol 仅保留为固件元数据，不能拿当前协议版本阻断网关升级。
        if (!Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)
                && StrUtil.isNotBlank(firmware.getProtocol()) && StrUtil.isNotBlank(device.getProtocolVersion())
                && !Objects.equals(normalizeVersion(firmware.getProtocol()), normalizeVersion(device.getProtocolVersion()))) return false;
        return true;
    }

    /**
     * OTA 候选查询：网关的 protocol 是目标下发值，不能用设备当前 protocolVersion 过滤。
     */
    private List<VersionDO> selectUpgradeFirmwareCandidates(DeviceDO device, String protocolVersion, String hardwareVersion) {
        if (Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return versionMapper.selectGatewayOtaEnabledList(
                    device.getModelId(), device.getDeviceType(), hardwareVersion);
        }
        return versionMapper.selectCompatibleEnabledList(
                device.getModelId(), protocolVersion, hardwareVersion);
    }

    private boolean isProdRuntime() {
        if (environment == null) return false;
        for (String profile : environment.getActiveProfiles()) {
            if ("prod".equalsIgnoreCase(profile)) {
                return true;
            }
        }
        return false;
    }

    private DeviceDO resolveUpgradeDevice(SelfIotUpgradeReqVO reqVO) {
        if (reqVO == null) {
            throw new IllegalArgumentException("OTA请求不能为空");
        }
        if (reqVO.getDeviceId() != null) {
            DeviceDO device = deviceMapper.selectById(reqVO.getDeviceId());
            if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
                throw new IllegalArgumentException("设备不存在: deviceId=" + reqVO.getDeviceId());
            }
            return device;
        }
        if (reqVO.getBindId() != null) {
            RoomDeviceBindDO bind = requireBind(reqVO.getBindId());
            DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
            if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
                throw new IllegalArgumentException("设备不存在: deviceId=" + bind.getDeviceId());
            }
            return device;
        }
        throw new IllegalArgumentException("OTA升级必须传 deviceId；旧版调用可继续传 bindId");
    }

    private void requireUpgradePermission(DeviceDO device, RoomDeviceBindDO activeBind,
                                          SelfIotGatewayTopologyDO topology) {
        Long storeId = activeBind == null ? null : activeBind.getStoreId();
        if (storeId == null && topology != null) {
            storeId = topology.getStoreId();
        }
        if (storeId != null) {
            requireStorePermission(storeId);
            return;
        }
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        if (loginUserId == null || userStoreService == null || !userStoreService.isPlatformRoleUser(loginUserId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    @Override
    public SelfIotFirmwareOptionRespVO getLatestReleaseFirmware(Long deviceId) {
        // 兼容旧接口，但 release 只允许 prod 暴露。
        if (!isProdRuntime()) {
            return null;
        }
        if (deviceId == null) {
            throw new IllegalArgumentException("deviceId不能为空");
        }
        DeviceDO device = deviceMapper.selectById(deviceId);
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            throw new IllegalArgumentException("设备不存在: deviceId=" + deviceId);
        }

        SelfIotGatewayTopologyDO topology = Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)
                ? null : topologyMapper.selectActiveByChildDeviceId(device.getId());
        RoomDeviceBindDO activeBind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
        requireUpgradePermission(device, activeBind, topology);

        String hardwareVersion = normalizeVersion(device.getHardwareVersion());
        String protocolVersion = normalizeVersion(device.getProtocolVersion());
        if (device.getModelId() == null
                && (StrUtil.isBlank(hardwareVersion)
                || (!Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY) && StrUtil.isBlank(protocolVersion)))) {
            return null;
        }
        for (VersionDO candidate : selectUpgradeFirmwareCandidates(device, protocolVersion, hardwareVersion)) {
            if (!"release".equalsIgnoreCase(StrUtil.blankToDefault(candidate.getReleaseType(), ""))) continue;
            if (!isUpgradeFirmwareCompatible(candidate, device)) continue;
            if (StrUtil.isBlank(candidate.getUrl()) || StrUtil.isBlank(candidate.getVersion())) continue;
            return toFirmwareOption(candidate);
        }
        return null;
    }

    @Override
    public List<SelfIotFirmwareOptionRespVO> listUpgradeFirmwareOptions(Long deviceId) {
        if (deviceId == null) {
            throw new IllegalArgumentException("deviceId不能为空");
        }
        DeviceDO device = deviceMapper.selectById(deviceId);
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            throw new IllegalArgumentException("设备不存在: deviceId=" + deviceId);
        }

        SelfIotGatewayTopologyDO topology = Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)
                ? null : topologyMapper.selectActiveByChildDeviceId(device.getId());
        RoomDeviceBindDO activeBind = roomDeviceBindMapper.selectActiveByDeviceId(device.getId());
        requireUpgradePermission(device, activeBind, topology);

        String hardwareVersion = normalizeVersion(device.getHardwareVersion());
        String protocolVersion = normalizeVersion(device.getProtocolVersion());
        if (device.getModelId() == null
                && (StrUtil.isBlank(hardwareVersion)
                || (!Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY) && StrUtil.isBlank(protocolVersion)))) {
            return Collections.emptyList();
        }

        List<VersionDO> candidates = selectUpgradeFirmwareCandidates(device, protocolVersion, hardwareVersion);
        List<SelfIotFirmwareOptionRespVO> result = new ArrayList<>();

        if (isProdRuntime()) {
            // prod：只暴露当前兼容范围内按 id 倒序的第一条 release，不允许 test。
            for (VersionDO firmware : candidates) {
                if (!"release".equalsIgnoreCase(StrUtil.blankToDefault(firmware.getReleaseType(), ""))) continue;
                if (!isUpgradeFirmwareCompatible(firmware, device)) continue;
                if (StrUtil.isBlank(firmware.getUrl()) || StrUtil.isBlank(firmware.getVersion())) continue;
                result.add(toFirmwareOption(firmware));
                break;
            }
            return result;
        }

        // dev/test/stage 等非生产环境：可以有多个 test，绝不返回 release。
        for (VersionDO firmware : candidates) {
            if (!"test".equalsIgnoreCase(StrUtil.blankToDefault(firmware.getReleaseType(), ""))) continue;
            if (!isUpgradeFirmwareCompatible(firmware, device)) continue;
            if (StrUtil.isBlank(firmware.getUrl()) || StrUtil.isBlank(firmware.getVersion())) continue;
            result.add(toFirmwareOption(firmware));
        }
        return result;
    }

    @Override
    public List<SelfIotFirmwareOptionRespVO> listCompatibleFirmwares(Long bindId) {
        RoomDeviceBindDO bind = requireBind(bindId);
        requireStorePermission(bind.getStoreId());
        DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
        List<SelfIotFirmwareOptionRespVO> result = new ArrayList<>();
        Long modelId = device == null ? null : device.getModelId();
        String protocolVersion = device == null ? null : device.getProtocolVersion();
        String hardwareVersion = device == null ? null : device.getHardwareVersion();
        for (VersionDO firmware : versionMapper.selectCompatibleEnabledList(modelId,
                normalizeVersion(protocolVersion), normalizeVersion(hardwareVersion))) {
            if (!firmwareCompatible(firmware, bind, device)) continue;
            result.add(toFirmwareOption(firmware));
        }
        return result;
    }

    private SelfIotFirmwareOptionRespVO toFirmwareOption(VersionDO firmware) {
        SelfIotFirmwareOptionRespVO vo = new SelfIotFirmwareOptionRespVO();
        vo.setId(firmware.getId());
        vo.setFirmwareName(firmware.getAlias());
        vo.setCategoryId(firmware.getCategoryId());
        vo.setCategoryName(firmware.getCategoryName());
        vo.setProductId(firmware.getProductId());
        vo.setModelId(firmware.getModelId());
        vo.setDeviceType(firmware.getDeviceType());
        vo.setProductName(firmware.getProductName());
        vo.setHardwareVersion(firmware.getDeviceModel());
        vo.setProtocolVersion(firmware.getProtocol());
        vo.setFirmwareVersion(firmware.getVersion());
        vo.setReleaseType(firmware.getReleaseType());
        vo.setFileUrl(firmware.getUrl());
        vo.setFileSize(firmware.getFileSizeBytes());
        vo.setFileMd5(firmware.getFileMd5());
        vo.setUpgradeMode(firmware.getUpgradeMode());
        return vo;
    }

    @Override
    public SelfIotOtaTaskRespVO getOtaTask(String taskNo) {
        SelfIotOtaTaskDO task = otaTaskMapper.selectByTaskNo(taskNo);
        if (task == null) throw new IllegalArgumentException("OTA任务不存在: " + taskNo);
        RoomDeviceBindDO bind = requireBind(task.getBindId());
        requireStorePermission(bind.getStoreId());
        return otaManager.toResp(task);
    }

    @Override
    public List<SelfIotOtaTaskRespVO> listOtaTasks(Long bindId, Integer limit) {
        RoomDeviceBindDO bind = requireBind(bindId);
        requireStorePermission(bind.getStoreId());
        int safeLimit = limit == null ? 10 : Math.max(1, Math.min(limit, 100));
        List<SelfIotOtaTaskRespVO> result = new ArrayList<>();
        for (SelfIotOtaTaskDO task : otaTaskMapper.selectRecentByBindId(bindId, safeLimit)) {
            result.add(otaManager.toResp(task));
        }
        return result;
    }

    private boolean firmwareCompatible(VersionDO firmware, RoomDeviceBindDO bind, DeviceDO device) {
        if (firmware == null) return false;
        if (firmware.getDeviceType() != null && !Objects.equals(firmware.getDeviceType(), bind.getDeviceType())) return false;
        if (device != null && firmware.getModelId() != null && device.getModelId() != null
                && !Objects.equals(firmware.getModelId(), device.getModelId())) return false;
        if (StrUtil.isNotBlank(firmware.getProductName()) && StrUtil.isNotBlank(bind.getProductName())
                && !firmware.getProductName().trim().equalsIgnoreCase(bind.getProductName().trim())) return false;
        if (device != null && StrUtil.isNotBlank(firmware.getDeviceModel()) && StrUtil.isNotBlank(device.getHardwareVersion())
                && !normalizeVersion(firmware.getDeviceModel()).equals(normalizeVersion(device.getHardwareVersion()))) return false;
        if (device != null && !Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY)
                && StrUtil.isNotBlank(firmware.getProtocol()) && StrUtil.isNotBlank(device.getProtocolVersion())
                && !normalizeVersion(firmware.getProtocol()).equals(normalizeVersion(device.getProtocolVersion()))) return false;
        return StrUtil.isNotBlank(firmware.getUrl())
                && StrUtil.isNotBlank(firmware.getVersion());
    }

    /**
     * 子设备绑定时解析房间网关。
     *
     * 未指定 gatewayBindId 时，为兼容旧流程仍自动取当前房间唯一有效网关；
     * 显式指定 gatewayBindId 时，只要求网关与子设备属于同门店，不再要求同房间，
     * 从而支持楼层/区域网关管理多个房间中的门锁或其它网关子设备。
     */
    private RoomDeviceBindDO resolveGatewayBind(SelfIotBindReqVO reqVO) {
        RoomDeviceBindDO gatewayBind;
        if (reqVO.getGatewayBindId() != null) {
            gatewayBind = roomDeviceBindMapper.selectActiveGatewayByStoreAndBindId(reqVO.getStoreId(), reqVO.getGatewayBindId());
        } else {
            gatewayBind = roomDeviceBindMapper.selectActiveGatewayByRoom(reqVO.getStoreId(), reqVO.getRoomId());
        }
        if (gatewayBind == null) {
            throw exception(SELF_IOT_GATEWAY_REQUIRED);
        }
        if (StrUtil.isNotBlank(reqVO.getGatewayMac()) && !Objects.equals(normalizeMac(reqVO.getGatewayMac()), gatewayBind.getDeviceMac())) {
            throw exception(SELF_IOT_GATEWAY_MAC_NOT_MATCH);
        }
        return gatewayBind;
    }

    /**
     * 从 h_device 加载并校验设备主数据。
     *
     * 绑定弹窗可以按 MAC/SN/名称模糊搜索设备，但最终保存必须落到一个确定的 h_device.id + deviceMac；
     * 这里再次校验设备类型、协议版本、硬件版本和用户选择的型号一致，避免前端传参被篡改。
     */
    private DeviceDO loadAndValidateDevice(SelfIotBindReqVO reqVO, DeviceModelDO model, String mac) {
        DeviceDO device = reqVO.getDeviceId() == null ? deviceMapper.selectByDeviceMac(mac) : deviceMapper.selectById(reqVO.getDeviceId());
        if (device == null || Boolean.TRUE.equals(device.getDeleted())) {
            throw exception0(SELF_IOT_DEVICE_MASTER_NOT_EXISTS.getCode(), "设备主数据不存在，请先录入该设备MAC，再进行房间绑定：{}", mac);
        }
        if (StrUtil.isNotBlank(device.getDeviceMac()) && !Objects.equals(normalizeMac(device.getDeviceMac()), mac)) {
            throw exception(SELF_IOT_DEVICE_ID_MAC_NOT_MATCH);
        }
        if (device.getStatus() != null && device.getStatus() != 1) {
            throw exception0(SELF_IOT_DEVICE_DISABLED.getCode(), "设备状态不是正常状态，不能绑定。当前状态={}", device.getStatus());
        }
        if (!Objects.equals(device.getDeviceType(), reqVO.getDeviceType())) {
            throw exception0(SELF_IOT_DEVICE_TYPE_NOT_MATCH.getCode(), "设备主数据类型与本次绑定型号不一致。设备主数据={}，本次选择={}",
                    typeName(device.getDeviceType()), typeName(reqVO.getDeviceType()));
        }
        String reqProtocol = normalizeVersion(reqVO.getProtocolVersion());
        String reqHardware = normalizeVersion(reqVO.getHardwareVersion());
        String deviceProtocol = normalizeVersion(device.getProtocolVersion());
        String deviceHardware = normalizeVersion(device.getHardwareVersion());
        if (!Objects.equals(deviceProtocol, reqProtocol) || !Objects.equals(deviceHardware, reqHardware)) {
            throw exception0(SELF_IOT_DEVICE_MODEL_NOT_MATCH.getCode(), "设备主数据型号与本次选择不匹配。设备主数据=协议{}/硬件{}，本次选择=协议{}/硬件{}",
                    firstNonBlank(deviceProtocol, "空"), firstNonBlank(deviceHardware, "空"), reqProtocol, reqHardware);
        }

        device.setModelId(model.getId());
        device.setDeviceSn(firstNonBlank(reqVO.getDeviceSn(), device.getDeviceSn()));
        device.setDeviceName(firstNonBlank(reqVO.getDeviceName(), device.getDeviceName()));
        device.setProductName(firstNonBlank(reqVO.getProductName(), model.getProductName()));
        device.setProtocolVersion(reqProtocol);
        device.setHardwareVersion(reqHardware);
        device.setFirmwareVersion(firstNonBlank(reqVO.getFirmwareVersion(), device.getFirmwareVersion()));
        device.setHardwareConfig(model.getHardwareConfig());
        device.setFunctionDesc(model.getFunctionDesc());
        device.setBindStatus(1);
        deviceMapper.updateById(device);
        return device;
    }

    private RoomDeviceBindDO buildBind(SelfIotBindReqVO reqVO, RoomDO room, DeviceModelDO model, DeviceDO device,
                                       String bindRole, RoomDeviceBindDO gatewayBind) {
        RoomDeviceBindDO bind = new RoomDeviceBindDO();
        bind.setStoreId(reqVO.getStoreId());
        bind.setRoomId(reqVO.getRoomId());
        bind.setBuildId(room.getBuildId());
        bind.setFloorId(room.getFloorId());
        bind.setDeviceId(device.getId());
        bind.setModelId(model.getId());
        bind.setDeviceMac(device.getDeviceMac());
        bind.setDeviceSn(device.getDeviceSn());
        bind.setDeviceType(device.getDeviceType());
        bind.setProductName(device.getProductName());
        bind.setBindRole(bindRole);
        bind.setPositionNo(reqVO.getPositionNo() == null ? 1 : reqVO.getPositionNo());
        bind.setPrimaryFlag(Objects.equals(device.getDeviceType(), DEVICE_TYPE_GATEWAY) ? 1 : (reqVO.getPrimaryFlag() == null ? 0 : reqVO.getPrimaryFlag()));
        if (gatewayBind != null) {
            bind.setGatewayBindId(gatewayBind.getId());
            bind.setGatewayDeviceId(gatewayBind.getDeviceId());
            bind.setGatewayMac(gatewayBind.getDeviceMac());
        }
        bind.setBindSource(BIND_SOURCE_SELF);
        bind.setControlChannel(StrUtil.blankToDefault(model.getControlChannelDefault(), CHANNEL_SELF_GATEWAY));
        bind.setBindTime(LocalDateTime.now());
        bind.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        bind.setOperatorName(operatorName());
        bind.setRemark(reqVO.getRemark());
        bind.setCreator(operatorName());
        bind.setUpdater(operatorName());
        bind.setCreateTime(LocalDateTime.now());
        bind.setUpdateTime(LocalDateTime.now());
        bind.setDeleted(false);
        return bind;
    }

    /**
     * 使用显式网关创建命令。业务校验留在本Service，命令创建/commandId/持久化/投递统一交给 GatewayCommandService。
     */
    private SelfIotCommandRespVO createAndDispatchCommandWithGateway(RoomDeviceBindDO bind,
                                                                      RoomDeviceBindDO gateway,
                                                                      String commandType,
                                                                      String commandName,
                                                                      String action,
                                                                      Object payload,
                                                                      Integer expireSeconds) {
        GatewayCommandRequest request = new GatewayCommandRequest();
        fillCommonCommandContext(request, bind, gateway);
        request.setCommandType(commandType);
        request.setCommandName(commandName);
        request.setAction(action);
        request.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        request.setPayload(payload);
        request.setExpireSeconds(expireSeconds == null ? 60 : expireSeconds);
        request.setResultMsg("绑定关系命令已进入公共GatewayCommandService；平台关系等待网关业务回执后再提交");
        SelfIotCommandDO command = gatewayCommandService.submit(request);
        return toCommandResp(command);
    }

    /** 创建正式业务命令并统一进入 GatewayCommandService。 */
    private SelfIotCommandRespVO createAndDispatchCommand(RoomDeviceBindDO bind, String commandType, String commandName,
                                                          String action, Object payload, Integer expireSeconds) {
        return createAndDispatchCommand(bind, commandType, commandName, action, payload, expireSeconds, null);
    }

    private SelfIotCommandRespVO createAndDispatchCommand(RoomDeviceBindDO bind, String commandType, String commandName,
                                                          String action, Object payload, Integer expireSeconds,
                                                          Long requestedProtocolCommandId) {
        RoomDeviceBindDO gateway = resolveCommandGateway(bind);
        validateActionTopology(bind, gateway);

        GatewayCommandRequest request = new GatewayCommandRequest();
        fillCommonCommandContext(request, bind, gateway);
        request.setCommandType(commandType);
        request.setCommandName(commandName);
        request.setAction(action);
        request.setSourceType(CommandAckPolicyResolver.SOURCE_BUSINESS);
        request.setPayload(payload);
        request.setExpireSeconds(expireSeconds == null ? 30 : expireSeconds);
        request.setRequestedProtocolCommandId(requestedProtocolCommandId);
        request.setResultMsg("正式业务命令已进入公共GatewayCommandService");
        SelfIotCommandDO command = gatewayCommandService.submit(request);
        return toCommandResp(command);
    }

    private void fillCommonCommandContext(GatewayCommandRequest request, RoomDeviceBindDO bind, RoomDeviceBindDO gateway) {
        request.setStoreId(bind.getStoreId());
        request.setRoomId(bind.getRoomId());
        request.setBindId(bind.getId());
        request.setDeviceId(bind.getDeviceId());
        request.setDeviceMac(bind.getDeviceMac());
        request.setGatewayDeviceId(gateway == null ? null : gateway.getDeviceId());
        request.setGatewayMac(gateway == null ? bind.getDeviceMac() : gateway.getDeviceMac());
    }

    private SelfIotCommandRespVO toCommandResp(SelfIotCommandDO command) {
        SelfIotCommandRespVO resp = new SelfIotCommandRespVO();
        resp.setCommandId(command.getId());
        resp.setCommandNo(command.getCommandNo());
        resp.setProtocolCommandId(command.getProtocolCommandId());
        resp.setProtocolCommandIdHex(command.getProtocolCommandId() == null
                ? null : String.format("%08X", command.getProtocolCommandId() & 0xFFFFFFFFL));
        resp.setStatus(command.getStatus());
        resp.setAckMode(command.getAckMode());
        resp.setSourceType(command.getSourceType());
        resp.setMessage(command.getResultMsg());
        return resp;
    }

    private void validateActionTopology(RoomDeviceBindDO bind, RoomDeviceBindDO gateway) {
        if (bind == null || gateway == null) {
            return;
        }
        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            return;
        }
        String gatewayMac = normalizeMac(gateway.getDeviceMac());
        String childMac = normalizeMac(bind.getDeviceMac());
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByGatewayChildMac(gatewayMac, childMac);
        if (topology == null) {
            throw new IllegalArgumentException("子设备尚未建立网关拓扑关系，禁止下发BLE透传/子设备控制：gatewayMac="
                    + gatewayMac + ", childMac=" + childMac);
        }
    }

    private void validateBlePassthroughTarget(String gatewayMac, int cmdType, int cmdSubType, byte[] content) {
        if (cmdType != 0xF3 || cmdSubType != 0x01) {
            return;
        }
        if (content == null || content.length < 6) {
            throw new IllegalArgumentException("F3/01 BLE透传content必须以门锁MAC 6B开头");
        }
        String childMac = LklHexUtils.toHex(Arrays.copyOfRange(content, 0, 6));
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByGatewayChildMac(gatewayMac, childMac);
        if (topology == null) {
            throw new IllegalArgumentException("BLE透传目标门锁不属于当前网关，禁止下发：gatewayMac="
                    + normalizeMac(gatewayMac) + ", lockMac=" + childMac);
        }
    }


    /**
     * 解析实际下发命令的网关。
     *
     * 网关控制自己时直接下发到网关；子设备控制时，通过同门店有效网关代控。
     * 网关与子设备允许处于同门店不同房间。
     */
    private RoomDeviceBindDO resolveCommandGateway(RoomDeviceBindDO bind) {
        RoomDeviceBindDO gateway;
        if (Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            gateway = bind;
        } else {
            if (bind.getGatewayBindId() == null) {
                throw exception(SELF_IOT_COMMAND_GATEWAY_REQUIRED);
            }
            gateway = roomDeviceBindMapper.selectActiveGatewayByStoreAndBindId(
                    bind.getStoreId(), bind.getGatewayBindId());
            if (gateway == null) {
                throw exception(SELF_IOT_COMMAND_GATEWAY_NOT_EXISTS);
            }
        }
        // 远程控制、配置等 MQTT 指令与网关绑定指令保持同一在线判定口径：
        // h_device.online_status 由 EMQX 上下线事件维护，不能再使用 h_self_iot_device_status 的业务快照。
        DeviceDO gatewayDevice = deviceMapper.selectById(gateway.getDeviceId());
        if (gatewayDevice == null || Boolean.TRUE.equals(gatewayDevice.getDeleted())
                || !Objects.equals(gatewayDevice.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw exception(SELF_IOT_COMMAND_GATEWAY_NOT_EXISTS);
        }
        assertGatewayMqttOnline(gatewayDevice);
        return gateway;
    }

    /**
     * 校验网关 MQTT 在线状态。
     *
     * <p>唯一判定源为 h_device.online_status。该字段由 EmqxClientStatusServiceImpl
     * 在 EMQX connected/disconnected 事件到达时实时维护；h_self_iot_device_status
     * 仅作为设备属性/事件运行快照，可能长期没有业务上报，因此不能作为 MQTT 在线门禁。</p>
     */
    private void assertGatewayMqttOnline(DeviceDO gatewayDevice) {
        if (gatewayDevice == null || !Integer.valueOf(1).equals(gatewayDevice.getOnlineStatus())) {
            log.warn("[网关MQTT在线校验失败] gatewayDeviceId={}, gatewayMac={}, hDeviceOnlineStatus={}",
                    gatewayDevice == null ? null : gatewayDevice.getId(),
                    gatewayDevice == null ? null : gatewayDevice.getDeviceMac(),
                    gatewayDevice == null ? null : gatewayDevice.getOnlineStatus());
            throw exception(SELF_IOT_COMMAND_GATEWAY_OFFLINE);
        }
    }

    private RoomDeviceBindDO requireBind(Long bindId) {
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectById(bindId);
        if (bind == null || Boolean.TRUE.equals(bind.getDeleted())) {
            throw exception(SELF_IOT_BIND_NOT_EXISTS);
        }
        return bind;
    }

    private void upsertStatus(DeviceDO device, RoomDeviceBindDO bind, RoomDeviceBindDO gatewayBind, Object payload, Object event) {
        SelfIotDeviceStatusDO status = statusMapper.selectByDeviceId(device.getId());
        if (status == null) {
            status = new SelfIotDeviceStatusDO();
            status.setDeviceId(device.getId());
            status.setDeviceMac(device.getDeviceMac());
            status.setDeleted(false);
        }
        status.setStoreId(bind.getStoreId());
        status.setRoomId(bind.getRoomId());
        status.setBindId(bind.getId());
        status.setGatewayDeviceId(gatewayBind == null ? null : gatewayBind.getDeviceId());
        status.setGatewayMac(gatewayBind == null ? null : gatewayBind.getDeviceMac());
        status.setOnlineStatus(device.getOnlineStatus() == null ? 0 : device.getOnlineStatus());
        status.setWorkStatus(String.valueOf(event));
        status.setFirmwareVersion(device.getFirmwareVersion());
        status.setHardwareVersion(device.getHardwareVersion());
        status.setProtocolVersion(device.getProtocolVersion());
        status.setLastPropertyJson(JsonUtils.toJsonString(payload == null ? Collections.emptyMap() : payload));
        status.setLastReportTime(LocalDateTime.now());
        status.setLastSeenTime(LocalDateTime.now());
        if (status.getId() == null) {
            try {
                statusMapper.insert(status);
            } catch (DuplicateKeyException ex) {
                SelfIotDeviceStatusDO existing = statusMapper.selectByDeviceId(device.getId());
                if (existing != null) {
                    status.setId(existing.getId());
                    statusMapper.updateById(status);
                } else {
                    throw ex;
                }
            }
        } else {
            statusMapper.updateById(status);
        }
    }

    private void insertEvent(DeviceDO device, RoomDeviceBindDO bind, String gatewayMac, String eventType, String eventName, String json, LocalDateTime reportTime) {
        SelfIotDeviceEventDO event = new SelfIotDeviceEventDO();
        event.setDeviceId(device == null ? bind.getDeviceId() : device.getId());
        event.setDeviceMac(device == null ? bind.getDeviceMac() : device.getDeviceMac());
        event.setStoreId(bind.getStoreId());
        event.setRoomId(bind.getRoomId());
        event.setBindId(bind.getId());
        event.setGatewayMac(normalizeMac(gatewayMac));
        event.setEventType(eventType);
        event.setEventName(eventName);
        event.setPayloadJson(json);
        event.setReportTime(reportTime == null ? LocalDateTime.now() : reportTime);
        event.setReceiveTime(LocalDateTime.now());
        event.setDeleted(false);
        eventMapper.insert(event);
    }

    private void saveRecord(RoomDeviceBindDO oldBind, RoomDeviceBindDO newBind, Integer actionType, String remark) {
        RoomDeviceBindDO source = newBind != null ? newBind : oldBind;
        if (source == null) {
            return;
        }
        DeviceBindRecordDO record = new DeviceBindRecordDO();
        record.setDeviceId(source.getDeviceId());
        record.setDeviceMac(source.getDeviceMac());
        record.setDeviceType(source.getDeviceType());
        record.setProductName(source.getProductName());
        record.setActionType(actionType);
        record.setRelationType("ROOM");
        if (oldBind != null) {
            record.setOldBindId(oldBind.getId());
            record.setOldStoreId(oldBind.getStoreId());
            record.setOldRoomId(oldBind.getRoomId());
            record.setOldBuildId(oldBind.getBuildId());
            record.setOldFloorId(oldBind.getFloorId());
        }
        if (newBind != null) {
            record.setNewBindId(newBind.getId());
            record.setNewStoreId(newBind.getStoreId());
            record.setNewRoomId(newBind.getRoomId());
            record.setNewBuildId(newBind.getBuildId());
            record.setNewFloorId(newBind.getFloorId());
        }
        record.setBindRole(source.getBindRole());
        record.setPositionNo(source.getPositionNo());
        record.setPrimaryFlag(source.getPrimaryFlag());
        record.setGatewayBindId(source.getGatewayBindId());
        record.setGatewayDeviceId(source.getGatewayDeviceId());
        record.setGatewayMac(source.getGatewayMac());
        record.setBindSource(source.getBindSource());
        record.setControlChannel(source.getControlChannel());
        record.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
        record.setOperatorName(operatorName());
        record.setRemark(StrUtil.blankToDefault(remark, defaultRecordRemark(actionType)));
        record.setCreator(operatorName());
        record.setUpdater(operatorName());
        record.setCreateTime(LocalDateTime.now());
        record.setUpdateTime(LocalDateTime.now());
        record.setDeleted(false);
        deviceBindRecordMapper.insert(record);
    }

    private SelfIotRoomDeviceRespVO buildRoomDeviceResp(RoomDeviceBindDO bind, SelfIotDeviceStatusDO status) {
        SelfIotRoomDeviceRespVO resp = new SelfIotRoomDeviceRespVO();
        resp.setBindId(bind.getId());
        resp.setStoreId(bind.getStoreId());
        resp.setRoomId(bind.getRoomId());
        resp.setBuildId(bind.getBuildId());
        resp.setFloorId(bind.getFloorId());
        resp.setDeviceId(bind.getDeviceId());
        resp.setDeviceMac(bind.getDeviceMac());
        resp.setDeviceSn(bind.getDeviceSn());
        resp.setProductName(bind.getProductName());
        resp.setDeviceType(bind.getDeviceType());
        resp.setDeviceTypeName(typeName(bind.getDeviceType()));
        resp.setBindRole(bind.getBindRole());
        resp.setBindRoleName(roleName(bind.getBindRole()));
        resp.setPositionNo(bind.getPositionNo());
        resp.setPrimaryFlag(bind.getPrimaryFlag());
        resp.setModelId(bind.getModelId());
        resp.setGatewayBindId(bind.getGatewayBindId());
        resp.setGatewayDeviceId(bind.getGatewayDeviceId());
        resp.setGatewayMac(bind.getGatewayMac());
        resp.setBindSource(bind.getBindSource());
        resp.setBindSourceName(sourceName(bind.getBindSource()));
        resp.setControlChannel(bind.getControlChannel());
        if (!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildBindId(bind.getId());
            if (topology != null) {
                resp.setTopologyId(topology.getId());
                resp.setDirectIndex(topology.getDirectIndex());
                resp.setConfiguredFlag(topology.getConfiguredFlag());
                resp.setDirectConnectStatus(topology.getDirectConnectStatus());
                resp.setLastBroadcastHex(topology.getLastBroadcastHex());
            }
        }
        boolean externalLocked = isBeancommBind(bind);
        resp.setGateway(Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY));
        resp.setSubDevice(!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY));
        resp.setExternalSourceLocked(externalLocked);
        resp.setManageMessage(externalLocked ? "外部同步设备仅展示设备信息和在线状态，不能在本页执行绑定、解绑、配置、升级或控制" : null);
        resp.setCanControl(canControl(bind));
        resp.setCanConfig(canConfig(bind));
        resp.setCanUpgrade(canUpgrade(bind));
        resp.setCanUnbind(canUnbind(bind));
        resp.setControlActions(externalLocked ? Collections.emptyList() : resolveActions(bind.getDeviceType()));
        if (status != null) {
            resp.setGatewayDeviceId(status.getGatewayDeviceId() == null ? resp.getGatewayDeviceId() : status.getGatewayDeviceId());
            resp.setGatewayMac(firstNonBlank(status.getGatewayMac(), resp.getGatewayMac()));
            resp.setOnlineStatus(status.getOnlineStatus());
            resp.setWorkStatus(status.getWorkStatus());
            resp.setPower(status.getPower());
            resp.setSignalStrength(status.getSignalStrength());
            resp.setProtocolVersion(status.getProtocolVersion());
            resp.setHardwareVersion(status.getHardwareVersion());
            resp.setFirmwareVersion(status.getFirmwareVersion());
            resp.setLastProperty(safeParseMap(status.getLastPropertyJson()));
            resp.setLastEvent(safeParseMap(status.getLastEventJson()));
            resp.setLastReportTime(status.getLastReportTime());
            resp.setLastSeenTime(status.getLastSeenTime());
        }

        if (externalLocked) {
            Integer externalOnline = resolveExternalOnlineStatus(bind.getBeancommOnlineStatus());
            if (resp.getOnlineStatus() == null) {
                resp.setOnlineStatus(externalOnline);
            }
            resp.setWorkStatus(firstNonBlank(resp.getWorkStatus(), bind.getBeancommOnlineStatus()));
            if (resp.getLastProperty() == null) {
                resp.setLastProperty(safeParseMap(firstNonBlank(bind.getBeancommLastStatus(), bind.getBeancommRawJson())));
            }
            LocalDateTime reportTime = firstNonNullTime(resp.getLastReportTime(), bind.getBeancommSyncTime(), bind.getUpdateTime(), bind.getBindTime());
            resp.setLastReportTime(reportTime);
            resp.setLastSeenTime(firstNonNullTime(resp.getLastSeenTime(), reportTime));
        }

        DeviceDO device = deviceMapper.selectById(bind.getDeviceId());
        if (device != null) {
            resp.setProtocolVersion(firstNonBlank(resp.getProtocolVersion(), device.getProtocolVersion()));
            resp.setHardwareVersion(firstNonBlank(resp.getHardwareVersion(), device.getHardwareVersion()));
            resp.setFirmwareVersion(firstNonBlank(resp.getFirmwareVersion(), device.getFirmwareVersion()));
            if (resp.getOnlineStatus() == null) {
                resp.setOnlineStatus(device.getOnlineStatus());
            }
        }
        return resp;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> safeParseMap(String json) {
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return JsonUtils.parseObject(json, Map.class);
        } catch (Exception e) {
            log.warn("设备状态JSON解析失败，保留原始文本，json={}", json, e);
            Map<String, Object> fallback = new LinkedHashMap<>();
            fallback.put("raw", json);
            return fallback;
        }
    }

    private Integer resolveExternalOnlineStatus(String status) {
        if (StrUtil.isBlank(status)) {
            return null;
        }
        String value = status.trim().toLowerCase(Locale.ROOT);
        if ("1".equals(value) || "true".equals(value) || "online".equals(value) || "on".equals(value)
                || "在线".equals(status.trim())) {
            return 1;
        }
        if ("0".equals(value) || "false".equals(value) || "offline".equals(value) || "off".equals(value)
                || "离线".equals(status.trim())) {
            return 0;
        }
        return null;
    }

    private LocalDateTime firstNonNullTime(LocalDateTime... values) {
        if (values == null) {
            return null;
        }
        for (LocalDateTime value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private void validateModelForRoomBind(DeviceModelDO model) {
        if (model == null) {
            throw exception(SELF_IOT_MODEL_EMPTY);
        }
        Integer level = model.getDeviceLevel() == null ? inferDeviceLevel(model.getDeviceType()) : model.getDeviceLevel();
        Integer roomBindable = model.getRoomBindable() == null ? (Objects.equals(level, 3) ? 0 : 1) : model.getRoomBindable();
        if (Objects.equals(roomBindable, 0)) {
            throw exception0(SELF_IOT_MODEL_NOT_ROOM_BINDABLE.getCode(), "该设备型号不允许绑定到房间：{} / 硬件{}", model.getProductName(), model.getHardwareVersion());
        }
        if (Objects.equals(level, 1) && !Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw exception0(SELF_IOT_MASTER_MODEL_INVALID.getCode(), "主设备当前只允许网关类型，请检查设备型号配置：{}", model.getProductName());
        }
        if (Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY) && !Objects.equals(level, 1)) {
            throw exception(SELF_IOT_GATEWAY_MODEL_LEVEL_INVALID);
        }
    }

    private boolean isGatewayModel(DeviceModelDO model) {
        Integer level = model.getDeviceLevel() == null ? inferDeviceLevel(model.getDeviceType()) : model.getDeviceLevel();
        return Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY) && Objects.equals(level, 1);
    }

    private int inferDeviceLevel(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) {
            return 1;
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_CARD_READER)) {
            return 3;
        }
        return 2;
    }

    private void assertGatewayControlTarget(RoomDeviceBindDO bind) {
        if (!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_GATEWAY)) {
            throw exception(SELF_IOT_CONTROL_ONLY_GATEWAY);
        }
    }

    private void validateBindSlot(SelfIotBindReqVO reqVO, DeviceModelDO model, String bindRole, String mac) {
        int positionNo = reqVO.getPositionNo() == null ? 1 : reqVO.getPositionNo();
        if (Objects.equals(model.getDeviceType(), DEVICE_TYPE_GATEWAY) && positionNo != 1) {
            throw exception0(SELF_IOT_ROOM_TYPE_ALREADY_BIND.getCode(), "网关固定使用 positionNo=1，当前={}", positionNo);
        }
        if (Objects.equals(model.getDeviceType(), DEVICE_TYPE_LOCK) && (positionNo < 1 || positionNo > MAX_GATEWAY_DIRECT_LOCKS)) {
            throw exception0(SELF_IOT_ROOM_TYPE_ALREADY_BIND.getCode(), "一个网关当前最多直连 {} 把门锁，门锁槽位必须为1~{}，当前={}",
                    MAX_GATEWAY_DIRECT_LOCKS, MAX_GATEWAY_DIRECT_LOCKS, positionNo);
        }
        RoomDeviceBindDO sameSlotBind = roomDeviceBindMapper.selectActiveByRoomRolePosition(reqVO.getStoreId(), reqVO.getRoomId(), bindRole, positionNo);
        if (sameSlotBind != null && !Objects.equals(normalizeMac(sameSlotBind.getDeviceMac()), mac)) {
            String source = isBeancommBind(sameSlotBind) ? "外部系统同步" : "本系统绑定";
            throw exception0(SELF_IOT_ROOM_TYPE_ALREADY_BIND.getCode(), "当前房间已存在同角色同槽位设备，管理方式={}，角色={}，槽位={}，bindId={}",
                    source, roleName(bindRole), positionNo, sameSlotBind.getId());
        }
    }

    private Map<String, Object> defaultChildConfigPayload(RoomDeviceBindDO bind) {
        if (!Objects.equals(bind.getDeviceType(), DEVICE_TYPE_LOCK)) {
            throw new UnsupportedOperationException("F004只用于已确认的BLE直连门锁配置，其它子设备请使用对应协议");
        }
        SelfIotGatewayTopologyDO topology = topologyMapper.selectActiveByChildDeviceId(bind.getDeviceId());
        if (topology == null || !"BLE_DIRECT".equals(topology.getLinkMode()) || topology.getSlotNo() == null) {
            throw new IllegalStateException("门锁尚未分配网关F004直连槽位，不能下发BLE直连配置");
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("gatewayMac", bind.getGatewayMac());
        payload.put("targetMac", bind.getDeviceMac());
        payload.put("childMac", bind.getDeviceMac());
        payload.put("deviceType", bind.getDeviceType());
        // positionNo 是房间内业务槽位；F004 使用 topology.slotNo（网关范围全局槽位）。
        payload.put("positionNo", topology.getSlotNo());
        payload.put("directIndex", topology.getDirectIndex());
        payload.put("configProtocol", "F004_SLOT+MAC");
        return payload;
    }

    private void assertSelfManaged(RoomDeviceBindDO bind, String operationName) {
        if (isBeancommBind(bind)) {
            throw exception0(SELF_IOT_EXTERNAL_DEVICE_OPERATION_DENIED.getCode(), "外部同步设备仅展示设备信息和在线状态，不能在本页执行{}", operationName);
        }
    }

    private boolean canUnbind(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind);
    }

    private boolean canConfig(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind) && Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY);
    }

    private boolean canUpgrade(RoomDeviceBindDO bind) {
        return !isBeancommBind(bind) && Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY);
    }

    /**
     * 前端是否展示控制动作。
     *
     * 子设备也允许展示控制动作，但实际下发仍走 roomDeviceBind.gatewayBindId 指向的网关。
     */
    private boolean canControl(RoomDeviceBindDO bind) {
        if (isBeancommBind(bind)) {
            return false;
        }
        return Objects.equals(bind.getControlChannel(), CHANNEL_SELF_GATEWAY)
                && !resolveActions(bind.getDeviceType()).isEmpty();
    }

    private void validateAction(Integer deviceType, String action) {
        if (!resolveActions(deviceType).contains(action)) {
            throw exception0(SELF_IOT_ACTION_NOT_SUPPORTED.getCode(), "当前设备类型不支持该动作：{} / {}", typeName(deviceType), action);
        }
    }

    private List<String> resolveActions(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) {
            return Arrays.asList("query_status", "reboot");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK)) {
            return Arrays.asList("open", "close", "query_status");
        }
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) {
            return Arrays.asList("turn_on", "turn_off", "query_status");
        }
        return Collections.emptyList();
    }

    private String resolveBindRole(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK)) return "MASTER_LOCK";
        if (Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)) return "DRY_CONTACT";
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK_MODULE)) return "DOOR_LOCK_MODULE";
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) return "POWER_SWITCH";
        if (Objects.equals(deviceType, DEVICE_TYPE_BLE_485)) return "BLE_485";
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) return "GATEWAY";
        if (Objects.equals(deviceType, DEVICE_TYPE_ELEVATOR)) return "ELEVATOR";
        if (Objects.equals(deviceType, DEVICE_TYPE_ACCESS_CONTROL)) return "ACCESS_CONTROL";
        return "OTHER";
    }

    private String typeName(Integer deviceType) {
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK)) return "门锁";
        if (Objects.equals(deviceType, DEVICE_TYPE_DRY_CONTACT)) return "干接点模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_LOCK_MODULE)) return "门锁模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_POWER_SWITCH)) return "取电开关";
        if (Objects.equals(deviceType, DEVICE_TYPE_BLE_485)) return "蓝牙485模块";
        if (Objects.equals(deviceType, DEVICE_TYPE_CARD_READER)) return "发卡器";
        if (Objects.equals(deviceType, DEVICE_TYPE_GATEWAY)) return "网关";
        if (Objects.equals(deviceType, DEVICE_TYPE_ELEVATOR)) return "梯禁";
        if (Objects.equals(deviceType, DEVICE_TYPE_ACCESS_CONTROL)) return "门禁";
        return "未知设备";
    }

    private String roleName(String role) {
        if ("MASTER_LOCK".equals(role)) return "门锁";
        if ("POWER_SWITCH".equals(role)) return "取电开关";
        if ("GATEWAY".equals(role)) return "网关";
        if ("ACCESS_CONTROL".equals(role)) return "门禁";
        if ("ELEVATOR".equals(role)) return "梯禁";
        if ("BLE_485".equals(role)) return "蓝牙485模块";
        if ("DRY_CONTACT".equals(role)) return "干接点模块";
        if ("DOOR_LOCK_MODULE".equals(role)) return "门锁模块";
        return "其他";
    }

    private String sourceName(Integer source) {
        if (source == null) return "未知";
        if (source == 1) return "本系统绑定";
        if (source == 2) return "外部系统同步";
        if (source == 3) return "工厂导入";
        if (source == 4) return "历史迁移";
        return "未知";
    }

    private boolean isBeancommBind(RoomDeviceBindDO bind) {
        return bind != null && (Objects.equals(bind.getBindSource(), 2)
                || bind.getBeancommSyncStatus() != null && bind.getBeancommSyncStatus() == 1
                || StrUtil.isNotBlank(bind.getBeancommMac())
                || StrUtil.isNotBlank(bind.getBeancommDeviceType()));
    }

    private void requireStorePermission(Long storeId) {
        if (!hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private boolean hasStorePermission(Long storeId) {
        return storeId != null && userStoreService != null && userStoreService.hasStorePermission(storeId);
    }

    private String operatorName() {
        String displayName = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isNotBlank(displayName)) return displayName;
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        return loginUserId == null ? "system" : String.valueOf(loginUserId);
    }

    private String defaultRecordRemark(Integer actionType) {
        if (Objects.equals(actionType, 1)) return "本系统绑定设备";
        if (Objects.equals(actionType, 2)) return "本系统解绑设备";
        if (Objects.equals(actionType, 3)) return "本系统换绑设备";
        return "本系统设备绑定操作";
    }

    private static String normalizeMac(String mac) {
        return mac == null ? null : mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    private static String normalizeVersion(String value) {
        return value == null ? null : value.trim().replace("0x", "").replace("0X", "").toUpperCase();
    }

    private static String firstNonBlank(String a, String b) {
        return StrUtil.isNotBlank(a) ? a : b;
    }
}
