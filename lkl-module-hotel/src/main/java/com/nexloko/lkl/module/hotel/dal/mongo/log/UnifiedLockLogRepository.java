package com.nexloko.lkl.module.hotel.dal.mongo.log;

import cn.hutool.core.util.IdUtil;
import com.mongodb.client.result.UpdateResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogWindowRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.service.log.LockLogProtocolDecoder;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogProtocol;
import com.nexloko.lkl.module.hotel.service.log.LockLogTenantPolicy;
import org.bson.BsonType;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.util.CloseableIterator;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.regex.Pattern;
import java.util.concurrent.TimeUnit;

import static com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository.COLLECTION_NAME;

@Repository
public class UnifiedLockLogRepository {

    private static final ZoneId CHINA = ZoneId.of("Asia/Shanghai");
    private static final List<String> C_SOURCES = List.of("C_CLIENT", "C_CLIENT_RCU");
    private static final List<String> B_SOURCES = List.of("B_CLIENT");
    private static final List<String> PC_SOURCES = List.of("ADMIN_RCU", "ADMIN", "PC");
    private static final List<String> GATEWAY_SOURCES = List.of("C_CLIENT_RCU", "ADMIN_RCU", "BEANCOMM", "NEXLOKO_SELF_GATEWAY");
    private static final List<String> BLE_SOURCES = List.of("B_CLIENT", "C_CLIENT", "BLUETOOTH_TEST");
    private static final List<String> FACTORY_SOURCES = List.of("FACTORY_TEST", "FACTORY", "LOCK_FACTORY_TEST");
    private static final Pattern LEGACY_BROADCAST = Pattern.compile("^(ADV|ADVERTISE|BROADCAST|广播)$", Pattern.CASE_INSENSITIVE);

    private static final Sort PAGE_SORT = Sort.by(Sort.Order.desc("create_time"), Sort.Order.desc("_id"));
    private static final List<String> UNIFIED_EXCHANGE_FIELDS = List.of("_id", "store_id", "storeId", "room",
            "deviceMac", "device_mac", "create_time", "createTime", "log_kind", "source_client", "transport",
            "send.raw_hex", "send.cmd", "send.event_id", "send.observed_at", "send.entrypoint",
            "reply.raw_hex", "reply.cmd", "reply.event_id", "reply.observed_at", "reply.entrypoint",
            "reply_b2.raw_hex", "reply_b2.cmd", "reply_b2.event_id", "reply_b2.observed_at", "reply_b2.entrypoint",
            "exchange_id");

    @Resource
    private MongoTemplate mongoTemplate;
    @Resource
    private LogMongoRepository legacy;
    @Resource
    private LockLogTenantPolicy tenantPolicy;
    @Value("${lkl.lock-log.query-max-time-ms:5000}")
    private long queryMaxTimeMs = 5000;
    @Value("${lkl.lock-log.count-max-time-ms:15000}")
    private long countMaxTimeMs = 15000;

    public Document insertBroadcast(Document document) {
        try {
            document.put("id", IdUtil.getSnowflakeNextId());
            return mongoTemplate.insert(document, COLLECTION_NAME);
        } catch (DuplicateKeyException duplicate) {
            return mongoTemplate.findById(document.getString("_id"), Document.class, COLLECTION_NAME);
        }
    }

    /**
     * Each side is immutable after its first observation. A concurrent upsert that lost the _id
     * race either attaches the other side or reuses the identical observation.
     */
    public Document writeFrame(Document identity, String side, Document frame, Document legacyFields) {
        String id = identity.getString("_id");
        Query absentSide = Query.query(Criteria.where("_id").is(id).and(side).exists(false));
        Update update = frameUpdate(identity, side, frame, legacyFields);
        try {
            mongoTemplate.upsert(absentSide, update, COLLECTION_NAME);
        } catch (DuplicateKeyException duplicate) {
            mongoTemplate.updateFirst(absentSide, update, COLLECTION_NAME);
        }
        return mongoTemplate.findById(id, Document.class, COLLECTION_NAME);
    }

    private Update frameUpdate(Document identity, String side, Document frame, Document legacyFields) {
        Update update = new Update().set(side, frame).set("update_time", new Date());
        identity.forEach((name, value) -> {
            if (!"_id".equals(name)) {
                update.setOnInsert(name, value);
            }
        });
        update.setOnInsert("id", IdUtil.getSnowflakeNextId());
        if ("send".equals(side)) {
            legacyFields.forEach(update::set);
        } else {
            legacyFields.forEach(update::setOnInsert);
        }
        return update;
    }

    public Document findGatewaySend(Long tenantId, Long storeId, String mac, String exchangeId, String serial, Date receivedAt) {
        if (exchangeId == null || exchangeId.isBlank()) {
            return null;
        }
        Criteria criteria = Criteria.where("tenant_id").is(tenantId).and("store_id").is(storeId)
                .and("deviceMac").is(mac).and("transport").is("GATEWAY")
                .and("deleted").ne(true).and("send.message_id").is(serial);
        if (exchangeId.endsWith("-")) {
            criteria.and("exchange_id").regex("^" + Pattern.quote(exchangeId));
        } else {
            criteria.and("exchange_id").is(exchangeId);
        }
        criteria.and("send.observed_at")
                .gte(Date.from(receivedAt.toInstant().minus(2, ChronoUnit.MINUTES)))
                .lte(Date.from(receivedAt.toInstant().plusSeconds(10)));
        List<Document> matches = mongoTemplate.find(Query.query(criteria).limit(2), Document.class, COLLECTION_NAME);
        return matches.size() == 1 ? matches.get(0) : null;
    }

    public List<Document> pendingAlerts(Date cutoff) {
        Query query = Query.query(all(Criteria.where("physical_alert").is(true)
                        .and("alert_done").ne(true).and("deleted").ne(true)
                        .and("create_time").lt(cutoff),
                        any(Criteria.where("alert_next_at").exists(false),
                                Criteria.where("alert_next_at").lte(new Date()))))
                .with(Sort.by(Sort.Order.asc("create_time"))).limit(50);
        return mongoTemplate.find(query, Document.class, COLLECTION_NAME);
    }

    public boolean claimAlert(String id, Date now, Date leaseExpiredBefore) {
        Query query = Query.query(new Criteria().andOperator(Criteria.where("_id").is(id),
                Criteria.where("alert_done").ne(true), Criteria.where("deleted").ne(true),
                new Criteria().orOperator(Criteria.where("alert_claimed_at").exists(false),
                        Criteria.where("alert_claimed_at").lt(leaseExpiredBefore))));
        UpdateResult result = mongoTemplate.updateFirst(query, new Update().set("alert_claimed_at", now), COLLECTION_NAME);
        return result.getModifiedCount() == 1;
    }

