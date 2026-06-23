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
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertStatusEnum;
import com.nexloko.lkl.module.hotel.enums.alert.NotifyStatusEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Validated
@Slf4j
public class AlertEventServiceImpl implements AlertEventService {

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
    private LiveOrderMapper liveOrderMapper;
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
            for (AlertCandidate candidate : candidates) {
                AlertRuleDO rule = findRule(rules, candidate.getEventType());
                if (rule == null) {
                    rule = buildRuntimeDefaultRule(candidate.getEventType(), candidate.getEventLevel());
                }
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
        if (StrUtil.isNotBlank(logDO.getDeviceMac())) {
            bind = roomDeviceBindMapper.selectActiveByDeviceMac(logDO.getDeviceMac());
        }
        if (bind == null && logDO.getDeviceId() != null) {
            bind = roomDeviceBindMapper.selectActiveByDeviceId(logDO.getDeviceId());
        }
        RoomDO room = null;
        if (bind != null && bind.getRoomId() != null) {
            room = roomMapper.selectById(bind.getRoomId());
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
        return new AlertContext(logDO, bind, room, activeOrder, roomNo, eventTime, mergeText(logDO));
    }

    private List<AlertCandidate> buildCandidates(AlertContext context) {
        List<AlertCandidate> list = new ArrayList<AlertCandidate>();
        String text = context.getText();
        boolean unlock = isUnlock(text);
        boolean success = isSuccess(text);
        boolean failed = isFailed(text);
        boolean noActiveOrder = context.getActiveOrder() == null;
        boolean noBind = context.getBind() == null;
        boolean stoppedRoom = context.getRoom() != null
                && ("0".equals(context.getRoom().getStatus()) || Integer.valueOf(0).equals(context.getRoom().getLiveStatus()));

        if (unlock && success && noActiveOrder) {
            list.add(new AlertCandidate(AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode(), 3, "疑似飞房：无有效入住单产生开锁", "当前房间未查询到有效入住单，但门锁产生了成功开锁记录。"));
        }
        if (unlock && noActiveOrder && Integer.valueOf(1).equals(context.getLogDO().getType())) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_ORDER_UNLOCK.getCode(), 3, "非订单期开锁", "后台/系统在非订单期产生开锁相关记录。"));
        }
        if (unlock && noActiveOrder && Integer.valueOf(2).equals(context.getLogDO().getType())) {
            list.add(new AlertCandidate(AlertEventTypeEnum.NON_STAY_FEEDBACK_UNLOCK.getCode(), 3, "非入住期反馈开锁", "设备在非入住期反馈开锁结果。"));
        }
        if (unlock && containsAny(text, "员工", "后台", "RCU", "手机蓝牙", "手机开门", "管理端")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.STAFF_OUTSIDE_STAY_UNLOCK.getCode(), noActiveOrder ? 2 : 1, "员工/后台开门提醒", "检测到员工、后台或手机蓝牙类开门记录，请确认是否属于正常服务行为。"));
        }
        if (unlock && stoppedRoom) {
            list.add(new AlertCandidate(AlertEventTypeEnum.STOPPED_ROOM_CUSTOMER_OPEN.getCode(), 3, "停用房/异常房产生开门", "房间处于停用或未知入住状态，但产生了开门记录。"));
        }
        if (containsAny(text, "手工发钥匙", "手动发钥匙", "机械钥匙", "人工发钥匙")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.MANUAL_KEY_ISSUED.getCode(), 2, "手工发钥匙提醒", "检测到手工发钥匙/机械钥匙相关记录。"));
        }
        if (containsAny(text, "临时卡", "临时开门", "临时制卡", "CD")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.TEMP_CARD_OPEN.getCode(), 2, "临时卡/临时开门提醒", "检测到临时卡制作或临时开门相关记录。"));
        }
        if (failed || containsAny(text, "失败", "错误", "异常", "不可开锁", "未到入住时间")) {
            list.add(new AlertCandidate(AlertEventTypeEnum.UNLOCK_FAILED.getCode(), 2, "开锁失败/异常提醒", "检测到开锁失败、门锁返回错误或异常结果。"));
        }
        Integer power = parsePower(context.getLogDO().getPower(), text);
        if (power != null && power <= 20) {
            list.add(new AlertCandidate(AlertEventTypeEnum.LOW_POWER.getCode(), 2, "门锁低电量提醒", "门锁电量低于 20%，当前电量约为 " + power + "。"));
        }
        if (noBind && StrUtil.isNotBlank(context.getLogDO().getDeviceMac())) {
            list.add(new AlertCandidate(AlertEventTypeEnum.DEVICE_UNBIND_LOG.getCode(), 2, "未绑定设备产生日志", "当前设备 MAC 未查询到有效房间绑定关系。"));
        }
        return distinctByEventType(list);
    }

    private void createEventIfNeeded(AlertContext context, AlertCandidate candidate, AlertRuleDO rule) {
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

    private String buildEventContent(AlertContext context, AlertCandidate candidate) {
        StringBuilder sb = new StringBuilder();
        sb.append(candidate.getContent());
        sb.append(" 门店ID=").append(context.getLogDO().getStoreId());
        sb.append("，房间=").append(StrUtil.blankToDefault(context.getRoomNo(), "-"));
        sb.append("，设备MAC=").append(StrUtil.blankToDefault(context.getLogDO().getDeviceMac(), "-"));
        sb.append("，messageId=").append(StrUtil.blankToDefault(context.getLogDO().getMessageId(), "-"));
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

    private LocalDateTime firstTime(LogDO logDO) {
        if (logDO.getSendTime() != null) {
            return logDO.getSendTime();
        }
        if (logDO.getCreateTime() != null) {
            return logDO.getCreateTime();
        }
        return LocalDateTime.now();
    }

    private String mergeText(LogDO logDO) {
        return (safe(logDO.getContentStr()) + " " + safe(logDO.getContent()) + " " + safe(logDO.getDescription())
                + " " + safe(logDO.getCmd()) + " " + safe(logDO.getSendCmd()) + " " + safe(logDO.getExecuteResult())
                + " " + safe(logDO.getSource())).toUpperCase();
    }

    private boolean isUnlock(String text) {
        return containsAny(text, "开门", "开锁", "UNLOCK", "OPEN", "B0");
    }

    private boolean isSuccess(String text) {
        return containsAny(text, "成功", "执行成功", "SUCCESS", "01");
    }

    private boolean isFailed(String text) {
        return containsAny(text, "失败", "FAIL", "ERROR", "E0", "E1", "E2", "E3", "E4", "E5", "F4", "F7");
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
