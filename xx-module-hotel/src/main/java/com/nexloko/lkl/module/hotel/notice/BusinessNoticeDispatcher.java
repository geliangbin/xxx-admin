package com.nexloko.lkl.module.hotel.notice;

import cn.hutool.crypto.SecureUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.common.error.WxErrorException;
import me.chanjar.weixin.mp.api.WxMpService;
import me.chanjar.weixin.mp.bean.template.WxMpTemplateData;
import me.chanjar.weixin.mp.bean.template.WxMpTemplateMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.*;

@Slf4j
@Service
class BusinessNoticeDispatcher {
    private static final Set<Integer> RETRYABLE_REJECTIONS = Set.of(-1, 40001, 42001, 45011);
    private static final int MAX_ATTEMPTS = 3;

    private final BusinessNoticeRepository repo;
    private final BusinessNoticeService service;
    private final BusinessNoticeTemplate template;
    private final StoreMapper storeMapper;
    private final FlyRoomAccessGuard guard;
    private final WxMpService wxMp;

    BusinessNoticeDispatcher(BusinessNoticeRepository repo, BusinessNoticeService service,
                             BusinessNoticeTemplate template, StoreMapper storeMapper,
                             FlyRoomAccessGuard guard, WxMpService wxMp) {
        this.repo = repo;
        this.service = service;
        this.template = template;
        this.storeMapper = storeMapper;
        this.guard = guard;
        this.wxMp = wxMp;
    }

    /**
     * The claim and all recipient inserts commit together. If expansion rolls back, the event remains PENDING.
     * This transaction never calls WeChat.
     */
    @Transactional(rollbackFor = Exception.class)
    public void fanout(WorkItem item) {
        StoreScope scope = new StoreScope(item.tenantId(), item.storeId());
        if (!repo.claimEvent(scope, item.id())) {
            return;
        }
        Event event = repo.event(scope, item.id());
        if (event == null) {
            throw new IllegalStateException("已领取的业务通知事件不存在");
        }
        StoreDO store = activeStore(scope);
        String skipReason = eventSkipReason(event, store);
        if (skipReason != null) {
            repo.insertDelivery(event, null, "EVENT", template.id(), null, "SKIPPED", skipReason);
        } else {
            createDeliveryRows(event, store);
        }
        repo.refreshEventStatus(scope, item.id());
    }

    public void deliver(WorkItem item) {
        StoreScope scope = new StoreScope(item.tenantId(), item.storeId());
        if (!repo.claimDelivery(scope, item.id())) {
            return;
        }
        Delivery delivery = repo.delivery(scope, item.id());
        Event event = repo.event(scope, delivery.eventId());
        String openid = destination(delivery, event);
        if (openid == null) {
            finish(delivery, "SKIPPED", "规则、模板、门店人员或微信绑定已变更", null, 0);
            return;
        }
        List<WxMpTemplateData> data;
        try {
            data = template.data(delivery.templatePayload());
        } catch (JsonProcessingException | IllegalArgumentException ex) {
            finish(delivery, "FAILED", "模板字段不完整或无法读取", null, 0);
            return;
        }
        WxMpTemplateMessage message = WxMpTemplateMessage.builder()
                .toUser(openid)
                .templateId(delivery.templateId())
                .url(template.detailUrl(event))
                .data(data)
                .build();
        String messageId;
        try {
            messageId = wxMp.getTemplateMsgService().sendTemplateMsg(message);
        } catch (WxErrorException ex) {
            handleWechatError(delivery, ex);
            return;
        } catch (RuntimeException ex) {
            log.warn("业务通知发送结果未确认 deliveryId={}, exceptionType={}", delivery.id(),
                    ex.getClass().getSimpleName());
            finish(delivery, "UNKNOWN", "微信请求结果未确认，请核对服务号记录", null, 0);
            return;
        }
        if (messageId == null || messageId.isBlank()) {
            finish(delivery, "UNKNOWN", "微信未返回消息编号，请核对服务号记录", null, 0);
            return;
        }
        finish(delivery, "SUCCESS", null, messageId, 0);
    }

