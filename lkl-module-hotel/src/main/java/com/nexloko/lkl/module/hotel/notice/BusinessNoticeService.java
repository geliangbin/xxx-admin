package com.nexloko.lkl.module.hotel.notice;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.datapermission.core.annotation.DataPermission;
import com.nexloko.lkl.framework.security.core.service.SecurityFrameworkService;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.WxUserBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.WxUserBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard;
import com.nexloko.lkl.module.system.dal.dataobject.user.AdminUserDO;
import com.nexloko.lkl.module.system.dal.mysql.user.AdminUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.*;

@Service
@DataPermission(enable = false)
public class BusinessNoticeService {
    private final BusinessNoticeRepository repo;
    private final BusinessNoticeTemplate template;
    private final FlyRoomAccessGuard guard;
    private final StoreMapper storeMapper;
    private final AdminUserMapper users;
    private final WxUserBindMapper binds;
    private final SecurityFrameworkService security;
    private final BusinessNoticeReceiverSync receiverSync;

    BusinessNoticeService(BusinessNoticeRepository repo, BusinessNoticeTemplate template, FlyRoomAccessGuard guard,
                          StoreMapper storeMapper, AdminUserMapper users, WxUserBindMapper binds,
                          SecurityFrameworkService security, BusinessNoticeReceiverSync receiverSync) {
        this.repo = repo;
        this.template = template;
        this.guard = guard;
        this.storeMapper = storeMapper;
        this.users = users;
        this.binds = binds;
        this.security = security;
        this.receiverSync = receiverSync;
    }

    public List<RuleView> rules(long storeId) {
        StoreScope scope = scope(storeId);
        List<BusinessNoticeType> enabled = repo.enabledTypes(scope);
        boolean canViewReceivers = security.hasPermission("hotel:alert-receiver:query");
        Map<BusinessNoticeType, Long> counts = canViewReceivers ? repo.enabledReceiverCounts(scope) : Map.of();
        return Arrays.stream(BusinessNoticeType.values()).map(type -> new RuleView(type, type.label(),
                enabled.contains(type), template.id(), "57293", template.id() != null, template.fields(), false,
                template.hasDetailRoute(), canViewReceivers ? counts.getOrDefault(type, 0L) : null)).toList();
    }

    public void changeRule(RuleChange change) {
        repo.saveRule(scope(change.storeId()), change, guard.requireActor());
    }

    public PageResult<EventView> events(PageQuery query) {
        PageResult<Event> events = repo.events(scope(query.getStoreId()), query);
        return new PageResult<>(events.getList().stream().map(event -> eventView(event, null)).toList(),
                events.getTotal());
    }

    public EventView event(long storeId, long id) {
        Event event = repo.event(scope(storeId), id);
        if (event == null) {
            throw FlyRoomAccessGuard.forbidden();
        }
        String sourcePermission = switch (event.sourceType()) {
            case "CHAT" -> "hotel:chat-record:query";
            case "EVALUATE" -> "hotel:evaluate:query";
            case "ROOM_EXTENSION" -> "hotel:room-extension:query";
            default -> null;
        };
        long actor = guard.requireActor();
        boolean hasSourcePermission = sourcePermission != null && security.hasPermission(sourcePermission);
        boolean receivedNotice = !hasSourcePermission && guard.isUserCurrentlyInStore(actor, storeId)
                && repo.wasDeliveredTo(event, actor);
        String detail = hasSourcePermission || receivedNotice ? repo.sourceDetail(event) : null;
        return eventView(event, detail);
    }

    public PageResult<ReceiverView> receivers(PageQuery query) {
        StoreScope scope = scope(query.getStoreId());
        PageResult<Receiver> receivers = repo.receivers(scope, query);
        List<ReceiverView> views = receivers.getList().stream().map(receiver -> {
            AdminUserDO user = users.selectById(receiver.userId());
            return new ReceiverView(id(receiver.id()), id(scope.storeId()), id(receiver.userId()),
                    user == null ? null : user.getNickname(), receiver.eventType(), receiver.enabled(),
                    hasActiveBinding(scope, receiver.userId()));
        }).toList();
        return new PageResult<>(views, receivers.getTotal());
    }

