package com.nexloko.lkl.module.hotel.dal.mongo.log;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.RoomLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 门锁日志 MongoDB 查询仓储。
 *
 * <p>说明：</p>
 * <ul>
 *     <li>后台列表 / 详情 / 导出 / 入住详情关联日志，统一从 MongoDB 的 lock_log 集合读取。</li>
 *     <li>兼容历史迁移时可能出现的字段命名：store_id / storeId、create_time / createTime、mysql_id / id。</li>
 *     <li>MongoDB 只保存日志流水；酒店、房间、订单等强关联业务数据仍然走 MySQL 原有 Mapper。</li>
 * </ul>
 */
@Repository
public class LogMongoRepository {

    public static final String COLLECTION_NAME = "lock_log";

    private static final DateTimeFormatter NORMAL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * MongoDB 历史日志按 UTC 时间保存，管理后台面向中国用户展示时统一转为东八区。
     */
    private static final ZoneId CHINA_ZONE_ID = ZoneId.of("Asia/Shanghai");

    private static final int UTC_TO_CHINA_OFFSET_HOURS = 8;

    @Resource
    private MongoTemplate mongoTemplate;

    public Long insert(LogSaveReqVO reqVO) {
        if (reqVO == null) {
            return null;
        }

        Long id = reqVO.getId() != null ? reqVO.getId() : IdUtil.getSnowflakeNextId();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        String username = currentUsername();

        Document document = toDocument(reqVO);
        document.put("id", id);
        if (reqVO.getId() != null) {
            document.put("mysql_id", reqVO.getId());
        }
        document.put("tenant_id", TenantContextHolder.getTenantId());
        document.put("create_time", now);
        document.put("update_time", now);
        document.put("creator", username);
        document.put("updater", username);
        document.put("deleted", false);

        mongoTemplate.insert(document, COLLECTION_NAME);
        return id;
    }

    public boolean updateByBusinessId(LogSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getId() == null) {
            return false;
        }

        Query query = buildBusinessIdQuery(reqVO.getId());
        Update update = new Update();
        Document document = toDocument(reqVO);
        document.remove("id");
        document.remove("mysql_id");
        document.remove("_id");

        document.forEach(update::set);
        update.set("update_time", LocalDateTime.now(ZoneOffset.UTC));
        update.set("updater", currentUsername());