    private void createDeliveryRows(Event event, StoreDO store) {
        List<Receiver> receivers = repo.enabledReceivers(event.scope(), event.eventType());
        if (receivers.isEmpty()) {
            repo.insertDelivery(event, null, "EVENT", template.id(), null, "SKIPPED", "未配置启用的接收人");
            return;
        }
        String payload = template.payload(store, event);
        Set<String> destinations = new HashSet<>();
        for (Receiver receiver : receivers) {
            if (!guard.isUserCurrentlyInStore(receiver.userId(), event.storeId())) {
                skipReceiver(event, receiver, "接收人账号状态或门店权限已失效");
                continue;
            }
            String openid = service.activeOpenid(event.storeId(), receiver.userId());
            if (openid == null) {
                skipReceiver(event, receiver, "接收人未关注或未绑定服务号");
                continue;
            }
            String destination = destinationKey(openid);
            if (destinations.add(destination)) {
                repo.insertDelivery(event, receiver.userId(), destination, template.id(), payload, "PENDING", null);
            } else {
                skipReceiver(event, receiver, "重复的微信接收账号已去重");
            }
        }
    }

    private void skipReceiver(Event event, Receiver receiver, String reason) {
        repo.insertDelivery(event, receiver.userId(), "USER:" + receiver.userId(), template.id(), null, "SKIPPED",
                reason);
    }

    private String eventSkipReason(Event event, StoreDO store) {
        if (store == null) {
            return "门店不可用";
        }
        if (!repo.ruleEnabled(event.scope(), event.eventType())) {
            return "门店未启用此类业务通知";
        }
        if (template.id() == null) {
            return "服务号模板ID未配置或格式无效";
        }
        if (!template.hasDetailRoute()) {
            return "业务通知详情链接未配置或格式无效";
        }
        if (store.getName() == null || store.getName().isBlank()) {
            return "模板所需门店名称缺失";
        }
        if (template.location(event) == null) {
            return "模板所需实际服务地点缺失";
        }
        return null;
    }

    private String destination(Delivery delivery, Event event) {
        if (event == null || delivery.receiverUserId() == null || activeStore(delivery.scope()) == null
                || template.id() == null || !Objects.equals(template.id(), delivery.templateId())
                || !template.hasDetailRoute()
                || !repo.ruleEnabled(delivery.scope(), event.eventType())
                || !guard.isUserCurrentlyInStore(delivery.receiverUserId(), delivery.storeId())) {
            return null;
        }
        Receiver receiver = repo.receiver(delivery.scope(), delivery.receiverUserId(), event.eventType());
        if (receiver == null || !receiver.enabled()) {
            return null;
        }
        String openid = service.activeOpenid(delivery.storeId(), receiver.userId());
        return openid != null && destinationKey(openid).equals(delivery.destinationKey()) ? openid : null;
    }

    private StoreDO activeStore(StoreScope scope) {
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(scope.storeId());
        return store != null && BusinessNoticeService.tenantOf(store) == scope.tenantId()
                && Integer.valueOf(0).equals(store.getStatus()) ? store : null;
    }

    private static String destinationKey(String openid) {
        return "OPENID:" + SecureUtil.sha256(openid);
    }

    private void handleWechatError(Delivery delivery, WxErrorException ex) {
        if (ex.getError() == null) {
            finish(delivery, "UNKNOWN", "微信请求结果未确认，请核对服务号记录", null, 0);
            return;
        }
        int code = ex.getError().getErrorCode();
        if (RETRYABLE_REJECTIONS.contains(code) && delivery.attempts() < MAX_ATTEMPTS) {
            int retrySeconds = delivery.attempts() == 1 ? 60 : 300;
            finish(delivery, "FAILED", "微信暂时拒绝请求，错误码 " + code, null, retrySeconds);
        } else if (code > 0 || code == -1) {
            finish(delivery, "FAILED", "微信拒绝请求，错误码 " + code, null, 0);
        } else {
            finish(delivery, "UNKNOWN", "微信请求结果未确认，错误码 " + code, null, 0);
        }
    }

    private void finish(Delivery delivery, String status, String reason, String messageId, int retrySeconds) {
        repo.finishDelivery(delivery, status, reason, messageId, retrySeconds);
        repo.refreshEventStatus(delivery.scope(), delivery.eventId());
    }
}