    public void finishAlert(String id, Date lease, boolean completed) {
        Query query = Query.query(Criteria.where("_id").is(id).and("alert_claimed_at").is(lease));
        Update update = new Update().unset("alert_claimed_at");
        if (completed) {
            update.set("alert_done", true).unset("phone").unset("alert_next_at");
        } else {
            update.set("alert_next_at", Date.from(Instant.now().plusSeconds(60)));
        }
        mongoTemplate.updateFirst(query, update, COLLECTION_NAME);
    }

    public LogDO physicalLog(Document document) {
        return legacy.toLogDO(document);
    }

    public PageResult<UnifiedLockLogRespVO> page(UnifiedLockLogPageReqVO req, Long tenantId,
                                                Collection<Long> stores, String prefix, int exportLimit) {
        if (stores.isEmpty()) {
            return new PageResult<>(List.of(), 0L);
        }
        if ("BROADCAST".equals(req.getLogKind())) {
            return new BroadcastLockLogReader(mongoTemplate, legacy, queryMaxTimeMs, countMaxTimeMs)
                    .page(req, broadcastBranches(req, tenantId, stores), exportLimit, this::toView);
        }
        return exchangePage(req, prefix, exchangeBranches(req, tenantId, stores, prefix), exportLimit);
    }

    public UnifiedLockLogWindowRespVO window(UnifiedLockLogPageReqVO req, Long tenantId,
                                            Collection<Long> stores, String prefix) {
        if (stores.isEmpty()) {
            return new UnifiedLockLogWindowRespVO(List.of(), false);
        }
        if ("BROADCAST".equals(req.getLogKind())) {
            return new BroadcastLockLogReader(mongoTemplate, legacy, queryMaxTimeMs, countMaxTimeMs)
                    .window(req, broadcastBranches(req, tenantId, stores), this::toView);
        }
        int size = req.getPageSize();
        long offset = (req.getPageNo() - 1L) * size;
        return UnifiedLockLogWindowRespVO.from(mergeExchangePage(req, prefix,
                exchangeBranches(req, tenantId, stores, prefix), offset, size + 1,
                new QueryDeadline(queryMaxTimeMs)), size);
    }

    /** Accurate business-group count; never reads or renders an extra page. */
    public long count(UnifiedLockLogPageReqVO req, Long tenantId, Collection<Long> stores, String prefix) {
        if (stores.isEmpty()) return 0L;
        if ("BROADCAST".equals(req.getLogKind())) {
            return new BroadcastLockLogReader(mongoTemplate, legacy, queryMaxTimeMs, countMaxTimeMs)
                    .count(broadcastBranches(req, tenantId, stores));
        }
        long total = 0;
        QueryDeadline deadline = new QueryDeadline(countMaxTimeMs);
        for (ExchangeBranch branch : exchangeBranches(req, tenantId, stores, prefix)) {
            total += countBranch(req, prefix, branch, total, 0, deadline);
        }
        return total;
    }

    private List<ExchangeBranch> exchangeBranches(UnifiedLockLogPageReqVO req, Long tenantId,
                                                  Collection<Long> stores, String prefix) {
        List<ExchangeBranch> branches = new ArrayList<>();
        boolean exchangeFilters = hasExchangeFilters(req, prefix);
        boolean commandFilters = prefix != null || req.getSendCommandPrefix() != null || req.getReplyCommandPrefix() != null;
        boolean serialFilter = req.getMessageId() != null;
        boolean exchangeOnly = "EXCHANGE".equals(req.getLogKind());
        for (Criteria scope : scopes(req, tenantId, stores)) {
            if (serialFilter) {
                // Each arm starts with one sequence predicate and uses its own sort index.
                // Keep the arms disjoint: a paired send/reply is one business group.
                for (String serialSide : List.of("send", "reply", "reply_b2")) {
                    if (req.getReplyCommandPrefix() == null) {
                        branches.add(new ExchangeBranch(all(scope, currentCriteria(req, prefix, null, serialSide)), false, true));
                    } else {
                        for (String replySide : List.of("reply", "reply_b2")) {
                            branches.add(new ExchangeBranch(all(scope, currentCriteria(req, prefix, replySide, serialSide)), false, true));
                        }
                    }
                }
            } else if (req.getReplyCommandPrefix() == null) {
                addTimedExchangeBranches(branches, req, all(scope, currentCriteria(req, prefix)), false, exchangeOnly);
            } else {
                // Disjoint reply arms each have a single prefix equality and a usable sort index.
                // A broad reply/reply_b2 OR lets Mongo choose a store/time scan for rare replies.
                for (String replySide : List.of("reply", "reply_b2")) {
                    addTimedExchangeBranches(branches, req,
                            all(scope, currentCriteria(req, prefix, replySide)), false, exchangeOnly);
                }
            }
            if (req.getLogKind() == null && !exchangeFilters) {
                branches.add(new ExchangeBranch(all(scope, legacyCriteria(req, true)), false, false));
            }
            Criteria oldExchange = all(scope, oldExchangeCriteria(req), historicalCommandCriteria(req, prefix));
            if (!exchangeFilters) {
                addTimedExchangeBranches(branches, req, all(oldExchange,
                        any(Criteria.where("send").exists(false), replyPresence(false))), false, true);
                addTimedExchangeBranches(branches, req, all(oldExchange,
                        Criteria.where("send").exists(true), replyPresence(true)), true, true);
                Criteria legacyExchange = all(scope, legacyCriteria(req, false, false));
                if (hasRange(req)) {
                    branches.add(new ExchangeBranch(all(legacyExchange,
                            timeRange("create_time", req.getCreateTime())), false, false));
                    branches.add(new ExchangeBranch(all(legacyExchange,
                            Criteria.where("create_time").exists(false), timeRange("createTime", req.getCreateTime())), false, false));
                    branches.add(new ExchangeBranch(all(legacyExchange, timeRange("createTime", req.getCreateTime()),
                            new Criteria().norOperator(Criteria.where("create_time").is(null),
                                    Criteria.where("create_time").type(BsonType.DATE_TIME.getValue()))), true, false));
                } else {
                    branches.add(new ExchangeBranch(legacyExchange, false, false));
                }
            } else {
                // hitSide already enforces the actual frame time. With a selective wire predicate,
                // keep one compatibility cursor instead of repeating the same scan for four dates.
                if (commandFilters || serialFilter) branches.add(new ExchangeBranch(oldExchange, true, true));
                else addTimedExchangeBranches(branches, req, oldExchange, true, true);
                if (!"PAIRED".equals(req.getPairStatus())
                        && (req.getSendCommandPrefix() == null || req.getReplyCommandPrefix() == null)) {
                    branches.add(new ExchangeBranch(all(scope, legacyCriteria(req, false),
                            legacyCommandCriteria(req, prefix)), true, false));
                }
            }
        }
        // Do not union selective command branches back into one large OR: that hides their
        // independent prefix bounds and makes sparse/empty searches scan the entire store again.
        return commandFilters || serialFilter ? branches : compactExchangeBranches(branches);
    }

