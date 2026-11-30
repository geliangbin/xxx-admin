package com.nexloko.lkl.module.hotel.notice;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.*;

@Repository
class BusinessNoticeRepository {
    private static final String ROOM_NO = "COALESCE(NULLIF(TRIM(r.nickNum), ''), NULLIF(TRIM(r.num), ''), r.name)";
    private static final String EVENT_JOINS = """
            LEFT JOIN h_live_order o ON o.id = e.order_id AND o.store_id = e.store_id AND o.deleted = 0
            LEFT JOIN h_room r ON r.id = COALESCE(e.room_id, o.room_id) AND r.store_id = e.store_id AND r.deleted = 0
            LEFT JOIN h_floor f ON f.id = r.floor_id AND f.store_id = e.store_id AND f.deleted = 0
            LEFT JOIN h_build b ON b.id = r.build_id AND b.store_id = e.store_id AND b.deleted = 0
            """;
    private static final String EVENT_COLUMNS = "e.*, COALESCE(e.room_id, o.room_id) AS resolved_room_id, " + ROOM_NO + """
             AS room_no, f.name AS floor_name, f.floor_number, b.name AS build_name
            """;
    private static final RowMapper<Event> EVENT = (rs, row) -> new Event(
            rs.getLong("id"), rs.getLong("tenant_id"), rs.getLong("store_id"),
            BusinessNoticeType.valueOf(rs.getString("event_type")), rs.getString("source_type"),
            rs.getLong("source_id"), rs.getObject("resolved_room_id", Long.class),
            rs.getObject("order_id", Long.class), rs.getString("room_no"), rs.getString("floor_name"),
            rs.getObject("floor_number", Integer.class), rs.getString("build_name"),
            rs.getString("subtype"), rs.getString("title"), rs.getString("brief"), rs.getString("status"),
            time(rs, "occurred_at"), time(rs, "create_time"), time(rs, "appointment_at"),
            rs.getObject("rating", Integer.class));
    private static final RowMapper<Receiver> RECEIVER = (rs, row) -> new Receiver(
            rs.getLong("id"), rs.getLong("user_id"), BusinessNoticeType.valueOf(rs.getString("event_type")),
            rs.getBoolean("enabled"));
    private static final RowMapper<WorkItem> WORK = (rs, row) -> new WorkItem(
            rs.getLong("id"), rs.getLong("tenant_id"), rs.getLong("store_id"));
    private static final String ELIGIBLE_DELIVERY = """
            (status = 'PENDING' OR (status = 'FAILED' AND next_attempt_at <= CURRENT_TIMESTAMP))
            """;

    private final JdbcTemplate jdbc;

    BusinessNoticeRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    List<BusinessNoticeType> enabledTypes(StoreScope scope) {
        return jdbc.query("SELECT event_type FROM h_business_notice_rule WHERE tenant_id=? AND store_id=? AND enabled=1",
                (rs, row) -> BusinessNoticeType.valueOf(rs.getString(1)), scope.tenantId(), scope.storeId());
    }

    boolean ruleEnabled(StoreScope scope, BusinessNoticeType type) {
        return Boolean.TRUE.equals(first(jdbc.query("""
                SELECT enabled FROM h_business_notice_rule WHERE tenant_id=? AND store_id=? AND event_type=?
                """, (rs, row) -> rs.getBoolean(1), scope.tenantId(), scope.storeId(), type.name())));
    }

    void saveRule(StoreScope scope, RuleChange change, long actor) {
        jdbc.update("""
                INSERT INTO h_business_notice_rule(tenant_id,store_id,event_type,enabled,update_user_id)
                VALUES(?,?,?,?,?) ON DUPLICATE KEY UPDATE enabled=?, update_user_id=?
                """, scope.tenantId(), scope.storeId(), change.eventType().name(), change.enabled(), actor,
                change.enabled(), actor);
    }

    PageResult<Receiver> receivers(StoreScope scope, PageQuery query) {
        List<Object> args = new ArrayList<>(List.of(scope.tenantId(), scope.storeId()));
        String from = " FROM h_business_notice_receiver WHERE tenant_id=? AND store_id=?";
        if (query.getEventType() != null) {
            from += " AND event_type=?";
            args.add(query.getEventType().name());
        }
        return page("id,user_id,event_type,enabled", from, "id DESC", RECEIVER, query, args);
    }

