package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventHandleReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventPageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventDetailReqVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventDetailRespVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomclean.RoomCleanMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertStatusEnum;
import com.nexloko.lkl.module.hotel.enums.alert.NotifyStatusEnum;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LockPhysicalRecordParser;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventStatsRespVO;

import javax.annotation.Resource;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Validated
@Slf4j
public class AlertEventServiceImpl implements AlertEventService {

    /**
     * 飞房第一种情况：反锁信号开启后，超过 40 分钟没有检测到反锁取消信号。
     */
    private static final int FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES = 40;

    /**
     *  飞房第二种情况：非入住期间外开成功后，持续逗留/通电 1 小时以上。
     */
    private static final int FLY_ROOM_STAY_OVER_MINUTES = 60;

    /**
     * 飞房历史回看窗口，避免只看当前一条日志导致 40 分钟/1 小时这种延迟条件无法识别。
     */
    private static final int FLY_ROOM_HISTORY_LOOK_BACK_MINUTES = 24 * 60;

    /**
     * 清洁工单兜底窗口：事件前后短时间内存在清洁记录时，不按“无工单飞房”处理。
     */
    private static final int CLEAN_WORK_ORDER_LOOK_BACK_MINUTES = 180;
    private static final int CLEAN_WORK_ORDER_LOOK_FORWARD_MINUTES = 30;

    /**
     * 临时卡“制作 + 开门”组合判断窗口。
     */
    private static final int TEMP_CARD_PAIR_WINDOW_MINUTES = 24 * 60;

    /** 入住通 A4 下发与 B1/B5 蓝牙外开记录的最大关联窗口。 */
    private static final int GUEST_UNLOCK_COMMAND_CORRELATION_MINUTES = 5;

    @Resource
    private AlertEventMapper alertEventMapper;
    @Resource
    private AlertRuleService alertRuleService;
    @Resource
    private NotifyRecordService notifyRecordService;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private RoomTypeMapper roomTypeMapper;
    @Resource
    private RoomCleanMapper roomCleanMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;
    @Resource
    private GuestsMapper guestsMapper;
    @Resource
    private CardRecordMapper cardRecordMapper;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private UserStoreMapper userStoreMapper;
    @Resource
    private AdminUserMapper adminUserMapper;
    @Resource
    private LogMongoRepository logMongoRepository;

    @Resource
    private FlyRoomAccessGuard flyRoomAccessGuard;

    @Override
    public PageResult<AlertEventDO> getEventPage(AlertEventPageReqVO reqVO) {
        PageResult<AlertEventDO> pageResult = alertEventMapper.selectPageScoped(reqVO, flyRoomAccessGuard.scopedStoreIds(reqVO.getStoreId()));
        if (pageResult != null && CollUtil.isNotEmpty(pageResult.getList())) {
            // 历史记录中的 eventBrief 可能还是旧版“泛化说明”。
            // 返回给前端前统一根据 eventContent 重新生成用户可读摘要，不改动原始技术内容。
            pageResult.getList().forEach(event -> event.setEventBrief(resolveEventBrief(event)));
        }
        return pageResult;
    }

