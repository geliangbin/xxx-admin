package com.nexloko.lkl.module.hotel.dal.mongo.log;

import com.mongodb.MongoException;
import com.mongodb.client.MongoCursor;
import lombok.extern.slf4j.Slf4j;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Observation;
import com.nexloko.lkl.module.hotel.service.log.LockLogTenantPolicy;
import org.bson.BsonType;
import org.bson.Document;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import static com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository.COLLECTION_NAME;

@Repository
@Slf4j
public class LatestLockBroadcastRepository {

    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private static final int KEYS_PER_QUERY = 100;
    private static final long QUERY_BUDGET_MILLIS = 1500;
    private static final long MAX_QUERY_MILLIS = 600;
    private static final List<String> FACTORY_SOURCES = List.of("FACTORY_TEST", "FACTORY", "LOCK_FACTORY_TEST");
    private static final Pattern LEGACY_BROADCAST = Pattern.compile("^(ADV|ADVERTISE|BROADCAST|广播)$", Pattern.CASE_INSENSITIVE);
    private static final List<String> FIELDS = List.of("tenant_id", "tenantId", "store_id", "storeId",
            "room_id", "roomId", "room", "deviceId", "deviceMac", "device_mac", "raw_hex",
            "contentStr", "content_str", "content", "create_time", "createTime", "log_kind");

    @Resource
    private MongoTemplate mongoTemplate;
    @Resource
    private LogMongoRepository legacy;
    @Resource
    private LockLogTenantPolicy tenantPolicy;

    public record Key(Long tenantId, Long storeId, Long roomId, String roomNum, String roomNickNum, String mac,
                      LocalDateTime boundAt, LocalDateTime snapshotAt) {
    }

    public Map<Key, Observation> findLatest(Collection<Key> keys) {
        List<Key> work = new ArrayList<>(keys);
        Map<Key, Observation> result = new HashMap<>();
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(QUERY_BUDGET_MILLIS);
        for (ReadBranch branch : ReadBranch.values()) {
            for (int start = 0; start < work.size(); start += KEYS_PER_QUERY) {
                long remainingMillis = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
                if (remainingMillis <= 0) {
                    return result;
                }
                List<Key> batch = work.subList(start, Math.min(start + KEYS_PER_QUERY, work.size()));
                try {
                    read(batch, branch, result, Math.min(remainingMillis, MAX_QUERY_MILLIS));
                } catch (MongoException | DataAccessException ex) {
                    // A slow historical alias must never erase a result already read from another branch.
                    log.debug("门锁广播历史查询跳过，分支={}，门锁数={}", branch, batch.size(), ex);
                }
            }
        }
        return result;
    }

    private void read(List<Key> keys, ReadBranch branch, Map<Key, Observation> result, long timeoutMillis) {
        String dateField = branch.dateField;
        List<Criteria> scopes = new ArrayList<>();
        Map<String, List<Key>> byMac = new HashMap<>();
        for (Key key : keys) {
            byMac.computeIfAbsent(key.mac(), ignored -> new ArrayList<>()).add(key);
            List<Criteria> identity = new ArrayList<>();
            if (branch == ReadBranch.CURRENT) {
                identity.add(Criteria.where("store_id").is(key.storeId())
                        .and("deviceMac").is(key.mac()).and("room_id").is(key.roomId()));
                if (tenantPolicy.isEnabled()) {
                    identity.add(Criteria.where("tenant_id").is(key.tenantId()));
                }
            } else {
                identity.add(any(Criteria.where("store_id").is(key.storeId()), Criteria.where("storeId").is(key.storeId())));
                if (tenantPolicy.isEnabled()) {
                    identity.add(any(Criteria.where("tenant_id").is(key.tenantId()), Criteria.where("tenantId").is(key.tenantId()),
                            all(Criteria.where("tenant_id").is(null), Criteria.where("tenantId").is(null))));
                }
                identity.add(macCriteria(key.mac()));
                identity.add(roomCriteria(key));
            }
            LocalDateTime newer = result.containsKey(key) ? result.get(key).observedAt() : key.snapshotAt();
            if (key.boundAt() != null && (newer == null || key.boundAt().isAfter(newer))) {
                identity.add(Criteria.where(dateField).gte(atDate(key.boundAt())));
            } else if (newer != null) {
                identity.add(Criteria.where(dateField).gt(atDate(newer)));
            } else {
                identity.add(Criteria.where(dateField).type(BsonType.DATE_TIME.getValue()));
            }
            scopes.add(all(identity.toArray(Criteria[]::new)));
        }
        if (scopes.isEmpty()) {
            return;
        }
        Criteria kind = branch == ReadBranch.CURRENT
                ? Criteria.where("log_kind").is("BROADCAST").and("protocol").is("20")
                : Criteria.where("log_kind").is(null).and("cmd").regex(LEGACY_BROADCAST);
        List<Criteria> filters = new ArrayList<>(List.of(Criteria.where("deleted").ne(true), kind,
                any(scopes.toArray(Criteria[]::new))));
        for (String field : List.of("platform_source", "platformSource", "log_scene", "logScene")) {
            filters.add(Criteria.where(field).nin(FACTORY_SOURCES));
        }
        if (branch == ReadBranch.LEGACY_ALIAS) {
            filters.add(new Criteria().norOperator(Criteria.where("create_time").type(BsonType.DATE_TIME.getValue())));
        }
        Query query = Query.query(all(filters.toArray(Criteria[]::new)))
                .with(Sort.by(Sort.Order.desc(dateField), Sort.Order.desc("_id")));
        FIELDS.forEach(query.fields()::include);
        Set<Key> resolved = new HashSet<>();
        try (MongoCursor<Document> cursor = mongoTemplate.getCollection(COLLECTION_NAME).find(query.getQueryObject())
                .projection(query.getFieldsObject()).sort(query.getSortObject()).batchSize(64)
                .maxTime(timeoutMillis, TimeUnit.MILLISECONDS).iterator()) {
            while (resolved.size() < keys.size() && cursor.hasNext()) {
                Document doc = cursor.next();
                String mac = normalizeMac(first(doc, "deviceMac", "device_mac"));
                Observation value = Observation.parse(Objects.toString(
                        first(doc, "raw_hex", "contentStr", "content_str", "content"), null), mac,
                        legacy.toLocalDateTime(doc.get(dateField)));
                if (value == null) {
                    continue;
                }
                for (Key key : byMac.getOrDefault(mac, List.of())) {
                    if (!resolved.contains(key) && matches(doc, key, value, result.get(key))) {
                        result.put(key, value);
                        resolved.add(key);
                    }
                }
            }
        }
    }

