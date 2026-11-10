package com.nexloko.lkl.module.hotel.service.iot.gatewaylog;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.security.core.service.SecurityFrameworkService;
import com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog.GatewayLogRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;



import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Set;
import java.util.HashSet;

/** Immutable time-window / server-authorized-store filtering. All API reads pass this service. */
@Slf4j
@Service
@RequiredArgsConstructor
public class GatewayLogQueryService {
    private final MongoTemplate mongoTemplate;
    private final UserStoreService userStoreService;
    private final StoreMapper storeMapper;
    private final RoomMapper roomMapper;
    private final SecurityFrameworkService securityFrameworkService;
    private final GatewayLogCaptureService gatewayLogCaptureService;
    private static final Set<String> ALLOWED = new HashSet<>(Arrays.asList(
            "gatewayMac", "deviceMac", "direction", "eventCode", "commandNo", "batchId",
            "publishStatus", "processingStatus", "parseStatus", "logKind", "matchedCommandNo",
            "sourceClient", "sourceType", "sourceChannel", "logType", "logSubType", "cmdType", "cmdSubType",
            "businessStatus", "commandAckMatched", "roomId", "operatorId", "simulation", "simulationDuplicate"));
    /** 列表仅加载实际可见的字段，禁止将完整 HEX / 解码负载从 Mongo 拉到应用再丢弃。 */
    private static final List<String> PAGE_FIELDS = Arrays.asList(
            "ingestId", "createdAt", "receivedAt", "publishedAt", "direction", "storeId", "roomId",
            "gatewayMac", "deviceMac", "eventCode", "eventName", "commandName", "logKind",
            "commandNo", "matchedCommandNo", "sourceType", "sourceChannel", "simulation", "simulationMode", "simulationDuplicate");
    private static final List<String> SAFE = Arrays.asList(
            "ingestId", "environment", "direction", "logKind", "sourceType", "sourceClient", "sourceChannel", "scopeType",
            "operatorId", "operatorName", "externalAppId", "requestId", "requestUri", "clientIp", "sourceReference",
            "businessBatchId", "businessBatchType", "businessBatchStep",
            "simulation", "simulationMode", "simulationDuplicate", "simulationIngestId", "createdAt", "receivedAt", "reportedAt", "publishedAt", "processedAt", "storeId", "roomId",
            "gatewayMac", "deviceMac", "deviceName", "topic", "eventCode", "eventName", "commandName",
            "commandNo", "matchedCommandNo", "commandAckMatched", "mqttQos", "frameIndex", "frameCount",
            "mqttIngressId", "mysqlEventId", "mysqlCommandId", "logIdHex", "logType", "logSubType",
            "cmdType", "cmdSubType", "publishStatus", "processingStatus", "businessStatus", "parseStatus",
            "correlationStatus", "relatedIngestId", "parseStatus", "frameKind",
            "identityVerified", "reconstructed");

    private List<Long> allowedStores() {
        if (SecurityFrameworkUtils.getLoginUserId() == null) {
            throw exception(com.nexloko.lkl.framework.common.exception.enums.GlobalErrorCodeConstants.UNAUTHORIZED);
        }
        List<Long> ids = userStoreService.getLoginAuthorizedStoreIds();
        return ids == null ? Collections.emptyList() : ids;
    }