    List<Receiver> enabledReceivers(StoreScope scope, BusinessNoticeType type) {
        return jdbc.query("""
                SELECT id,user_id,event_type,enabled FROM h_business_notice_receiver
                WHERE tenant_id=? AND store_id=? AND event_type=? AND enabled=1 ORDER BY id
                """, RECEIVER, scope.tenantId(), scope.storeId(), type.name());
    }

    PageResult<PreferenceRow> preferencePage(StoreScope scope, ReceiverPreferenceQuery query) {
        List<Object> args = new ArrayList<>(List.of(scope.tenantId(), scope.storeId()));
        String grouped = """
                SELECT store_id, user_id,
                       GROUP_CONCAT(CASE WHEN enabled=1 THEN event_type END ORDER BY event_type) AS selected_types
                FROM h_business_notice_receiver WHERE tenant_id=? AND store_id=?
                """;
        if (query.getUserId() != null) {
            grouped += " AND user_id=?";
            args.add(query.getUserId());
        }
        grouped += " GROUP BY store_id,user_id";
        if (query.getEventType() != null) {
            grouped += " HAVING MAX(CASE WHEN event_type=? AND enabled=1 THEN 1 ELSE 0 END)=1";
            args.add(query.getEventType().name());
        }
        String columns = """
                p.user_id,p.selected_types,(SELECT MAX(w.bind_time) FROM h_wx_user_bind w
                    WHERE w.store_id=p.store_id AND w.user_id=p.user_id AND w.deleted=0) AS bind_time
                """;
        return page(columns, " FROM (" + grouped + ") p", "bind_time DESC,p.user_id DESC", (rs, row) -> {
            String selected = rs.getString("selected_types");
            List<BusinessNoticeType> types = selected == null ? List.of() : Arrays.stream(selected.split(","))
                    .map(BusinessNoticeType::valueOf).sorted().toList();
            return new PreferenceRow(rs.getLong("user_id"), types, time(rs, "bind_time"));
        }, query, args);
    }

    List<Receiver> userReceiversForUpdate(StoreScope scope, long userId) {
        return jdbc.query("""
                SELECT id,user_id,event_type,enabled FROM h_business_notice_receiver
                WHERE tenant_id=? AND store_id=? AND user_id=? ORDER BY id FOR UPDATE
                """, RECEIVER, scope.tenantId(), scope.storeId(), userId);
    }

    void savePreferences(StoreScope scope, PreferenceChange change, long actor, List<Receiver> existing) {
        Map<BusinessNoticeType, Receiver> current = new EnumMap<>(BusinessNoticeType.class);
        existing.forEach(row -> current.put(row.eventType(), row));
        for (BusinessNoticeType type : BusinessNoticeType.values()) {
            boolean enabled = change.eventTypes().contains(type);
            Receiver row = current.get(type);
            if (row == null) {
                insertReceiver(scope, new ReceiverChange(change.storeId(), change.userId(), type, enabled), actor);
            } else if (row.enabled() != enabled) {
                updateReceiver(scope, row.id(), enabled, actor);
            }
        }
    }

    int deletePreferences(StoreScope scope, long userId) {
        return jdbc.update("DELETE FROM h_business_notice_receiver WHERE tenant_id=? AND store_id=? AND user_id=?",
                scope.tenantId(), scope.storeId(), userId);
    }

    Map<BusinessNoticeType, Long> enabledReceiverCounts(StoreScope scope) {
        return jdbc.query("""
                SELECT event_type, COUNT(*) FROM h_business_notice_receiver
                WHERE tenant_id=? AND store_id=? AND enabled=1 GROUP BY event_type
                """, rs -> {
            Map<BusinessNoticeType, Long> counts = new EnumMap<>(BusinessNoticeType.class);
            while (rs.next()) {
                counts.put(BusinessNoticeType.valueOf(rs.getString(1)), rs.getLong(2));
            }
            return counts;
        }, scope.tenantId(), scope.storeId());
    }