    private boolean matches(Document doc, Key key, Observation value, Observation previous) {
        Long tenant = legacy.toLong(first(doc, "tenant_id", "tenantId"));
        Long store = legacy.toLong(first(doc, "store_id", "storeId"));
        Long room = legacy.toLong(first(doc, "room_id", "roomId"));
        if (!Objects.equals(store, key.storeId())
                || (tenantPolicy.isEnabled() && tenant != null && !tenant.equals(key.tenantId()))) {
            return false;
        }
        if (room != null && !room.equals(key.roomId())) {
            return false;
        }
        if (room == null) {
            String roomLabel = Objects.toString(doc.get("room"), "");
            boolean legacyRoomId = doc.get("log_kind") == null && doc.get("deviceId") instanceof String
                    && key.roomId().toString().equals(doc.get("deviceId"));
            if (!legacyRoomId && (roomLabel.isEmpty()
                    || (!roomLabel.equals(key.roomNum()) && !roomLabel.equals(key.roomNickNum())))) {
                return false;
            }
        }
        LocalDateTime newer = previous == null ? key.snapshotAt() : previous.observedAt();
        return (key.boundAt() == null || !value.observedAt().isBefore(key.boundAt()))
                && (newer == null || value.observedAt().isAfter(newer));
    }

    private static Criteria macCriteria(String mac) {
        String compatible = "^" + String.join("[: -]?", mac.split("")) + "$";
        return any(Criteria.where("deviceMac").is(mac), Criteria.where("deviceMac").regex(compatible, "i"),
                Criteria.where("device_mac").regex(compatible, "i"));
    }

    private static Criteria roomCriteria(Key key) {
        String roomId = key.roomId().toString();
        List<String> names = new ArrayList<>();
        if (key.roomNum() != null && !key.roomNum().isBlank()) names.add(key.roomNum());
        if (key.roomNickNum() != null && !key.roomNickNum().isBlank()) names.add(key.roomNickNum());
        return any(Criteria.where("room_id").in(key.roomId(), roomId),
                Criteria.where("roomId").in(key.roomId(), roomId),
                all(Criteria.where("room_id").is(null), Criteria.where("roomId").is(null),
                        any(Criteria.where("room").in(names), Criteria.where("deviceId").is(roomId))));
    }

    private static String normalizeMac(Object value) {
        return Objects.toString(value, "").replaceAll("[:\\s-]", "").toUpperCase(java.util.Locale.ROOT);
    }

    private static Object first(Document doc, String... fields) {
        for (String field : fields) {
            Object value = doc.get(field);
            if (value != null) return value;
        }
        return null;
    }

    private static Date atDate(LocalDateTime time) {
        return Date.from(time.atZone(CHINA).toInstant());
    }

    private enum ReadBranch {
        CURRENT("create_time"),
        LEGACY("create_time"),
        LEGACY_ALIAS("createTime");

        private final String dateField;

        ReadBranch(String dateField) {
            this.dateField = dateField;
        }
    }

    private static Criteria all(Criteria... criteria) {
        return new Criteria().andOperator(criteria);
    }

    private static Criteria any(Criteria... criteria) {
        return new Criteria().orOperator(criteria);
    }
}