        return mongoTemplate.updateFirst(query, update, COLLECTION_NAME).getMatchedCount() > 0;
    }

    public boolean softDeleteByBusinessId(Long id) {
        if (id == null) {
            return false;
        }
        Query query = buildBusinessIdQuery(id);
        Update update = new Update()
                .set("deleted", true)
                .set("update_time", LocalDateTime.now(ZoneOffset.UTC))
                .set("updater", currentUsername());
        return mongoTemplate.updateFirst(query, update, COLLECTION_NAME).getMatchedCount() > 0;
    }

    public long softDeleteByBusinessIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0L;
        }

        List<Long> realIds = ids.stream()
                .filter(item -> item != null && item > 0)
                .distinct()
                .collect(Collectors.toList());
        if (realIds.isEmpty()) {
            return 0L;
        }

        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, new Criteria().orOperator(
                Criteria.where("id").in(realIds),
                Criteria.where("mysql_id").in(realIds),
                Criteria.where("mysqlId").in(realIds)
        ));
        Query query = toQuery(criteriaList);
        Update update = new Update()
                .set("deleted", true)
                .set("update_time", LocalDateTime.now(ZoneOffset.UTC))
                .set("updater", currentUsername());
        return mongoTemplate.updateMulti(query, update, COLLECTION_NAME).getModifiedCount();
    }

    public LogDO selectByBusinessId(Long id) {
        if (id == null) {
            return null;
        }
        Document document = mongoTemplate.findOne(buildBusinessIdQuery(id), Document.class, COLLECTION_NAME);
        return toLogDO(document);
    }

    public PageResult<LogDO> selectPage(LogPageReqVO reqVO) {
        Query countQuery = buildPageQuery(reqVO);
        long total = mongoTemplate.count(countQuery, COLLECTION_NAME);
        if (total <= 0) {
            return PageResult.empty();
        }

        Query pageQuery = buildPageQuery(reqVO);
        pageQuery.with(defaultSort());

        Integer pageSize = reqVO == null ? 10 : reqVO.getPageSize();
        Integer pageNo = reqVO == null ? 1 : reqVO.getPageNo();
        if (pageSize != null && !PageParam.PAGE_SIZE_NONE.equals(pageSize)) {
            int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
            int safePageSize = pageSize < 1 ? 10 : pageSize;
            pageQuery.skip((long) (safePageNo - 1) * safePageSize).limit(safePageSize);
        }

        List<Document> documents = mongoTemplate.find(pageQuery, Document.class, COLLECTION_NAME);
        List<LogDO> list = documents.stream()
                .map(this::toLogDO)
                .collect(Collectors.toList());
        return new PageResult<>(list, total);
    }

    public List<LogDO> selectByDeviceIdAndTimeRange(Long deviceId,
                                                    LocalDateTime beginTime,
                                                    LocalDateTime endTime) {
        if (deviceId == null) {
            return Collections.emptyList();
        }

        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, eqAny(deviceId, "deviceId", "device_id"));
        addTimeRange(criteriaList, beginTime, endTime, "create_time", "createTime");

        Query query = toQuery(criteriaList).with(defaultSort());
        return mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                .stream()
                .map(this::toLogDO)
                .collect(Collectors.toList());
    }

    public List<LogDO> selectByRoomLockContextAndStoreIdAndTimeRange(Long storeId,
                                                                     String roomDeviceId,
                                                                     Long numericDeviceId,
                                                                     String roomNum,
                                                                     String roomNickNum,
                                                                     LocalDateTime beginTime,
                                                                     LocalDateTime endTime) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        String deviceMac = StrUtil.trimToNull(roomDeviceId);
        String finalRoomNum = StrUtil.trimToNull(roomNum);
        String finalRoomNickNum = StrUtil.trimToNull(roomNickNum);

        boolean hasDeviceMac = StrUtil.isNotBlank(deviceMac);
        boolean hasNumericDeviceId = numericDeviceId != null;
        boolean hasRoomNum = StrUtil.isNotBlank(finalRoomNum);
        boolean hasRoomNickNum = StrUtil.isNotBlank(finalRoomNickNum) && !StrUtil.equals(finalRoomNickNum, finalRoomNum);

        if (!hasDeviceMac && !hasNumericDeviceId && !hasRoomNum && !hasRoomNickNum) {
            return Collections.emptyList();
        }

        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, eqAny(storeId, "store_id", "storeId"));
        addTimeRange(criteriaList, beginTime, endTime, "create_time", "createTime");

        List<Criteria> relationCriteria = new ArrayList<>();
        if (hasDeviceMac) {
            add(relationCriteria, eqAny(deviceMac, "deviceMac", "device_mac"));
        }
        if (hasNumericDeviceId) {
            add(relationCriteria, eqAny(numericDeviceId, "deviceId", "device_id"));
        }
        if (hasRoomNum) {
            add(relationCriteria, eqAny(finalRoomNum, "room"));
        }
        if (hasRoomNickNum) {
            add(relationCriteria, eqAny(finalRoomNickNum, "room"));
        }
        add(criteriaList, new Criteria().orOperator(relationCriteria.toArray(new Criteria[0])));

        Query query = toQuery(criteriaList).with(defaultSort()).limit(200);
        return mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                .stream()
                .map(this::toLogDO)
                .collect(Collectors.toList());
    }



    /**
     * 飞房告警识别专用：按门店 + 房间/门锁上下文 + 事件时间范围查询日志。
     *
     * <p>和 selectByRoomLockContextAndStoreIdAndTimeRange 的区别：这里同时匹配 sendTime/send_time/create_time/createTime，
     * 适用于判断“本次外开时间 - 上次外开时间 > 2 小时”。</p>
     */
    public List<LogDO> selectByRoomLockContextAndStoreIdAndEventTimeRange(Long storeId,
                                                                          String roomDeviceId,
                                                                          Long numericDeviceId,
                                                                          String roomNum,
                                                                          String roomNickNum,
                                                                          LocalDateTime beginTime,
                                                                          LocalDateTime endTime) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        String deviceMac = StrUtil.trimToNull(roomDeviceId);
        String finalRoomNum = StrUtil.trimToNull(roomNum);
        String finalRoomNickNum = StrUtil.trimToNull(roomNickNum);

        boolean hasDeviceMac = StrUtil.isNotBlank(deviceMac);
        boolean hasNumericDeviceId = numericDeviceId != null;
        boolean hasRoomNum = StrUtil.isNotBlank(finalRoomNum);
        boolean hasRoomNickNum = StrUtil.isNotBlank(finalRoomNickNum) && !StrUtil.equals(finalRoomNickNum, finalRoomNum);

        if (!hasDeviceMac && !hasNumericDeviceId && !hasRoomNum && !hasRoomNickNum) {
            return Collections.emptyList();
        }

        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, eqAny(storeId, "store_id", "storeId"));
        addTimeRange(criteriaList, beginTime, endTime, "sendTime", "send_time", "create_time", "createTime");

        List<Criteria> relationCriteria = new ArrayList<>();
        if (hasDeviceMac) {
            add(relationCriteria, eqAny(deviceMac, "deviceMac", "device_mac"));
        }
        if (hasNumericDeviceId) {
            add(relationCriteria, eqAny(numericDeviceId, "deviceId", "device_id"));
        }
        if (hasRoomNum) {
            add(relationCriteria, eqAny(finalRoomNum, "room"));
        }
        if (hasRoomNickNum) {
            add(relationCriteria, eqAny(finalRoomNickNum, "room"));
        }
        add(criteriaList, new Criteria().orOperator(relationCriteria.toArray(new Criteria[0])));

        Query query = toQuery(criteriaList).with(defaultSort()).limit(500);
        return mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                .stream()
                .map(this::toLogDO)
                .collect(Collectors.toList());
    }

    public List<LogDO> selectRoomLockLogsForQuery(Long storeId,
                                                  String roomDeviceId,
                                                  Long numericDeviceId,
                                                  String roomNum,
                                                  String roomNickNum,
                                                  LocalDateTime beginTime,
                                                  LocalDateTime endTime,
                                                  RoomLockLogPageReqVO reqVO) {
        if (storeId == null) {
            return Collections.emptyList();
        }

        String deviceMac = StrUtil.trimToNull(roomDeviceId);
        String finalRoomNum = StrUtil.trimToNull(roomNum);
        String finalRoomNickNum = StrUtil.trimToNull(roomNickNum);

        boolean hasDeviceMac = StrUtil.isNotBlank(deviceMac);
        boolean hasNumericDeviceId = numericDeviceId != null;
        boolean hasRoomNum = StrUtil.isNotBlank(finalRoomNum);
        boolean hasRoomNickNum = StrUtil.isNotBlank(finalRoomNickNum) && !StrUtil.equals(finalRoomNickNum, finalRoomNum);

        if (!hasDeviceMac && !hasNumericDeviceId && !hasRoomNum && !hasRoomNickNum) {
            return Collections.emptyList();
        }

        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, eqAny(storeId, "store_id", "storeId"));
        addTimeRange(criteriaList, beginTime, endTime, "sendTime", "send_time", "create_time", "createTime");

        List<Criteria> relationCriteria = new ArrayList<>();
        if (hasDeviceMac) {
            add(relationCriteria, eqAny(deviceMac, "deviceMac", "device_mac"));
        }
        if (hasNumericDeviceId) {
            add(relationCriteria, eqAny(numericDeviceId, "deviceId", "device_id"));
        }
        if (hasRoomNum) {
            add(relationCriteria, eqAny(finalRoomNum, "room"));
        }
        if (hasRoomNickNum) {
            add(relationCriteria, eqAny(finalRoomNickNum, "room"));
        }
        add(criteriaList, new Criteria().orOperator(relationCriteria.toArray(new Criteria[0])));

        if (reqVO != null) {
            add(criteriaList, eqAny(StrUtil.trimToNull(reqVO.getCmd()), "cmd"));
            add(criteriaList, likeAny(reqVO.getDeviceMac(), "deviceMac", "device_mac"));
            add(criteriaList, likeAny(reqVO.getPhone(), "phone"));
            add(criteriaList, likeAny(reqVO.getMessageId(), "messageId", "message_id"));

            String keyword = StrUtil.trimToNull(reqVO.getKeyword());
            if (StrUtil.isNotBlank(keyword)) {
                add(criteriaList, new Criteria().orOperator(
                        likeCriteria(keyword, "cmd"),
                        likeCriteria(keyword, "sendCmd"),
                        likeCriteria(keyword, "send_cmd"),
                        likeCriteria(keyword, "messageId"),
                        likeCriteria(keyword, "message_id"),
                        likeCriteria(keyword, "deviceMac"),
                        likeCriteria(keyword, "device_mac"),
                        likeCriteria(keyword, "phone"),
                        likeCriteria(keyword, "content"),
                        likeCriteria(keyword, "contentStr"),
                        likeCriteria(keyword, "content_str"),
                        likeCriteria(keyword, "description"),
                        likeCriteria(keyword, "executeResult"),
                        likeCriteria(keyword, "execute_result")
                ));
            }
        }

        Query query = toQuery(criteriaList).with(defaultSort()).limit(5000);
        return mongoTemplate.find(query, Document.class, COLLECTION_NAME)
                .stream()
                .map(this::toLogDO)
                .collect(Collectors.toList());
    }

    private Query buildBusinessIdQuery(Long id) {
        List<Criteria> criteriaList = baseCriteriaList();
        add(criteriaList, new Criteria().orOperator(
                Criteria.where("id").is(id),
                Criteria.where("mysql_id").is(id),
                Criteria.where("mysqlId").is(id)
        ));
        return toQuery(criteriaList);
    }

    private Query buildPageQuery(LogPageReqVO reqVO) {
        List<Criteria> criteriaList = baseCriteriaList();
        if (reqVO == null) {
            return toQuery(criteriaList);
        }

        add(criteriaList, eqAny(reqVO.getStoreId(), "store_id", "storeId"));
        add(criteriaList, eqAny(reqVO.getType(), "type"));
        add(criteriaList, eqAny(reqVO.getDeviceId(), "deviceId", "device_id"));

        add(criteriaList, likeAny(reqVO.getRoom(), "room"));
        add(criteriaList, likeAny(reqVO.getContentStr(), "contentStr", "content_str"));
        add(criteriaList, likeAny(reqVO.getCmd(), "cmd"));
        add(criteriaList, likeAny(reqVO.getSendCmd(), "sendCmd", "send_cmd"));
        add(criteriaList, likeAny(reqVO.getMessageId(), "messageId", "message_id"));
        add(criteriaList, likeAny(reqVO.getSource(), "source"));
        add(criteriaList, likeAny(reqVO.getExecuteResult(), "executeResult", "execute_result"));
        add(criteriaList, likeAny(reqVO.getPower(), "power"));
        add(criteriaList, likeAny(reqVO.getVersion(), "version"));
        add(criteriaList, likeAny(reqVO.getDeviceMac(), "deviceMac", "device_mac"));
        add(criteriaList, likeAny(reqVO.getStoreCode(), "storeCode", "store_code"));
        add(criteriaList, likeAny(reqVO.getActivation(), "activation"));
        add(criteriaList, likeAny(reqVO.getProtocol(), "protocol"));
        add(criteriaList, likeAny(reqVO.getHardware(), "hardware"));
        add(criteriaList, likeAny(reqVO.getFirmware(), "firmware"));
        add(criteriaList, likeAny(reqVO.getReadCardRegion(), "readCardRegion", "read_card_region"));
        add(criteriaList, likeAny(reqVO.getCrc(), "crc"));
        add(criteriaList, likeAny(reqVO.getRecordMessageId(), "recordMessageId", "record_message_id"));
        add(criteriaList, likeAny(reqVO.getBuilding(), "building"));
        add(criteriaList, likeAny(reqVO.getFloor(), "floor"));
        add(criteriaList, likeAny(reqVO.getFunctionMode(), "functionMode", "function_mode"));
        add(criteriaList, likeAny(reqVO.getContent(), "content"));
        add(criteriaList, likeAny(reqVO.getBaseId(), "baseId", "base_id"));
        add(criteriaList, likeAny(reqVO.getPhone(), "phone"));
        add(criteriaList, likeAny(reqVO.getDescription(), "description"));

        addDateRange(criteriaList, reqVO.getSendTime(), "sendTime", "send_time");
        addDateRange(criteriaList, reqVO.getCreateTime(), "create_time", "createTime");

        String commandKeyword = StrUtil.trimToNull(reqVO.getCommandKeyword());
        if (StrUtil.isNotBlank(commandKeyword)) {
            add(criteriaList, new Criteria().orOperator(
                    likeCriteria(commandKeyword, "cmd"),
                    likeCriteria(commandKeyword, "sendCmd"),
                    likeCriteria(commandKeyword, "send_cmd"),
                    likeCriteria(commandKeyword, "content"),
                    likeCriteria(commandKeyword, "contentStr"),
                    likeCriteria(commandKeyword, "content_str"),
                    likeCriteria(commandKeyword, "description")
            ));
        }

        return toQuery(criteriaList);
    }

    private List<Criteria> baseCriteriaList() {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(Criteria.where("deleted").ne(true));

        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null && !TenantContextHolder.isIgnore()) {
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("tenant_id").is(tenantId),
                    Criteria.where("tenantId").is(tenantId)
            ));
        }
        return criteriaList;
    }

    private Query toQuery(List<Criteria> criteriaList) {
        Query query = new Query();
        List<Criteria> realCriteriaList = criteriaList == null ? Collections.emptyList() : criteriaList.stream()
                .filter(item -> item != null)
                .collect(Collectors.toList());
        if (realCriteriaList.size() == 1) {
            query.addCriteria(realCriteriaList.get(0));
        } else if (realCriteriaList.size() > 1) {
            query.addCriteria(new Criteria().andOperator(realCriteriaList.toArray(new Criteria[0])));
        }
        return query;
    }

    private void add(List<Criteria> criteriaList, Criteria criteria) {
        if (criteria != null) {
            criteriaList.add(criteria);
        }
    }

    private Sort defaultSort() {
        return Sort.by(
                Sort.Order.desc("create_time"),
                Sort.Order.desc("createTime"),
                Sort.Order.desc("id"),
                Sort.Order.desc("mysql_id")
        );
    }

    private void addDateRange(List<Criteria> criteriaList, LocalDateTime[] range, String... fields) {
        if (range == null || range.length == 0) {
            return;
        }
        LocalDateTime beginTime = range.length > 0 ? range[0] : null;
        LocalDateTime endTime = range.length > 1 ? range[1] : null;
        addTimeRange(criteriaList, beginTime, endTime, fields);
    }

    private void addTimeRange(List<Criteria> criteriaList, LocalDateTime beginTime, LocalDateTime endTime, String... fields) {
        if (beginTime == null && endTime == null) {
            return;
        }

        // 页面传入的是中国时间；MongoDB 里历史日志按 UTC 保存，所以查询前要减 8 小时。
        LocalDateTime storageBeginTime = toStorageUtcTime(beginTime);
        LocalDateTime storageEndTime = toStorageUtcTime(endTime);

        List<Criteria> ranges = new ArrayList<>();
        for (String field : uniqueFields(fields)) {
            Criteria criteria = Criteria.where(field);
            if (storageBeginTime != null) {
                criteria = criteria.gte(storageBeginTime);
            }
            if (storageEndTime != null) {
                criteria = criteria.lte(storageEndTime);
            }
            ranges.add(criteria);
        }
        add(criteriaList, new Criteria().orOperator(ranges.toArray(new Criteria[0])));
    }

    private LocalDateTime toStorageUtcTime(LocalDateTime chinaTime) {
        return chinaTime == null ? null : chinaTime.minusHours(UTC_TO_CHINA_OFFSET_HOURS);
    }

    private Criteria eqAny(Object value, String... fields) {
        if (value == null) {
            return null;
        }
        List<Criteria> criteriaList = new ArrayList<>();
        for (String field : uniqueFields(fields)) {
            criteriaList.add(Criteria.where(field).is(value));
        }
        if (criteriaList.size() == 1) {
            return criteriaList.get(0);
        }
        return new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    private Criteria likeAny(String value, String... fields) {
        String keyword = StrUtil.trimToNull(value);
        if (StrUtil.isBlank(keyword)) {
            return null;
        }
        List<Criteria> criteriaList = new ArrayList<>();
        for (String field : uniqueFields(fields)) {
            criteriaList.add(likeCriteria(keyword, field));
        }
        if (criteriaList.size() == 1) {
            return criteriaList.get(0);
        }
        return new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    private Criteria likeCriteria(String keyword, String field) {
        Pattern pattern = Pattern.compile(Pattern.quote(keyword), Pattern.CASE_INSENSITIVE);
        return Criteria.where(field).regex(pattern);
    }

    private Set<String> uniqueFields(String... fields) {
        Set<String> result = new LinkedHashSet<>();
        if (fields == null) {
            return result;
        }
        for (String field : fields) {
            if (StrUtil.isNotBlank(field)) {
                result.add(field);
            }
        }
        return result;
    }

    private Document toDocument(LogSaveReqVO reqVO) {
        Document document = new Document();
        if (reqVO == null) {
            return document;
        }

        put(document, "store_id", reqVO.getStoreId());
        put(document, "deviceId", reqVO.getDeviceId());
        put(document, "room", reqVO.getRoom());
        put(document, "type", reqVO.getType());
        put(document, "contentStr", reqVO.getContentStr());
        put(document, "cmd", reqVO.getCmd());
        put(document, "sendCmd", reqVO.getSendCmd());
        put(document, "messageId", reqVO.getMessageId());
        put(document, "source", reqVO.getSource());
        put(document, "executeResult", reqVO.getExecuteResult());
        put(document, "power", reqVO.getPower());
        put(document, "version", reqVO.getVersion());
        put(document, "sendTime", reqVO.getSendTime());
        put(document, "deviceMac", reqVO.getDeviceMac());
        put(document, "storeCode", reqVO.getStoreCode());
        put(document, "activation", reqVO.getActivation());
        put(document, "protocol", reqVO.getProtocol());
        put(document, "hardware", reqVO.getHardware());
        put(document, "firmware", reqVO.getFirmware());
        put(document, "readCardRegion", reqVO.getReadCardRegion());
        put(document, "crc", reqVO.getCrc());
        put(document, "recordMessageId", reqVO.getRecordMessageId());
        put(document, "building", reqVO.getBuilding());
        put(document, "floor", reqVO.getFloor());
        put(document, "functionMode", reqVO.getFunctionMode());
        put(document, "content", reqVO.getContent());
        put(document, "baseId", reqVO.getBaseId());
        put(document, "phone", reqVO.getPhone());
        put(document, "description", reqVO.getDescription());
        return document;
    }

    private void put(Document document, String key, Object value) {
        document.put(key, value);
    }

    private LogDO toLogDO(Document document) {
        if (document == null) {
            return null;
        }

        LogDO logDO = new LogDO();
        logDO.setMongoId(toStringValue(first(document, "_id")));
        logDO.setId(toLong(first(document, "id", "mysql_id", "mysqlId")));
        logDO.setTenantId(toLong(first(document, "tenant_id", "tenantId")));
        logDO.setStoreId(toLong(first(document, "store_id", "storeId")));
        logDO.setDeviceId(toLong(first(document, "deviceId", "device_id")));
        logDO.setRoom(toStringValue(first(document, "room")));
        logDO.setType(toInteger(first(document, "type")));
        logDO.setContentStr(toStringValue(first(document, "contentStr", "content_str")));
        logDO.setCmd(toStringValue(first(document, "cmd")));
        logDO.setSendCmd(toStringValue(first(document, "sendCmd", "send_cmd")));
        logDO.setMessageId(toStringValue(first(document, "messageId", "message_id")));
        logDO.setSource(toStringValue(first(document, "source")));
        logDO.setExecuteResult(toStringValue(first(document, "executeResult", "execute_result")));
        logDO.setPower(toStringValue(first(document, "power")));
        logDO.setVersion(toStringValue(first(document, "version")));
        logDO.setSendTime(toLocalDateTime(first(document, "sendTime", "send_time")));
        logDO.setDeviceMac(toStringValue(first(document, "deviceMac", "device_mac")));
        logDO.setStoreCode(toStringValue(first(document, "storeCode", "store_code")));
        logDO.setActivation(toStringValue(first(document, "activation")));
        logDO.setProtocol(toStringValue(first(document, "protocol")));
        logDO.setHardware(toStringValue(first(document, "hardware")));
        logDO.setFirmware(toStringValue(first(document, "firmware")));
        logDO.setReadCardRegion(toStringValue(first(document, "readCardRegion", "read_card_region")));
        logDO.setCrc(toStringValue(first(document, "crc")));
        logDO.setRecordMessageId(toStringValue(first(document, "recordMessageId", "record_message_id")));
        logDO.setBuilding(toStringValue(first(document, "building")));
        logDO.setFloor(toStringValue(first(document, "floor")));
        logDO.setFunctionMode(toStringValue(first(document, "functionMode", "function_mode")));
        logDO.setContent(toStringValue(first(document, "content")));
        logDO.setBaseId(toStringValue(first(document, "baseId", "base_id")));
        logDO.setPhone(toStringValue(first(document, "phone")));
        logDO.setDescription(toStringValue(first(document, "description")));
        logDO.setCreator(toStringValue(first(document, "creator")));
        logDO.setUpdater(toStringValue(first(document, "updater")));
        logDO.setCreateTime(toLocalDateTime(first(document, "create_time", "createTime")));
        logDO.setUpdateTime(toLocalDateTime(first(document, "update_time", "updateTime")));
        logDO.setDeleted(toBoolean(first(document, "deleted")));
        return logDO;
    }

    private Object first(Document document, String... keys) {
        if (document == null || keys == null) {
            return null;
        }
        for (String key : keys) {
            if (document.containsKey(key)) {
                return document.get(key);
            }
        }
        return null;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private Integer toInteger(Object value) {
        Long longValue = toLong(value);
        return longValue == null ? null : longValue.intValue();
    }

    private Boolean toBoolean(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue() != 0;
        }
        return Boolean.valueOf(String.valueOf(value));
    }

    private String toStringValue(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof ObjectId) {
            return ((ObjectId) value).toHexString();
        }
        return String.valueOf(value);
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime) {
            return ((LocalDateTime) value).plusHours(UTC_TO_CHINA_OFFSET_HOURS);
        }
        if (value instanceof Date) {
            return LocalDateTime.ofInstant(((Date) value).toInstant(), CHINA_ZONE_ID);
        }
        if (value instanceof Instant) {
            return LocalDateTime.ofInstant((Instant) value, CHINA_ZONE_ID);
        }
        if (value instanceof Number) {
            long timestamp = ((Number) value).longValue();
            if (timestamp < 10_000_000_000L) {
                timestamp = timestamp * 1000;
            }
            return LocalDateTime.ofInstant(Instant.ofEpochMilli(timestamp), CHINA_ZONE_ID);
        }

        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }

        try {
            return LocalDateTime.parse(text, NORMAL_DATE_TIME_FORMATTER).plusHours(UTC_TO_CHINA_OFFSET_HOURS);
        } catch (DateTimeParseException ignore) {
            // 继续尝试 ISO 格式
        }
        try {
            return LocalDateTime.parse(text).plusHours(UTC_TO_CHINA_OFFSET_HOURS);
        } catch (DateTimeParseException ignore) {
            return null;
        }
    }

    private String currentUsername() {
        try {
            return SecurityFrameworkUtils.getLoginUsername();
        } catch (Exception ex) {
            return null;
        }
    }
}