    @Override
    public AlertEventDO getEvent(Long id) {
        AlertEventDO event = alertEventMapper.selectById(id);
        if (event != null) flyRoomAccessGuard.assertStore(event.getStoreId());
        if (event != null) {
            event.setEventBrief(resolveEventBrief(event));
        }
        return event;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleEvent(AlertEventHandleReqVO reqVO) {
        AlertEventDO existing = alertEventMapper.selectById(reqVO.getId());
        if (existing == null) throw FlyRoomAccessGuard.forbidden();
        flyRoomAccessGuard.assertStore(existing.getStoreId());
        String username;
        Long userId;
        try {
            username = SecurityFrameworkUtils.getLoginUsername();
            userId = SecurityFrameworkUtils.getLoginUserId();
        } catch (Exception ex) {
            username = "system";
            userId = null;
        }
        alertEventMapper.update(null, new LambdaUpdateWrapper<AlertEventDO>()
                .set(AlertEventDO::getStatus, reqVO.getStatus())
                .set(AlertEventDO::getHandleUserId, userId)
                .set(AlertEventDO::getHandleUserName, username)
                .set(AlertEventDO::getHandleTime, LocalDateTime.now())
                .set(AlertEventDO::getHandleRemark, reqVO.getHandleRemark())
                .eq(AlertEventDO::getId, reqVO.getId())
                .eq(AlertEventDO::getStoreId, existing.getStoreId())
                .eq(AlertEventDO::getDeleted, false));
    }

    @Override
    public void detectByLockLog(LogDO logDO) {
        try {
            detectByLockLogStrict(logDO);
        } catch (Exception ex) {
            log.warn("[detectByLockLog][飞房/异常告警识别失败 logId={}, reason={}]",
                    logDO == null ? null : logDO.getId(), ex.getMessage(), ex);
        }
    }

    /** Strict version: new durable MySQL->Mongo projection records any exception for retry. */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void detectByLockLogStrict(LogDO logDO) {
        if (logDO == null || logDO.getStoreId() == null) return;
        AlertContext context = buildContext(logDO);
        List<AlertCandidate> candidates = buildCandidates(context);
        if (CollUtil.isEmpty(candidates)) {
            return;
        }
        // 必须查询启用+停用规则，门店停用规则才能真正覆盖全局启用规则。
        List<AlertRuleDO> rules = alertRuleService.getApplicableRules(logDO.getStoreId());
        for (AlertCandidate candidate : candidates) {
            AlertRuleDO rule = findEffectiveRule(rules, logDO.getStoreId(), candidate.getEventType());
            if (rule != null && !Integer.valueOf(1).equals(rule.getEnableStatus())) {
                log.info("[detectByLockLog][门店有效规则已停用，跳过 eventType={}, storeId={}, ruleId={}]",
                        candidate.getEventType(), logDO.getStoreId(), rule.getId());
                continue;
            }
            if (rule == null) {
                // 没有任何门店/全局规则时，只落告警事件，不允许“凭代码默认值”静默开启微信推送。
                // 是否推送必须由数据库规则显式配置，避免新门店或漏初始化门店意外通知。
                rule = buildRuntimeDefaultRule(candidate.getEventType(), candidate.getEventLevel());
            }
            applySameEventGlobalTemplate(rule, findGlobalRule(rules, candidate.getEventType()));
            createEventIfNeeded(context, candidate, rule);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer scanDisconnectedLocks(Integer minutes, Integer limit) {
        // 为避免多租户大库误扫，保留兼容入口但不做全库扫描。
        // 真实使用请调用 scanDisconnectedLocks(storeId, minutes, limit)，或配置 lockDisconnectedScanJob 参数。
        return 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer scanDisconnectedLocks(Long storeId, Integer minutes, Integer limit) {
        //  当前未要求“门锁长期未连接”作为服务号推送/告警条件，这里保留接口兼容但不再生成告警，避免无关条件继续推送。
        log.info("[scanDisconnectedLocks][已跳过][未配置门锁长期未连接告警条件 storeId={}, minutes={}, limit={}]", storeId, minutes, limit);
        return 0;
    }

    

    private AlertContext buildContext(LogDO logDO) {
        RoomDeviceBindDO bind = null;

        /* 设备绑定关系必须带 storeId，避免多门店/历史解绑数据串房。 */
        if (StrUtil.isNotBlank(logDO.getDeviceMac())) {
            bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(logDO.getStoreId(), logDO.getDeviceMac());
        }
        if (bind == null && logDO.getDeviceId() != null) {
            bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceId(logDO.getStoreId(), logDO.getDeviceId());
        }

        RoomDO room = null;
        if (bind != null && bind.getRoomId() != null) {
            RoomDO bindRoom = roomMapper.selectById(bind.getRoomId());
            if (bindRoom != null && Objects.equals(logDO.getStoreId(), bindRoom.getStoreId())) {
                room = bindRoom;
            }
        }
        if (room == null && StrUtil.isNotBlank(logDO.getRoom())) {
            room = roomMapper.selectByStoreIdAndRoomNoForAlert(logDO.getStoreId(), logDO.getRoom());
        }

        LocalDateTime eventTime = firstTime(logDO);
        OccupancyResolution occupancy = resolveOccupancy(logDO.getStoreId(), room, eventTime);
        LiveOrderDO activeOrder = occupancy.getOrder();
        String roomNo = room != null ? firstNotBlank(room.getNum(), room.getNickNum(), logDO.getRoom()) : logDO.getRoom();
        String text = mergeText(logDO);
        LockPhysicalRecordParser.ParseResult physicalRecord = LockPhysicalRecordParser.parse(logDO);

        boolean hasCleanWorkOrder = room != null && room.getId() != null && eventTime != null
                && roomCleanMapper.existsCleanWorkOrderForAlert(
                logDO.getStoreId(), room.getId(), eventTime,
                CLEAN_WORK_ORDER_LOOK_BACK_MINUTES, CLEAN_WORK_ORDER_LOOK_FORWARD_MINUTES);

        LocalDateTime previousSuccessfulUnlockTime = findPreviousSuccessfulUnlockTime(
                logDO, bind, room, eventTime, FLY_ROOM_STAY_OVER_MINUTES);
        Long minutesSincePreviousUnlock = null;
        if (previousSuccessfulUnlockTime != null && eventTime != null) {
            minutesSincePreviousUnlock = ChronoUnit.MINUTES.between(previousSuccessfulUnlockTime, eventTime);
        }

        return new AlertContext(logDO, bind, room, activeOrder, occupancy.getState(), occupancy.getReason(),
                roomNo, eventTime, text, physicalRecord, hasCleanWorkOrder,
                previousSuccessfulUnlockTime, minutesSincePreviousUnlock);
    }

    private OccupancyResolution resolveOccupancy(Long storeId, RoomDO room, LocalDateTime eventTime) {
        if (storeId == null || room == null || room.getId() == null || eventTime == null) {
            return OccupancyResolution.unknown("房间或门锁事件时间无法确认");
        }
        List<LiveOrderDO> orders = liveOrderMapper.selectCoveringOrdersForAlert(storeId, room.getId(), eventTime);
        if (CollUtil.isEmpty(orders)) {
            return OccupancyResolution.nonStay();
        }
        if (orders.size() == 1) {
            return OccupancyResolution.stay(orders.get(0));
        }
        log.error("[resolveOccupancy][同一房间事件时间存在重叠入住单，停止飞房判定 storeId={}, roomId={}, eventTime={}, orderIds={}]",
                storeId, room.getId(), eventTime, orders);
        return OccupancyResolution.unknown("同一时间存在重叠入住单");
    }

    private List<AlertCandidate> buildCandidates(AlertContext context) {
        List<AlertCandidate> list = new ArrayList<AlertCandidate>();
        if (context == null || context.getLogDO() == null) {
            return list;
        }

        LogDO logDO = context.getLogDO();
        String text = context.getText();

        /*
         * 严格按 《服务号推送内容以及飞防逻辑设计》触发：
         * 1. 设备告警只认 B1 物理记录（RCU 上报的 B5 按 B1 兼容物理记录处理），不再用 B0/B4 文本或“电量<=40%”兜底误触发；
         * 2. 飞房只保留两条流程图条件；
         * 3. 外开/入住期非客人开锁只认 B1/B5 的外开动作 + 操作模式，不再把后台关键字、蓝牙关键字等泛化为告警。
         */
        String platformSource = normalizePlatformSource(logDO);
        boolean factoryTest = LockLogPlatformConstants.PLATFORM_FACTORY_TEST.equals(platformSource);
        LockPhysicalRecordParser.ParseResult physicalRecord = context.getPhysicalRecord();
        boolean PhysicalLog = physicalRecord != null && physicalRecord.isValid();
        boolean noActiveOrder = OccupancyState.NON_STAY.equals(context.getOccupancyState());
        boolean hasActiveOrder = OccupancyState.STAY.equals(context.getOccupancyState());
        String physicalActionCode = PhysicalLog ? physicalRecord.getPhysicalActionCode() : null;

        // “查不到订单”不能直接等于“确认非入住”。房间/时间/订单数据异常时，不生成两类高敏感开锁告警。
        if (OccupancyState.UNKNOWN.equals(context.getOccupancyState())) {
            log.warn("[buildCandidates][入住状态未知，跳过飞房及入住/非入住开锁判定 storeId={}, room={}, reason={}, logId={}]",
                    logDO.getStoreId(), context.getRoomNo(), context.getOccupancyReason(), logDO.getId());
        }

        /* 低电量预警：收到门锁 B1 日志，物理模式 0x09 / 0x0A。 */
        if (PhysicalLog && isLowPowerPhysicalAction(physicalActionCode)) {
            Integer power = parsePower(context.getLogDO().getPower(), text);
            list.add(new AlertCandidate(AlertEventTypeEnum.LOW_POWER.getCode(), 1,
                    "低电量预警",
                    power == null ? "门锁剩余电量较低" : "门锁剩余电量" + power + "%"));
        }

        /* 假锁预警：收到门锁 B1 日志，物理模式 0x0B。 */
        if (PhysicalLog && isFakeLockPhysicalAction(physicalActionCode)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.FAKE_LOCK_ALARM.getCode(), 1,
                    "假锁预警",
                    "门没有关紧"));
        }

        /* 操作门锁失败：收到门锁 B1 日志，物理模式 0xE0~0xE3。 */
        if (PhysicalLog && isLockOperationFailedCode(physicalActionCode)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.LOCK_OPERATION_FAILED.getCode(), 1,
                    "操作门锁失败",
                    StrUtil.blankToDefault(resolveLockResultName(physicalActionCode), "操作门锁异常")));
        }

        /* 开锁失败：收到门锁 B1 日志，物理模式 0xE4~0xF0。 */
        if (PhysicalLog && isUnlockFailedCode(physicalActionCode)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.UNLOCK_FAILED.getCode(), 1,
                    "开锁失败",
                    StrUtil.blankToDefault(resolveLockResultName(physicalActionCode), "开锁失败")));
        }

        /* 飞房第一种情况：非入住期间，反锁开启超过 40 分钟没有反锁取消。 */
        if (!factoryTest && noActiveOrder
                && hasAntiLockOnWithoutCancelOverMinutes(context, FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode(), 2,
                    "疑似飞房预警",
                    "在非订单入住期间在房间逗留大于1小时；检测到反锁信号开启后超过 "
                            + FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES + " 分钟未检测到反锁取消信号。"));
        }

        /* 飞房第二种情况：非入住期间，外开成功后 1 小时又有开门信号，或取电持续 1 小时以上。 */
        if (!factoryTest && noActiveOrder
                && hasExternalOpenStayOverMinutes(context, FLY_ROOM_STAY_OVER_MINUTES)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode(), 2,
                    "疑似飞房预警",
                    "在非订单入住期间在房间逗留大于1小时；检测到外开成功后，1小时后收到开门信号或持续通电1小时以上。"));
        }

        /* 非入住时段外开：根据 B1 操作模式位判断外开成功。 */
        if (!factoryTest && noActiveOrder && isExternalOpenSuccess(context)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode(), 1,
                    "非入住时段外开",
                    resolveExternalOpenActionName(logDO, text)));
        }

        /*
         * 入住时段非客人开锁：
         * 1. 本房当前有效房卡 => 客人，不告警；
         * 2. C端住客小程序蓝牙 / C端RCU网络开锁，手机号能匹配当前入住人 => 客人，不告警；
         * 3. B1/B5 的内容字段可能不是 A4 指令序号，不能只靠“content末3B = A4 messageId”做唯一核验，
         *    否则住客真实开门会被误推“入住时段非客人开锁”。
         */
        if (!factoryTest && hasActiveOrder && isExternalOpenSuccess(context)) {
            GuestUnlockJudgement judgement = judgeCurrentGuestUnlock(context);
            if (judgement.isConfirmedNonGuest()) {
                // 业务最终决策：该事件类型不再生成后台告警，也不进入通知链路。
                // 身份判断仍保留，便于日志排查，但这里只记录普通运行日志。
                log.info("[buildCandidates][已屏蔽入住时段非客人开锁事件，不生成后台记录 "
                                + "storeId={}, room={}, logId={}, messageId={}, reason={}]",
                        logDO.getStoreId(), context.getRoomNo(), logDO.getId(), logDO.getMessageId(), judgement.getReason());
            } else if (judgement.isUnknown()) {
                // 高敏感告警必须有“确认非住客”的正向证据。缺手机号、A4未及时入库、数据库暂时异常等
                // 都只能判定为 UNKNOWN，禁止把“没有核验成功”反向解释成“确定是非当前入住人”。
                log.warn("[buildCandidates][住客开锁身份暂无法确认，跳过入住时段非客人开锁通知 "
                                + "storeId={}, room={}, logId={}, messageId={}, reason={}]",
                        logDO.getStoreId(), context.getRoomNo(), logDO.getId(), logDO.getMessageId(), judgement.getReason());
            }
        }

        return distinctByEventType(list);
    }

    

    private void createEventIfNeeded(AlertContext context, AlertCandidate candidate, AlertRuleDO rule) {
        // 公共房型允许不同人员、不同终端频繁开门，不能套用普通客房的飞房告警规则。
        // 在统一落库/通知入口拦截，覆盖 B1/B5 上报、C 端开锁及后续新增的其他开锁来源。
        if (context != null && isPublicRoomType(context)
                && isPublicRoomFlyRoomAlert(candidate == null ? null : candidate.getEventType())) {
            log.info("[createEventIfNeeded][公共房型已屏蔽飞房/开锁告警，不落库、不通知 "
                            + "eventType={}, storeId={}, roomId={}, roomTypeId={}, room={}, logId={}]",
                    candidate == null ? null : candidate.getEventType(),
                    context.getLogDO() == null ? null : context.getLogDO().getStoreId(),
                    context.getRoom() == null ? null : context.getRoom().getId(),
                    context.getRoom() == null ? null : context.getRoom().getTypeId(),
                    context.getRoomNo(),
                    context.getLogDO() == null ? null : context.getLogDO().getId());
            return;
        }
        // 落库前的最终保险：即使未来其他检测逻辑再次产生该候选，也不能写入后台事件表。
        if (candidate != null && AlertEventPersistencePolicy.shouldDiscard(candidate.getEventType())) {
            log.warn("[createEventIfNeeded][已硬屏蔽告警事件，不落库、不通知 eventType={}, storeId={}, room={}, logId={}]",
                    candidate.getEventType(),
                    context == null || context.getLogDO() == null ? null : context.getLogDO().getStoreId(),
                    context == null ? null : context.getRoomNo(),
                    context == null || context.getLogDO() == null ? null : context.getLogDO().getId());
            return;
        }
        if (context == null || context.getEventTime() == null
                || (StrUtil.isBlank(context.getRoomNo()) && StrUtil.isBlank(context.getLogDO().getDeviceMac()))) {
            log.warn("[createEventIfNeeded][缺少事件时间或房间/设备身份，跳过告警 eventType={}, logId={}]",
                    candidate == null ? null : candidate.getEventType(),
                    context == null || context.getLogDO() == null ? null : context.getLogDO().getId());
            return;
        }
        if (context.getLogDO().getId() != null
                && alertEventMapper.existsBySourceLogAndType(context.getLogDO().getId(), candidate.getEventType())) {
            return;
        }
        if (!reachThreshold(context, candidate, rule)) {
            return;
        }
        int silence = rule.getSilenceMinutes() == null || rule.getSilenceMinutes() <= 0 ? 5 : rule.getSilenceMinutes();
        LocalDateTime afterTime = context.getEventTime().minusMinutes(silence);
        AlertEventDO duplicate = alertEventMapper.selectRecentDuplicate(
                context.getLogDO().getStoreId(), context.getRoomNo(), context.getLogDO().getDeviceMac(), candidate.getEventType(), afterTime);
        if (duplicate != null) {
            return;
        }
        String eventContent = buildEventContent(context, candidate);
        String eventBrief = buildUserEventBrief(candidate.getEventType(), candidate.getTitle(), eventContent, context.getRoomNo());
        AlertEventDO event = AlertEventDO.builder()
                .storeId(context.getLogDO().getStoreId())
                .roomId(context.getRoom() == null ? null : context.getRoom().getId())
                .roomNo(context.getRoomNo())
                .deviceMac(context.getLogDO().getDeviceMac())
                .eventType(candidate.getEventType())
                .eventLevel(rule.getEventLevel() == null ? candidate.getEventLevel() : rule.getEventLevel())
                .eventTitle(candidate.getTitle())
                .eventBrief(eventBrief)
                .eventContent(eventContent)
                .sourceLogId(context.getLogDO().getId())
                .sourceMongoId(context.getLogDO().getMongoId())
                .messageId(context.getLogDO().getMessageId())
                .eventTime(context.getEventTime())
                .status(AlertStatusEnum.UNHANDLED)
                .notifyStatus(NotifyStatusEnum.WAITING)
                .build();
        alertEventMapper.insert(event);
        Integer notifyStatus = notifyRecordService.notifyAlertEvent(event, rule);
        alertEventMapper.updateNotifyStatus(event.getId(), notifyStatus == null ? NotifyStatusEnum.WAITING : notifyStatus);
    }


    private boolean reachThreshold(AlertContext context, AlertCandidate candidate, AlertRuleDO rule) {
        if (context == null || candidate == null || rule == null) {
            return true;
        }
        int threshold = rule.getThresholdCount() == null || rule.getThresholdCount() <= 0 ? 1 : rule.getThresholdCount();
        if (threshold <= 1) {
            return true;
        }
        int window = rule.getTimeWindowMinutes() == null || rule.getTimeWindowMinutes() <= 0 ? 5 : rule.getTimeWindowMinutes();
        LocalDateTime eventTime = context.getEventTime() == null ? LocalDateTime.now() : context.getEventTime();
        LocalDateTime beginTime = eventTime.minusMinutes(window);

        List<LogDO> logs = logMongoRepository.selectByRoomLockContextAndStoreIdAndEventTimeRange(
                context.getLogDO().getStoreId(),
                context.getBind() == null ? context.getLogDO().getDeviceMac() : firstNotBlank(context.getBind().getDeviceMac(), context.getLogDO().getDeviceMac()),
                context.getBind() == null ? context.getLogDO().getDeviceId() : context.getBind().getDeviceId(),
                context.getRoom() == null ? context.getLogDO().getRoom() : context.getRoom().getNum(),
                context.getRoom() == null ? null : context.getRoom().getNickNum(),
                beginTime, eventTime);

        int count = 1;
        if (CollUtil.isNotEmpty(logs)) {
            for (LogDO item : logs) {
                if (item == null || isSameLog(context.getLogDO(), item)) {
                    continue;
                }
                if (roughlyMatchesCandidate(context, item, candidate.getEventType())) {
                    count++;
                    if (count >= threshold) {
                        return true;
                    }
                }
            }
        }
        log.info("[reachThreshold][告警未达到阈值 eventType={}, threshold={}, currentCount={}, windowMinutes={}, logId={}]",
                candidate.getEventType(), threshold, count, window, context.getLogDO().getId());
        return false;
    }

    private boolean roughlyMatchesCandidate(AlertContext baseContext, LogDO historyLog, String eventType) {
        AlertContext historyContext = buildThresholdContext(baseContext, historyLog);
        if (historyContext == null) {
            return false;
        }
        String text = historyContext.getText();
        boolean noActiveOrder = OccupancyState.NON_STAY.equals(historyContext.getOccupancyState());
        boolean hasActiveOrder = OccupancyState.STAY.equals(historyContext.getOccupancyState());
        String physicalActionCode = historyContext.getPhysicalRecord() != null
                ? historyContext.getPhysicalRecord().getPhysicalActionCode() : null;

        if (AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode().equals(eventType)) {
            return noActiveOrder
                    && (isExternalOpenSuccess(historyContext)
                    || isAntiLockOn(historyLog, text)
                    || isDoorOpenSignal(historyLog, text)
                    || isPowerOn(text));
        }
        if (AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode().equals(eventType)) {
            return noActiveOrder && isExternalOpenSuccess(historyContext);
        }
        if (AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode().equals(eventType)) {
            return hasActiveOrder && isExternalOpenSuccess(historyContext)
                    && judgeCurrentGuestUnlock(historyContext).isConfirmedNonGuest();
        }
        if (AlertEventTypeEnum.LOCK_OPERATION_FAILED.getCode().equals(eventType)) {
            return isLockPhysicalLog(historyLog) && isLockOperationFailedCode(physicalActionCode);
        }
        if (AlertEventTypeEnum.UNLOCK_FAILED.getCode().equals(eventType)) {
            return isLockPhysicalLog(historyLog) && isUnlockFailedCode(physicalActionCode);
        }
        if (AlertEventTypeEnum.LOW_POWER.getCode().equals(eventType)) {
            return isLockPhysicalLog(historyLog) && isLowPowerPhysicalAction(physicalActionCode);
        }
        if (AlertEventTypeEnum.FAKE_LOCK_ALARM.getCode().equals(eventType)) {
            return isLockPhysicalLog(historyLog) && isFakeLockPhysicalAction(physicalActionCode);
        }
        return false;
    }

    private AlertContext buildThresholdContext(AlertContext baseContext, LogDO historyLog) {
        if (baseContext == null || historyLog == null || baseContext.getRoom() == null) {
            return null;
        }
        LocalDateTime eventTime = firstTime(historyLog);
        OccupancyResolution occupancy = resolveOccupancy(historyLog.getStoreId(), baseContext.getRoom(), eventTime);
        return new AlertContext(historyLog, baseContext.getBind(), baseContext.getRoom(), occupancy.getOrder(),
                occupancy.getState(), occupancy.getReason(), baseContext.getRoomNo(), eventTime, mergeText(historyLog),
                LockPhysicalRecordParser.parse(historyLog), false, null, null);
    }

    private String normalizePlatformSource(LogDO logDO) {
        if (logDO == null) {
            return LockLogPlatformConstants.PLATFORM_UNKNOWN;
        }
        return LockLogPlatformConstants.normalizePlatformSource(
                logDO.getPlatformSource(), logDO.getLogScene(), logDO.getCmd(), logDO.getSource(), logDO.getDescription());
    }

    private boolean isRcuRelated(LogDO logDO, String text) {
        String platformSource = normalizePlatformSource(logDO);
        return LockLogPlatformConstants.PLATFORM_BEANCOMM.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_ADMIN_RCU.equals(platformSource)
                || containsAny(text, "RCU", "网关", "客控", "干接点开锁", "BEANCOMM", "C端RCU", "后台RCU");
    }

    private boolean isLockPhysicalLog(LogDO logDO) {
        // B1 是门锁物理记录；B5 只在严格满足 B1 兼容/紧凑格式时才参与告警。
        return LockPhysicalRecordParser.parse(logDO).isValid();
    }

    private boolean isFailedPhysicalLog(LogDO logDO, String text) {
        String physicalActionCode = resolvePhysicalActionCode(logDO, text);
        return isLockOperationFailedCode(physicalActionCode) || isUnlockFailedCode(physicalActionCode)
                || containsAny(text, "失败", "错误", "异常", "不可开锁", "FAIL", "FAILED", "ERROR");
    }

    private String resolveOperationModeCode(LogDO logDO, String text) {
        if (logDO == null) {
            return findOperationModeCodeInText(text);
        }
        String raw = firstNotBlank(normalizeHex(logDO.getContentStr()), normalizeHex(logDO.getContent()), normalizeHex(logDO.getDescription()));
        if (raw != null && (raw.startsWith("B1") || raw.startsWith("B5"))) {
            if (raw.length() >= 40) {
                return raw.substring(28, 30).toUpperCase(Locale.ROOT);
            }
            if (raw.length() >= 14) {
                return raw.substring(12, 14).toUpperCase(Locale.ROOT);
            }
        }
        return findOperationModeCodeInText(text);
    }

    private String findOperationModeCodeInText(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        String upperText = text.toUpperCase(Locale.ROOT);
        String[] codes = {"10", "11", "12", "13", "14", "15", "16", "17", "18", "19", "1A", "1B"};
        for (String code : codes) {
            if (upperText.contains("操作模式=")) {
                int index = upperText.indexOf("(" + code + ")");
                if (index >= 0) {
                    return code;
                }
            }
            if (upperText.contains("操作模式位") && (upperText.contains("0X" + code) || upperText.contains(code))) {
                return code;
            }
        }
        if (containsAny(text, "客户卡刷卡", "客户卡", "客卡", "入住卡", "房卡")) return "10";
        if (containsAny(text, "其他卡")) return "11";
        if (containsAny(text, "楼层卡")) return "12";
        if (containsAny(text, "楼栋卡")) return "13";
        if (containsAny(text, "蓝牙开锁", "小程序开锁", "入住通小程序", "住客小程序")) return "15";
        if (containsAny(text, "密码按键开锁", "密码开锁")) return "16";
        if (containsAny(text, "扫码开锁", "二维码开锁", "二维码", "扫码")) return "17";
        if (containsAny(text, "干接点开锁", "远程控制开锁", "远程开锁", "远程开门", "RCU", "网关")) return "18";
        return null;
    }

    private boolean isExternalOperationMode(String operationModeCode) {
        String code = upper(operationModeCode);
        // “其他卡”按协议完整覆盖：身份证卡、测试卡、离线制卡不能因为码表遗漏而绕过外开告警。
        // 工厂测试链路已在上层通过 platformSource=FACTORY_TEST 排除。
        return "10".equals(code) || "11".equals(code) || "12".equals(code) || "13".equals(code)
                || "14".equals(code) || "15".equals(code) || "16".equals(code) || "17".equals(code)
                || "18".equals(code) || "19".equals(code) || "1A".equals(code) || "1B".equals(code);
    }


    private GuestUnlockJudgement judgeCurrentGuestUnlock(AlertContext context) {
        if (context == null || context.getLogDO() == null || context.getActiveOrder() == null
                || context.getRoom() == null || context.getPhysicalRecord() == null
                || !context.getPhysicalRecord().isValid()) {
            return GuestUnlockJudgement.unknown("无法取得当前入住单、房间或有效B1/B5协议字段");
        }
        String operationModeCode = upper(context.getPhysicalRecord().getOperationModeCode());

        // 0x10/0x1B 只代表房卡类开锁，必须继续核验是否属于当前订单、当前房间、有效期内的房卡。
        if ("10".equals(operationModeCode) || "1B".equals(operationModeCode)) {
            return verifyCurrentRoomCard(context);
        }

        // 0x15 是小程序/蓝牙外开。生产误报的核心就在这里：不能只用 B1.content 反推 A4 序号。
        if ("15".equals(operationModeCode)) {
            return verifyCurrentGuestMiniProgramUnlock(context);
        }

        // 0x18 是远程/RCU/网关外开。若来源明确是 C端住客网络开锁，且手机号是当前入住人，应视为客人开锁。
        if ("18".equals(operationModeCode)) {
            GuestUnlockJudgement trustedPhone = verifyTrustedGuestPhoneOnTrustedPlatform(context, "C端住客网络开锁");
            if (trustedPhone.isVerifiedGuest() || trustedPhone.isConfirmedNonGuest()) {
                return trustedPhone;
            }
            String platformSource = normalizePlatformSource(context.getLogDO());
            if (isExplicitNonGuestUnlockPlatform(platformSource)) {
                return GuestUnlockJudgement.nonGuest("远程/RCU开锁来源明确不是C端当前住客入口");
            }
            return GuestUnlockJudgement.unknown("远程/RCU开锁缺少可确认开锁人的证据");
        }

        return GuestUnlockJudgement.nonGuest("操作模式0x" + operationModeCode + "不是本房房卡、入住通小程序或C端网络开锁");
    }

    private GuestUnlockJudgement verifyCurrentGuestMiniProgramUnlock(AlertContext context) {
        /*
         * 0x15 是小程序/蓝牙外开。
         *
         * C 端小程序/蓝牙上报的 B1/B5 日志已经携带平台来源和登录手机号。
         * 可信 C 端来源 + 手机号命中当前入住单时，本次开锁就是当前入住人开锁，
         * 不应再强依赖 5 分钟内 A4 下发日志，否则 A4 延迟入库、桥接失败或 messageId 不一致
         * 都会把真实住客开锁误报成“入住时段非客人开锁”。
         */
        GuestUnlockJudgement trustedPhone = verifyTrustedGuestPhoneOnTrustedPlatform(context, "C端住客小程序/蓝牙开锁");
        if (trustedPhone.isVerifiedGuest()) {
            return trustedPhone;
        }

        Set<String> relatedMessageIds = GuestUnlockEvidence.resolveRelatedA4MessageIds(
                context.getLogDO(), context.getPhysicalRecord());
        List<LogDO> history = findHistoryLogs(context, GUEST_UNLOCK_COMMAND_CORRELATION_MINUTES);
        if (CollUtil.isEmpty(history)) {
            if (trustedPhone.isConfirmedNonGuest()) {
                return trustedPhone;
            }
            String platformSource = normalizePlatformSource(context.getLogDO());
            if (isExplicitNonGuestUnlockPlatform(platformSource)) {
                return GuestUnlockJudgement.nonGuest("小程序/蓝牙开锁来源明确不是C端住客入口");
            }
            return GuestUnlockJudgement.unknown("未找到近期A4开锁下发记录，暂不能确认开锁人");
        }

        GuestUnlockJudgement commandJudgement = verifyRecentCurrentGuestA4Command(context, history, relatedMessageIds);
        if (commandJudgement.isVerifiedGuest()) {
            return commandJudgement;
        }
        if (trustedPhone.isConfirmedNonGuest()) {
            return trustedPhone;
        }
        String platformSource = normalizePlatformSource(context.getLogDO());
        if (isExplicitNonGuestUnlockPlatform(platformSource)) {
            return GuestUnlockJudgement.nonGuest("小程序/蓝牙开锁来源明确不是C端住客入口");
        }
        return commandJudgement;
    }

    /**
     * 对可信 C端入口，直接用日志手机号核验当前入住人。
     *
     * <p>只信任 C_CLIENT / C_CLIENT_RCU，不能把 BEANCOMM、ADMIN_RCU、后台、未知来源的 phone 字段
     * 当作真实开锁人，否则员工或系统代开会被误放过。</p>
     */
    private GuestUnlockJudgement verifyTrustedGuestPhoneOnTrustedPlatform(AlertContext context, String actionName) {
        if (context == null || context.getLogDO() == null) {
            return GuestUnlockJudgement.unknown("日志为空");
        }
        String platformSource = normalizePlatformSource(context.getLogDO());
        if (!isTrustedGuestUnlockPlatform(platformSource)) {
            return GuestUnlockJudgement.unknown("来源不是C端住客入口");
        }
        String phone = extractPhone(context.getLogDO());
        if (StrUtil.isBlank(phone)) {
            return GuestUnlockJudgement.unknown("C端日志缺少手机号");
        }
        GuestPhoneMatch phoneMatch = matchCurrentOrderGuestPhone(context, phone);
        if (GuestPhoneMatch.MATCH.equals(phoneMatch)) {
            return GuestUnlockJudgement.guest(actionName + "手机号匹配当前入住人");
        }
        if (GuestPhoneMatch.UNKNOWN.equals(phoneMatch)) {
            return GuestUnlockJudgement.unknown("查询当前入住人手机号失败");
        }
        return GuestUnlockJudgement.nonGuest("C端日志手机号不是当前入住人");
    }

    private boolean isTrustedGuestUnlockPlatform(String platformSource) {
        return LockLogPlatformConstants.PLATFORM_C_CLIENT.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU.equals(platformSource);
    }

    private boolean isExplicitNonGuestUnlockPlatform(String platformSource) {
        return LockLogPlatformConstants.PLATFORM_B_CLIENT.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_BEANCOMM.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_ADMIN_RCU.equals(platformSource)
                || LockLogPlatformConstants.PLATFORM_OPEN_API.equals(platformSource);
    }

    private GuestUnlockJudgement verifyRecentCurrentGuestA4Command(AlertContext context,
                                                                  List<LogDO> history,
                                                                  Set<String> relatedMessageIds) {
        List<LogDO> currentGuestA4Logs = new ArrayList<LogDO>();
        boolean guestPhoneLookupFailed = false;
        for (LogDO commandLog : history) {
            if (commandLog == null || !"A4".equalsIgnoreCase(commandLog.getCmd())) {
                continue;
            }
            if (!isTrustedGuestUnlockPlatform(normalizePlatformSource(commandLog))) {
                continue;
            }

            /*
             * 最强证据：同门店、同房间/同门锁、5分钟内、可信 C端来源的 A4，且指令序号与 B1 精确一致。
             * profileapi 只有在当前住客、当前有效订单、当前房间主锁权限校验通过后才会生成 C_CLIENT A4，
             * 因而即使 B1 的 phone 字段暂时缺失，也不能把这条正常开锁反向误报成非住客。
             */
            if (GuestUnlockEvidence.containsMessageId(relatedMessageIds, commandLog.getMessageId())) {
                return GuestUnlockJudgement.guest("B1/B5已精确关联C端住客A4开锁指令");
            }

            String phone = extractPhone(commandLog);
            if (StrUtil.isBlank(phone)) {
                continue;
            }
            GuestPhoneMatch phoneMatch = matchCurrentOrderGuestPhone(context, phone);
            if (GuestPhoneMatch.MATCH.equals(phoneMatch)) {
                currentGuestA4Logs.add(commandLog);
            } else if (GuestPhoneMatch.UNKNOWN.equals(phoneMatch)) {
                guestPhoneLookupFailed = true;
            }
        }

        if (CollUtil.isEmpty(currentGuestA4Logs)) {
            return GuestUnlockJudgement.unknown(guestPhoneLookupFailed
                    ? "当前入住人查询异常，暂不能确认A4开锁人"
                    : "未匹配到可确认开锁人的近期A4记录");
        }

        /*
         * B1.content 在部分现场固件中为 00000000。只要同一房间/门锁的短窗口内查到的
         * C端 A4 都属于当前入住人，多次点击产生多条 A4 也仍然是正常住客操作，不能因为
         * “不是唯一一条”而制造误报。
         */
        return GuestUnlockJudgement.guest("已匹配当前入住人近期C端A4开锁指令，数量=" + currentGuestA4Logs.size());
    }

    private GuestUnlockJudgement verifyCurrentRoomCard(AlertContext context) {
        String credential = context.getPhysicalRecord().getCredentialContent();
        if (StrUtil.isBlank(credential)) {
            return GuestUnlockJudgement.nonGuest("客户卡日志缺少4B凭证内容，无法确认是本房当前房卡");
        }
        List<CardRecordDO> cards = cardRecordMapper.selectEffectiveForAlert(
                context.getLogDO().getStoreId(), context.getActiveOrder().getId(),
                context.getRoom().getId(), context.getEventTime());
        if (CollUtil.isEmpty(cards)) {
            return GuestUnlockJudgement.nonGuest("当前入住单没有可核验的有效房卡记录");
        }
        Set<String> actualTokens = credentialTokens(credential);
        for (CardRecordDO card : cards) {
            Set<String> expected = new HashSet<String>();
            expected.addAll(credentialTokens(card.getBaseId()));
            expected.addAll(credentialTokens(card.getCardNumber()));
            for (String token : actualTokens) {
                if (expected.contains(token)) {
                    return GuestUnlockJudgement.guest("已核验为当前订单、当前房间、有效期内的房卡");
                }
            }
        }
        return GuestUnlockJudgement.nonGuest("客户卡凭证与当前订单/房间的有效房卡记录不匹配");
    }

    private Set<String> credentialTokens(String value) {
        Set<String> tokens = new HashSet<String>();
        if (StrUtil.isBlank(value)) {
            return tokens;
        }
        String compact = value.trim().replace("0x", "").replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "").toUpperCase(Locale.ROOT);
        if (StrUtil.isBlank(compact)) {
            return tokens;
        }
        tokens.add(stripLeadingZero(compact));
        try {
            BigInteger hexValue = new BigInteger(compact, 16);
            tokens.add(hexValue.toString(16).toUpperCase(Locale.ROOT));
            tokens.add(hexValue.toString(10));
        } catch (Exception ignore) {
            // 忽略无法按十六进制解析的数据。
        }
        if (value.trim().matches("[0-9]+")) {
            try {
                BigInteger decimalValue = new BigInteger(value.trim(), 10);
                tokens.add(decimalValue.toString(10));
                tokens.add(decimalValue.toString(16).toUpperCase(Locale.ROOT));
            } catch (Exception ignore) {
                // 忽略超长/非法数字。
            }
        }
        tokens.remove("");
        return tokens;
    }

    private String stripLeadingZero(String value) {
        if (value == null) {
            return "";
        }
        String stripped = value.replaceFirst("^0+(?!$)", "");
        return stripped == null ? "" : stripped;
    }

    private boolean isExternalOpenSuccess(AlertContext context) {
        return context != null && isExternalOpenSuccess(context.getPhysicalRecord());
    }

    

    private boolean isExternalOpenSuccess(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        return isExternalOpenSuccess(record);
    }

    private boolean isExternalOpenSuccess(LockPhysicalRecordParser.ParseResult record) {
        return record != null && record.isValid()
                && "01".equalsIgnoreCase(record.getPhysicalActionCode())
                && isExternalOperationMode(record.getOperationModeCode())
                && record.isExecuteSuccess();
    }

    

    private boolean isExternalOpenMode(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        return record.isValid()
                && "01".equalsIgnoreCase(record.getPhysicalActionCode())
                && isExternalOperationMode(record.getOperationModeCode());
    }

    

    private String buildExternalOpenReason(AlertContext context, String prefix) {
        String sourceName = LockLogPlatformConstants.getPlatformSourceName(normalizePlatformSource(context == null ? null : context.getLogDO()));
        String actionName = resolveExternalOpenActionName(context == null ? null : context.getLogDO(), context == null ? null : context.getText());
        return prefix + "，来源=" + sourceName + "，动作=" + actionName + "。";
    }

    private String resolveExternalOpenActionName(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        String operationModeCode = record.isValid() ? upper(record.getOperationModeCode()) : null;
        if ("18".equals(operationModeCode)) return "远程控制开锁-外开成功";
        if ("12".equals(operationModeCode)) return "楼层卡开锁-外开成功";
        if ("13".equals(operationModeCode)) return "楼栋卡开锁-外开成功";
        if ("11".equals(operationModeCode)) return "其他卡开锁-外开成功";
        if ("16".equals(operationModeCode)) return "密码开锁-外开成功";
        if ("17".equals(operationModeCode)) return "二维码开锁-外开成功";
        if ("15".equals(operationModeCode)) return "小程序/蓝牙开锁-外开成功";
        if ("14".equals(operationModeCode)) return "身份证开锁-外开成功";
        if ("19".equals(operationModeCode)) return "测试A卡开锁-外开成功";
        if ("1A".equals(operationModeCode)) return "测试B卡开锁-外开成功";
        if ("1B".equals(operationModeCode)) return "离线房卡开锁-外开成功";
        if ("10".equals(operationModeCode)) return "客户房卡开锁-外开成功";
        return "外开成功（操作模式未识别）";
    }

    private boolean hasAntiLockOnWithoutCancelOverMinutes(AlertContext context, int minutes) {
        if (context == null || context.getEventTime() == null) {
            return false;
        }
        List<LogDO> logs = findHistoryLogs(context, FLY_ROOM_HISTORY_LOOK_BACK_MINUTES);
        if (CollUtil.isEmpty(logs)) {
            return false;
        }
        LocalDateTime currentTime = context.getEventTime();
        for (LogDO item : logs) {
            if (item == null || isSameLog(context.getLogDO(), item)) {
                continue;
            }
            String itemText = mergeText(item);
            if (!isAntiLockOn(item, itemText)) {
                continue;
            }
            LocalDateTime startTime = firstTime(item);
            if (startTime == null || !startTime.isBefore(currentTime)) {
                continue;
            }
            if (ChronoUnit.MINUTES.between(startTime, currentTime) < minutes) {
                continue;
            }
            if (!isConfirmedNonStayInterval(context, startTime, currentTime)) {
                continue;
            }
            if (!hasAntiLockOffBetween(logs, context.getLogDO(), startTime, currentTime)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasExternalOpenStayOverMinutes(AlertContext context, int minutes) {
        if (context == null || context.getEventTime() == null || context.getLogDO() == null
                || context.getRoom() == null || context.getRoom().getId() == null) {
            return false;
        }
        String currentText = context.getText();
        boolean currentDoorSignal = isDoorOpenSignal(context.getLogDO(), currentText);
        boolean currentPowerSignal = isPowerOn(currentText);
        if (!currentDoorSignal && !currentPowerSignal) {
            return false;
        }

        List<LogDO> logs = findHistoryLogs(context, FLY_ROOM_HISTORY_LOOK_BACK_MINUTES);
        if (CollUtil.isEmpty(logs)) {
            return false;
        }
        LocalDateTime currentTime = context.getEventTime();
        for (LogDO externalOpenLog : logs) {
            if (externalOpenLog == null || isSameLog(context.getLogDO(), externalOpenLog)) {
                continue;
            }
            LocalDateTime externalOpenTime = firstTime(externalOpenLog);
            if (externalOpenTime == null || !externalOpenTime.isBefore(currentTime)
                    || ChronoUnit.MINUTES.between(externalOpenTime, currentTime) < minutes
                    || !isExternalOpenSuccess(externalOpenLog, mergeText(externalOpenLog))) {
                continue;
            }
            // 不能把入住前后的日志串成一条飞房链路。
            if (!isConfirmedNonStayInterval(context, externalOpenTime, currentTime)) {
                continue;
            }

            // 流程图分支一：外开成功至少1小时后再次收到开门信号。
            if (currentDoorSignal) {
                return true;
            }

            // 流程图分支二：外开之后才开始取电，并连续通电满1小时，中间没有断电。
            LocalDateTime powerOnTime = findPowerOnAfter(logs, context.getLogDO(), externalOpenTime, currentTime);
            if (powerOnTime != null
                    && ChronoUnit.MINUTES.between(powerOnTime, currentTime) >= minutes
                    && !hasPowerOffBetween(logs, context.getLogDO(), powerOnTime, currentTime)) {
                return true;
            }
        }
        return false;
    }

    private LocalDateTime findPowerOnAfter(List<LogDO> logs,
                                           LogDO currentLog,
                                           LocalDateTime externalOpenTime,
                                           LocalDateTime currentTime) {
        LocalDateTime earliest = null;
        for (LogDO item : logs) {
            if (item == null || isSameLog(currentLog, item)) {
                continue;
            }
            LocalDateTime time = firstTime(item);
            if (time == null || time.isBefore(externalOpenTime) || time.isAfter(currentTime)) {
                continue;
            }
            if (isPowerOn(mergeText(item)) && (earliest == null || time.isBefore(earliest))) {
                earliest = time;
            }
        }
        return earliest;
    }

    private boolean isConfirmedNonStayInterval(AlertContext context,
                                               LocalDateTime beginTime,
                                               LocalDateTime endTime) {
        if (context == null || context.getLogDO() == null || context.getRoom() == null
                || context.getRoom().getId() == null || beginTime == null || endTime == null) {
            return false;
        }
        return !liveOrderMapper.existsOrderOverlapForAlert(
                context.getLogDO().getStoreId(), context.getRoom().getId(), beginTime, endTime);
    }

    private List<LogDO> findHistoryLogs(AlertContext context, int lookBackMinutes) {
        if (context == null || context.getLogDO() == null || context.getLogDO().getStoreId() == null || context.getEventTime() == null) {
            return Collections.emptyList();
        }
        LocalDateTime beginTime = context.getEventTime().minusMinutes(lookBackMinutes <= 0 ? FLY_ROOM_HISTORY_LOOK_BACK_MINUTES : lookBackMinutes);
        return logMongoRepository.selectByRoomLockContextAndStoreIdAndEventTimeRange(
                context.getLogDO().getStoreId(),
                context.getBind() == null ? context.getLogDO().getDeviceMac() : firstNotBlank(context.getBind().getDeviceMac(), context.getLogDO().getDeviceMac()),
                context.getBind() == null ? context.getLogDO().getDeviceId() : context.getBind().getDeviceId(),
                context.getRoom() == null ? context.getLogDO().getRoom() : context.getRoom().getNum(),
                context.getRoom() == null ? null : context.getRoom().getNickNum(),
                beginTime, context.getEventTime());
    }

    private boolean hasAntiLockOffBetween(List<LogDO> logs, LogDO currentLog, LocalDateTime beginTime, LocalDateTime endTime) {
        for (LogDO item : logs) {
            if (item == null || isSameLog(currentLog, item)) {
                continue;
            }
            LocalDateTime time = firstTime(item);
            if (time == null || time.isBefore(beginTime) || time.isAfter(endTime)) {
                continue;
            }
            String text = mergeText(item);
            if (isAntiLockOff(item, text)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPowerOffBetween(List<LogDO> logs, LogDO currentLog, LocalDateTime beginTime, LocalDateTime endTime) {
        for (LogDO item : logs) {
            if (item == null || isSameLog(currentLog, item)) {
                continue;
            }
            LocalDateTime time = firstTime(item);
            if (time == null || time.isBefore(beginTime) || time.isAfter(endTime)) {
                continue;
            }
            if (isPowerOff(mergeText(item))) {
                return true;
            }
        }
        return false;
    }

    private boolean isAntiLockOn(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        return record.isValid() && "05".equalsIgnoreCase(record.getPhysicalActionCode());
    }

    

    private boolean isAntiLockOff(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        return record.isValid() && "06".equalsIgnoreCase(record.getPhysicalActionCode());
    }

    

    private boolean isDoorOpenSignal(LogDO logDO, String text) {
        LockPhysicalRecordParser.ParseResult record = LockPhysicalRecordParser.parse(logDO);
        return record.isValid() && record.isExecuteSuccess()
                && ("01".equalsIgnoreCase(record.getPhysicalActionCode())
                || "02".equalsIgnoreCase(record.getPhysicalActionCode()));
    }

    

    private boolean isPowerOff(String text) {
        return containsAny(text, "断电", "关电", "取电关闭", "拔卡", "POWER OFF", "POWEROFF");
    }

    private String resolvePhysicalActionCode(LogDO logDO, String text) {
        if (logDO == null) {
            return findKnownCodeInText(text);
        }
        String cmd = upper(logDO.getCmd());
        String raw = firstNotBlank(normalizeHex(logDO.getContentStr()), normalizeHex(logDO.getContent()), normalizeHex(logDO.getDescription()));
        if (("B1".equals(cmd) || "B5".equals(cmd)) && StrUtil.isNotBlank(logDO.getFunctionMode())
                && isKnownPhysicalOrResultCode(logDO.getFunctionMode())) {
            return upper(logDO.getFunctionMode());
        }
        if (raw != null && (raw.startsWith("B1") || raw.startsWith("B5"))) {
            if (raw.length() >= 40) {
                return raw.substring(16, 18).toUpperCase(Locale.ROOT);
            }
            if (raw.length() >= 12) {
                return raw.substring(10, 12).toUpperCase(Locale.ROOT);
            }
        }
        return findKnownCodeInText(text);
    }

    private String resolveCommandResultCode(LogDO logDO, String text) {
        String b0Code = parseB0ExecuteResultCode(logDO);
        if (StrUtil.isNotBlank(b0Code)) {
            return upper(b0Code);
        }
        if (logDO != null) {
            String raw = firstNotBlank(normalizeHex(logDO.getContentStr()), normalizeHex(logDO.getContent()), normalizeHex(logDO.getDescription()));
            if (raw != null && raw.startsWith("B4") && raw.length() >= 10) {
                return raw.substring(8, 10).toUpperCase(Locale.ROOT);
            }
            if (raw != null && (raw.startsWith("B1") || raw.startsWith("B5")) && raw.length() >= 2) {
                String tail = raw.substring(raw.length() - 2).toUpperCase(Locale.ROOT);
                if (isKnownPhysicalOrResultCode(tail)) {
                    return tail;
                }
            }
        }
        return findKnownCodeInText(firstNotBlank(logDO == null ? null : logDO.getExecuteResult(), text));
    }

    private String findKnownCodeInText(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        String upperText = text.toUpperCase(Locale.ROOT);
        String[] codes = {"09", "0A", "0B", "E0", "E1", "E2", "E3", "E4", "E5", "E6", "E7", "E8", "E9", "EA", "EB", "EC", "ED", "EE", "EF", "F0"};
        for (String code : codes) {
            if (upperText.contains("0X" + code) || upperText.contains("(" + code + ")") || upperText.contains("= " + code) || upperText.contains("=" + code)) {
                return code;
            }
        }
        return null;
    }

    private boolean isKnownPhysicalOrResultCode(String code) {
        String c = upper(code);
        return isLowPowerPhysicalAction(c) || isFakeLockPhysicalAction(c)
                || isLockOperationFailedCode(c) || isUnlockFailedCode(c)
                || "01".equals(c) || "02".equals(c) || "03".equals(c) || "04".equals(c) || "05".equals(c) || "06".equals(c);
    }

    private boolean isLowPowerPhysicalAction(String code) {
        String c = upper(code);
        return "09".equals(c) || "0A".equals(c);
    }

    private boolean isFakeLockPhysicalAction(String code) {
        return "0B".equalsIgnoreCase(code);
    }

    private boolean isLockOperationFailedCode(String code) {
        String c = upper(code);
        return "E0".equals(c) || "E1".equals(c) || "E2".equals(c) || "E3".equals(c);
    }

    private boolean isUnlockFailedCode(String code) {
        String c = upper(code);
        return "E4".equals(c) || "E5".equals(c) || "E6".equals(c) || "E7".equals(c)
                || "E8".equals(c) || "E9".equals(c) || "EA".equals(c) || "EB".equals(c)
                || "EC".equals(c) || "ED".equals(c) || "EE".equals(c) || "EF".equals(c)
                || "F0".equals(c);
    }

    private String resolveLockResultName(String code) {
        String c = upper(code);
        if ("09".equals(c)) return "门锁剩余电量低于40%";
        if ("0A".equals(c)) return "门锁剩余电量低于20%";
        if ("0B".equals(c)) return "门没有关紧";
        if ("E0".equals(c)) return "未激活状态";
        if ("E1".equals(c)) return "指令格式失败";
        if ("E2".equals(c)) return "校验位失败";
        if ("E3".equals(c)) return "校验密码失败";
        if ("E4".equals(c)) return "已反锁-不可开锁失败";
        if ("E5".equals(c)) return "指令时间过期";
        if ("E6".equals(c)) return "普通开锁失败-基准ID过期";
        if ("E7".equals(c)) return "楼层开锁失败-通卡基准ID过期";
        if ("E8".equals(c)) return "楼栋开锁失败-通卡基准ID过期";
        if ("E9".equals(c)) return "楼层标识错误";
        if ("EA".equals(c)) return "楼栋标识错误";
        if ("EB".equals(c)) return "套房外门标识错误";
        if ("EC".equals(c)) return "套房内门标识错误";
        if ("ED".equals(c)) return "凭证不存在";
        if ("EE".equals(c)) return "CPU卡读卡失败";
        if ("EF".equals(c)) return "未配置主机MAC";
        if ("F0".equals(c)) return "扇区密码错误";
        return null;
    }

    private String safeCode(String code) {
        return StrUtil.isBlank(code) ? "-" : "0x" + upper(code);
    }

    /**
     * 生成给酒店员工/B端小程序看的简短说明。
     *
     * <p>eventContent 继续保存完整技术证据；eventBrief 从 eventContent 中提取“房间、入住状态、
     * 开门方式、执行结果、业务原因”等关键内容，再转换成普通用户能直接理解的表达。</p>
     *
     * <p>例如：</p>
     * <pre>
     * eventContent = 小程序/蓝牙开锁-外开成功 门店ID=47，房间=702，...，入住状态=NON_STAY，...
     * eventBrief   = 702房当前无入住订单；开门方式：小程序/蓝牙；结果：从门外开门成功。请确认是否为工作人员正常操作。
     * </pre>
     */
    private String buildUserEventBrief(String eventType, String eventTitle, String eventContent, String roomNo) {
        String technicalContent = StrUtil.blankToDefault(eventContent, "");
        String roomLabel = buildBriefRoomLabel(roomNo, technicalContent);
        String businessText = extractBusinessText(technicalContent);

        if (AlertEventTypeEnum.LOW_POWER.getCode().equals(eventType)) {
            Integer power = extractPowerFromEventContent(technicalContent);
            return power == null
                    ? roomLabel + "门锁电量较低，请尽快更换电池。"
                    : roomLabel + "门锁电量仅剩 " + power + "%，请尽快更换电池。";
        }
        if (AlertEventTypeEnum.FAKE_LOCK_ALARM.getCode().equals(eventType)) {
            return roomLabel + "房门未关紧，请到现场检查并重新关门。";
        }
        if (AlertEventTypeEnum.LOCK_OPERATION_FAILED.getCode().equals(eventType)) {
            String reason = cleanBusinessReason(businessText, "门锁操作失败");
            return roomLabel + "门锁操作失败" + (StrUtil.isBlank(reason) ? "" : "；原因：" + reason) + "。请检查门锁状态后重试。";
        }
        if (AlertEventTypeEnum.UNLOCK_FAILED.getCode().equals(eventType)) {
            String reason = cleanBusinessReason(businessText, "开锁失败");
            return roomLabel + "开锁失败" + (StrUtil.isBlank(reason) ? "" : "；原因：" + reason) + "。请检查开锁权限和门锁状态。";
        }
        if (AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode().equals(eventType)) {
            if (technicalContent.contains("反锁") || businessText.contains("反锁")) {
                return roomLabel + "当前无入住订单；异常情况：反锁持续超过 "
                        + FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES + " 分钟未解除，疑似房间被使用，请及时核查。";
            }
            return roomLabel + "当前无入住订单；异常情况：开门后持续有活动或通电超过 1 小时，疑似房间被使用，请及时核查。";
        }
        if (AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode().equals(eventType)) {
            String unlockSource = extractUnlockSource(businessText, technicalContent);
            return roomLabel + "当前无入住订单；开门方式：" + StrUtil.blankToDefault(unlockSource, "未知方式")
                    + "；结果：从门外开门成功。请确认是否为工作人员正常操作。";
        }
        if (AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode().equals(eventType)) {
            String unlockSource = extractUnlockSource(businessText, technicalContent);
            return roomLabel + "当前有住客入住；开门方式：" + StrUtil.blankToDefault(unlockSource, "未知方式")
                    + "；结果：从门外开门成功，但未匹配当前住客。请核查实际开门人员。";
        }

        if (StrUtil.isNotBlank(businessText)) {
            return roomLabel + businessText + (businessText.endsWith("。") ? "" : "。");
        }
        return roomLabel + StrUtil.blankToDefault(eventTitle, "发现异常，请及时核查。");
    }

    /**
     * 兼容历史告警：旧数据即使已经保存了旧版 eventBrief，只要 eventContent 仍包含结构化技术证据，
     * 返回接口时就实时重建摘要，因此不需要批量更新历史数据。
     */
    private String resolveEventBrief(AlertEventDO event) {
        if (event == null) {
            return "发现异常，请及时核查。";
        }
        String technicalContent = StrUtil.blankToDefault(event.getEventContent(), "");
        if (isStructuredEventContent(technicalContent)) {
            return buildUserEventBrief(event.getEventType(), event.getEventTitle(), technicalContent, event.getRoomNo());
        }
        if (StrUtil.isNotBlank(event.getEventBrief())) {
            return event.getEventBrief().trim();
        }
        return buildUserEventBrief(event.getEventType(), event.getEventTitle(), technicalContent, event.getRoomNo());
    }

    private boolean isStructuredEventContent(String content) {
        return StrUtil.isNotBlank(content)
                && (content.contains("门店ID=")
                || content.contains("入住状态=")
                || content.contains("日志摘要=")
                || content.contains("设备MAC=")
                || content.contains("messageId="));
    }

    private String buildBriefRoomLabel(String roomNo, String eventContent) {
        String resolvedRoomNo = StrUtil.blankToDefault(roomNo, extractStructuredValue(eventContent, "房间"));
        if (StrUtil.isBlank(resolvedRoomNo) || "-".equals(resolvedRoomNo)) {
            return "该房间";
        }
        return resolvedRoomNo.trim() + "房";
    }

    /** 只取 eventContent 前面的业务语义，截掉门店ID、MAC、messageId、日志摘要等技术信息。 */
    private String extractBusinessText(String eventContent) {
        if (StrUtil.isBlank(eventContent)) {
            return "";
        }
        String text = eventContent.trim();
        String[] technicalMarkers = {" 门店ID=", "，门店ID=", ",门店ID=", "门店ID="};
        int cut = -1;
        for (String marker : technicalMarkers) {
            int index = text.indexOf(marker);
            if (index >= 0 && (cut < 0 || index < cut)) {
                cut = index;
            }
        }
        if (cut >= 0) {
            text = text.substring(0, cut);
        }
        return text.trim();
    }

    private String extractStructuredValue(String eventContent, String key) {
        if (StrUtil.isBlank(eventContent) || StrUtil.isBlank(key)) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:^|[\\s，,])" + java.util.regex.Pattern.quote(key) + "=([^，,\\s]+)")
                .matcher(eventContent);
        return matcher.find() ? matcher.group(1).trim() : null;
    }

    private Integer extractPowerFromEventContent(String eventContent) {
        if (StrUtil.isBlank(eventContent)) {
            return null;
        }
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:门锁剩余电量|电量(?:仅剩)?)\\s*(\\d{1,3})%")
                .matcher(eventContent);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.valueOf(matcher.group(1));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String cleanBusinessReason(String businessText, String defaultText) {
        String reason = StrUtil.blankToDefault(businessText, "").trim();
        if (StrUtil.isBlank(reason) || reason.equals(defaultText)) {
            return null;
        }
        while (reason.endsWith("。") || reason.endsWith("；") || reason.endsWith(";")) {
            reason = reason.substring(0, reason.length() - 1).trim();
        }
        return reason;
    }

    /**
     * 从 eventContent 的业务前缀或 B1/B5 解析摘要中提取“开门方式”。
     * 对用户展示时不出现操作模式码（15/16/18 等），只保留“蓝牙、房卡、密码、远程控制”等可理解名称。
     */
    private String extractUnlockSource(String businessText, String eventContent) {
        String source = StrUtil.blankToDefault(businessText, "").trim();
        int successIndex = source.indexOf("-外开成功");
        if (successIndex >= 0) {
            source = source.substring(0, successIndex).trim();
        }
        if (source.startsWith("外开成功")) {
            source = "";
        }
        if (StrUtil.isBlank(source)) {
            java.util.regex.Matcher matcher = java.util.regex.Pattern
                    .compile("操作模式=[^，,\\s]*\\(([^)]+)\\)")
                    .matcher(StrUtil.blankToDefault(eventContent, ""));
            if (matcher.find()) {
                source = matcher.group(1).trim();
            }
        }
        source = source.replace("开锁", "").trim();
        if (source.contains("小程序/蓝牙") || source.contains("蓝牙")) {
            return "小程序/蓝牙";
        }
        if (source.contains("客户房卡")) return "客户房卡";
        if (source.contains("离线房卡")) return "离线房卡";
        if (source.contains("楼层卡")) return "楼层卡";
        if (source.contains("楼栋卡")) return "楼栋卡";
        if (source.contains("其他卡")) return "其他房卡";
        if (source.contains("身份证")) return "身份证";
        if (source.contains("二维码")) return "二维码";
        if (source.contains("密码")) return "密码";
        if (source.contains("远程控制")) return "远程控制";
        if (source.contains("测试A卡")) return "测试A卡";
        if (source.contains("测试B卡")) return "测试B卡";
        return StrUtil.isBlank(source) ? null : source;
    }

    private String buildEventContent(AlertContext context, AlertCandidate candidate) {
        StringBuilder sb = new StringBuilder();
        sb.append(candidate.getContent());
        sb.append(" 门店ID=").append(context.getLogDO().getStoreId());
        sb.append("，房间=").append(StrUtil.blankToDefault(context.getRoomNo(), "-"));
        sb.append("，设备MAC=").append(StrUtil.blankToDefault(context.getLogDO().getDeviceMac(), "-"));
        sb.append("，messageId=").append(StrUtil.blankToDefault(context.getLogDO().getMessageId(), "-"));
        sb.append("，入住状态=").append(context.getOccupancyState());
        if (StrUtil.isNotBlank(context.getOccupancyReason())) {
            sb.append("（").append(context.getOccupancyReason()).append("）");
        }
        sb.append("，清洁工单兜底=").append(context.isHasCleanWorkOrder() ? "是" : "否");
        if (context.getPreviousSuccessfulUnlockTime() != null) {
            sb.append("，上次成功外开时间=").append(context.getPreviousSuccessfulUnlockTime());
            sb.append("，距离上次成功外开分钟=").append(context.getMinutesSincePreviousUnlock());
        } else {
            sb.append("，上次成功外开时间=未查询到");
        }
        sb.append("，日志摘要=").append(shortText(context.getText(), 120));
        return sb.toString();
    }

    private AlertRuleDO findEffectiveRule(List<AlertRuleDO> rules, Long storeId, String eventType) {
        if (CollUtil.isEmpty(rules) || StrUtil.isBlank(eventType)) {
            return null;
        }
        AlertRuleDO global = null;
        for (AlertRuleDO rule : rules) {
            if (rule == null || !eventType.equals(rule.getEventType())) {
                continue;
            }
            if (storeId != null && Objects.equals(storeId, rule.getStoreId())) {
                return rule;
            }
            if (rule.getStoreId() == null || Long.valueOf(0L).equals(rule.getStoreId())) {
                if (global == null || compareRuleId(rule, global) > 0) {
                    global = rule;
                }
            }
        }
        return global;
    }

    private AlertRuleDO findGlobalRule(List<AlertRuleDO> rules, String eventType) {
        if (CollUtil.isEmpty(rules)) {
            return null;
        }
        AlertRuleDO result = null;
        for (AlertRuleDO rule : rules) {
            if (rule == null || !eventType.equals(rule.getEventType())) {
                continue;
            }
            if (rule.getStoreId() == null || Long.valueOf(0L).equals(rule.getStoreId())) {
                if (result == null || compareRuleId(rule, result) > 0) {
                    result = rule;
                }
            }
        }
        return result;
    }

    private int compareRuleId(AlertRuleDO left, AlertRuleDO right) {
        long l = left == null || left.getId() == null ? 0L : left.getId();
        long r = right == null || right.getId() == null ? 0L : right.getId();
        return Long.compare(l, r);
    }

    private AlertRuleDO buildRuntimeDefaultRule(String eventType, Integer eventLevel) {
        return AlertRuleDO.builder()
                .ruleName(AlertEventTypeEnum.getName(eventType))
                .eventType(eventType)
                .enableStatus(1)
                .eventLevel(eventLevel == null ? 2 : eventLevel)
                .timeWindowMinutes(5)
                .thresholdCount(1)
                .silenceMinutes(5)
                .notifyWechat(0)
                .notifySms(0)
                .build();
    }

    /** 只允许同事件类型的全局规则给门店覆盖规则补模板，禁止跨事件套用模板。 */
    private void applySameEventGlobalTemplate(AlertRuleDO rule, AlertRuleDO globalRule) {
        if (rule == null || globalRule == null || !Objects.equals(rule.getEventType(), globalRule.getEventType())) {
            return;
        }
        if (StrUtil.isBlank(rule.getTemplateId())) {
            rule.setTemplateId(globalRule.getTemplateId());
        }
        if (StrUtil.isBlank(rule.getDetailUrl())) {
            rule.setDetailUrl(globalRule.getDetailUrl());
        }
    }

    private LocalDateTime firstTime(LogDO logDO) {
        if (logDO == null) {
            return null;
        }
        // 严禁用“当前时间”替代缺失的门锁发生时间，否则延迟/脏日志会被归到错误入住时段。
        return firstValidTime(logDO.getLockEventTime(), logDO.getSendTime(), logDO.getCreateTime());
    }

    private LocalDateTime firstValidTime(LocalDateTime... values) {
        if (values == null) {
            return null;
        }
        for (LocalDateTime value : values) {
            if (value != null && value.getYear() >= 2020) {
                return value;
            }
        }
        return null;
    }

    private String mergeText(LogDO logDO) {
        return (safe(logDO.getContentStr()) + " " + safe(logDO.getContent()) + " " + safe(logDO.getDescription())
                + " " + safe(logDO.getCmd()) + " " + safe(logDO.getSendCmd()) + " " + safe(logDO.getExecuteResult())
                + " " + safe(logDO.getSource())).toUpperCase();
    }

    private LocalDateTime findPreviousSuccessfulUnlockTime(LogDO currentLog,
                                                           RoomDeviceBindDO bind,
                                                           RoomDO room,
                                                           LocalDateTime eventTime,
                                                           Integer lookBackMinutes) {
        if (currentLog == null || currentLog.getStoreId() == null || eventTime == null) {
            return null;
        }
        int minutes = lookBackMinutes == null || lookBackMinutes <= 0 ? FLY_ROOM_STAY_OVER_MINUTES : lookBackMinutes;
        LocalDateTime beginTime = eventTime.minusMinutes(minutes);
        List<LogDO> logs = logMongoRepository.selectByRoomLockContextAndStoreIdAndEventTimeRange(
                currentLog.getStoreId(),
                bind == null ? currentLog.getDeviceMac() : firstNotBlank(bind.getDeviceMac(), currentLog.getDeviceMac()),
                bind == null ? currentLog.getDeviceId() : bind.getDeviceId(),
                room == null ? currentLog.getRoom() : room.getNum(),
                room == null ? null : room.getNickNum(),
                beginTime, eventTime);
        if (CollUtil.isEmpty(logs)) {
            return null;
        }
        LocalDateTime latest = null;
        for (LogDO item : logs) {
            if (item == null || isSameLog(currentLog, item)) {
                continue;
            }
            String text = mergeText(item);
            if (!isSuccessfulUnlock(item, text)) {
                continue;
            }
            LocalDateTime time = firstTime(item);
            if (time == null || !time.isBefore(eventTime)) {
                continue;
            }
            if (latest == null || time.isAfter(latest)) {
                latest = time;
            }
        }
        return latest;
    }

    private boolean isSameLog(LogDO currentLog, LogDO historyLog) {
        if (currentLog == null || historyLog == null) {
            return false;
        }
        if (currentLog.getId() != null && currentLog.getId().equals(historyLog.getId())) {
            return true;
        }
        return StrUtil.isNotBlank(currentLog.getMessageId())
                && StrUtil.equals(currentLog.getMessageId(), historyLog.getMessageId());
    }

    private boolean isPreviousUnlockOverGap(AlertContext context) {
        if (context == null || context.getPreviousSuccessfulUnlockTime() == null) {
            return true;
        }
        Long minutes = context.getMinutesSincePreviousUnlock();
        return minutes == null || minutes > FLY_ROOM_STAY_OVER_MINUTES;
    }

    private boolean isSuccessfulUnlock(LogDO logDO, String text) {
        if (!isUnlock(logDO, text) || isFailed(logDO, text)) {
            return false;
        }
        return isSuccess(logDO, text);
    }

    private boolean isDeviceFeedback(LogDO logDO) {
        return logDO != null && Integer.valueOf(2).equals(logDO.getType());
    }

    private boolean isStoppedRoom(RoomDO room) {
        return room != null && "0".equals(StrUtil.trimToEmpty(room.getStatus()));
    }

    /** 公共房型屏蔽的飞房/开锁事件；低电量、假锁等设备运维告警不受影响。 */
    private boolean isPublicRoomFlyRoomAlert(String eventType) {
        return StrUtil.equals(eventType, AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode())
                || StrUtil.equals(eventType, AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode())
                || StrUtil.equals(eventType, AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode());
    }

    /**
     * 根据房型管理中的名称和编码判断公共房间。
     * 不读取 h_room.type；查询同时携带 typeId 和 storeId，防止跨门店串房型。
     */
    private boolean isPublicRoomType(AlertContext context) {
        if (context == null || context.getRoom() == null || context.getRoom().getTypeId() == null
                || context.getLogDO() == null || context.getLogDO().getStoreId() == null) {
            return false;
        }
        RoomTypeDO roomType = roomTypeMapper.selectByIdAndStoreId(
                context.getRoom().getTypeId(), context.getLogDO().getStoreId());
        if (roomType == null) {
            return false;
        }
        String name = StrUtil.trimToEmpty(roomType.getName()).toLowerCase(Locale.ROOT);
        // code 已变为后台生成的唯一标识；公共区域识别应使用字典类型值。
        String code = StrUtil.trimToEmpty(
                StrUtil.isNotBlank(roomType.getRoomType()) ? roomType.getRoomType() : roomType.getCode())
                .toLowerCase(Locale.ROOT);
        return containsAny(name, "公共", "公区", "公共区域", "公共房", "健身", "键身",
                "洗衣", "门禁", "电梯", "大厅", "前台", "走廊")
                || containsAny(code, "sport", "wash", "public", "common", "gym", "fitness",
                "laundry", "access", "elevator", "lobby");
    }

    /**
     * 入住期员工外开判断。
     *
     * 核心修复：
     * 1. “手机蓝牙”不能直接等于员工外开，因为住客小程序也可能走蓝牙；
     * 2. 优先用日志手机号判断身份：当前入住人手机号 => 住客，不告警；门店后台员工手机号 => 员工，告警；
     * 3. 没有手机号时，再用后台/管理端/员工/RCU 等明确关键词兜底。
     */
    private boolean isStaffOperation(AlertContext context) {
        if (context == null) {
            return false;
        }
        return isStaffOperation(context, context.getLogDO(), context.getText());
    }

    private boolean isStaffOperation(AlertContext context, LogDO logDO, String text) {
        String phone = extractPhone(logDO);
        if (StrUtil.isNotBlank(phone)) {
            if (isCurrentOrderGuestPhone(context, phone)) {
                return false;
            }
            if (isStoreStaffPhone(context == null || context.getLogDO() == null ? null : context.getLogDO().getStoreId(), phone)) {
                return true;
            }
        }

        // 关键词兜底时，不再把“手机蓝牙/蓝牙开锁/蓝牙开门”直接认定为员工。
        return containsAny(text, "员工", "管家", "保洁", "服务员", "后台", "管理端", "PC", "RCU", "客控", "网关");
    }

    /**
     * 停用期客户外开判断。
     *
     * 核心修复：
     * 不再因为文本里有“开门/B0/OPEN”就认定是客户操作；必须有客户侧凭证、住客手机号或住客/小程序/房卡/密码等关键词。
     */
    private boolean isCustomerOperation(AlertContext context) {
        if (context == null) {
            return false;
        }
        return isCustomerOperation(context, context.getLogDO(), context.getText());
    }

    private boolean isCustomerOperation(AlertContext context, LogDO logDO, String text) {
        String phone = extractPhone(logDO);
        if (StrUtil.isNotBlank(phone) && isCurrentOrderGuestPhone(context, phone)) {
            return true;
        }
        return containsAny(text, "客户", "客人", "住客", "房卡", "客卡", "入住卡", "密码", "小程序", "住客蓝牙", "客人蓝牙");
    }

    private boolean isManualKey(String text) {
        return containsAny(text,
                "手工发钥匙", "手动发钥匙", "人工发钥匙", "手工下发钥匙", "手动下发钥匙",
                "后台发钥匙", "后台下发钥匙", "管理端发钥匙", "管理端下发钥匙",
                "机械钥匙", "备用钥匙", "应急钥匙");
    }

    private boolean isWriteCard(String text) {
        // A4 是开锁指令，不是制卡指令，不能放在这里，否则会把远程/蓝牙开锁误判为制卡。
        return containsAny(text,
                "制卡", "写卡", "发卡", "制作房卡", "制作入住卡", "制作客卡",
                "临时制卡", "制作临时卡", "写入房卡", "房卡写入");
    }

    private boolean isPasswordIssued(String text) {
        return containsAny(text, "下发密码", "密码下发", "生成密码", "临时密码", "动态密码", "一次性密码");
    }

    private boolean isPowerOn(String text) {
        if (containsAny(text, "断电", "关电", "取电关闭", "拔卡", "POWER OFF", "POWEROFF", "未知")) {
            return false;
        }
        return containsAny(text, "插卡取电/通电", "插卡取电", "远程通电", "持续通电", "通电", "上电", "POWER ON", "POWERON");
    }

    

    private boolean isTempCardOpen(LogDO logDO, String text) {
        return containsAny(text, "临时卡开门", "临时卡开锁", "临时开门", "临时开锁", "CD卡开门", "CD卡开锁")
                || (containsAny(text, "临时卡", "CD卡", "一次性卡") && isUnlock(logDO, text));
    }

    private boolean hasRecentTempCardIssue(AlertContext context, Integer lookBackMinutes) {
        if (context == null || context.getLogDO() == null || context.getEventTime() == null) {
            return false;
        }
        int minutes = lookBackMinutes == null || lookBackMinutes <= 0 ? TEMP_CARD_PAIR_WINDOW_MINUTES : lookBackMinutes;
        LocalDateTime beginTime = context.getEventTime().minusMinutes(minutes);
        List<LogDO> logs = logMongoRepository.selectByRoomLockContextAndStoreIdAndEventTimeRange(
                context.getLogDO().getStoreId(),
                context.getBind() == null ? context.getLogDO().getDeviceMac() : firstNotBlank(context.getBind().getDeviceMac(), context.getLogDO().getDeviceMac()),
                context.getBind() == null ? context.getLogDO().getDeviceId() : context.getBind().getDeviceId(),
                context.getRoom() == null ? context.getLogDO().getRoom() : context.getRoom().getNum(),
                context.getRoom() == null ? null : context.getRoom().getNickNum(),
                beginTime, context.getEventTime());
        if (CollUtil.isEmpty(logs)) {
            return false;
        }
        for (LogDO item : logs) {
            if (item == null || isSameLog(context.getLogDO(), item)) {
                continue;
            }
            String historyText = mergeText(item);
            if (containsAny(historyText, "临时制卡", "制作临时卡", "制临时卡", "临时卡", "CD卡", "一次性卡")
                    && isWriteCard(historyText)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断当前日志是否属于“开锁/开门”动作。
     *
     * 核心修复：
     * 不能把所有 B0 都当成开锁。B0 是执行结果反馈，只有当 B0 反馈的下发指令是 A4 等开锁指令时，才算开锁反馈。
     */
    private boolean isUnlock(LogDO logDO, String text) {
        if (logDO == null) {
            return false;
        }

        String cmd = upper(logDO.getCmd());
        String sendCmd = upper(logDO.getSendCmd());
        String b0SendCmd = parseB0SendCommandCode(logDO);

        // 1. A4 明确是开锁/开门类指令。
        if (isUnlockCommand(cmd) || isUnlockCommand(sendCmd) || isUnlockCommand(b0SendCmd)) {
            return true;
        }

        // 2. 日志文字明确写了开门/开锁，也认为是开锁类日志。
        if (containsAny(text, "开门", "开锁", "UNLOCK", "OPEN")) {
            return true;
        }

        // 3. B1 如果是物理开门/开锁上报，结合文本兜底。
        return "B1".equals(cmd) && containsAny(text, "开门成功", "开锁成功", "开门", "开锁");
    }

    private boolean isUnlockCommand(String command) {
        if (StrUtil.isBlank(command)) {
            return false;
        }
        String cmd = upper(command);
        // 当前协议中 A4 为蓝牙/远程开锁。后续新增开锁指令时，只需要补充这里。
        return "A4".equals(cmd) || cmd.contains("A4");
    }

    private boolean isSuccess(LogDO logDO, String text) {
        String resultCode = parseB0ExecuteResultCode(logDO);
        if (resultCode != null) {
            return isB0SuccessCode(resultCode);
        }
        String executeResult = upper(logDO == null ? null : logDO.getExecuteResult());
        return containsAny(executeResult, "成功", "执行成功", "开锁成功", "开门成功", "SUCCESS")
                || containsAny(text, "成功", "执行成功", "开锁成功", "开门成功", "UNLOCK SUCCESS", "OPEN SUCCESS", "SUCCESS");
    }

    private boolean isFailed(LogDO logDO, String text) {
        String executeResult = upper(logDO == null ? null : logDO.getExecuteResult());

        // 1. 优先使用已经解析好的执行结果字段。
        if (containsAny(executeResult,
                "失败", "错误", "异常", "不可开锁", "未到入住时间", "未激活状态", "指令格式失败",
                "校验位失败", "校验密码失败", "指令时间过期", "基准ID过期", "凭证不存在", "房号不匹配",
                "FAIL", "FAILED", "ERROR")) {
            return true;
        }

        // 2. B0 固定位置解析执行结果码，避免在 MAC 或报文里全文搜索 E0/E1/E2 造成误判。
        String resultCode = parseB0ExecuteResultCode(logDO);
        if (resultCode != null) {
            return isB0FailedCode(resultCode);
        }

        // 3. 普通文本只判断明确失败词，不判断 E0/E1/E2 这类短码。
        return containsAny(text, "失败", "错误", "异常", "不可开锁", "未到入住时间", "FAIL", "FAILED", "ERROR");
    }

    private String parseB0SendCommandCode(LogDO logDO) {
        if (logDO == null) {
            return null;
        }
        if (StrUtil.isNotBlank(logDO.getSendCmd())) {
            return upper(logDO.getSendCmd());
        }
        String data = normalizeHex(logDO.getContentStr());
        if (data == null || !data.startsWith("B0") || data.length() < 4) {
            return null;
        }
        // B0 + 下发指令头，例如 B0A4......
        return data.substring(2, 4);
    }

    private String parseB0ExecuteResultCode(LogDO logDO) {
        if (logDO == null) {
            return null;
        }
        String data = normalizeHex(logDO.getContentStr());
        if (data == null || !data.startsWith("B0") || data.length() < 14) {
            return null;
        }
        // B0: 指令头2位 + 下发指令2位 + 指令序号6位 + 来源2位 + 执行结果2位。
        return data.substring(12, 14).toUpperCase();
    }

    private boolean isB0SuccessCode(String code) {
        String c = upper(code);
        // 结合当前 LockUtil4 解析，01/02/03 按成功类处理。
        return "01".equals(c) || "02".equals(c) || "03".equals(c);
    }

    private boolean isB0FailedCode(String code) {
        String c = upper(code);
        if (StrUtil.isBlank(c)) {
            return false;
        }
        if (isB0SuccessCode(c)) {
            return false;
        }
        return c.startsWith("E") || c.startsWith("F") || "04".equals(c) || "05".equals(c) || "06".equals(c);
    }

    private String normalizeHex(String value) {
        if (value == null) {
            return null;
        }
        String data = value.replace("0x", "")
                .replace("0X", "")
                .replaceAll("[^0-9A-Fa-f]", "")
                .toUpperCase();
        return data.length() == 0 ? null : data;
    }

    private String upper(String value) {
        return value == null ? "" : value.trim().toUpperCase();
    }

    private String extractPhone(LogDO logDO) {
        if (logDO == null || StrUtil.isBlank(logDO.getPhone())) {
            return null;
        }
        return GuestUnlockEvidence.normalizePhone(logDO.getPhone());
    }

    private boolean isCurrentOrderGuestPhone(AlertContext context, String phone) {
        return GuestPhoneMatch.MATCH.equals(matchCurrentOrderGuestPhone(context, phone));
    }

    private GuestPhoneMatch matchCurrentOrderGuestPhone(AlertContext context, String phone) {
        if (context == null || context.getLogDO() == null || context.getActiveOrder() == null || StrUtil.isBlank(phone)) {
            return GuestPhoneMatch.NOT_MATCH;
        }
        String normalizedPhone = GuestUnlockEvidence.normalizePhone(phone);
        if (StrUtil.isBlank(normalizedPhone)) {
            return GuestPhoneMatch.NOT_MATCH;
        }
        try {
            // 快速路径：兼容目前绝大多数 11 位手机号数据。
            GuestsDO guest = guestsMapper.selectByOrderIdAndStoreIdAndPhone(
                    context.getActiveOrder().getId(), context.getLogDO().getStoreId(), normalizedPhone);
            if (guest != null) {
                return GuestPhoneMatch.MATCH;
            }

            /*
             * 兼容历史手机号格式：+86、0086、空格和短横线。
             * SQL 精确等值匹配失败时，只查询当前订单、当前门店的少量入住人并在 Java 中归一化比较，
             * 避免为了兼容格式在数据库列上套函数而破坏索引。
             */
            List<GuestsDO> orderGuests = guestsMapper.selectByOrderIdAndStoreId(
                    context.getActiveOrder().getId(), context.getLogDO().getStoreId());
            if (CollUtil.isNotEmpty(orderGuests)) {
                for (GuestsDO orderGuest : orderGuests) {
                    if (orderGuest == null || !isGuestEffectiveAtEventTime(orderGuest, context.getEventTime())) {
                        continue;
                    }
                    if (GuestUnlockEvidence.samePhone(normalizedPhone, orderGuest.getPhone())) {
                        return GuestPhoneMatch.MATCH;
                    }
                }
            }
            return GuestPhoneMatch.NOT_MATCH;
        } catch (Exception ex) {
            log.warn("[matchCurrentOrderGuestPhone][查询入住人手机号失败 storeId={}, orderId={}, phone={}, reason={}]",
                    context.getLogDO().getStoreId(), context.getActiveOrder().getId(), maskPhone(normalizedPhone), ex.getMessage());
            return GuestPhoneMatch.UNKNOWN;
        }
    }

    private boolean isGuestEffectiveAtEventTime(GuestsDO guest, LocalDateTime eventTime) {
        if (guest == null || Integer.valueOf(2).equals(guest.getStatus())) {
            return false;
        }
        if (eventTime == null) {
            return true;
        }
        if (guest.getLiveInAt() != null && guest.getLiveInAt().isAfter(eventTime)) {
            return false;
        }
        return guest.getLiveOutAt() == null || guest.getLiveOutAt().isAfter(eventTime);
    }

    private boolean isStoreStaffPhone(Long storeId, String phone) {
        if (storeId == null || StrUtil.isBlank(phone)) {
            return false;
        }
        try {
            AdminUserDO user = adminUserMapper.selectByMobile(phone);
            if (user == null || user.getId() == null) {
                return false;
            }
            // system_users.status 通常 0=开启，非 0 的禁用账号不作为员工开门依据。
            if (user.getStatus() != null && !Integer.valueOf(0).equals(user.getStatus())) {
                return false;
            }
            if (userStoreMapper.existsByUserIdAndStoreId(user.getId(), storeId)) {
                return true;
            }
            StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
            return store != null && store.getDeptId() != null && store.getDeptId().equals(user.getDeptId());
        } catch (Exception ex) {
            log.warn("[isStoreStaffPhone][查询门店员工手机号失败 storeId={}, phone={}, reason={}]",
                    storeId, maskPhone(phone), ex.getMessage());
            return false;
        }
    }

    private String maskPhone(String phone) {
        if (StrUtil.isBlank(phone) || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private boolean containsAny(String text, String... keywords) {
        if (StrUtil.isBlank(text) || keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && text.contains(keyword.toUpperCase())) {
                return true;
            }
        }
        return false;
    }

    private boolean isMasterLock(RoomDeviceBindDO bind) {
        if (bind == null) {
            return false;
        }
        return Integer.valueOf(1).equals(bind.getDeviceType())
                || "MASTER_LOCK".equalsIgnoreCase(bind.getBindRole())
                || "DOOR_LOCK_MODULE".equalsIgnoreCase(bind.getBindRole());
    }

    private Integer parsePower(String power, String text) {
        String value = StrUtil.trimToNull(power);
        if (value == null && text != null) {
            int index = text.indexOf("电量");
            if (index >= 0) {
                String tail = text.substring(index);
                String digits = tail.replaceAll("[^0-9]", " ").trim();
                if (digits.contains(" ")) {
                    digits = digits.substring(0, digits.indexOf(" "));
                }
                value = digits;
            }
        }
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Integer.valueOf(value.replace("%", "").trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private List<AlertCandidate> distinctByEventType(List<AlertCandidate> list) {
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        List<AlertCandidate> result = new ArrayList<AlertCandidate>();
        Set<String> set = new HashSet<String>();
        for (AlertCandidate item : list) {
            if (set.add(item.getEventType())) {
                result.add(item);
            }
        }
        return result;
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value;
            }
        }
        return null;
    }

    private String safe(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private String shortText(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        return text.length() > maxLength ? text.substring(0, maxLength) : text;
    }

    private enum OccupancyState {
        STAY,
        NON_STAY,
        UNKNOWN
    }

    private enum GuestPhoneMatch {
        MATCH,
        NOT_MATCH,
        UNKNOWN
    }

    private enum GuestUnlockDecision {
        VERIFIED_GUEST,
        CONFIRMED_NON_GUEST,
        UNKNOWN
    }

    @Data
    @AllArgsConstructor
    private static class OccupancyResolution {
        private OccupancyState state;
        private LiveOrderDO order;
        private String reason;

        static OccupancyResolution stay(LiveOrderDO order) {
            return new OccupancyResolution(OccupancyState.STAY, order, null);
        }

        static OccupancyResolution nonStay() {
            return new OccupancyResolution(OccupancyState.NON_STAY, null, null);
        }

        static OccupancyResolution unknown(String reason) {
            return new OccupancyResolution(OccupancyState.UNKNOWN, null, reason);
        }
    }

    @Data
    @AllArgsConstructor
    private static class GuestUnlockJudgement {
        private GuestUnlockDecision decision;
        private String reason;

        static GuestUnlockJudgement guest(String reason) {
            return new GuestUnlockJudgement(GuestUnlockDecision.VERIFIED_GUEST, reason);
        }

        static GuestUnlockJudgement nonGuest(String reason) {
            return new GuestUnlockJudgement(GuestUnlockDecision.CONFIRMED_NON_GUEST, reason);
        }

        static GuestUnlockJudgement unknown(String reason) {
            return new GuestUnlockJudgement(GuestUnlockDecision.UNKNOWN, reason);
        }

        boolean isVerifiedGuest() {
            return GuestUnlockDecision.VERIFIED_GUEST.equals(decision);
        }

        boolean isConfirmedNonGuest() {
            return GuestUnlockDecision.CONFIRMED_NON_GUEST.equals(decision);
        }

        boolean isUnknown() {
            return GuestUnlockDecision.UNKNOWN.equals(decision);
        }
    }

    @Data
    @AllArgsConstructor
    private static class AlertContext {
        private LogDO logDO;
        private RoomDeviceBindDO bind;
        private RoomDO room;
        private LiveOrderDO activeOrder;
        private OccupancyState occupancyState;
        private String occupancyReason;
        private String roomNo;
        private LocalDateTime eventTime;
        private String text;
        private LockPhysicalRecordParser.ParseResult physicalRecord;
        private boolean hasCleanWorkOrder;
        private LocalDateTime previousSuccessfulUnlockTime;
        private Long minutesSincePreviousUnlock;
    }

    @Data
    @AllArgsConstructor
    private static class AlertCandidate {
        private String eventType;
        private Integer eventLevel;
        private String title;
        private String content;
    }

    /**
     * 小程序端固定展示的7个事件类型
     */
    private static final List<AlertEventTypeEnum> APP_FIXED_EVENT_TYPES = List.of(
            AlertEventTypeEnum.SUSPECTED_FLY_ROOM,
            AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK,
            AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK,
            AlertEventTypeEnum.LOCK_OPERATION_FAILED,
            AlertEventTypeEnum.FAKE_LOCK_ALARM,
            AlertEventTypeEnum.LOW_POWER,
            AlertEventTypeEnum.UNLOCK_FAILED
    );

    @Override
    public List<AppAlertEventSummaryRespVO> getEventSummary(Long storeId) {
        flyRoomAccessGuard.assertStore(storeId);
        List<AlertEventDO> allEvents = alertEventMapper.selectList(new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, storeId)
                .eq(AlertEventDO::getDeleted, false));
        
        Map<String, List<AlertEventDO>> eventGroupMap = allEvents.stream()
                .collect(Collectors.groupingBy(AlertEventDO::getEventType));
        
        List<AppAlertEventSummaryRespVO> summaryList = new ArrayList<>();
        
        int totalAllCount = 0;
        int totalHandledCount = 0;
        
        // 固定返回7个事件类型，即使没有数据也返回（未处理数为0）
        for (AlertEventTypeEnum fixedType : APP_FIXED_EVENT_TYPES) {
            String eventType = fixedType.getCode();
            List<AlertEventDO> events = eventGroupMap.getOrDefault(eventType, new ArrayList<>());
            
            AppAlertEventSummaryRespVO summary = new AppAlertEventSummaryRespVO();
            summary.setEventType(eventType);
            summary.setEventTitle(fixedType.getName());
            summary.setTotalCount(events.size());
            
            long handledCount = events.stream()
                    .filter(e -> Integer.valueOf(1).equals(e.getStatus()))
                    .count();
            summary.setHandledCount((int) handledCount);
            summary.setUnhandledCount(events.size() - (int) handledCount);
            
            summaryList.add(summary);
            
            totalAllCount += events.size();
            totalHandledCount += (int) handledCount;
        }
        
        // 添加"全部"汇总项
        AppAlertEventSummaryRespVO allSummary = new AppAlertEventSummaryRespVO();
        allSummary.setEventType("ALL");
        allSummary.setEventTitle("全部");
        allSummary.setTotalCount(totalAllCount);
        allSummary.setHandledCount(totalHandledCount);
        allSummary.setUnhandledCount(totalAllCount - totalHandledCount);
        summaryList.add(0, allSummary);
        
        return summaryList;
    }

    @Override
    public PageResult<AppAlertEventDetailRespVO> getEventDetailPage(AppAlertEventDetailReqVO reqVO) {
        flyRoomAccessGuard.assertStore(reqVO.getStoreId());
        LambdaQueryWrapper<AlertEventDO> wrapper = new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, reqVO.getStoreId())
                .eq(AlertEventDO::getDeleted, false)
                .eq(reqVO.getEventType() != null, AlertEventDO::getEventType, reqVO.getEventType())
                .eq(reqVO.getStatus() != null, AlertEventDO::getStatus, reqVO.getStatus());
        
        // 处理时间范围查询，避免空指针异常
        if (reqVO.getEventTime() != null && reqVO.getEventTime().length > 0) {
            wrapper.ge(AlertEventDO::getEventTime, reqVO.getEventTime()[0]);
        }
        if (reqVO.getEventTime() != null && reqVO.getEventTime().length > 1) {
            wrapper.le(AlertEventDO::getEventTime, reqVO.getEventTime()[1]);
        }
        
        wrapper.orderByDesc(AlertEventDO::getEventTime)
                .orderByDesc(AlertEventDO::getId);
        
        PageResult<AlertEventDO> pageResult = alertEventMapper.selectPage(reqVO, wrapper);
        
        Map<Long, RoomDeviceBindDO> masterLockMap = roomDeviceBindMapper.selectActiveListByStoreId(reqVO.getStoreId()).stream()
                .filter(item -> "MASTER_LOCK".equals(item.getBindRole()))
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, item -> item, (a, b) -> a));
        
        List<AppAlertEventDetailRespVO> detailList = pageResult.getList().stream()
                .map(event -> {
                    AppAlertEventDetailRespVO respVO = new AppAlertEventDetailRespVO();
                    respVO.setId(event.getId());
                    respVO.setRoomNo(event.getRoomNo());
                    respVO.setEventTitle(event.getEventTitle());
                    String eventBrief = resolveEventBrief(event);
                    respVO.setEventBrief(eventBrief);
                    // 兼容已经上线、仍读取 eventContent 的旧版 B 端：这里也只返回用户可读文案，
                    // 不再把 MAC、messageId、内部枚举、日志摘要等技术信息暴露给普通用户。
                    respVO.setEventContent(eventBrief);
                    respVO.setEventTime(event.getEventTime());
                    respVO.setStatus(event.getStatus());
                    respVO.setNotifyStatus(event.getNotifyStatus());
                    
                    RoomDeviceBindDO masterLock = masterLockMap.get(event.getRoomId());
                    respVO.setHasMasterLock(masterLock != null);
                    
                    if (event.getRoomId() != null) {
                        RoomDO room = roomMapper.selectById(event.getRoomId());
                        if (room != null) {
                            respVO.setPower(StrUtil.blankToDefault(room.getPower(), "0"));
                        } else {
                            respVO.setPower("0");
                        }
                    } else {
                        respVO.setPower("0");
                    }
                    
                    return respVO;
                })
                .collect(Collectors.toList());
        
        return new PageResult<>(detailList, pageResult.getTotal());
    }

        @Override
    public AppAlertEventStatsRespVO getEventStats(Long storeId) {
        flyRoomAccessGuard.assertStore(storeId);
        AppAlertEventStatsRespVO resp = new AppAlertEventStatsRespVO();
        if (storeId == null) {
            resp.setChartData(Collections.emptyList());
            resp.setTypeStats(Collections.emptyMap());
            return resp;
        }

        // 一次性查出该门店全部未删除告警，后续按时间区间在 Java 端过滤
        // deleted 字段有 @TableLogic 注解，MyBatis-Plus 会自动追加 deleted = 0 条件，无需手动添加
        List<AlertEventDO> allEvents = alertEventMapper.selectList(new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, storeId));

        LocalDateTime now = LocalDateTime.now();
        LocalDate today = now.toLocalDate();
        LocalDateTime todayStart = today.atStartOfDay();
        LocalDateTime yesterdayStart = todayStart.minusDays(1);
        // 各区间均不含今天，截止到昨天 23:59:59（end 为排除边界）
        // 近7天 / 近30天：以昨天为最后一天，往前推 7 / 30 天
        LocalDateTime last7Start = todayStart.minusDays(7);
        LocalDateTime last30Start = todayStart.minusDays(30);
        LocalDateTime thisMonthStart = now.withDayOfMonth(1).toLocalDate().atStartOfDay();
        LocalDateTime lastMonthStart = thisMonthStart.minusMonths(1);
        LocalDateTime lastMonthEnd = thisMonthStart;

        // 5 个时间区间（end 均为排除边界，即截止到昨天 23:59:59；上月为上月 1 号至月底）
        List<PeriodRange> ranges = new ArrayList<>();
        ranges.add(new PeriodRange("yesterday", "昨天", yesterdayStart, todayStart));
        ranges.add(new PeriodRange("last7days", "近7天", last7Start, todayStart));
        ranges.add(new PeriodRange("last30days", "近30天", last30Start, todayStart));
        ranges.add(new PeriodRange("thisMonth", "本月", thisMonthStart, todayStart));
        ranges.add(new PeriodRange("lastMonth", "上月", lastMonthStart, lastMonthEnd));

        List<AppAlertEventStatsRespVO.PeriodStat> chartData = new ArrayList<>();
        Map<String, List<AppAlertEventStatsRespVO.TypeStat>> typeStats = new LinkedHashMap<>();
        Map<String, List<AppAlertEventStatsRespVO.DailyStat>> dailyStats = new LinkedHashMap<>();

        for (PeriodRange range : ranges) {
            List<AlertEventDO> periodEvents = allEvents.stream()
                    .filter(e -> {
                        // eventTime 为空时回退到 createTime，避免旧数据被全部排除
                        LocalDateTime t = e.getEventTime() != null ? e.getEventTime() : e.getCreateTime();
                        return t != null
                                && !t.isBefore(range.start)
                                && t.isBefore(range.end);
                    })
                    .collect(Collectors.toList());

            int total = periodEvents.size();
            long handled = periodEvents.stream()
                    .filter(e -> Integer.valueOf(1).equals(e.getStatus()))
                    .count();

            AppAlertEventStatsRespVO.PeriodStat stat = new AppAlertEventStatsRespVO.PeriodStat();
            stat.setPeriodKey(range.key);
            stat.setPeriodLabel(range.label);
            stat.setTotalCount(total);
            stat.setHandledCount((int) handled);
            stat.setUnhandledCount(total - (int) handled);
            chartData.add(stat);

            // 该区间按事件类型分组
            Map<String, List<AlertEventDO>> groupMap = periodEvents.stream()
                    .collect(Collectors.groupingBy(AlertEventDO::getEventType));
            List<AppAlertEventStatsRespVO.TypeStat> typeList = new ArrayList<>();
            for (AlertEventTypeEnum fixedType : APP_FIXED_EVENT_TYPES) {
                List<AlertEventDO> events = groupMap.getOrDefault(fixedType.getCode(), Collections.emptyList());
                long typeHandled = events.stream()
                        .filter(e -> Integer.valueOf(1).equals(e.getStatus()))
                        .count();
                AppAlertEventStatsRespVO.TypeStat ts = new AppAlertEventStatsRespVO.TypeStat();
                ts.setEventType(fixedType.getCode());
                ts.setEventTitle(fixedType.getName());
                ts.setTotalCount(events.size());
                ts.setHandledCount((int) typeHandled);
                ts.setUnhandledCount(events.size() - (int) typeHandled);
                typeList.add(ts);
            }
            typeStats.put(range.key, typeList);

            // 该区间按日期分组，用于按天柱状图
            dailyStats.put(range.key, buildDailyStats(periodEvents, range, today));
        }

        resp.setChartData(chartData);
        resp.setTypeStats(typeStats);
        resp.setDailyStats(dailyStats);
        return resp;
    }

    private static final DateTimeFormatter DAILY_KEY_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DAILY_LABEL_FMT = DateTimeFormatter.ofPattern("MM-dd");

    /**
     * 构建按天的明细：遍历区间内的每一天，每天返回 7 个固定类型的小计。
     * 每天的 typeList 与 APP_FIXED_EVENT_TYPES 顺序保持一致，便于前端分组柱状图对齐。
     */
    private List<AppAlertEventStatsRespVO.DailyStat> buildDailyStats(List<AlertEventDO> periodEvents,
                                                                     PeriodRange range, LocalDate today) {
        // 计算区间内涉及的日期（按天）
        List<LocalDate> days = new ArrayList<>();
        LocalDate startDay = range.start.toLocalDate();
        LocalDate endDay = range.end.toLocalDate();
        for (LocalDate d = startDay; !d.isAfter(endDay); d = d.plusDays(1)) {
            LocalDateTime dayStart = d.atStartOfDay();
            LocalDateTime dayEnd = d.plusDays(1).atStartOfDay();
            // 仅保留与区间有交集的日期
            if (dayStart.isBefore(range.end) && dayEnd.isAfter(range.start)) {
                days.add(d);
            }
        }
        // 倒序：最近一天在前
        Collections.reverse(days);

        // 按日期 + 类型预分组（eventTime 为空时回退到 createTime）
        Map<LocalDate, Map<String, List<AlertEventDO>>> dayTypeMap = new HashMap<>();
        for (AlertEventDO e : periodEvents) {
            LocalDateTime et = e.getEventTime() != null ? e.getEventTime() : e.getCreateTime();
            if (et == null) {
                continue;
            }
            LocalDate d = et.toLocalDate();
            dayTypeMap.computeIfAbsent(d, k -> new HashMap<>())
                    .computeIfAbsent(e.getEventType(), k -> new ArrayList<>())
                    .add(e);
        }

        List<AppAlertEventStatsRespVO.DailyStat> dailyList = new ArrayList<>();
        for (LocalDate d : days) {
            AppAlertEventStatsRespVO.DailyStat ds = new AppAlertEventStatsRespVO.DailyStat();
            ds.setDateKey(d.format(DAILY_KEY_FMT));
            ds.setDateLabel(buildDailyLabel(d, today));

            Map<String, List<AlertEventDO>> typeMap = dayTypeMap.getOrDefault(d, Collections.emptyMap());
            List<AppAlertEventStatsRespVO.TypeStat> dayTypeList = new ArrayList<>();
            for (AlertEventTypeEnum fixedType : APP_FIXED_EVENT_TYPES) {
                List<AlertEventDO> events = typeMap.getOrDefault(fixedType.getCode(), Collections.emptyList());
                long typeHandled = events.stream()
                        .filter(e -> Integer.valueOf(1).equals(e.getStatus()))
                        .count();
                AppAlertEventStatsRespVO.TypeStat ts = new AppAlertEventStatsRespVO.TypeStat();
                ts.setEventType(fixedType.getCode());
                ts.setEventTitle(fixedType.getName());
                ts.setTotalCount(events.size());
                ts.setHandledCount((int) typeHandled);
                ts.setUnhandledCount(events.size() - (int) typeHandled);
                dayTypeList.add(ts);
            }
            ds.setTypeList(dayTypeList);
            dailyList.add(ds);
        }
        return dailyList;
    }

    private String buildDailyLabel(LocalDate d, LocalDate today) {
        if (d.equals(today)) {
            return "今天";
        }
        if (d.equals(today.minusDays(1))) {
            return "昨天";
        }
        return d.format(DAILY_LABEL_FMT);
    }

    @AllArgsConstructor
    @Data
    private static class PeriodRange {
        private String key;
        private String label;
        private LocalDateTime start;
        private LocalDateTime end;
    }
}