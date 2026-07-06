package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventHandleReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomclean.RoomCleanMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.userstore.UserStoreMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertStatusEnum;
import com.nexloko.lkl.module.hotel.enums.alert.NotifyStatusEnum;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
    private RoomCleanMapper roomCleanMapper;
    @Resource
    private LiveOrderMapper liveOrderMapper;
    @Resource
    private GuestsMapper guestsMapper;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private UserStoreMapper userStoreMapper;
    @Resource
    private AdminUserMapper adminUserMapper;
    @Resource
    private LogMongoRepository logMongoRepository;

    @Override
    public PageResult<AlertEventDO> getEventPage(AlertEventPageReqVO reqVO) {
        return alertEventMapper.selectPage(reqVO);
    }

    @Override
    public AlertEventDO getEvent(Long id) {
        return alertEventMapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void handleEvent(AlertEventHandleReqVO reqVO) {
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
                .eq(AlertEventDO::getDeleted, false));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void detectByLockLog(LogDO logDO) {
        if (logDO == null || logDO.getStoreId() == null) {
            return;
        }
        try {
            AlertContext context = buildContext(logDO);
            List<AlertCandidate> candidates = buildCandidates(context);
            if (CollUtil.isEmpty(candidates)) {
                return;
            }
            List<AlertRuleDO> rules = alertRuleService.getEnabledRules(logDO.getStoreId());
            AlertRuleDO fallbackTemplateRule = findFallbackTemplateRule(rules);
            for (AlertCandidate candidate : candidates) {
                AlertRuleDO rule = findRule(rules, candidate.getEventType());
                if (rule == null) {
                    rule = buildRuntimeDefaultRule(candidate.getEventType(), candidate.getEventLevel());
                }
                applyFallbackTemplate(rule, fallbackTemplateRule);
                createEventIfNeeded(context, candidate, rule);
            }
        } catch (Exception ex) {
            // 告警识别不能影响门锁日志主链路。
            log.warn("[detectByLockLog][飞房/异常告警识别失败 logId={}, mongoId={}, reason={}]",
                    logDO.getId(), logDO.getMongoId(), ex.getMessage(), ex);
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
        if (storeId == null) {
            return 0;
        }
        int safeMinutes = minutes == null || minutes <= 0 ? 1440 : minutes;
        int safeLimit = limit == null || limit <= 0 ? 200 : Math.min(limit, 1000);
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime beginTime = now.minusMinutes(safeMinutes);
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByStoreId(storeId);
        if (CollUtil.isEmpty(binds)) {
            return 0;
        }
        List<AlertRuleDO> rules = alertRuleService.getEnabledRules(storeId);
        AlertRuleDO rule = findRule(rules, AlertEventTypeEnum.LOCK_DISCONNECTED_LONG.getCode());
        if (rule == null) {
            rule = buildRuntimeDefaultRule(AlertEventTypeEnum.LOCK_DISCONNECTED_LONG.getCode(), 2);
            rule.setSilenceMinutes(safeMinutes);
        }
        int count = 0;
        for (RoomDeviceBindDO bind : binds) {
            if (count >= safeLimit || !isMasterLock(bind)) {
                continue;
            }
            RoomDO room = bind.getRoomId() == null ? null : roomMapper.selectById(bind.getRoomId());
            String roomNo = room == null ? null : firstNotBlank(room.getNum(), room.getNickNum());
            List<LogDO> logs = logMongoRepository.selectByRoomLockContextAndStoreIdAndTimeRange(
                    storeId, bind.getDeviceMac(), bind.getDeviceId(), room == null ? null : room.getNum(),
                    room == null ? null : room.getNickNum(), beginTime, now);
            if (CollUtil.isNotEmpty(logs)) {
                continue;
            }
            AlertEventDO duplicate = alertEventMapper.selectRecentDuplicate(
                    storeId, roomNo, bind.getDeviceMac(), AlertEventTypeEnum.LOCK_DISCONNECTED_LONG.getCode(), now.minusMinutes(rule.getSilenceMinutes() == null ? safeMinutes : rule.getSilenceMinutes()));
            if (duplicate != null) {
                continue;
            }
            AlertEventDO event = AlertEventDO.builder()
                    .storeId(storeId)
                    .roomId(bind.getRoomId())
                    .roomNo(roomNo)
                    .deviceMac(bind.getDeviceMac())
                    .eventType(AlertEventTypeEnum.LOCK_DISCONNECTED_LONG.getCode())
                    .eventLevel(rule.getEventLevel() == null ? 2 : rule.getEventLevel())
                    .eventTitle("门锁长期未连接")
                    .eventContent("门锁超过 " + safeMinutes + " 分钟没有日志/心跳上报。门店ID=" + storeId
                            + "，房间=" + StrUtil.blankToDefault(roomNo, "-")
                            + "，设备MAC=" + StrUtil.blankToDefault(bind.getDeviceMac(), "-"))
                    .eventTime(now)
                    .status(AlertStatusEnum.UNHANDLED)
                    .notifyStatus(NotifyStatusEnum.WAITING)
                    .build();
            alertEventMapper.insert(event);
            Integer notifyStatus = notifyRecordService.notifyAlertEvent(event, rule);
            alertEventMapper.updateNotifyStatus(event.getId(), notifyStatus == null ? NotifyStatusEnum.WAITING : notifyStatus);
            count++;
        }
        return count;
    }

    private AlertContext buildContext(LogDO logDO) {
        RoomDeviceBindDO bind = null;

        /*
         * 关键修复：设备绑定关系必须带 storeId 查询。
         * 原代码只按 deviceMac/deviceId 查询，在多门店或历史解绑数据存在时，可能串到别的门店房间，
         * 进而造成飞房误报或漏报。
         */
        if (StrUtil.isNotBlank(logDO.getDeviceMac())) {
            bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(logDO.getStoreId(), logDO.getDeviceMac());
        }
        if (bind == null && logDO.getDeviceId() != null) {
            bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceId(logDO.getStoreId(), logDO.getDeviceId());
        }

        RoomDO room = null;
        if (bind != null && bind.getRoomId() != null) {
            RoomDO bindRoom = roomMapper.selectById(bind.getRoomId());
            if (bindRoom != null && logDO.getStoreId().equals(bindRoom.getStoreId())) {
                room = bindRoom;
            }
        }
        if (room == null && StrUtil.isNotBlank(logDO.getRoom())) {
            room = roomMapper.selectByStoreIdAndRoomNoForAlert(logDO.getStoreId(), logDO.getRoom());
        }

        LocalDateTime eventTime = firstTime(logDO);
        LiveOrderDO activeOrder = null;
        if (room != null && room.getId() != null) {
            activeOrder = liveOrderMapper.selectActiveByStoreIdAndRoomIdForAlert(logDO.getStoreId(), room.getId(), eventTime);
        }

        String roomNo = room != null ? firstNotBlank(room.getNum(), room.getNickNum(), logDO.getRoom()) : logDO.getRoom();
        String text = mergeText(logDO);
        boolean hasCleanWorkOrder = room != null && room.getId() != null
                && roomCleanMapper.existsCleanWorkOrderForAlert(
                logDO.getStoreId(), room.getId(), eventTime,
                CLEAN_WORK_ORDER_LOOK_BACK_MINUTES, CLEAN_WORK_ORDER_LOOK_FORWARD_MINUTES);

        LocalDateTime previousSuccessfulUnlockTime = findPreviousSuccessfulUnlockTime(
                logDO, bind, room, eventTime, FLY_ROOM_STAY_OVER_MINUTES);
        Long minutesSincePreviousUnlock = null;
        if (previousSuccessfulUnlockTime != null && eventTime != null) {
            minutesSincePreviousUnlock = ChronoUnit.MINUTES.between(previousSuccessfulUnlockTime, eventTime);
        }

        return new AlertContext(logDO, bind, room, activeOrder, roomNo, eventTime, text,
                hasCleanWorkOrder, previousSuccessfulUnlockTime, minutesSincePreviousUnlock);
    }

    private List<AlertCandidate> buildCandidates(AlertContext context) {
        List<AlertCandidate> list = new ArrayList<AlertCandidate>();
        if (context == null || context.getLogDO() == null) {
            return list;
        }

        LogDO logDO = context.getLogDO();
        String text = context.getText();

        /*
         * 数据来源统一归一：
         * - C_CLIENT：C 端小程序 / profileapi / 蓝牙；
         * - FACTORY_TEST：工厂测试；
         * - BEANCOMM：RCU 网关上报或后台通过 RCU 下发。
         *
         * 工厂测试允许触发“设备本身异常”（低电量、假锁、失败码），但不参与飞房/入住期非客人开锁，
         * 避免测试台上的日志被误当成酒店房间真实入住风险。
         */
        String platformSource = normalizePlatformSource(logDO);
        boolean factoryTest = LockLogPlatformConstants.PLATFORM_FACTORY_TEST.equals(platformSource);

        boolean unlock = isUnlock(logDO, text);
        boolean successUnlock = isSuccessfulUnlock(logDO, text);
        boolean failed = isFailed(logDO, text);
        boolean noActiveOrder = context.getActiveOrder() == null;
        boolean hasActiveOrder = context.getActiveOrder() != null;
        boolean noBind = context.getBind() == null;
        boolean noCleanWorkOrder = !context.isHasCleanWorkOrder();
        boolean stoppedRoom = isStoppedRoom(context.getRoom());
        boolean deviceFeedback = isDeviceFeedback(logDO);
        boolean staffOperation = isStaffOperation(context);
        boolean customerOperation = isCustomerOperation(context);
        boolean currentGuestUnlock = isCurrentGuestUnlock(context);
        boolean manualKey = isManualKey(text);
        boolean tempCardOpen = isTempCardOpen(logDO, text);
        boolean recentTempCardIssue = successUnlock && hasRecentTempCardIssue(context, TEMP_CARD_PAIR_WINDOW_MINUTES);
        boolean writeCard = isWriteCard(text);
        boolean passwordIssued = isPasswordIssued(text);
        boolean powerOn = isPowerOn(text);
        boolean externalOpenSuccess = isExternalOpenSuccess(context);
        String physicalActionCode = resolvePhysicalActionCode(logDO, text);
        String commandResultCode = resolveCommandResultCode(logDO, text);

        /*
         * 飞房逻辑，当前阶段不接 PMS，只基于当前系统入住单 + 门锁/取电日志判断：
         * 1）非入住期间检测到反锁开启，超过 40 分钟未检测到反锁取消；
         * 2）非入住期间检测到外开成功后，1 小时后又收到开门信号，或取电持续 1 小时以上。
         */
        if (!factoryTest && noActiveOrder && noCleanWorkOrder
                && hasAntiLockOnWithoutCancelOverMinutes(context, FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode(), 2,
                    "疑似飞房：反锁信号未取消",
                    "非入住期间检测到反锁开启，超过 " + FLY_ROOM_ANTI_LOCK_CANCEL_TIMEOUT_MINUTES + " 分钟未检测到反锁取消信号。"));
        }
        if (!factoryTest && noActiveOrder && noCleanWorkOrder
                && hasExternalOpenStayOverMinutes(context, FLY_ROOM_STAY_OVER_MINUTES)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode(), 2,
                    "疑似飞房：非入住期间逗留超1小时",
                    "非入住期间检测到外开成功后，持续逗留、再次开门或取电超过 " + FLY_ROOM_STAY_OVER_MINUTES + " 分钟。"));
        }

        /* 非入住时段外开。 */
        if (!factoryTest && noActiveOrder && noCleanWorkOrder && externalOpenSuccess) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode(), 1,
                    "非入住时段外开",
                    buildExternalOpenReason(context, "非入住时段检测到外开成功")));
        }

        /* 入住时段非客人开锁。 */
        if (!factoryTest && hasActiveOrder && externalOpenSuccess && !currentGuestUnlock) {
            list.add(new AlertCandidate(AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode(), 1,
                    "入住时段非客人开锁",
                    buildExternalOpenReason(context, "入住时段检测到非本房住客外开成功")));
        }

        /* 兼容原有非订单开锁/反馈开锁。 */
        if (!factoryTest && successUnlock && noActiveOrder && noCleanWorkOrder) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_ORDER_UNLOCK.getCode(), 3,
                    "非订单期开锁",
                    "当前房间没有有效入住单，也没有清洁工单兜底，但产生了成功开锁/开门记录。"));
        }
        if (!factoryTest && successUnlock && deviceFeedback && noActiveOrder) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_FEEDBACK_UNLOCK.getCode(), 3,
                    "非入住期反馈开锁",
                    "设备在非入住期反馈了成功开锁/开门结果。"));
        }

        if (!factoryTest && successUnlock && hasActiveOrder && staffOperation) {
            list.add(new AlertCandidate(AlertEventTypeEnum.STAFF_OUTSIDE_STAY_UNLOCK.getCode(), 2,
                    "入住期员工外开",
                    "入住单生效期间，检测到员工账号、后台、管理端、RCU 或非住客手机蓝牙类开门记录。"));
        }

        if (!factoryTest && successUnlock && stoppedRoom && customerOperation) {
            list.add(new AlertCandidate(AlertEventTypeEnum.STOPPED_ROOM_CUSTOMER_OPEN.getCode(), 3,
                    "停用期客户外开",
                    "房间处于停用状态，但产生了客户/住客侧成功开门记录。"));
        }

        if (manualKey) {
            list.add(new AlertCandidate(AlertEventTypeEnum.MANUAL_KEY_ISSUED.getCode(), 2,
                    "手工发钥匙提醒",
                    "检测到手工发钥匙、机械钥匙、备用钥匙或应急钥匙相关记录。"));
            if (!factoryTest && noActiveOrder) {
                list.add(new AlertCandidate(AlertEventTypeEnum.NO_ORDER_KEY_ISSUED.getCode(), 3,
                        "无订单发钥匙",
                        "当前房间无有效入住单，但产生了发钥匙/钥匙下发相关操作。"));
            }
        }

        if (successUnlock && (tempCardOpen || recentTempCardIssue)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.TEMP_CARD_OPEN.getCode(), 2,
                    "制作临时卡与开门",
                    "检测到临时卡、CD 卡、一次性卡等临时凭证制作记录，并产生成功开门记录。"));
        }

        if (!factoryTest && noActiveOrder && writeCard) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_WRITE_CARD.getCode(), 3,
                    "非入住期制卡",
                    "当前房间无有效入住单，但产生了制卡、写卡或发卡记录。"));
        }
        if (!factoryTest && noActiveOrder && passwordIssued) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_PASSWORD_ISSUED.getCode(), 3,
                    "非入住期下发密码",
                    "当前房间无有效入住单，但产生了密码下发、临时密码或动态密码生成记录。"));
        }
        if (!factoryTest && noActiveOrder && powerOn) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_POWER_ON.getCode(), 3,
                    "非入住期通电",
                    "当前房间无有效入住单，但产生了插卡取电、远程通电或设备通电记录。"));
        }

        if (successUnlock && containsAny(text, "后台", "远程开锁", "远程开门", "管理端", "PC")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.BACKEND_REMOTE_UNLOCK.getCode(), 2,
                    "后台远程开锁",
                    "检测到后台管理端或系统接口主动下发远程开锁并成功。"));
        }
        if (successUnlock && containsAny(text, "手机蓝牙", "蓝牙开锁", "蓝牙开门", "小程序蓝牙", "BLE")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.MOBILE_BLUETOOTH_UNLOCK.getCode(), 2,
                    "手机蓝牙开锁",
                    "检测到手机蓝牙或小程序蓝牙开锁成功。"));
        }
        if (successUnlock && isRcuRelated(logDO, text)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.RCU_UNLOCK.getCode(), 2,
                    "RCU开锁",
                    "检测到 RCU、网关或客控设备产生开锁记录。"));
        }
        if (successUnlock && containsAny(text, "机械钥匙", "备用钥匙", "应急钥匙")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.MECHANICAL_KEY_UNLOCK.getCode(), 2,
                    "机械钥匙开门",
                    "检测到机械钥匙、备用钥匙或应急钥匙开门。"));
        }

        /* 低电量预警，B1/B5 物理模式 0x09 / 0x0A。 */
        Integer power = parsePower(context.getLogDO().getPower(), text);
        if (isLowPowerPhysicalAction(physicalActionCode) || (power != null && power <= 40)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.LOW_POWER.getCode(), 1,
                    "低电量预警",
                    power == null ? "收到门锁低电量物理模式 " + safeCode(physicalActionCode) + "。"
                            : "门锁剩余电量" + power + "%"));
        }

        /* 假锁预警，B1/B5 物理模式 0x0B。 */
        if (isFakeLockPhysicalAction(physicalActionCode)) {
            list.add(new AlertCandidate(AlertEventTypeEnum.FAKE_LOCK_ALARM.getCode(), 1,
                    "假锁预警",
                    "门没有关紧。"));
        }

        /*：操作门锁失败，B1/B4/B5 返回 0xE0~0xE3。 */
        if (isLockOperationFailedCode(commandResultCode) || isLockOperationFailedCode(physicalActionCode)) {
            String code = firstNotBlank(commandResultCode, physicalActionCode);
            list.add(new AlertCandidate(AlertEventTypeEnum.LOCK_OPERATION_FAILED.getCode(), 1,
                    "操作门锁失败",
                    StrUtil.blankToDefault(resolveLockResultName(code), "操作门锁异常")));
        }

        /* 开锁失败，B1/B4/B5 返回 0xE4~0xF0。 */
        if (isUnlockFailedCode(commandResultCode) || isUnlockFailedCode(physicalActionCode)) {
            String code = firstNotBlank(commandResultCode, physicalActionCode);
            list.add(new AlertCandidate(AlertEventTypeEnum.UNLOCK_FAILED.getCode(), 1,
                    "开锁失败",
                    StrUtil.blankToDefault(resolveLockResultName(code), "开锁失败")));
        } else if (unlock && failed) {
            list.add(new AlertCandidate(AlertEventTypeEnum.UNLOCK_FAILED.getCode(), 1,
                    "开锁失败/异常提醒",
                    "检测到开锁失败、门锁返回错误、不可开锁或未到入住时间等异常结果。"));
        }

        if (noBind && StrUtil.isNotBlank(context.getLogDO().getDeviceMac())) {
            list.add(new AlertCandidate(AlertEventTypeEnum.DEVICE_UNBIND_LOG.getCode(), 2,
                    "未绑定设备产生日志",
                    "当前设备 MAC 未查询到当前门店有效房间绑定关系。"));
        }
        return distinctByEventType(list);
    }

    private void createEventIfNeeded(AlertContext context, AlertCandidate candidate, AlertRuleDO rule) {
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
        AlertEventDO event = AlertEventDO.builder()
                .storeId(context.getLogDO().getStoreId())
                .roomId(context.getRoom() == null ? null : context.getRoom().getId())
                .roomNo(context.getRoomNo())
                .deviceMac(context.getLogDO().getDeviceMac())
                .eventType(candidate.getEventType())
                .eventLevel(rule.getEventLevel() == null ? candidate.getEventLevel() : rule.getEventLevel())
                .eventTitle(candidate.getTitle())
                .eventContent(buildEventContent(context, candidate))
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
        String text = mergeText(historyLog);
        boolean successUnlock = isSuccessfulUnlock(historyLog, text);
        boolean noActiveOrder = baseContext.getActiveOrder() == null;
        boolean hasActiveOrder = baseContext.getActiveOrder() != null;
        boolean noCleanWorkOrder = !baseContext.isHasCleanWorkOrder();
        boolean stoppedRoom = isStoppedRoom(baseContext.getRoom());
        String physicalActionCode = resolvePhysicalActionCode(historyLog, text);
        String commandResultCode = resolveCommandResultCode(historyLog, text);

        if (AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode().equals(eventType)) {
            return noActiveOrder && noCleanWorkOrder
                    && (isExternalOpenSuccess(historyLog, text) || isAntiLockOn(historyLog, text) || isDoorOpenSignal(historyLog, text) || isPowerOn(text));
        }
        if (AlertEventTypeEnum.NON_STAY_EXTERNAL_UNLOCK.getCode().equals(eventType)) {
            return noActiveOrder && noCleanWorkOrder && isExternalOpenSuccess(historyLog, text);
        }
        if (AlertEventTypeEnum.STAY_NON_GUEST_UNLOCK.getCode().equals(eventType)) {
            return hasActiveOrder && isExternalOpenSuccess(historyLog, text);
        }
        if (AlertEventTypeEnum.NON_ORDER_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && noActiveOrder && noCleanWorkOrder;
        }
        if (AlertEventTypeEnum.NON_STAY_FEEDBACK_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && isDeviceFeedback(historyLog) && noActiveOrder;
        }
        if (AlertEventTypeEnum.STAFF_OUTSIDE_STAY_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && hasActiveOrder && isStaffOperation(baseContext, historyLog, text);
        }
        if (AlertEventTypeEnum.STOPPED_ROOM_CUSTOMER_OPEN.getCode().equals(eventType)) {
            return successUnlock && stoppedRoom && isCustomerOperation(baseContext, historyLog, text);
        }
        if (AlertEventTypeEnum.MANUAL_KEY_ISSUED.getCode().equals(eventType)) {
            return isManualKey(text);
        }
        if (AlertEventTypeEnum.NO_ORDER_KEY_ISSUED.getCode().equals(eventType)) {
            return noActiveOrder && isManualKey(text);
        }
        if (AlertEventTypeEnum.TEMP_CARD_OPEN.getCode().equals(eventType)) {
            return successUnlock && isTempCardOpen(historyLog, text);
        }
        if (AlertEventTypeEnum.NON_STAY_WRITE_CARD.getCode().equals(eventType)) {
            return noActiveOrder && isWriteCard(text);
        }
        if (AlertEventTypeEnum.NON_STAY_PASSWORD_ISSUED.getCode().equals(eventType)) {
            return noActiveOrder && isPasswordIssued(text);
        }
        if (AlertEventTypeEnum.NON_STAY_POWER_ON.getCode().equals(eventType)) {
            return noActiveOrder && isPowerOn(text);
        }
        if (AlertEventTypeEnum.BACKEND_REMOTE_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && containsAny(text, "后台", "远程开锁", "远程开门", "管理端", "PC");
        }
        if (AlertEventTypeEnum.MOBILE_BLUETOOTH_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && containsAny(text, "手机蓝牙", "蓝牙开锁", "蓝牙开门", "小程序蓝牙", "BLE");
        }
        if (AlertEventTypeEnum.RCU_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && isRcuRelated(historyLog, text);
        }
        if (AlertEventTypeEnum.MECHANICAL_KEY_UNLOCK.getCode().equals(eventType)) {
            return successUnlock && containsAny(text, "机械钥匙", "备用钥匙", "应急钥匙");
        }
        if (AlertEventTypeEnum.LOCK_OPERATION_FAILED.getCode().equals(eventType)) {
            return isLockOperationFailedCode(commandResultCode) || isLockOperationFailedCode(physicalActionCode);
        }
        if (AlertEventTypeEnum.UNLOCK_FAILED.getCode().equals(eventType)) {
            return isUnlockFailedCode(commandResultCode) || isUnlockFailedCode(physicalActionCode)
                    || (isUnlock(historyLog, text) && isFailed(historyLog, text));
        }
        if (AlertEventTypeEnum.LOW_POWER.getCode().equals(eventType)) {
            Integer power = parsePower(historyLog.getPower(), text);
            return isLowPowerPhysicalAction(physicalActionCode) || (power != null && power <= 40);
        }
        if (AlertEventTypeEnum.FAKE_LOCK_ALARM.getCode().equals(eventType)) {
            return isFakeLockPhysicalAction(physicalActionCode);
        }
        if (AlertEventTypeEnum.DEVICE_UNBIND_LOG.getCode().equals(eventType)) {
            return baseContext.getBind() == null && StrUtil.isNotBlank(historyLog.getDeviceMac());
        }
        return false;
    }

    private String normalizePlatformSource(LogDO logDO) {
        if (logDO == null) {
            return LockLogPlatformConstants.PLATFORM_UNKNOWN;
        }
        return LockLogPlatformConstants.normalizePlatformSource(
                logDO.getPlatformSource(), logDO.getLogScene(), logDO.getCmd(), logDO.getSource(), logDO.getDescription());
    }

    private boolean isRcuRelated(LogDO logDO, String text) {
        return LockLogPlatformConstants.PLATFORM_BEANCOMM.equals(normalizePlatformSource(logDO))
                || containsAny(text, "RCU", "网关", "客控", "干接点开锁", "BEANCOMM");
    }

    private boolean isCurrentGuestUnlock(AlertContext context) {
        if (context == null || context.getLogDO() == null) {
            return false;
        }
        String phone = extractPhone(context.getLogDO());
        if (StrUtil.isNotBlank(phone) && isCurrentOrderGuestPhone(context, phone)) {
            return true;
        }
        String text = context.getText();
        return containsAny(text, "入住通小程序", "住客小程序", "客户卡刷卡", "客户卡", "客卡", "入住卡", "住客开锁", "住客蓝牙");
    }

    private boolean isExternalOpenSuccess(AlertContext context) {
        return context != null && isExternalOpenSuccess(context.getLogDO(), context.getText());
    }

    private boolean isExternalOpenSuccess(LogDO logDO, String text) {
        return isSuccessfulUnlock(logDO, text) && isExternalOpenMode(logDO, text);
    }

    private boolean isExternalOpenMode(LogDO logDO, String text) {
        String platform = normalizePlatformSource(logDO);
        if (containsAny(text,
                "外开", "小程序开锁", "远程控制开锁", "远程开锁", "远程开门", "后台开锁", "后台开门",
                "楼层卡", "楼栋卡", "其他卡", "密码开锁", "二维码开锁", "扫码开锁", "干接点开锁", "蓝牙开锁", "蓝牙开门")) {
            return true;
        }
        // C 端和 RCU 链路的 A4/B4 成功开锁，默认属于外开/远程开锁来源。
        return (LockLogPlatformConstants.PLATFORM_C_CLIENT.equals(platform)
                || LockLogPlatformConstants.PLATFORM_BEANCOMM.equals(platform))
                && isUnlock(logDO, text);
    }

    private String buildExternalOpenReason(AlertContext context, String prefix) {
        String sourceName = LockLogPlatformConstants.getPlatformSourceName(normalizePlatformSource(context == null ? null : context.getLogDO()));
        String actionName = resolveExternalOpenActionName(context == null ? null : context.getLogDO(), context == null ? null : context.getText());
        return prefix + "，来源=" + sourceName + "，动作=" + actionName + "。";
    }

    private String resolveExternalOpenActionName(LogDO logDO, String text) {
        if (containsAny(text, "干接点开锁", "RCU", "网关", "远程控制开锁", "远程开锁", "远程开门")) {
            return "远程控制开锁-外开成功";
        }
        if (containsAny(text, "楼层卡")) {
            return "楼层卡开锁-外开成功";
        }
        if (containsAny(text, "楼栋卡")) {
            return "楼栋卡开锁-外开成功";
        }
        if (containsAny(text, "其他卡")) {
            return "其他卡开锁-外开成功";
        }
        if (containsAny(text, "密码")) {
            return "密码开锁-外开成功";
        }
        if (containsAny(text, "二维码", "扫码")) {
            return "二维码开锁-外开成功";
        }
        if (containsAny(text, "小程序")) {
            return "小程序开锁-外开成功";
        }
        if (containsAny(text, "蓝牙")) {
            return "手机蓝牙开锁成功";
        }
        String platform = normalizePlatformSource(logDO);
        if (LockLogPlatformConstants.PLATFORM_BEANCOMM.equals(platform)) {
            return "远程控制开锁-外开成功";
        }
        if (LockLogPlatformConstants.PLATFORM_C_CLIENT.equals(platform)) {
            return "小程序开锁-外开成功";
        }
        return "外开成功";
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
            if (!hasAntiLockOffBetween(logs, context.getLogDO(), startTime, currentTime)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasExternalOpenStayOverMinutes(AlertContext context, int minutes) {
        if (context == null || context.getEventTime() == null || context.getLogDO() == null) {
            return false;
        }
        String currentText = context.getText();
        boolean currentIsStaySignal = isDoorOpenSignal(context.getLogDO(), currentText)
                || isExternalOpenSuccess(context)
                || isPowerOn(currentText);
        if (!currentIsStaySignal) {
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
            LocalDateTime startTime = firstTime(item);
            if (startTime == null || !startTime.isBefore(currentTime)) {
                continue;
            }
            long gap = ChronoUnit.MINUTES.between(startTime, currentTime);
            if (gap < minutes) {
                continue;
            }
            if (isExternalOpenSuccess(item, itemText)) {
                return true;
            }
            if (isPowerOn(itemText) && !hasPowerOffBetween(logs, context.getLogDO(), startTime, currentTime)) {
                return true;
            }
        }
        return false;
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
        String code = resolvePhysicalActionCode(logDO, text);
        return "05".equalsIgnoreCase(code) || containsAny(text, "反锁开启", "反锁信号开锁", "反锁打开");
    }

    private boolean isAntiLockOff(LogDO logDO, String text) {
        String code = resolvePhysicalActionCode(logDO, text);
        return "06".equalsIgnoreCase(code) || containsAny(text, "反锁关闭", "反锁取消", "取消反锁");
    }

    private boolean isDoorOpenSignal(LogDO logDO, String text) {
        String code = resolvePhysicalActionCode(logDO, text);
        return "01".equalsIgnoreCase(code) || "02".equalsIgnoreCase(code)
                || containsAny(text, "开门信号", "外开门", "内开门", "开门成功", "开锁成功");
    }

    private boolean isPowerOff(String text) {
        return containsAny(text, "断电", "关电", "取电关闭", "POWER OFF", "POWEROFF", "OFF");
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

    private String buildEventContent(AlertContext context, AlertCandidate candidate) {
        StringBuilder sb = new StringBuilder();
        sb.append(candidate.getContent());
        sb.append(" 门店ID=").append(context.getLogDO().getStoreId());
        sb.append("，房间=").append(StrUtil.blankToDefault(context.getRoomNo(), "-"));
        sb.append("，设备MAC=").append(StrUtil.blankToDefault(context.getLogDO().getDeviceMac(), "-"));
        sb.append("，messageId=").append(StrUtil.blankToDefault(context.getLogDO().getMessageId(), "-"));
        sb.append("，有效入住单=").append(context.getActiveOrder() == null ? "否" : "是");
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

    private AlertRuleDO findRule(List<AlertRuleDO> rules, String eventType) {
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        for (AlertRuleDO rule : rules) {
            if (eventType.equals(rule.getEventType())) {
                return rule;
            }
        }
        return null;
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
                .notifyWechat(1)
                .notifySms(0)
                .build();
    }

    private AlertRuleDO findFallbackTemplateRule(List<AlertRuleDO> rules) {
        if (rules == null || rules.isEmpty()) {
            return null;
        }
        for (AlertRuleDO rule : rules) {
            if (rule != null && StrUtil.isNotBlank(rule.getTemplateId())) {
                return rule;
            }
        }
        return null;
    }

    private void applyFallbackTemplate(AlertRuleDO rule, AlertRuleDO fallbackTemplateRule) {
        if (rule == null || fallbackTemplateRule == null) {
            return;
        }
        if (StrUtil.isBlank(rule.getTemplateId())) {
            rule.setTemplateId(fallbackTemplateRule.getTemplateId());
        }
        if (StrUtil.isBlank(rule.getDetailUrl())) {
            rule.setDetailUrl(fallbackTemplateRule.getDetailUrl());
        }
    }

    private LocalDateTime firstTime(LogDO logDO) {
        if (logDO == null) {
            return LocalDateTime.now();
        }
        LocalDateTime time = firstValidTime(logDO.getLockEventTime(), logDO.getSendTime(), logDO.getCreateTime());
        return time == null ? LocalDateTime.now() : time;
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
        return containsAny(text, "插卡取电", "远程通电", "通电", "取电", "上电", "POWER ON", "POWERON");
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
        return logDO.getPhone().replaceAll("[^0-9]", "");
    }

    private boolean isCurrentOrderGuestPhone(AlertContext context, String phone) {
        if (context == null || context.getLogDO() == null || context.getActiveOrder() == null || StrUtil.isBlank(phone)) {
            return false;
        }
        try {
            GuestsDO guest = guestsMapper.selectByOrderIdAndStoreIdAndPhone(
                    context.getActiveOrder().getId(), context.getLogDO().getStoreId(), phone);
            return guest != null;
        } catch (Exception ex) {
            log.warn("[isCurrentOrderGuestPhone][查询入住人手机号失败 storeId={}, orderId={}, phone={}, reason={}]",
                    context.getLogDO().getStoreId(), context.getActiveOrder().getId(), maskPhone(phone), ex.getMessage());
            return false;
        }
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

    @Data
    @AllArgsConstructor
    private static class AlertContext {
        private LogDO logDO;
        private RoomDeviceBindDO bind;
        private RoomDO room;
        private LiveOrderDO activeOrder;
        private String roomNo;
        private LocalDateTime eventTime;
        private String text;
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
}