    private Criteria scope(Map<String, String> params) {
        List<Long> allowed = allowedStores();
        if ("UNASSIGNED".equals(params.get("scopeType"))) {
            if (!securityFrameworkService.hasPermission("iot:gateway-log:unassigned")) {
                throw exception(HOTEL_GATEWAY_LOG_QUERY_219);
            }
            if (params.get("storeId") != null && !params.get("storeId").isBlank()) {
                throw exception(HOTEL_GATEWAY_LOG_QUERY_530);
            }
            return Criteria.where("scopeType").is("UNASSIGNED");
        }
        if (params.containsKey("scopeType") && !params.get("scopeType").isBlank()) {
            throw exception(HOTEL_GATEWAY_LOG_QUERY_531);
        }
        if (allowed.isEmpty()) return Criteria.where("_id").exists(false);
        String storeId = params.get("storeId");
        if (storeId != null && !storeId.isBlank()) {
            long id;
            try { id = Long.parseLong(storeId); }
            catch (NumberFormatException e) { throw exception(HOTEL_GATEWAY_LOG_QUERY_532); }
            if (!allowed.contains(id)) throw exception(HOTEL_GATEWAY_LOG_QUERY_220);
            return Criteria.where("storeId").is(id);
        }
        // Unknown store is always excluded, including for platform users: there is no safe ownership proof.
        return Criteria.where("storeId").in(allowed);
    }

    private Query query(Map<String, String> params, boolean cursor) {
        Instant to;
        Instant from;
        try {
            to = params.get("to") == null || params.get("to").isBlank()
                    ? Instant.now() : Instant.parse(params.get("to"));
            from = params.get("from") == null || params.get("from").isBlank()
                    ? to.minus(Duration.ofHours(24)) : Instant.parse(params.get("from"));
        } catch (RuntimeException error) { throw exception(HOTEL_GATEWAY_LOG_QUERY_533); }
        if (to.isBefore(from)) {
            throw exception(HOTEL_GATEWAY_LOG_QUERY_534);
        }
        if (Duration.between(from, to).compareTo(Duration.ofDays(30)) > 0) {
            throw exception(HOTEL_GATEWAY_LOG_QUERY_535);
        }
        List<Criteria> conditions = new ArrayList<>();
        conditions.add(scope(params));
        conditions.add(Criteria.where("environment").is(gatewayLogCaptureService.environmentName()));
        conditions.add(Criteria.where("createdAt").gte(Date.from(from)).lte(Date.from(to)));
        for (String key : ALLOWED) {
            String value = params.get(key);
            if (value != null && !value.isBlank()) {
                if ((key.equals("gatewayMac") || key.equals("deviceMac"))
                        && !value.matches("(?i)[0-9a-f]{2,12}")) throw exception(HOTEL_GATEWAY_LOG_QUERY_536);
                if (key.equals("gatewayMac") || key.equals("deviceMac")) {
                    conditions.add(Criteria.where(key).regex("^" + value.toUpperCase()));
                } else if (key.equals("commandAckMatched") || key.equals("simulation") || key.equals("simulationDuplicate")) {
                    if (!value.equals("true") && !value.equals("false")) throw exception(HOTEL_GATEWAY_LOG_QUERY_537, key);
                    conditions.add(Criteria.where(key).is(Boolean.parseBoolean(value)));
                } else if (key.equals("roomId") || key.equals("operatorId")) {
                    try { conditions.add(Criteria.where(key).is(Long.parseLong(value))); }
                    catch (NumberFormatException invalid) { throw exception(HOTEL_GATEWAY_LOG_QUERY_538, key); }
                } else {
                    if (value.length() > 128) throw exception(HOTEL_GATEWAY_LOG_QUERY_539);
                    conditions.add(Criteria.where(key).is(value));
                }
            }
        }
        if (cursor && params.get("cursor") != null && !params.get("cursor").isBlank()) {
            try {
                String decoded = new String(Base64.getUrlDecoder().decode(params.get("cursor")), StandardCharsets.UTF_8);
                String[] parts = decoded.split("\\|", -1);
                if (parts.length != 2 || !ObjectId.isValid(parts[1])) throw new IllegalArgumentException();
                Date cut = new Date(Long.parseLong(parts[0]));
                conditions.add(new Criteria().orOperator(
                        Criteria.where("createdAt").lt(cut),
                        new Criteria().andOperator(Criteria.where("createdAt").is(cut),
                                Criteria.where("_id").lt(new ObjectId(parts[1])))));
            } catch (RuntimeException ex) { throw exception(HOTEL_GATEWAY_LOG_QUERY_540); }
        }
        return Query.query(new Criteria().andOperator(conditions.toArray(new Criteria[0])));
    }

