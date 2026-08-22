package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyMockAlertSendReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertEventMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertRuleMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.NotifyRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxUserBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.enums.alert.AlertStatusEnum;
import com.nexloko.lkl.module.hotel.enums.alert.NotifyStatusEnum;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.template.WxMpTemplateData;
import me.chanjar.weixin.mp.bean.template.WxMpTemplateMessage;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
@Validated
@Slf4j
public class NotifyRecordServiceImpl implements NotifyRecordService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private NotifyRecordMapper notifyRecordMapper;
    @Resource
    private AlertReceiverService alertReceiverService;
    @Resource
    private WxUserBindMapper wxUserBindMapper;
    @Resource
    private WxMpService wxMpService;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private AlertEventMapper alertEventMapper;
    @Resource
    private AlertRuleMapper alertRuleMapper;

    @Override
    public PageResult<NotifyRecordDO> getNotifyRecordPage(NotifyRecordPageReqVO reqVO) {
        return notifyRecordMapper.selectPage(reqVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer notifyAlertEvent(AlertEventDO eventDO, AlertRuleDO ruleDO) {
        // 防御性校验：停用规则绝不能因为调用方回退逻辑而继续发送通知。
        if (ruleDO != null && !Integer.valueOf(1).equals(ruleDO.getEnableStatus())) {
            log.info("[notifyAlertEvent][规则已停用，跳过推送 eventId={}, ruleId={}]",
                    eventDO == null ? null : eventDO.getId(), ruleDO.getId());
            return NotifyStatusEnum.SKIPPED;
        }
        if (eventDO == null || eventDO.getStoreId() == null) {
            return NotifyStatusEnum.SKIPPED;
        }
        // 正常检测入口已在事件落库前丢弃该类型；这里处理历史事件或其他直接调用。
        // 不创建“跳过”的通知记录，避免后台继续保留新的该类型通知数据。
        if (WechatAlertNotificationPolicy.isHardBlocked(eventDO, null)) {
            logHardBlocked(eventDO, null, "首次发送入口");
            return NotifyStatusEnum.SKIPPED;
        }
        if (!AlertEventTypeEnum.isPdfEnabled(eventDO.getEventType())) {
            createSkippedRecord(eventDO, "非PDF配置的飞房/告警条件，不推送");
            return NotifyStatusEnum.SKIPPED;
        }
        if (ruleDO != null && Integer.valueOf(0).equals(ruleDO.getNotifyWechat())) {
            createSkippedRecord(eventDO, "规则未开启微信推送");
            return NotifyStatusEnum.SKIPPED;
        }
        List<AlertReceiverDO> receivers = alertReceiverService.getEnabledReceivers(eventDO.getStoreId());
        if (receivers == null || receivers.isEmpty()) {
            createSkippedRecord(eventDO, "未配置告警接收人");
            return NotifyStatusEnum.SKIPPED;
        }

        boolean hasMatchedReceiver = false;
        boolean hasSuccess = false;
        boolean hasFailed = false;
        boolean hasSkipped = false;
        // 同一个告警事件对同一个公众号 openid 只发送一次，避免重复接收人或历史脏数据造成重复通知。
        Set<String> sentOpenids = new HashSet<>();

        for (AlertReceiverDO receiver : receivers) {
            if (!matchReceiver(receiver, eventDO)) {
                continue;
            }
            hasMatchedReceiver = true;
            List<WxUserBindDO> binds = wxUserBindMapper.selectActiveByStoreAndReceiver(
                    eventDO.getStoreId(), receiver.getUserId(), cleanPhone(receiver.getPhone()));
            if (binds == null || binds.isEmpty()) {
                createReceiverRecord(eventDO, ruleDO, receiver, null, NotifyStatusEnum.SKIPPED, "接收人未关注/未绑定微信服务号");
                hasSkipped = true;
                continue;
            }
            boolean receiverHasValidOpenid = false;
            for (WxUserBindDO bind : binds) {
                if (bind == null || StrUtil.isBlank(bind.getOpenid())) {
                    continue;
                }
                String openid = StrUtil.trim(bind.getOpenid());
                receiverHasValidOpenid = true;
                if (!sentOpenids.add(openid)) {
                    continue;
                }

                // 业务方法被重复调用时，不为同一事件和同一 openid 再创建第二条推送记录。
                NotifyRecordDO oldRecord = notifyRecordMapper.selectByAlertEventIdAndOpenid(eventDO.getId(), openid);
                if (oldRecord != null) {
                    if (NotifyStatusEnum.SUCCESS.equals(oldRecord.getSendStatus())) {
                        hasSuccess = true;
                    } else if (NotifyStatusEnum.FAILED.equals(oldRecord.getSendStatus())) {
                        hasFailed = true;
                    } else {
                        hasSkipped = true;
                    }
                    continue;
                }

                NotifyRecordDO record;
                try {
                    record = createReceiverRecord(eventDO, ruleDO, receiver, openid, NotifyStatusEnum.WAITING, null);
                } catch (DuplicateKeyException duplicate) {
                    // 多实例/并发触发时，数据库唯一键保证同一事件只给同一 OpenID 建立一条推送任务。
                    NotifyRecordDO concurrentRecord = notifyRecordMapper.selectByAlertEventIdAndOpenid(eventDO.getId(), openid);
                    if (concurrentRecord != null && NotifyStatusEnum.SUCCESS.equals(concurrentRecord.getSendStatus())) {
                        hasSuccess = true;
                    } else if (concurrentRecord != null && NotifyStatusEnum.FAILED.equals(concurrentRecord.getSendStatus())) {
                        hasFailed = true;
                    } else {
                        hasSkipped = true;
                    }
                    log.info("[notifyAlertEvent][并发通知已被唯一键去重 eventId={} openid={}]", eventDO.getId(), openid);
                    continue;
                }
                Integer status = sendWechat(record, eventDO, ruleDO);
                if (NotifyStatusEnum.SUCCESS.equals(status)) {
                    hasSuccess = true;
                } else if (NotifyStatusEnum.FAILED.equals(status)) {
                    hasFailed = true;
                } else if (NotifyStatusEnum.SKIPPED.equals(status)) {
                    hasSkipped = true;
                }
            }
            if (!receiverHasValidOpenid) {
                createReceiverRecord(eventDO, ruleDO, receiver, null, NotifyStatusEnum.SKIPPED, "接收人绑定记录缺少 openid");
                hasSkipped = true;
            }
        }

        if (!hasMatchedReceiver) {
            createSkippedRecord(eventDO, "没有接收人匹配该事件类型或等级");
            return NotifyStatusEnum.SKIPPED;
        }
        if (hasSuccess) {
            return NotifyStatusEnum.SUCCESS;
        }
        if (hasFailed) {
            return NotifyStatusEnum.FAILED;
        }
        if (hasSkipped) {
            return NotifyStatusEnum.SKIPPED;
        }
        return NotifyStatusEnum.WAITING;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long mockAlertSend(NotifyMockAlertSendReqVO reqVO) {
        String eventType = StrUtil.blankToDefault(reqVO.getEventType(), AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode());
        if (!AlertEventTypeEnum.isPdfEnabled(eventType)) {
            eventType = AlertEventTypeEnum.SUSPECTED_FLY_ROOM.getCode();
        }
        // 模拟发送同样不能绕过真实检测链路的事件持久化策略。
        if (AlertEventPersistencePolicy.shouldDiscard(eventType)) {
            log.warn("[mockAlertSend][已屏蔽模拟告警，不生成后台事件 eventType={}, storeId={}, room={}]",
                    eventType, reqVO.getStoreId(), reqVO.getRoomNo());
            return null;
        }
        String eventTitle = StrUtil.blankToDefault(reqVO.getEventTitle(), AlertEventTypeEnum.getName(eventType));
        LocalDateTime eventTime = parseTime(reqVO.getEventTime());
        AlertEventDO event = AlertEventDO.builder()
                .storeId(reqVO.getStoreId())
                .roomNo(reqVO.getRoomNo())
                .deviceMac(reqVO.getDeviceMac())
                .eventType(eventType)
                .eventLevel(AlertEventTypeEnum.getDefaultLevel(eventType) == null ? 3 : AlertEventTypeEnum.getDefaultLevel(eventType))
                .eventTitle(eventTitle)
                .eventContent(StrUtil.blankToDefault(reqVO.getEventContent(), "Postman模拟飞房/门锁异常通知"))
                .eventTime(eventTime)
                .status(AlertStatusEnum.UNHANDLED)
                .notifyStatus(NotifyStatusEnum.WAITING)
                .build();
        alertEventMapper.insert(event);

        AlertRuleDO rule = buildMockRule(reqVO, eventType);
        Integer notifyStatus = notifyAlertEvent(event, rule);
        alertEventMapper.updateNotifyStatus(event.getId(), notifyStatus);
        return event.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void retry(Long notifyRecordId) {
        NotifyRecordDO record = notifyRecordMapper.selectById(notifyRecordId);
        if (record == null || record.getAlertEventId() == null) {
            return;
        }
        AlertEventDO event = alertEventMapper.selectById(record.getAlertEventId());
        if (event == null) {
            event = new AlertEventDO();
            event.setId(record.getAlertEventId());
            event.setStoreId(record.getStoreId());
            event.setEventTitle("告警重试推送");
            event.setEventContent(record.getTemplateData());
            event.setEventTime(LocalDateTime.now());
            event.setStatus(AlertStatusEnum.UNHANDLED);
        }
        // 历史失败/待重试记录也必须在重试入口转为“跳过”，防止部署后补发旧通知。
        if (WechatAlertNotificationPolicy.isHardBlocked(event, record)) {
            markHardBlocked(record, event, "历史重试入口");
            return;
        }
        if (!AlertEventTypeEnum.isPdfEnabled(event.getEventType())) {
            notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.SKIPPED, LocalDateTime.now(), "非PDF配置的飞房/告警条件，不重试推送", record.getRetryCount(), null);
            return;
        }
        AlertRuleDO rule = new AlertRuleDO();
        rule.setTemplateId(record.getTemplateId());
        sendWechat(record, event, rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer retryWaiting(Integer limit) {
        List<NotifyRecordDO> list = notifyRecordMapper.selectNeedRetry(LocalDateTime.now(), limit);
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int count = 0;
        for (NotifyRecordDO record : list) {
            retry(record.getId());
            count++;
        }
        return count;
    }

    private AlertRuleDO buildMockRule(NotifyMockAlertSendReqVO reqVO, String eventType) {
        AlertRuleDO rule = null;
        List<AlertRuleDO> rules = alertRuleMapper.selectEnabledByStoreId(reqVO.getStoreId());
        if (rules != null) {
            for (AlertRuleDO item : rules) {
                if (eventType.equals(item.getEventType())) {
                    rule = item;
                    break;
                }
            }
        }
        if (rule == null) {
            rule = new AlertRuleDO();
            rule.setStoreId(reqVO.getStoreId());
            rule.setEventType(eventType);
            rule.setRuleName(AlertEventTypeEnum.getName(eventType));
            rule.setNotifyWechat(1);
        }
        if (StrUtil.isNotBlank(reqVO.getTemplateId())) {
            rule.setTemplateId(reqVO.getTemplateId());
        }
        if (StrUtil.isNotBlank(reqVO.getDetailUrl())) {
            rule.setDetailUrl(reqVO.getDetailUrl());
        }
        return rule;
    }

    private NotifyRecordDO createReceiverRecord(AlertEventDO eventDO,
                                                AlertRuleDO ruleDO,
                                                AlertReceiverDO receiver,
                                                String openid,
                                                Integer status,
                                                String failReason) {
        NotifyRecordDO record = NotifyRecordDO.builder()
                .storeId(eventDO.getStoreId())
                .alertEventId(eventDO.getId())
                .channel("WECHAT_MP")
                .receiverUserId(receiver == null ? null : receiver.getUserId())
                .receiverName(receiver == null ? null : receiver.getReceiverName())
                .receiverPhone(receiver == null ? null : cleanPhone(receiver.getPhone()))
                .openid(openid)
                .templateId(ruleDO == null ? null : ruleDO.getTemplateId())
                .templateData(buildTemplateDataText(eventDO))
                .sendStatus(status)
                .sendTime(LocalDateTime.now())
                .failReason(failReason)
                .retryCount(0)
                .nextRetryTime(status != null && status.equals(NotifyStatusEnum.FAILED) ? LocalDateTime.now().plusMinutes(1) : null)
                .build();
        notifyRecordMapper.insert(record);
        return record;
    }

    private void createSkippedRecord(AlertEventDO eventDO, String reason) {
        NotifyRecordDO record = NotifyRecordDO.builder()
                .storeId(eventDO.getStoreId())
                .alertEventId(eventDO.getId())
                .channel("WECHAT_MP")
                .templateData(buildTemplateDataText(eventDO))
                .sendStatus(NotifyStatusEnum.SKIPPED)
                .sendTime(LocalDateTime.now())
                .failReason(reason)
                .retryCount(0)
                .build();
        notifyRecordMapper.insert(record);
    }

    private Integer sendWechat(NotifyRecordDO record, AlertEventDO eventDO, AlertRuleDO ruleDO) {
        if (record == null) {
            return NotifyStatusEnum.SKIPPED;
        }
        // 微信 SDK 调用前的最后一道保险。即使未来新增调用入口，也无法绕过本策略。
        if (WechatAlertNotificationPolicy.isHardBlocked(eventDO, record)) {
            markHardBlocked(record, eventDO, "微信发送边界");
            return NotifyStatusEnum.SKIPPED;
        }
        int retry = record.getRetryCount() == null ? 0 : record.getRetryCount();
        if (StrUtil.isBlank(record.getOpenid())) {
            notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.SKIPPED, LocalDateTime.now(), "openid 为空，无法推送", retry, null);
            return NotifyStatusEnum.SKIPPED;
        }
        String templateId = StrUtil.blankToDefault(record.getTemplateId(), ruleDO == null ? null : ruleDO.getTemplateId());
        if (StrUtil.isBlank(templateId)) {
            notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.FAILED, LocalDateTime.now(), "未配置微信模板ID", retry + 1, LocalDateTime.now().plusMinutes(5));
            return NotifyStatusEnum.FAILED;
        }
        try {
            WxMpTemplateMessage message = WxMpTemplateMessage.builder()
                    .toUser(record.getOpenid())
                    .templateId(templateId)
                    .url(ruleDO == null ? null : ruleDO.getDetailUrl())
                    .data(buildTemplateData(eventDO))
                    .build();
            wxMpService.getTemplateMsgService().sendTemplateMsg(message);
            notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.SUCCESS, LocalDateTime.now(), null, retry, null);
            return NotifyStatusEnum.SUCCESS;
        } catch (WxErrorException ex) {
            String reason = ex.getError() == null ? ex.getMessage() : ex.getError().toString();
            notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.FAILED, LocalDateTime.now(), reason, retry + 1, LocalDateTime.now().plusMinutes(Math.min(30, (retry + 1) * 5)));
            log.warn("[sendWechat][服务号模板消息推送失败 recordId={}, reason={}]", record.getId(), reason);
            return NotifyStatusEnum.FAILED;
        }
    }

    private void markHardBlocked(NotifyRecordDO record, AlertEventDO eventDO, String entry) {
        int retry = record.getRetryCount() == null ? 0 : record.getRetryCount();
        notifyRecordMapper.updateSendResult(record.getId(), NotifyStatusEnum.SKIPPED, LocalDateTime.now(),
                WechatAlertNotificationPolicy.HARD_BLOCK_REASON, retry, null);
        if (eventDO != null && eventDO.getId() != null) {
            alertEventMapper.updateNotifyStatus(eventDO.getId(), NotifyStatusEnum.SKIPPED);
        }
        logHardBlocked(eventDO, record, entry);
    }

    private void logHardBlocked(AlertEventDO eventDO, NotifyRecordDO record, String entry) {
        log.warn("[wechatHardBlock][已屏蔽入住时段非客人开锁通知 entry={}, eventId={}, recordId={}]",
                entry,
                eventDO == null ? null : eventDO.getId(),
                record == null ? null : record.getId());
    }

    /**
     * 微信模板：42907 设备告警通知。
     *
     * 当前服务号推送使用重新配置后的 5 个字段：
     * 1. 事件类型：{{thing8.DATA}}
     * 2. 告警对象：{{thing2.DATA}}
     * 3. 告警地点：{{thing4.DATA}}
     * 4. 告警时间：{{time3.DATA}}
     * 5. 告警原因：{{thing70.DATA}}
     *
     * 后台处理状态仍保留在 h_alert_event.status、handle_user_id、handle_time、handle_remark；
     * 这里只是不再把“处理状态 phrase19”发送到微信消息，避免接收人看到“待处理/已处理/已忽略”。
     */
    private List<WxMpTemplateData> buildTemplateData(AlertEventDO eventDO) {
        if (eventDO == null) {
            return Collections.emptyList();
        }
        List<WxMpTemplateData> data = new ArrayList<WxMpTemplateData>();
        data.add(new WxMpTemplateData("thing8", limit(buildEventTypeText(eventDO), 20)));
        data.add(new WxMpTemplateData("thing2", limit(buildAlertTarget(eventDO), 20)));
        data.add(new WxMpTemplateData("thing4", limit(buildAlertLocation(eventDO), 20)));
        data.add(new WxMpTemplateData("time3", eventDO.getEventTime() == null ? FORMATTER.format(LocalDateTime.now()) : FORMATTER.format(eventDO.getEventTime())));
        data.add(new WxMpTemplateData("thing70", limit(buildAlertReason(eventDO), 20)));
        return data;
    }

    private String buildTemplateDataText(AlertEventDO eventDO) {
        if (eventDO == null) {
            return "";
        }
        return "事件类型=" + buildEventTypeText(eventDO)
                + "; 告警对象=" + buildAlertTarget(eventDO)
                + "; 告警地点=" + buildAlertLocation(eventDO)
                + "; 告警时间=" + (eventDO.getEventTime() == null ? FORMATTER.format(LocalDateTime.now()) : FORMATTER.format(eventDO.getEventTime()))
                + "; 告警原因=" + buildAlertReason(eventDO)
                + "; 内容=" + safe(eventDO.getEventContent());
    }

    private String buildAlertTarget(AlertEventDO eventDO) {
        String storeName = getStoreName(eventDO.getStoreId());
        String roomNo = StrUtil.blankToDefault(eventDO.getRoomNo(), "-");
        return StrUtil.isBlank(storeName) ? roomNo + "房" : storeName + "/" + roomNo + "房";
    }

    private String buildAlertLocation(AlertEventDO eventDO) {
        String storeName = getStoreName(eventDO.getStoreId());
        String roomNo = StrUtil.blankToDefault(eventDO.getRoomNo(), "-");
        return StrUtil.blankToDefault(storeName, "门店") + " " + roomNo + "房";
    }

    private String buildEventTypeText(AlertEventDO eventDO) {
        String name = AlertEventTypeEnum.getName(eventDO.getEventType());
        return StrUtil.blankToDefault(name, safe(eventDO.getEventTitle()));
    }

    private String buildAlertReason(AlertEventDO eventDO) {
        String reason = StrUtil.blankToDefault(eventDO.getEventContent(), eventDO.getEventTitle());
        if (StrUtil.isBlank(reason)) {
            return buildEventTypeText(eventDO);
        }
        // eventContent 会附带门店、房间、MAC、messageId、日志摘要等后台排查信息，
        // 微信模板的“告警原因”只保留前面的业务原因，避免模板字段过长或展示杂乱。
        int detailIndex = reason.indexOf(" 门店ID=");
        if (detailIndex < 0) {
            detailIndex = reason.indexOf("门店ID=");
        }
        if (detailIndex >= 0) {
            reason = reason.substring(0, detailIndex);
        }
        return StrUtil.blankToDefault(reason.trim(), buildEventTypeText(eventDO));
    }

    private String getStoreName(Long storeId) {
        if (storeId == null) {
            return null;
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        return store == null ? null : store.getName();
    }

    private boolean matchReceiver(AlertReceiverDO receiver, AlertEventDO eventDO) {
        if (receiver == null || eventDO == null) {
            return false;
        }
        if (StrUtil.isNotBlank(receiver.getReceiveEventTypes())
                && !containsCode(receiver.getReceiveEventTypes(), eventDO.getEventType())) {
            return false;
        }
        if (StrUtil.isNotBlank(receiver.getReceiveLevels())
                && !containsCode(receiver.getReceiveLevels(), String.valueOf(eventDO.getEventLevel()))) {
            return false;
        }
        return true;
    }

    private boolean containsCode(String config, String code) {
        if (StrUtil.isBlank(config) || StrUtil.isBlank(code)) {
            return false;
        }
        String[] parts = config.split(",");
        for (String part : parts) {
            if (code.equals(StrUtil.trim(part))) {
                return true;
            }
        }
        return false;
    }

    private LocalDateTime parseTime(String text) {
        if (StrUtil.isBlank(text)) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(text.trim(), FORMATTER);
        } catch (Exception ignore) {
            try {
                return LocalDateTime.parse(text.trim());
            } catch (Exception ignore2) {
                return LocalDateTime.now();
            }
        }
    }

    private String safe(Object value) {
        if (value == null) {
            return "-";
        }
        String text = String.valueOf(value);
        return text.length() > 60 ? text.substring(0, 60) : text;
    }

    private String limit(String text, int maxLength) {
        String safe = StrUtil.blankToDefault(text, "-");
        return safe.length() > maxLength ? safe.substring(0, maxLength) : safe;
    }

    private String cleanPhone(String phone) {
        if (phone == null) {
            return null;
        }
        String cleaned = phone.replaceAll("\\D", "");
        if (cleaned.length() == 13 && cleaned.startsWith("86") && cleaned.charAt(2) == '1') {
            cleaned = cleaned.substring(2);
        } else if (cleaned.length() == 15 && cleaned.startsWith("0086") && cleaned.charAt(4) == '1') {
            cleaned = cleaned.substring(4);
        }
        return cleaned.trim().length() == 0 ? null : cleaned.trim();
    }
}