    public PageResult<PreferenceView> preferencePage(ReceiverPreferenceQuery query) {
        StoreScope scope = scope(query.getStoreId());
        PageResult<PreferenceRow> page = repo.preferencePage(scope, query);
        List<PreferenceView> views = page.getList().stream().map(row -> {
            AdminUserDO user = users.selectById(row.userId());
            return new PreferenceView(id(scope.storeId()), id(row.userId()), user == null ? null : user.getNickname(),
                    row.eventTypes(), hasActiveBinding(scope, row.userId()), row.bindTime());
        }).toList();
        return new PageResult<>(views, page.getTotal());
    }

    private boolean hasActiveBinding(StoreScope scope, long userId) {
        return guard.isUserCurrentlyInStore(userId, scope.storeId()) && activeOpenid(scope.storeId(), userId) != null;
    }

    @Transactional(rollbackFor = Exception.class)
    public void savePreferences(PreferenceChange change) {
        StoreScope scope = scope(change.storeId());
        List<Receiver> existing = lockEditableReceivers(scope, change.userId());
        requirePermission(existing.isEmpty() ? "hotel:alert-receiver:create" : "hotel:alert-receiver:update");
        repo.savePreferences(scope, change, guard.requireActor(), existing);
    }

    private List<Receiver> lockEditableReceivers(StoreScope scope, long userId) {
        guard.assertQrIssuer(scope.storeId(), userId);
        if (!receiverSync.lockUser(userId)) {
            throw FlyRoomAccessGuard.forbidden();
        }
        return repo.userReceiversForUpdate(scope, userId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveReceiver(ReceiverChange change) {
        StoreScope scope = scope(change.storeId());
        List<Receiver> existing = lockEditableReceivers(scope, change.userId());
        long actor = guard.requireActor();
        Receiver current = existing.stream().filter(row -> row.eventType() == change.eventType()).findFirst().orElse(null);
        if (current == null) {
            requirePermission("hotel:alert-receiver:create");
            repo.insertReceiver(scope, change, actor);
        } else {
            requirePermission("hotel:alert-receiver:update");
            repo.updateReceiver(scope, current.id(), change.enabled(), actor);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteReceiver(long storeId, long id) {
        StoreScope scope = scope(storeId);
        Receiver receiver = repo.receiverById(scope, id);
        if (receiver == null) {
            throw FlyRoomAccessGuard.forbidden();
        }
        lockForReceiverDeletion(scope, receiver.userId());
        repo.deleteReceiver(scope, id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deletePreferences(long storeId, long userId) {
        StoreScope scope = scope(storeId);
        lockForReceiverDeletion(scope, userId);
        if (repo.deletePreferences(scope, userId) == 0) {
            throw FlyRoomAccessGuard.forbidden();
        }
    }

    private void lockForReceiverDeletion(StoreScope scope, long userId) {
        guard.assertBindingAdministrator();
        if (guard.isUserCurrentlyInStore(userId, scope.storeId())) {
            guard.assertQrIssuer(scope.storeId(), userId);
        }
        // Departed employees can still have recipient settings awaiting removal.
        receiverSync.lockUser(userId);
    }

    public PageResult<DeliveryView> deliveries(PageQuery query) {
        return repo.deliveries(scope(query.getStoreId()), query);
    }

    public String activeOpenid(long storeId, long userId) {
        return binds.selectActiveByStoreAndReceiver(storeId, userId, null).stream()
                .filter(bind -> Objects.equals(bind.getUserId(), userId))
                .map(WxUserBindDO::getOpenid)
                .filter(openid -> openid != null && !openid.isBlank())
                .map(String::strip)
                .findFirst().orElse(null);
    }

    private EventView eventView(Event event, String detail) {
        return new EventView(id(event.id()), id(event.storeId()), event.eventType(), event.eventType().label(),
                event.sourceType(), id(event.sourceId()), event.sourceNumber(), id(event.roomId()), id(event.orderId()),
                event.roomNo(), template.location(event), event.subtype(), event.title(), template.safeBrief(event.brief()),
                event.status(), event.occurredAt(), event.createTime(), event.appointmentAt(), event.rating(), detail);
    }

    private StoreScope scope(long storeId) {
        guard.assertStore(storeId);
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw FlyRoomAccessGuard.forbidden();
        }
        return new StoreScope(tenantOf(store), storeId);
    }

    static long tenantOf(StoreDO store) {
        return store.getTenantId() == null ? 0L : store.getTenantId().longValue();
    }

    private void requirePermission(String permission) {
        if (!security.hasPermission(permission)) {
            throw FlyRoomAccessGuard.forbidden();
        }
    }
}