    private List<ExchangeBranch> compactExchangeBranches(List<ExchangeBranch> branches) {
        if (branches.size() <= 1) return branches;
        // Keep the indexed canonical head first. Union disjoint compatibility
        // predicates on the server instead of opening a cursor for every variant.
        List<ExchangeBranch> compact = new ArrayList<>();
        compact.add(branches.get(0));
        for (boolean wire : List.of(false, true)) {
            List<Criteria> rest = branches.subList(1, branches.size()).stream()
                    .filter(branch -> branch.wireCheck() == wire).map(ExchangeBranch::criteria).toList();
            if (!rest.isEmpty()) compact.add(new ExchangeBranch(any(rest.toArray(Criteria[]::new)), wire, false));
        }
        return compact;
    }

    private void addTimedExchangeBranches(List<ExchangeBranch> branches, UnifiedLockLogPageReqVO req,
                                          Criteria criteria, boolean wireCheck, boolean exchangeOnly) {
        if (!exchangeOnly || !hasRange(req)) {
            branches.add(new ExchangeBranch(criteria, wireCheck, exchangeOnly));
            return;
        }
        // The common path has a bounded create_time scan and can use the stable sort index.
        Criteria time = timeRange("create_time", req.getCreateTime());
        branches.add(new ExchangeBranch(all(criteria, time), wireCheck, true));
        // A send/reply may arrive out of order or span the range boundary. Keep these
        // disjoint branches and constrain EACH to one frame-time index, never drop them.
        List<Criteria> previousHits = new ArrayList<>();
        for (String side : List.of("send", "reply", "reply_b2")) {
            if (("SEND".equals(req.getMatchSide()) && !"send".equals(side))
                    || ("REPLY".equals(req.getMatchSide()) && "send".equals(side))) continue;
            Criteria hit = all(Criteria.where(side).exists(true), timeRange(side + ".observed_at", req.getCreateTime()));
            List<Criteria> filters = new ArrayList<>(List.of(criteria, new Criteria().norOperator(time), hit));
            if (!previousHits.isEmpty()) filters.add(new Criteria().norOperator(previousHits.toArray(Criteria[]::new)));
            branches.add(new ExchangeBranch(all(filters.toArray(Criteria[]::new)), wireCheck, true));
            previousHits.add(hit);
        }
    }

    private List<BroadcastLockLogReader.Branch> broadcastBranches(UnifiedLockLogPageReqVO req, Long tenantId,
                                                                  Collection<Long> stores) {
        List<BroadcastLockLogReader.Branch> branches = new ArrayList<>();
        Criteria primaryTime = hasRange(req) ? timeRange("create_time", req.getCreateTime())
                : Criteria.where("create_time").exists(true);
        for (Criteria scope : scopes(req, tenantId, stores)) {
            Criteria legacy = all(scope, legacyCriteria(req, true, false));
            branches.add(new BroadcastLockLogReader.Branch(all(scope, currentCriteria(req, null)), "create_time", false));
            branches.add(new BroadcastLockLogReader.Branch(all(legacy, primaryTime), "create_time", true));
            Criteria fallback = all(legacy, new Criteria().norOperator(primaryTime));
            if (hasRange(req)) fallback = all(fallback, timeRange("createTime", req.getCreateTime()));
            branches.add(new BroadcastLockLogReader.Branch(fallback, "createTime", true));
        }
        if (branches.size() <= 1) return branches;
        List<BroadcastLockLogReader.Branch> compact = new ArrayList<>();
        compact.add(branches.get(0));
        for (String field : List.of("create_time", "createTime")) {
            List<Criteria> rest = branches.subList(1, branches.size()).stream()
                    .filter(branch -> field.equals(branch.dateField())).map(BroadcastLockLogReader.Branch::criteria).toList();
            if (!rest.isEmpty()) compact.add(new BroadcastLockLogReader.Branch(any(rest.toArray(Criteria[]::new)), field, true));
        }
        return compact;
    }