    /**
     * 只查当前页实际涉及的门店（最多100个），避免对Mongo审计日志做N+1 MySQL查询。
     * 分页/详情的数据已通过scope或authorized做过授权校验；此处只负责显示名称。
     * 门店已被删除或找不到名称时不泄露ID作为门店名称。
     */
    /** 门店房间下拉专用接口：先校验门店授权，再以 MySQL 投影只取房间标识及房号。 */
    public List<Map<String, Object>> roomOptions(Long storeId) {
        if (storeId == null || storeId <= 0) throw exception(HOTEL_GATEWAY_LOG_QUERY_541);
        if (!allowedStores().contains(storeId)) {
            throw exception(HOTEL_GATEWAY_LOG_QUERY_220);
        }
        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .select(RoomDO::getId, RoomDO::getNum, RoomDO::getNickNum, RoomDO::getName)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .orderByAsc(RoomDO::getNum)
                .orderByAsc(RoomDO::getId));
        List<Map<String, Object>> options = new ArrayList<>();
        for (RoomDO room : rooms) {
            String label = firstNonBlank(room.getNickNum(), room.getNum(), room.getName());
            Map<String, Object> option = new LinkedHashMap<>();
            option.put("id", room.getId());
            option.put("roomNo", label == null ? "未命名房间" : label);
            options.add(option);
        }
        return options;
    }

    private String firstNonBlank(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return null;
    }

    private Map<Long, String> storeNames(List<Document> documents) {
        Set<Long> ids = new HashSet<>();
        for (Document document : documents) {
            Object id = document.get("storeId");
            if (id instanceof Number) ids.add(((Number) id).longValue());
        }
        if (ids.isEmpty()) return Collections.emptyMap();
        return storeMapper.selectListByIds(ids).stream()
                .filter(store -> store.getName() != null && !store.getName().isBlank())
                .collect(Collectors.toMap(StoreDO::getId, StoreDO::getName,
                        (first, second) -> first));
    }

    private Map<String, Object> safe(Document doc, Map<Long, String> names) {
        if (doc == null) return null;
        Map<String, Object> data = new LinkedHashMap<>();
        for (String field : SAFE) if (doc.containsKey(field)) data.put(field, doc.get(field));
        Object storeId = doc.get("storeId");
        if (storeId instanceof Number) {
            String name = names.get(((Number) storeId).longValue());
            if (name != null) data.put("storeName", name);
        }
        return data;
    }

    public Map<String, Object> page(Map<String, String> params) {
        int limit = 20;
        if (params.get("pageSize") != null) {
            try { limit = Integer.parseInt(params.get("pageSize")); }
            catch (NumberFormatException e) { throw exception(HOTEL_GATEWAY_LOG_QUERY_542); }
        }
        if (limit < 1 || limit > 100) throw exception(HOTEL_GATEWAY_LOG_QUERY_543);
        long filterStartedAt = System.nanoTime();
        Query query = query(params, true);
        long filterElapsedMs = (System.nanoTime() - filterStartedAt) / 1_000_000L;
        // MongoDB 服务端投影：大报文日志中 rawPayloadHex/payloadJson 可能非常大。
        for (String field : PAGE_FIELDS) query.fields().include(field);
        query.with(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("_id"))).limit(limit + 1);
        long mongoStartedAt = System.nanoTime();
        List<Document> docs = mongoTemplate.find(query, Document.class, GatewayLogRepository.COLLECTION);
        long mongoElapsedMs = (System.nanoTime() - mongoStartedAt) / 1_000_000L;
        boolean hasMore = docs.size() > limit;
        if (hasMore) docs = docs.subList(0, limit);
        List<Map<String, Object>> list = new ArrayList<>();
        long storeLookupStartedAt = System.nanoTime();
        Map<Long, String> names = storeNames(docs);
        long storeLookupMs = (System.nanoTime() - storeLookupStartedAt) / 1_000_000L;
        if (filterElapsedMs > 500L || mongoElapsedMs > 1000L || storeLookupMs > 500L) {
            // 过滤条件授权/构造、Mongo 查询、MySQL 门店名称查询分别计时，便于定位慢点。
            // 日志不包含原始消息、设备 MAC、游标或用户输入内容。
            log.warn("[gateway-audit][SLOW_PAGE][filterMs={},mongoMs={},storeLookupMs={},pageSize={},storeId={},scopeType={}]",
                    filterElapsedMs, mongoElapsedMs, storeLookupMs,
                    limit, params.get("storeId"), params.get("scopeType"));
        }
        for (Document doc : docs) list.add(safe(doc, names));
        String next = null;
        if (hasMore && !docs.isEmpty()) {
            Document last = docs.get(docs.size() - 1);
            String token = ((Date) last.get("createdAt")).getTime() + "|" + last.getObjectId("_id").toHexString();
            next = Base64.getUrlEncoder().withoutPadding().encodeToString(token.getBytes(StandardCharsets.UTF_8));
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("list", list);
        response.put("hasMore", hasMore);
        response.put("nextCursor", next);
        return response;
    }

    public Map<String, Object> detail(String ingestId, boolean raw) {
        if (ingestId == null || !ingestId.matches("[a-zA-Z0-9-]{10,70}")) throw exception(HOTEL_GATEWAY_LOG_QUERY_544);
        List<Long> allowed = allowedStores();
        boolean canInspectUnassigned = securityFrameworkService.hasPermission("iot:gateway-log:unassigned");
        if (allowed.isEmpty() && !canInspectUnassigned) throw exception(HOTEL_GATEWAY_LOG_QUERY_221);
        Criteria authorized = canInspectUnassigned
                ? new Criteria().orOperator(Criteria.where("storeId").in(allowed),
                    Criteria.where("scopeType").is("UNASSIGNED"))
                : Criteria.where("storeId").in(allowed);
        Query query = Query.query(new Criteria().andOperator(
                authorized, Criteria.where("ingestId").is(ingestId)));
        Document doc = mongoTemplate.findOne(query, Document.class, GatewayLogRepository.COLLECTION);
        if (doc == null) throw exception(HOTEL_GATEWAY_LOG_QUERY_222);
        if (raw) {
            log.warn("[gateway-audit][RAW_READ][operatorId={},ingestId={}]",
                    SecurityFrameworkUtils.getLoginUserId(), ingestId);
            Map<String, Object> result = new LinkedHashMap<>(doc);
            result.remove("_id");
            return result;
        }
        return safe(doc, storeNames(Collections.singletonList(doc)));
    }

    public Map<String, Object> summary(Map<String, String> params) {
        // 一次 $match + $group 替代三次独立 count；只在筛选条件变化时调用。
        // 统计与分页独立请求，慢统计不得拖慢列表首屏。
        Query query = query(params, false);
        Aggregation aggregation = Aggregation.newAggregation(
                (AggregationOperation) context -> new Document("$match", query.getQueryObject()),
                Aggregation.group("direction").count().as("count"));
        long total = 0L;
        long up = 0L;
        long down = 0L;
        for (Document bucket : mongoTemplate.aggregate(aggregation, GatewayLogRepository.COLLECTION,
                Document.class).getMappedResults()) {
            long count = ((Number) bucket.get("count")).longValue();
            total += count;
            if ("UP".equals(bucket.getString("_id"))) up += count;
            if ("DOWN".equals(bucket.getString("_id"))) down += count;
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", total);
        result.put("up", up);
        result.put("down", down);
        return result;
    }
}