    Receiver receiver(StoreScope scope, long userId, BusinessNoticeType type) {
        return first(jdbc.query("""
                SELECT id,user_id,event_type,enabled FROM h_business_notice_receiver
                WHERE tenant_id=? AND store_id=? AND user_id=? AND event_type=?
                """, RECEIVER, scope.tenantId(), scope.storeId(), userId, type.name()));
    }

    Receiver receiverById(StoreScope scope, long id) {
        return first(jdbc.query("""
                SELECT id,user_id,event_type,enabled FROM h_business_notice_receiver
                WHERE tenant_id=? AND store_id=? AND id=?
                """, RECEIVER, scope.tenantId(), scope.storeId(), id));
    }

    void insertReceiver(StoreScope scope, ReceiverChange change, long actor) {
        jdbc.update("""
                INSERT INTO h_business_notice_receiver(tenant_id,store_id,user_id,event_type,enabled,update_user_id)
                VALUES(?,?,?,?,?,?)
                """, scope.tenantId(), scope.storeId(), change.userId(), change.eventType().name(),
                change.enabled(), actor);
    }

    void updateReceiver(StoreScope scope, long id, boolean enabled, long actor) {
        jdbc.update("""
                UPDATE h_business_notice_receiver SET enabled=?, update_user_id=?
                WHERE tenant_id=? AND store_id=? AND id=?
                """, enabled, actor, scope.tenantId(), scope.storeId(), id);
    }

    void deleteReceiver(StoreScope scope, long id) {
        jdbc.update("DELETE FROM h_business_notice_receiver WHERE tenant_id=? AND store_id=? AND id=?",
                scope.tenantId(), scope.storeId(), id);
    }

    PageResult<Event> events(StoreScope scope, PageQuery query) {
        List<Object> args = new ArrayList<>(List.of(scope.tenantId(), scope.storeId()));
        String from = " FROM h_business_notice_event e " + EVENT_JOINS + " WHERE e.tenant_id=? AND e.store_id=?"
                + eventFilters(query, "e", args);
        return page(EVENT_COLUMNS, from, "e.id DESC", EVENT, query, args);
    }

    Event event(StoreScope scope, long eventId) {
        return first(jdbc.query("SELECT " + EVENT_COLUMNS + " FROM h_business_notice_event e " + EVENT_JOINS
                        + " WHERE e.tenant_id=? AND e.store_id=? AND e.id=?",
                EVENT, scope.tenantId(), scope.storeId(), eventId));
    }

    String sourceDetail(Event event) {
        String sql = switch (event.sourceType()) {
            case "CHAT" -> "SELECT text FROM h_chat_record WHERE id=? AND store_id=? AND deleted=0";
            case "EVALUATE" -> "SELECT content FROM h_evaluate WHERE id=? AND store_id=? AND deleted=0";
            case "ROOM_EXTENSION" -> """
                    SELECT NULLIF(CONCAT_WS(CHAR(10),
                        CONCAT('申请原因：', NULLIF(TRIM(reason), '')),
                        CONCAT('备注：', NULLIF(TRIM(remark), ''))), '')
                    FROM h_room_extension WHERE id=? AND store_id=? AND deleted=0
                    """;
            default -> null;
        };
        return sql == null ? null : first(jdbc.query(sql, (rs, row) -> rs.getString(1), event.sourceId(), event.storeId()));
    }