    /** Disjoint store branches allow each store/time index to be bounded independently. */
    private List<Criteria> scopes(UnifiedLockLogPageReqVO req, Long tenant, Collection<Long> stores) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("deleted").ne(true));
        if (tenantPolicy.isEnabled()) {
            filters.add(any(Criteria.where("tenant_id").is(tenant), Criteria.where("tenantId").is(tenant),
                    all(Criteria.where("tenant_id").is(null), Criteria.where("tenantId").is(null))));
        }
        if (hasText(req.getRoom())) {
            String room = req.getRoom().trim();
            filters.add(Boolean.TRUE.equals(req.getRoomExact()) ? Criteria.where("room").is(room)
                    : textMatch("room", room, req));
        }
        if (hasText(req.getDeviceMac())) {
            String mac = req.getDeviceMac().replaceAll("[:\\s-]", "").toUpperCase(Locale.ROOT);
            if (mac.matches("[0-9A-F]{1,12}")) {
                String legacyMac = String.join("[: -]?", mac.split(""));
                boolean fullMac = mac.length() == 12;
                String start = fullMac || !Boolean.TRUE.equals(req.getFuzzy()) ? "^" : "";
                String endpoint = fullMac ? "$" : "";
                Criteria currentMac = fullMac ? Criteria.where("deviceMac").is(mac)
                        : Criteria.where("deviceMac").regex(start + mac);
                filters.add(any(currentMac, all(Criteria.where("log_kind").exists(false),
                        any(Criteria.where("deviceMac").regex(start + legacyMac + endpoint, "i"),
                                Criteria.where("device_mac").regex(start + legacyMac + endpoint, "i")))));
            } else filters.add(Criteria.where("deviceMac").is(mac));
        }
        Criteria common = all(filters.toArray(Criteria[]::new));
        return List.of(all(common, Criteria.where("store_id").in(stores)),
                all(common, Criteria.where("storeId").in(stores), Criteria.where("store_id").nin(stores)));
    }

    private Criteria currentCriteria(UnifiedLockLogPageReqVO req, String prefix) {
        return currentCriteria(req, prefix, null);
    }

    private Criteria currentCriteria(UnifiedLockLogPageReqVO req, String prefix, String replySide) {
        return currentCriteria(req, prefix, replySide, null);
    }

    private Criteria currentCriteria(UnifiedLockLogPageReqVO req, String prefix, String replySide, String serialSide) {
        List<Criteria> alternatives = new ArrayList<>();
        if (!"BROADCAST".equals(req.getLogKind())) {
            List<Criteria> filters = currentMetadata(req, "EXCHANGE");
            filters.add(Criteria.where("query_version").is(2));
            if (req.getSendCommandPrefix() != null) filters.add(Criteria.where("send.prefixes").is(req.getSendCommandPrefix()));
            if (req.getReplyCommandPrefix() != null) {
                String side = replySide == null ? "reply" : replySide;
                filters.add(Criteria.where(side + ".prefixes").is(req.getReplyCommandPrefix()));
                if ("reply_b2".equals(side)) filters.add(Criteria.where("reply.prefixes").ne(req.getReplyCommandPrefix()));
            }
            if (req.getMessageId() != null) {
                if (serialSide == null) {
                    filters.add(any(serialCriteria("send.message_id", req), serialCriteria("reply.message_id", req),
                            serialCriteria("reply_b2.message_id", req)));
                } else {
                    filters.add(serialCriteria(serialSide + ".message_id", req));
                    for (String previous : List.of("send", "reply", "reply_b2")) {
                        if (previous.equals(serialSide)) break;
                        filters.add(new Criteria().norOperator(serialCriteria(previous + ".message_id", req)));
                    }
                }
            }
            switch (Objects.toString(req.getPairStatus(), "")) {
                case "PAIRED" -> filters.add(all(Criteria.where("send").exists(true), replyPresence(true)));
                case "NO_REPLY" -> filters.add(all(Criteria.where("send").exists(true), replyPresence(false)));
                case "UNMATCHED_REPLY" -> filters.add(all(Criteria.where("send").exists(false), replyPresence(true)));
                default -> { }
            }
            filters.add(hitSide(req, prefix));
            alternatives.add(all(filters.toArray(Criteria[]::new)));
        }
        if (!"EXCHANGE".equals(req.getLogKind()) && ("BROADCAST".equals(req.getLogKind()) || !hasExchangeFilters(req, prefix))) {
            List<Criteria> filters = currentMetadata(req, "BROADCAST");
            if (hasRange(req)) filters.add(timeRange("create_time", req.getCreateTime()));
            addBroadcastFilters(filters, req, false);
            alternatives.add(all(filters.toArray(Criteria[]::new)));
        }
        return any(alternatives.toArray(Criteria[]::new));
    }

    private boolean hasExchangeFilters(UnifiedLockLogPageReqVO req, String prefix) {
        return prefix != null || req.getSendCommandPrefix() != null || req.getReplyCommandPrefix() != null
                || req.getMessageId() != null || req.getPairStatus() != null
                || "SEND".equals(req.getMatchSide()) || "REPLY".equals(req.getMatchSide());
    }

    private boolean hasRange(UnifiedLockLogPageReqVO req) {
        return req.getCreateTime() != null && Arrays.stream(req.getCreateTime()).anyMatch(Objects::nonNull);
    }

    private List<Criteria> currentMetadata(UnifiedLockLogPageReqVO req, String kind) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("log_kind").is(kind));
        if (req.getSourceClient() != null) filters.add(Criteria.where("source_client").is(req.getSourceClient()));
        if (req.getTransport() != null) filters.add(Criteria.where("transport").is(req.getTransport()));
        return filters;
    }

    private Criteria oldExchangeCriteria(UnifiedLockLogPageReqVO req) {
        List<Criteria> filters = currentMetadata(req, "EXCHANGE");
        filters.add(Criteria.where("query_version").ne(2));
        filters.add(hitSide(req, null));
        return all(filters.toArray(Criteria[]::new));
    }

    private Criteria historicalCommandCriteria(UnifiedLockLogPageReqVO req, String prefix) {
        List<Criteria> filters = new ArrayList<>();
        if (req.getMessageId() != null) filters.add(UnifiedLockLogSequenceCriteria.frames(req.getMessageId(), partialSerial(req)));
        if (req.getSendCommandPrefix() != null)
            filters.add(UnifiedLockLogCommandCriteria.frame("send", req.getSendCommandPrefix()));
        if (req.getReplyCommandPrefix() != null) filters.add(any(
                UnifiedLockLogCommandCriteria.frame("reply", req.getReplyCommandPrefix()),
                UnifiedLockLogCommandCriteria.frame("reply_b2", req.getReplyCommandPrefix())));
        if (prefix != null) {
            List<Criteria> sides = new ArrayList<>();
            if (!"REPLY".equals(req.getMatchSide())) sides.add(UnifiedLockLogCommandCriteria.frame("send", prefix));
            if (!"SEND".equals(req.getMatchSide())) {
                sides.add(UnifiedLockLogCommandCriteria.frame("reply", prefix));
                sides.add(UnifiedLockLogCommandCriteria.frame("reply_b2", prefix));
            }
            filters.add(any(sides.toArray(Criteria[]::new)));
        }
        return filters.isEmpty() ? new Criteria() : all(filters.toArray(Criteria[]::new));
    }

    private Criteria legacyCommandCriteria(UnifiedLockLogPageReqVO req, String prefix) {
        List<Criteria> filters = new ArrayList<>();
        if (req.getMessageId() != null) filters.add(UnifiedLockLogSequenceCriteria.legacy(req.getMessageId(), partialSerial(req)));
        for (String code : new String[]{req.getSendCommandPrefix(), req.getReplyCommandPrefix(), prefix}) {
            if (code != null) filters.add(UnifiedLockLogCommandCriteria.legacy(code));
        }
        return filters.isEmpty() ? new Criteria() : all(filters.toArray(Criteria[]::new));
    }

    private Criteria hitSide(UnifiedLockLogPageReqVO req, String prefix) {
        List<Criteria> choices = new ArrayList<>();
        for (String side : List.of("send", "reply", "reply_b2")) {
            if (("SEND".equals(req.getMatchSide()) && !"send".equals(side))
                    || ("REPLY".equals(req.getMatchSide()) && "send".equals(side))) continue;
            Criteria hit = prefix == null ? Criteria.where(side).exists(true) : Criteria.where(side + ".prefixes").is(prefix);
            choices.add(hasRange(req) ? all(hit, timeRange(side + ".observed_at", req.getCreateTime())) : hit);
        }
        return any(choices.toArray(Criteria[]::new));
    }

    private Criteria replyPresence(boolean present) {
        Criteria regular = Criteria.where("reply").exists(present);
        Criteria config = Criteria.where("reply_b2").exists(present);
        return present ? any(regular, config) : all(regular, config);
    }

    private Criteria legacyCriteria(UnifiedLockLogPageReqVO req, boolean broadcast) {
        return legacyCriteria(req, broadcast, true);
    }

    private Criteria legacyCriteria(UnifiedLockLogPageReqVO req, boolean broadcast, boolean includeDate) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("log_kind").exists(false));
        filters.add(Criteria.where("log_kind").is(null));
        filters.add(broadcast ? Criteria.where("cmd").regex(LEGACY_BROADCAST) : Criteria.where("cmd").not().regex(LEGACY_BROADCAST));
        if (includeDate && hasRange(req)) filters.add(any(timeRange("create_time", req.getCreateTime()),
                timeRange("createTime", req.getCreateTime())));
        for (String name : List.of("platform_source", "platformSource", "log_scene", "logScene")) {
            filters.add(Criteria.where(name).nin(FACTORY_SOURCES));
        }
        if (req.getSourceClient() != null) {
            Collection<String> sources = switch (req.getSourceClient()) {
                case "B" -> B_SOURCES;
                case "C" -> C_SOURCES;
                case "PC" -> PC_SOURCES;
                default -> null;
            };
            if (sources == null) {
                List<String> known = new ArrayList<>(B_SOURCES);
                known.addAll(C_SOURCES);
                known.addAll(PC_SOURCES);
                for (String field : List.of("platform_source", "platformSource", "log_scene", "logScene"))
                    filters.add(Criteria.where(field).nin(known));
            } else {
                filters.add(platform(sources));
            }
        }
        if (req.getTransport() != null) filters.add(platform("GATEWAY".equals(req.getTransport()) ? GATEWAY_SOURCES : BLE_SOURCES));
        if (broadcast) addBroadcastFilters(filters, req, true);
        return all(filters.toArray(Criteria[]::new));
    }

    private PageResult<UnifiedLockLogRespVO> exchangePage(UnifiedLockLogPageReqVO req, String prefix,
                                                          List<ExchangeBranch> branches, int exportLimit) {
        long total = 0;
        QueryDeadline countDeadline = new QueryDeadline(countMaxTimeMs);
        List<ExchangeBranch> matched = new ArrayList<>();
        for (ExchangeBranch branch : branches) {
            long count = countBranch(req, prefix, branch, total, exportLimit, countDeadline);
            if (count > 0) matched.add(branch);
            total += count;
            if (exportLimit > 0 && total > exportLimit) return new PageResult<>(List.of(), total);
        }

        boolean paginated = !PageParam.PAGE_SIZE_NONE.equals(req.getPageSize());
        long offset = paginated ? (req.getPageNo() - 1L) * req.getPageSize() : 0;
        if (offset >= total) return new PageResult<>(List.of(), total);

        int size = paginated ? req.getPageSize() : (exportLimit > 0 ? exportLimit : Integer.MAX_VALUE);
        QueryDeadline readDeadline = new QueryDeadline(queryMaxTimeMs);
        if (matched.size() == 1 && !matched.get(0).wireCheck()) {
            Query query = exchangeReadQuery(matched.get(0), readDeadline).skip(offset).limit(size);
            return new PageResult<>(mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                    .stream().map(this::toView).toList(), total);
        }
        return new PageResult<>(mergeExchangePage(req, prefix, matched, offset, size, readDeadline), total);
    }

    private long countBranch(UnifiedLockLogPageReqVO req, String prefix, ExchangeBranch branch,
                              long previous, int exportLimit, QueryDeadline deadline) {
        if (branch.wireCheck()) return countCompatible(req, prefix, branch, previous, exportLimit, deadline);
        Query query = Query.query(branch.criteria()).maxTimeMsec(deadline.remainingMillis());
        if (exportLimit > 0) query.limit((int) (exportLimit - previous + 1));
        return mongoTemplate.count(query, COLLECTION_NAME);
    }

    private Query exchangeReadQuery(ExchangeBranch branch, QueryDeadline deadline) {
        Query query = Query.query(branch.criteria()).with(PAGE_SORT).maxTimeMsec(deadline.remainingMillis());
        if (branch.projectUnifiedFields()) UNIFIED_EXCHANGE_FIELDS.forEach(query.fields()::include);
        return query;
    }

    private long countCompatible(UnifiedLockLogPageReqVO req, String prefix, ExchangeBranch branch, long direct,
                                  int exportLimit, QueryDeadline deadline) {
        long count = 0;
        Query query = Query.query(branch.criteria()).maxTimeMsec(deadline.remainingMillis()).cursorBatchSize(256);
        if (branch.projectUnifiedFields()) UNIFIED_EXCHANGE_FIELDS.forEach(query.fields()::include);
        try (var docs = mongoTemplate.stream(query, Document.class, COLLECTION_NAME)) {
            while (docs.hasNext()) {
                deadline.remainingMillis();
                for (UnifiedLockLogRespVO group : historicalGroups(docs.next(), false)) {
                    if (matchesGroup(group, req, prefix)) count++;
                    if (exportLimit > 0 && direct + count > exportLimit) return count;
                }
            }
        }
        return count;
    }

    private List<UnifiedLockLogRespVO> mergeExchangePage(UnifiedLockLogPageReqVO req, String prefix,
                                                         List<ExchangeBranch> branches, long offset, int size,
                                                         QueryDeadline deadline) {
        return mergeExchangePage(req, prefix, branches, offset, size, true, deadline);
    }

    private List<UnifiedLockLogRespVO> mergeExchangePage(UnifiedLockLogPageReqVO req, String prefix,
                                                         List<ExchangeBranch> branches, long offset, int size,
                                                         boolean useFloor, QueryDeadline deadline) {
        PriorityQueue<ExchangeHead> heads = new PriorityQueue<>((left, right) -> comparePageKeys(right.doc(), left.doc()));
        List<CloseableIterator<Document>> cursors = new ArrayList<>();
        List<UnifiedLockLogRespVO> rows = new ArrayList<>();
        Date floor = useFloor ? exchangePageFloor(branches, offset + size, deadline) : null;
        try {
            for (ExchangeBranch branch : branches) {
                Query query = exchangeReadQuery(branch, deadline).cursorBatchSize(Math.min(size, 128));
                if (floor != null) query.addCriteria(Criteria.where("create_time").gte(floor));
                long maximum = offset + size;
                if (!branch.wireCheck() && maximum <= Integer.MAX_VALUE) query.limit((int) maximum);
                CloseableIterator<Document> docs = mongoTemplate.stream(query, Document.class, COLLECTION_NAME);
                cursors.add(docs);
                if (docs.hasNext()) heads.add(new ExchangeHead(branch, docs, docs.next()));
            }

            long seen = 0;
            while (!heads.isEmpty() && rows.size() < size) {
                deadline.remainingMillis();
                ExchangeHead head = heads.remove();
                if (head.branch().wireCheck()) {
                    List<UnifiedLockLogRespVO> candidates = historicalGroups(head.doc(), false);
                    List<UnifiedLockLogRespVO> rendered = null;
                    for (int index = 0; index < candidates.size() && rows.size() < size; index++) {
                        if (matchesGroup(candidates.get(index), req, prefix) && seen++ >= offset) {
                            if (rendered == null) rendered = historicalGroups(head.doc(), true);
                            rows.add(rendered.get(index));
                        }
                    }
                } else if (seen++ >= offset) {
                    rows.add(toView(head.doc()));
                }
                if (rows.size() < size && head.docs().hasNext()) {
                    heads.add(new ExchangeHead(head.branch(), head.docs(), head.docs().next()));
                }
            }
        } finally {
            cursors.forEach(CloseableIterator::close);
        }
        // Replies/deletions may change a filter between probe and read. Retry once
        // without the bound when the candidates no longer fill the requested window.
        if (floor != null && rows.size() < size)
            return mergeExchangePage(req, prefix, branches, offset, size, false, deadline);
        return rows;
    }

    /**
     * If the first disjoint branch already supplies K groups, the global top K
     * cannot contain a record older than its Kth key. Probe only sort keys, cap
     * memory, and push that inclusive date bound into every remaining branch.
     * Equal-time IDs are retained so BSON ID types and split groups remain correct.
     */
    private Date exchangePageFloor(List<ExchangeBranch> branches, long needed, QueryDeadline deadline) {
        if (branches.isEmpty() || needed < 1 || needed > 2000) return null;
        ExchangeBranch first = branches.get(0);
        if (first.wireCheck() || !first.projectUnifiedFields()) return null;
        Query probe = Query.query(first.criteria()).with(PAGE_SORT).limit((int) needed).maxTimeMsec(deadline.remainingMillis());
        probe.fields().include("_id").include("create_time");
        List<Document> keys = mongoTemplate.find(probe, Document.class, COLLECTION_NAME);
        if (keys.size() < needed) return null;
        Object value = keys.get(keys.size() - 1).get("create_time");
        return value instanceof Date date ? date : null;
    }

    private int comparePageKeys(Document left, Document right) {
        int byTime = BroadcastLockLogReader.compareValue(left.get("create_time"), right.get("create_time"));
        return byTime == 0 ? BroadcastLockLogReader.compareValue(left.get("_id"), right.get("_id")) : byTime;
    }

    private record ExchangeBranch(Criteria criteria, boolean wireCheck, boolean projectUnifiedFields) { }

    private record ExchangeHead(ExchangeBranch branch, CloseableIterator<Document> docs, Document doc) { }

    /** One budget per operation, including Java decoding and all compatibility cursors/retries. */
    private static final class QueryDeadline {
        private final long started = System.nanoTime();
        private final long duration;

        private QueryDeadline(long millis) {
            duration = TimeUnit.MILLISECONDS.toNanos(Math.max(1, millis));
        }

        private long remainingMillis() {
            long remaining = duration - (System.nanoTime() - started);
            if (remaining <= 0) throw new QueryTimeoutException("门锁日志查询超时，请缩小时间范围或增加房间/MAC条件后重试");
            return Math.max(1, TimeUnit.NANOSECONDS.toMillis(remaining));
        }
    }

    private List<UnifiedLockLogRespVO> historicalGroups(Document doc, boolean includeLabels) {
        UnifiedLockLogRespVO group = toView(doc, includeLabels);
        if (group.getSend() == null || group.getReply() == null) return List.of(group);
        List<UnifiedLockLogRespVO.Frame> replies = new ArrayList<>();
        replies.add(group.getReply());
        if (group.getAdditionalReplies() != null) replies.addAll(group.getAdditionalReplies());
        group.setReply(null);
        group.setAdditionalReplies(null);
        List<UnifiedLockLogRespVO> groups = new ArrayList<>();
        groups.add(group);
        for (UnifiedLockLogRespVO.Frame reply : replies) {
            if (verifiedReply(group, reply)) {
                if (group.getReply() == null) group.setReply(reply);
                else group.setAdditionalReplies(List.of(reply));
            } else {
                UnifiedLockLogRespVO solo = new UnifiedLockLogRespVO();
                solo.setId(group.getId());
                solo.setStoreId(group.getStoreId());
                solo.setDeviceMac(group.getDeviceMac());
                solo.setRoom(group.getRoom());
                solo.setSourceClient(group.getSourceClient());
                solo.setTransport(group.getTransport());
                solo.setLogKind("EXCHANGE");
                solo.setObservedAt(reply.getObservedAt());
                solo.setReply(reply);
                setPairStatus(solo);
                groups.add(solo);
            }
        }
        setPairStatus(group);
        return groups;
    }

    private boolean verifiedReply(UnifiedLockLogRespVO group, UnifiedLockLogRespVO.Frame reply) {
        UnifiedLockLogRespVO.Frame send = group.getSend();
        if (send.getMessageId() == null || !send.getMessageId().equals(reply.getMessageId())) return false;
        String raw = reply.getRawHex();
        if ("B0".equals(reply.getCmd())) return raw != null && raw.length() >= 38 && raw.substring(2, 4).equalsIgnoreCase(send.getCmd())
                && raw.substring(26, 38).equalsIgnoreCase(group.getDeviceMac());
        if ("B2".equals(reply.getCmd())) return UnifiedLockLogProtocol.matchesConfigurationReply(send.getRawHex(), raw);
        return "B4".equals(reply.getCmd()) && "GATEWAY".equals(group.getTransport());
    }

    private boolean matchesGroup(UnifiedLockLogRespVO row, UnifiedLockLogPageReqVO req, String prefix) {
        if (req.getPairStatus() != null && !req.getPairStatus().equals(row.getPairStatus())) return false;
        UnifiedLockLogRespVO.Frame send = row.getSend();
        List<UnifiedLockLogRespVO.Frame> replies = new ArrayList<>();
        if (row.getReply() != null) replies.add(row.getReply());
        if (row.getAdditionalReplies() != null) replies.addAll(row.getAdditionalReplies());
        if (req.getSendCommandPrefix() != null && !matchesCode(send, req.getSendCommandPrefix())) return false;
        if (req.getReplyCommandPrefix() != null && replies.stream().noneMatch(r -> matchesCode(r, req.getReplyCommandPrefix()))) return false;
        String serial = req.getMessageId();
        if (serial != null && !serialMatches(send, req)
                && replies.stream().noneMatch(reply -> serialMatches(reply, req))) return false;
        return (!"REPLY".equals(req.getMatchSide()) && frameHit(send, req, prefix))
                || (!"SEND".equals(req.getMatchSide()) && replies.stream().anyMatch(r -> frameHit(r, req, prefix)));
    }

    private boolean partialSerial(UnifiedLockLogPageReqVO req) {
        return Boolean.TRUE.equals(req.getFuzzy()) && req.getMessageId().length() < 6;
    }

    private Criteria serialCriteria(String field, UnifiedLockLogPageReqVO req) {
        String serial = req.getMessageId();
        return partialSerial(req) ? Criteria.where(field).regex(Pattern.quote(serial))
                : Criteria.where(field).is(serial);
    }

    private boolean serialMatches(UnifiedLockLogRespVO.Frame frame, UnifiedLockLogPageReqVO req) {
        if (frame == null || frame.getMessageId() == null) return false;
        return partialSerial(req) ? frame.getMessageId().contains(req.getMessageId())
                : frame.getMessageId().equals(req.getMessageId());
    }

    private boolean matchesCode(UnifiedLockLogRespVO.Frame frame, String prefix) {
        return frame != null && frame.getCommandCode() != null && frame.getCommandCode().startsWith(prefix);
    }

    private boolean frameHit(UnifiedLockLogRespVO.Frame frame, UnifiedLockLogPageReqVO req, String prefix) {
        if (frame == null || (prefix != null && !matchesCode(frame, prefix))) return false;
        if (!hasRange(req)) return true;
        LocalDateTime at = frame.getObservedAt();
        LocalDateTime[] range = req.getCreateTime();
        return at != null && (range[0] == null || !at.isBefore(range[0]))
                && (range.length < 2 || range[1] == null || at.isBefore(range[1].plusSeconds(1)));
    }

    private void addBroadcastFilters(List<Criteria> filters, UnifiedLockLogPageReqVO req, boolean old) {
        if (hasText(req.getFirmware())) filters.add(versionMatch("firmware", req.getFirmware(), req));
        if (hasText(req.getHardware())) filters.add(versionMatch("hardware", req.getHardware(), req));
        if (req.getPowerMin() != null || req.getPowerMax() != null) {
            if (old) {
                int min = req.getPowerMin() == null ? 0 : req.getPowerMin();
                int max = req.getPowerMax() == null ? 100 : req.getPowerMax();
                List<Object> values = new ArrayList<>();
                for (int power = min; power <= max; power++) {
                    values.add(power);
                    values.add(String.valueOf(power));
                    values.add(power + "%");
                }
                filters.add(Criteria.where("power").in(values));
            } else {
                filters.add(numberRange("power", req.getPowerMin(), req.getPowerMax()));
            }
        }
        if (req.getRssiMin() != null || req.getRssiMax() != null) {
            filters.add(numberRange("rssi", req.getRssiMin(), req.getRssiMax()));
        }
    }

    private Criteria versionMatch(String field, String input, UnifiedLockLogPageReqVO req) {
        String version = input.trim();
        return Boolean.TRUE.equals(req.getFuzzy()) ? textMatch(field, version, req)
                : Criteria.where(field).is(version.toUpperCase(Locale.ROOT));
    }

    private Criteria textMatch(String field, String text, UnifiedLockLogPageReqVO req) {
        String start = Boolean.TRUE.equals(req.getFuzzy()) ? "" : "^";
        return Criteria.where(field).regex(start + Pattern.quote(text), "i");
    }

    private Criteria numberRange(String field, Integer min, Integer max) {
        Criteria result = Criteria.where(field);
        if (min != null) result.gte(min);
        if (max != null) result.lte(max);
        return result;
    }

    private Criteria timeRange(String field, LocalDateTime[] range) {
        Criteria criteria = Criteria.where(field);
        if (range[0] != null) criteria.gte(Date.from(range[0].atZone(CHINA).toInstant()));
        if (range.length > 1 && range[1] != null) criteria.lt(Date.from(range[1].plusSeconds(1).atZone(CHINA).toInstant()));
        return criteria;
    }

    private Criteria platform(Collection<String> values) {
        return any(Criteria.where("platform_source").in(values), Criteria.where("platformSource").in(values),
                Criteria.where("log_scene").in(values), Criteria.where("logScene").in(values));
    }

    private Criteria all(Criteria... criteria) {
        return criteria.length == 1 ? criteria[0] : new Criteria().andOperator(criteria);
    }

    private Criteria any(Criteria... criteria) {
        return criteria.length == 1 ? criteria[0] : new Criteria().orOperator(criteria);
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private UnifiedLockLogRespVO toView(Document doc) {
        return toView(doc, true);
    }

    private UnifiedLockLogRespVO toView(Document doc, boolean includeLabels) {
        UnifiedLockLogRespVO row = new UnifiedLockLogRespVO();
        row.setId(Objects.toString(doc.get("_id"), ""));
        row.setStoreId(legacy.toLong(first(doc, "store_id", "storeId")));
        row.setRoom(Objects.toString(doc.get("room"), null));
        row.setDeviceMac(Objects.toString(first(doc, "deviceMac", "device_mac"), null));
        row.setObservedAt(legacy.toLocalDateTime(first(doc, "create_time", "createTime")));
        String kind = doc.getString("log_kind");
        if (kind == null) {
            fillLegacy(row, legacy.toLogDO(doc), includeLabels);
            return row;
        }
        row.setLogKind(kind);
        row.setSourceClient(doc.getString("source_client"));
        row.setTransport(doc.getString("transport"));
        row.setFirmware(doc.getString("firmware"));
        row.setHardware(doc.getString("hardware"));
        row.setProtocol(doc.getString("protocol"));
        row.setPower(doc.getInteger("power"));
        row.setRssi(doc.getInteger("rssi"));
        row.setScanSessionId(doc.getString("scan_session_id"));
        row.setEntrypoint(doc.getString("entrypoint"));
        row.setRawHex(doc.getString("raw_hex"));
        row.setExchangeId(doc.getString("exchange_id"));
        row.setSend(frame(doc.get("send", Document.class), includeLabels));
        UnifiedLockLogRespVO.Frame reply = frame(doc.get("reply", Document.class), includeLabels);
        UnifiedLockLogRespVO.Frame configReply = frame(doc.get("reply_b2", Document.class), includeLabels);
        if (includeLabels) fillPairedReplyName(row, reply);
        row.setReply(reply == null ? configReply : reply);
        if (reply != null && configReply != null) row.setAdditionalReplies(List.of(configReply));
        setPairStatus(row);
        return row;
    }

    private UnifiedLockLogRespVO.Frame frame(Document value, boolean includeLabels) {
        if (value == null) return null;
        UnifiedLockLogRespVO.Frame frame = new UnifiedLockLogRespVO.Frame();
        frame.setCmd(value.getString("cmd"));
        frame.setCommandCode(UnifiedLockLogProtocol.commandCode(value.getString("raw_hex")));
        frame.setEventId(value.getString("event_id"));
        frame.setMessageId(UnifiedLockLogProtocol.sequence(value.getString("raw_hex")));
        frame.setRawHex(value.getString("raw_hex"));
        frame.setObservedAt(legacy.toLocalDateTime(value.get("observed_at")));
        frame.setEntrypoint(value.getString("entrypoint"));
        if (includeLabels) fillProtocolLabels(frame, LogDO.builder().cmd(frame.getCmd()).contentStr(frame.getRawHex())
                .type(frame.getCmd() != null && frame.getCmd().startsWith("A") ? 1 : 2).build());
        return frame;
    }

    private void fillLegacy(UnifiedLockLogRespVO row, LogDO log, boolean includeLabels) {
        String platform = Objects.toString(log.getPlatformSource(), "");
        row.setSourceClient(B_SOURCES.contains(platform) ? "B" : C_SOURCES.contains(platform) ? "C"
                : PC_SOURCES.contains(platform) ? "PC" : "UNKNOWN");
        row.setTransport(GATEWAY_SOURCES.contains(platform) ? "GATEWAY" : BLE_SOURCES.contains(platform) ? "BLE" : null);
        if (LEGACY_BROADCAST.matcher(Objects.toString(log.getCmd(), "")).matches()) {
            row.setLogKind("BROADCAST");
            row.setHardware(log.getHardware());
            row.setFirmware(log.getFirmware());
            row.setProtocol(log.getProtocol());
            row.setRawHex(LockLogProtocolDecoder.extractRawHex(log));
            String power = Objects.toString(log.getPower(), "").replace("%", "").trim();
            if (power.matches("\\d{1,3}") && Integer.parseInt(power) <= 100) row.setPower(Integer.valueOf(power));
            return;
        }
        row.setLogKind("EXCHANGE");
        UnifiedLockLogRespVO.Frame frame = new UnifiedLockLogRespVO.Frame();
        frame.setObservedAt(log.getCreateTime());
        frame.setRawHex(LockLogProtocolDecoder.extractRawHex(log));
        String header = Objects.toString(log.getCmd(), "").trim().toUpperCase(Locale.ROOT).replaceFirst("^0X", "");
        String wire = frame.getRawHex();
        String code = UnifiedLockLogProtocol.commandCode(wire);
        // The legacy content field can contain just the data bytes. Only a matching packet
        // header or a complete identifiable reply may supply an authoritative sequence/code.
        String storedCmd = header.substring(0, Math.min(header.length(), 2));
        boolean packet = code != null && ((storedCmd.length() == 2 && code.startsWith(storedCmd))
                || UnifiedLockLogProtocol.isCompleteReply(wire));
        String cmd = packet ? wire.substring(0, 2) : storedCmd;
        frame.setCmd(cmd);
        frame.setCommandCode(packet && code.length() > 2 ? code : legacyCode(cmd, header, log));
        String id = packet ? UnifiedLockLogProtocol.sequence(wire) : null;
        if (!packet && java.util.Set.of("A0", "A1", "A2", "A4", "B0", "B4").contains(cmd)) {
            String stored = Objects.toString(log.getMessageId(), "").trim().toUpperCase(Locale.ROOT);
            if (stored.matches("[0-9A-F]{6}")) id = stored;
        }
        frame.setMessageId(id);
        if (includeLabels) fillProtocolLabels(frame, log);
        if (cmd.startsWith("A") || (!cmd.startsWith("B") && Integer.valueOf(1).equals(log.getType()))) {
            row.setSend(frame);
        } else {
            row.setReply(frame);
        }
        setPairStatus(row);
    }

    private String legacyCode(String cmd, String header, LogDO log) {
        if (header.startsWith(cmd) && header.matches("[AB][0-9A-F]{3}")) return header;
        String mode = switch (cmd) {
            case "A1", "A2", "A4", "B1", "B2" -> log.getFunctionMode();
            case "B0" -> log.getSendCmd();
            default -> null;
        };
        String hex = Objects.toString(mode, "").trim().toUpperCase(Locale.ROOT).replaceFirst("^0X", "");
        return hex.matches("[0-9A-F]{2}") ? cmd + hex : cmd;
    }

    private void fillProtocolLabels(UnifiedLockLogRespVO.Frame frame, LogDO log) {
        String code = Objects.toString(frame.getCommandCode(), frame.getCmd());
        frame.setCommandName(LockLogProtocolDecoder.displayCommandName(code, frame.getRawHex(), log));
        var result = LockLogProtocolDecoder.decode(log);
        frame.setResultCode(result.getExecuteResultCode());
        frame.setResultName(result.getExecuteResultName());
    }

    private void fillPairedReplyName(UnifiedLockLogRespVO group, UnifiedLockLogRespVO.Frame reply) {
        UnifiedLockLogRespVO.Frame send = group.getSend();
        if (send == null || reply == null || send.getCommandName() == null) return;
        if (("B0".equals(reply.getCmd()) || "B4".equals(reply.getCmd())) && verifiedReply(group, reply)) {
            reply.setCommandName(send.getCommandName() + "执行回包");
        }
    }

    private void setPairStatus(UnifiedLockLogRespVO row) {
        if ("EXCHANGE".equals(row.getLogKind())) {
            row.setPairStatus(row.getSend() == null ? "UNMATCHED_REPLY" : row.getReply() == null ? "NO_REPLY" : "PAIRED");
        }
    }

    private Object first(Document doc, String... names) {
        return Arrays.stream(names).map(doc::get).filter(Objects::nonNull).findFirst().orElse(null);
    }
}
