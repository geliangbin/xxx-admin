package com.nexloko.lkl.module.hotel.dal.mongo.log;

import cn.hutool.core.util.IdUtil;
import com.mongodb.client.result.UpdateResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.service.log.LockLogProtocolDecoder;
import com.nexloko.lkl.module.hotel.service.liveorder.convert.LockLogViewConverter;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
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
import java.util.regex.Pattern;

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

    @Resource
    private MongoTemplate mongoTemplate;
    @Resource
    private LogMongoRepository legacy;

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

    public Document findGatewaySend(Long tenantId, Long storeId, String mac, String exchangeId, Date receivedAt) {
        if (exchangeId == null || exchangeId.isBlank()) {
            return null;
        }
        Criteria criteria = Criteria.where("tenant_id").is(tenantId).and("store_id").is(storeId)
                .and("deviceMac").is(mac).and("transport").is("GATEWAY")
                .and("deleted").ne(true).and("send").exists(true);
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
        Criteria filters = search(req, tenantId, stores, prefix);
        long total = mongoTemplate.count(Query.query(filters), COLLECTION_NAME);
        if (total == 0 || (exportLimit > 0 && total > exportLimit)) {
            return new PageResult<>(List.of(), total);
        }
        Query query = Query.query(filters).with(Sort.by(Sort.Order.desc("create_time"),
                Sort.Order.desc("_id")));
        if (!PageParam.PAGE_SIZE_NONE.equals(req.getPageSize())) {
            query.skip((long) (req.getPageNo() - 1) * req.getPageSize()).limit(req.getPageSize());
        } else if (exportLimit > 0) {
            query.limit(exportLimit);
        }
        List<UnifiedLockLogRespVO> rows = mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                .stream().map(this::toView).toList();
        return new PageResult<>(rows, total);
    }

    private Criteria search(UnifiedLockLogPageReqVO req, Long tenant, Collection<Long> stores, String prefix) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("deleted").ne(true));
        filters.add(any(Criteria.where("tenant_id").is(tenant), Criteria.where("tenantId").is(tenant),
                // IDs in h_store are globally unique. Pre-migration documents may have no tenant field.
                all(Criteria.where("tenant_id").is(null), Criteria.where("tenantId").is(null))));
        filters.add(any(Criteria.where("store_id").in(stores), Criteria.where("storeId").in(stores)));
        if (hasText(req.getRoom())) {
            String room = req.getRoom().trim();
            filters.add(Boolean.TRUE.equals(req.getRoomExact()) ? Criteria.where("room").is(room)
                    : Criteria.where("room").regex("^" + Pattern.quote(room), "i"));
        }
        if (hasText(req.getDeviceMac())) {
            String mac = req.getDeviceMac().replaceAll("[:\\s-]", "").toUpperCase(Locale.ROOT);
            if (mac.matches("[0-9A-F]{1,12}")) {
                String legacyMac = String.join("[: -]?", mac.split(""));
                String endpoint = mac.length() == 12 ? "$" : "";
                Criteria currentMac = mac.length() == 12 ? Criteria.where("deviceMac").is(mac)
                        : Criteria.where("deviceMac").regex("^" + mac);
                filters.add(any(currentMac,
                        all(Criteria.where("log_kind").exists(false),
                                any(Criteria.where("deviceMac").regex("^" + legacyMac + endpoint, "i"),
                                        Criteria.where("device_mac").regex("^" + legacyMac + endpoint, "i")))));
            } else {
                filters.add(Criteria.where("deviceMac").is(mac));
            }
        }
        filters.add(any(currentCriteria(req, prefix), legacyCriteria(req, prefix)));
        return all(filters.toArray(Criteria[]::new));
    }

    private Criteria currentCriteria(UnifiedLockLogPageReqVO req, String prefix) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("log_kind").in("BROADCAST", "EXCHANGE"));
        if (req.getLogKind() != null) filters.add(Criteria.where("log_kind").is(req.getLogKind()));
        if (req.getSourceClient() != null) filters.add(Criteria.where("source_client").is(req.getSourceClient()));
        if (req.getTransport() != null) filters.add(Criteria.where("transport").is(req.getTransport()));
        boolean exchange = !"BROADCAST".equals(req.getLogKind());
        LocalDateTime[] range = req.getCreateTime();
        boolean hasRange = range != null && range.length > 0 && Arrays.stream(range).anyMatch(Objects::nonNull);
        if (exchange) {
            if ("SEND".equals(req.getMatchSide())) filters.add(Criteria.where("send").exists(true));
            if ("REPLY".equals(req.getMatchSide())) filters.add(replyPresence(true));
            switch (Objects.toString(req.getPairStatus(), "")) {
                case "PAIRED" -> filters.add(all(Criteria.where("send").exists(true), replyPresence(true)));
                case "NO_REPLY" -> filters.add(all(Criteria.where("send").exists(true), replyPresence(false)));
                case "UNMATCHED_REPLY" -> filters.add(all(Criteria.where("send").exists(false), replyPresence(true)));
                default -> { }
            }
            if (prefix != null || (hasRange && "EXCHANGE".equals(req.getLogKind()))) {
                Criteria send = frameCriteria("send", prefix, range, hasRange);
                Criteria reply = any(frameCriteria("reply", prefix, range, hasRange),
                        frameCriteria("reply_b2", prefix, range, hasRange));
                filters.add("SEND".equals(req.getMatchSide()) ? send
                        : "REPLY".equals(req.getMatchSide()) ? reply : any(send, reply));
            } else if (hasRange) {
                filters.add(timeRange("create_time", range));
            }
        } else if (hasRange) {
            filters.add(timeRange("create_time", range));
        }
        if (!"EXCHANGE".equals(req.getLogKind())) {
            addBroadcastFilters(filters, req, false);
        }
        return all(filters.toArray(Criteria[]::new));
    }

    private Criteria replyPresence(boolean present) {
        Criteria regular = Criteria.where("reply").exists(present);
        Criteria config = Criteria.where("reply_b2").exists(present);
        return present ? any(regular, config) : all(regular, config);
    }

    private Criteria frameCriteria(String side, String prefix, LocalDateTime[] range, boolean hasRange) {
        if (prefix == null) {
            return timeRange(side + ".observed_at", range);
        }
        Criteria prefixCriteria = Criteria.where(side + ".prefixes").is(prefix);
        return hasRange ? all(prefixCriteria, timeRange(side + ".observed_at", range)) : prefixCriteria;
    }

    private Criteria legacyCriteria(UnifiedLockLogPageReqVO req, String prefix) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("log_kind").exists(false));
        LocalDateTime[] range = req.getCreateTime();
        if (range != null && range.length > 0 && Arrays.stream(range).anyMatch(Objects::nonNull)) {
            filters.add(any(timeRange("create_time", range), timeRange("createTime", range)));
        }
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
                filters.add(Criteria.where("platform_source").nin(known));
                filters.add(Criteria.where("platformSource").nin(known));
                filters.add(Criteria.where("log_scene").nin(known));
                filters.add(Criteria.where("logScene").nin(known));
            } else {
                filters.add(platform(sources));
            }
        }
        if (req.getTransport() != null) {
            filters.add(platform("GATEWAY".equals(req.getTransport()) ? GATEWAY_SOURCES : BLE_SOURCES));
        }
        if ("BROADCAST".equals(req.getLogKind())) {
            filters.add(Criteria.where("cmd").regex(LEGACY_BROADCAST));
            addBroadcastFilters(filters, req, true);
        } else {
            if ("EXCHANGE".equals(req.getLogKind())) {
                filters.add(Criteria.where("cmd").not().regex(LEGACY_BROADCAST));
            }
            if ("PAIRED".equals(req.getPairStatus())) {
                filters.add(Criteria.where("log_kind").exists(true)); // Legacy correlation was not persisted.
            }
            if ("SEND".equals(req.getMatchSide()) || "NO_REPLY".equals(req.getPairStatus())) {
                filters.add(Criteria.where("type").is(1));
                filters.add(Criteria.where("cmd").not().regex(LEGACY_BROADCAST));
            }
            if ("REPLY".equals(req.getMatchSide()) || "UNMATCHED_REPLY".equals(req.getPairStatus())) {
                filters.add(Criteria.where("type").is(2));
                filters.add(Criteria.where("cmd").not().regex(LEGACY_BROADCAST));
            }
            if (prefix != null) {
                String family = prefix.substring(0, Math.min(2, prefix.length()));
                List<Criteria> hits = new ArrayList<>();
                hits.add(Criteria.where("cmd").regex("^" + prefix, "i"));
                if (prefix.length() > 2) {
                    String subcode = prefix.substring(2);
                    if ("B0".equals(family)) {
                        String echoed = "^(?:0x)?" + subcode;
                        hits.add(all(Criteria.where("cmd").is(family),
                                any(Criteria.where("sendCmd").regex(echoed, "i"), Criteria.where("send_cmd").regex(echoed, "i"),
                                        Criteria.where("contentStr").regex("^B0" + subcode, "i"))));
                    }
                    hits.add(all(Criteria.where("cmd").is(family),
                            any(Criteria.where("functionMode").regex("^(?:0x)?" + subcode, "i"),
                                    Criteria.where("function_mode").regex("^(?:0x)?" + subcode, "i"))));
                }
                filters.add(any(hits.toArray(Criteria[]::new)));
            }
        }
        return all(filters.toArray(Criteria[]::new));
    }

    private void addBroadcastFilters(List<Criteria> filters, UnifiedLockLogPageReqVO req, boolean old) {
        if (hasText(req.getFirmware())) filters.add(Criteria.where("firmware").is(req.getFirmware().trim().toUpperCase(Locale.ROOT)));
        if (hasText(req.getHardware())) filters.add(Criteria.where("hardware").is(req.getHardware().trim().toUpperCase(Locale.ROOT)));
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
        return new Criteria().andOperator(criteria);
    }

    private Criteria any(Criteria... criteria) {
        return new Criteria().orOperator(criteria);
    }

    private boolean hasText(String text) {
        return text != null && !text.isBlank();
    }

    private UnifiedLockLogRespVO toView(Document doc) {
        UnifiedLockLogRespVO row = new UnifiedLockLogRespVO();
        row.setId(Objects.toString(doc.get("_id"), ""));
        row.setStoreId(legacy.toLong(first(doc, "store_id", "storeId")));
        row.setRoom(Objects.toString(doc.get("room"), null));
        row.setDeviceMac(Objects.toString(first(doc, "deviceMac", "device_mac"), null));
        row.setObservedAt(legacy.toLocalDateTime(first(doc, "create_time", "createTime")));
        String kind = doc.getString("log_kind");
        if (kind == null) {
            fillLegacy(row, legacy.toLogDO(doc));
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
        row.setSend(frame(doc.get("send", Document.class)));
        UnifiedLockLogRespVO.Frame reply = frame(doc.get("reply", Document.class));
        UnifiedLockLogRespVO.Frame configReply = frame(doc.get("reply_b2", Document.class));
        row.setReply(reply == null ? configReply : reply);
        if (reply != null && configReply != null) row.setAdditionalReplies(List.of(configReply));
        setPairStatus(row);
        return row;
    }

    private UnifiedLockLogRespVO.Frame frame(Document value) {
        if (value == null) return null;
        UnifiedLockLogRespVO.Frame frame = new UnifiedLockLogRespVO.Frame();
        frame.setCmd(value.getString("cmd"));
        frame.setCommandCode(value.getString("command_code"));
        frame.setEventId(value.getString("event_id"));
        frame.setMessageId(value.getString("message_id"));
        frame.setRawHex(value.getString("raw_hex"));
        frame.setObservedAt(legacy.toLocalDateTime(value.get("observed_at")));
        frame.setEntrypoint(value.getString("entrypoint"));
        fillProtocolLabels(frame, LogDO.builder().cmd(frame.getCmd()).contentStr(frame.getRawHex())
                .type(frame.getCmd() != null && frame.getCmd().startsWith("A") ? 1 : 2).build());
        return frame;
    }

    private void fillLegacy(UnifiedLockLogRespVO row, LogDO log) {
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
        frame.setCmd(log.getCmd());
        frame.setCommandCode(log.getCmd());
        frame.setMessageId(log.getMessageId());
        frame.setObservedAt(log.getCreateTime());
        frame.setRawHex(LockLogProtocolDecoder.extractRawHex(log));
        fillProtocolLabels(frame, log);
        if (Integer.valueOf(1).equals(log.getType())) {
            row.setSend(frame);
        } else {
            row.setReply(frame);
        }
        setPairStatus(row);
    }

    private void fillProtocolLabels(UnifiedLockLogRespVO.Frame frame, LogDO log) {
        var result = LockLogViewConverter.convert(log, null, null);
        frame.setCommandName(result.getCmdName());
        frame.setResultCode(result.getExecuteResultCode());
        frame.setResultName(result.getExecuteResultName());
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