    boolean wasDeliveredTo(Event event, long userId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM h_business_notice_delivery
                              WHERE event_id=? AND tenant_id=? AND store_id=? AND receiver_user_id=? AND status='SUCCESS')
                """, Boolean.class, event.id(), event.tenantId(), event.storeId(), userId));
    }

    PageResult<DeliveryView> deliveries(StoreScope scope, PageQuery query) {
        List<Object> args = new ArrayList<>(List.of(scope.tenantId(), scope.storeId()));
        String from = """
                 FROM h_business_notice_delivery d
                 JOIN h_business_notice_event e ON e.id=d.event_id AND e.tenant_id=d.tenant_id AND e.store_id=d.store_id
                 LEFT JOIN system_users u ON u.id=d.receiver_user_id AND u.deleted=0
                """ + EVENT_JOINS + " WHERE d.tenant_id=? AND d.store_id=?" + eventFilters(query, "d", args);
        String columns = "d.*,e.event_type,e.source_type,e.source_id,u.nickname," + ROOM_NO + " AS room_no";
        return page(columns, from, "d.id DESC", (rs, row) -> {
            BusinessNoticeType type = BusinessNoticeType.valueOf(rs.getString("event_type"));
            return new DeliveryView(rs.getString("id"), rs.getString("event_id"), rs.getString("store_id"), type,
                    type.label(), rs.getString("room_no"), rs.getString("source_type"), rs.getString("source_id"),
                    rs.getString("receiver_user_id"), rs.getString("nickname"), rs.getString("template_id"),
                    rs.getString("status"), rs.getInt("attempts"), rs.getString("reason"), rs.getString("wechat_msg_id"),
                    time(rs, "create_time"), time(rs, "sent_time"));
        }, query, args);
    }

    List<WorkItem> pendingEvents(int limit) {
        return jdbc.query("""
                SELECT id,tenant_id,store_id FROM h_business_notice_event WHERE status='PENDING' ORDER BY id LIMIT ?
                """, WORK, limit);
    }

    boolean claimEvent(StoreScope scope, long id) {
        return jdbc.update("""
                UPDATE h_business_notice_event SET status='PROCESSING'
                WHERE id=? AND tenant_id=? AND store_id=? AND status='PENDING'
                """, id, scope.tenantId(), scope.storeId()) == 1;
    }

    void insertDelivery(Event event, Long userId, String destination, String templateId, String payload,
                        String status, String reason) {
        jdbc.update("""
                INSERT INTO h_business_notice_delivery
                    (event_id,tenant_id,store_id,receiver_user_id,destination_key,template_id,template_payload,status,reason)
                VALUES(?,?,?,?,?,?,?,?,?)
                """, event.id(), event.tenantId(), event.storeId(), userId, destination,
                templateId, payload, status, reason);
    }

    List<WorkItem> readyDeliveries(int limit) {
        return jdbc.query("SELECT id,tenant_id,store_id FROM h_business_notice_delivery WHERE "
                + ELIGIBLE_DELIVERY + " ORDER BY id LIMIT ?", WORK, limit);
    }

    Delivery delivery(StoreScope scope, long id) {
        return first(jdbc.query("""
                SELECT id,event_id,tenant_id,store_id,receiver_user_id,destination_key,template_id,template_payload,attempts
                FROM h_business_notice_delivery WHERE id=? AND tenant_id=? AND store_id=?
                """, (rs, row) -> new Delivery(rs.getLong("id"), rs.getLong("event_id"),
                rs.getLong("tenant_id"), rs.getLong("store_id"), rs.getObject("receiver_user_id", Long.class),
                rs.getString("destination_key"), rs.getString("template_id"), rs.getString("template_payload"),
                rs.getInt("attempts")), id, scope.tenantId(), scope.storeId()));
    }

    boolean claimDelivery(StoreScope scope, long id) {
        return jdbc.update("""
                UPDATE h_business_notice_delivery
                SET status='SENDING', started_at=CURRENT_TIMESTAMP, next_attempt_at=NULL, attempts=attempts+1
                WHERE id=? AND tenant_id=? AND store_id=? AND
                """ + ELIGIBLE_DELIVERY, id, scope.tenantId(), scope.storeId()) == 1;
    }

    void finishDelivery(Delivery delivery, String status, String reason, String messageId, int retrySeconds) {
        jdbc.update("""
                UPDATE h_business_notice_delivery
                SET status=?, reason=?, wechat_msg_id=?,
                    sent_time=CASE WHEN ?='SUCCESS' THEN CURRENT_TIMESTAMP ELSE NULL END,
                    next_attempt_at=CASE WHEN ?>0 THEN TIMESTAMPADD(SECOND, ?, CURRENT_TIMESTAMP) ELSE NULL END
                WHERE id=? AND tenant_id=? AND store_id=? AND status='SENDING'
                """, status, reason, messageId, status, retrySeconds, retrySeconds, delivery.id(), delivery.tenantId(),
                delivery.storeId());
    }

    void markUnknownDeliveries(int limit) {
        jdbc.update("""
                UPDATE h_business_notice_delivery
                SET status='UNKNOWN', reason='发送结果未确认，请核对服务号记录'
                WHERE status='SENDING' AND started_at < CURRENT_TIMESTAMP - INTERVAL 5 MINUTE
                ORDER BY started_at,id LIMIT ?
                """, limit);
    }

    List<WorkItem> completedFanouts(int limit) {
        return jdbc.query("""
                SELECT e.id,e.tenant_id,e.store_id FROM h_business_notice_event e
                WHERE e.status='PROCESSING' AND EXISTS (
                    SELECT 1 FROM h_business_notice_delivery d WHERE d.event_id=e.id
                ) AND NOT EXISTS (
                    SELECT 1 FROM h_business_notice_delivery d
                    WHERE d.event_id=e.id AND (d.status IN ('PENDING','SENDING') OR d.next_attempt_at IS NOT NULL)
                )
                ORDER BY e.id LIMIT ?
                """, WORK, limit);
    }

    void refreshEventStatus(StoreScope scope, long eventId) {
        jdbc.update("""
                UPDATE h_business_notice_event e
                SET status=(SELECT CASE
                    WHEN SUM(d.status IN ('PENDING','SENDING') OR d.next_attempt_at IS NOT NULL)>0 THEN 'PROCESSING'
                    WHEN SUM(d.status='SUCCESS')=COUNT(*) THEN 'SUCCESS'
                    WHEN SUM(d.status='SUCCESS')>0 THEN 'PARTIAL'
                    WHEN SUM(d.status IN ('FAILED','UNKNOWN'))>0 THEN 'FAILED'
                    ELSE 'SKIPPED' END
                  FROM h_business_notice_delivery d WHERE d.event_id=e.id)
                WHERE e.id=? AND e.tenant_id=? AND e.store_id=? AND e.status='PROCESSING'
                """, eventId, scope.tenantId(), scope.storeId());
    }

    private String eventFilters(PageQuery query, String auditAlias, List<Object> args) {
        StringBuilder sql = new StringBuilder();
        if (query.getEventType() != null) {
            sql.append(" AND e.event_type=?");
            args.add(query.getEventType().name());
        }
        if (query.getRoomNo() != null && !query.getRoomNo().isBlank()) {
            sql.append(" AND ").append(ROOM_NO).append("=?");
            args.add(query.getRoomNo().trim());
        }
        if (query.getSourceId() != null) {
            sql.append(" AND e.source_id=?");
            args.add(query.getSourceId());
        }
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            sql.append(" AND ").append(auditAlias).append(".status=?");
            args.add(query.getStatus());
        }
        LocalDateTime[] timeRange = query.getCreateTime();
        if (timeRange != null && timeRange.length == 2 && timeRange[0] != null && timeRange[1] != null) {
            sql.append(" AND ").append(auditAlias).append(".create_time BETWEEN ? AND ?");
            args.add(timeRange[0]);
            args.add(timeRange[1]);
        }
        return sql.toString();
    }

    private <T> PageResult<T> page(String columns, String from, String sort, RowMapper<T> mapper,
                                   PageQuery query, List<Object> args) {
        Long count = jdbc.queryForObject("SELECT COUNT(*)" + from, Long.class, args.toArray());
        if (count == null || count == 0) {
            return new PageResult<>(List.of(), 0L);
        }
        args.add(query.getPageSize());
        args.add((query.getPageNo() - 1L) * query.getPageSize());
        List<T> rows = jdbc.query("SELECT " + columns + from + " ORDER BY " + sort + " LIMIT ? OFFSET ?",
                mapper, args.toArray());
        return new PageResult<>(rows, count);
    }

    private static LocalDateTime time(ResultSet rs, String field) throws SQLException {
        return rs.getObject(field, LocalDateTime.class);
    }

    private static <T> T first(List<T> rows) {
        return rows.isEmpty() ? null : rows.get(0);
    }
}
