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
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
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

    private static final int MIN_VALID_TIME_YEAR = 2020;

    private static final DateTimeFormatter NORMAL_DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Pattern PLAIN_DATE_TIME_PATTERN = Pattern.compile("(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2}:\\d{2})");

    private static final Pattern HEX_PACKET_PATTERN = Pattern.compile("[0-9A-F]{20,}");

    /** 明确是事件时间/发生时间的日期前缀。有效期截止时间不能命中这里。 */
    private static final Pattern EVENT_DATE_TIME_PATTERN = Pattern.compile(
            "(?:发生时间|事件时间|门锁发生时间|utc时间|UTC时间)[:：=]\\s*(\\d{4}[-/]\\d{2}[-/]\\d{2}[ T]\\d{2}:\\d{2}:\\d{2})",
            Pattern.CASE_INSENSITIVE);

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
        Date now = nowStorageDate();
        String username = currentUsername();

        Document document = toDocument(reqVO, now);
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

    /**
     * 检查是否存在相同的 messageId 和 deviceMac 的日志记录（去重）
     *
     * @param messageId  消息ID
     * @param deviceMac 设备MAC
     * @return 是否存在
     */
    public boolean existsByMessageIdAndDeviceMac(String messageId, String deviceMac) {
        if (StrUtil.isBlank(messageId) || StrUtil.isBlank(deviceMac)) {
            return false;
        }
        Query query = new Query();
        query.addCriteria(Criteria.where("messageId").is(messageId)
                .and("deviceMac").is(deviceMac)
                .and("deleted").is(false));
        return mongoTemplate.exists(query, COLLECTION_NAME);
    }

    /**
     * 检查是否存在相同的 cmd + messageId + deviceMac 组合的日志记录（去重）
     *
     * @param cmd       指令类型
     * @param messageId 消息ID
     * @param deviceMac 设备MAC
     * @return 是否存在
     */
    public boolean existsByCmdAndMessageIdAndDeviceMac(String cmd, String messageId, String deviceMac) {
        if (StrUtil.isBlank(cmd) || StrUtil.isBlank(messageId) || StrUtil.isBlank(deviceMac)) {
            return false;
        }
        Query query = new Query();
        query.addCriteria(Criteria.where("cmd").is(cmd)
                .and("messageId").is(messageId)
                .and("deviceMac").is(deviceMac)
                .and("deleted").is(false));
        return mongoTemplate.exists(query, COLLECTION_NAME);
    }

    /**
     * 根据 messageId 和 cmd 查询下发指令日志（用于B0回包时获取functionMode）
     *
     * @param cmd       指令类型
     * @param messageId 消息ID
     * @return 日志记录
     */
    public LogDO findDownCommandLogByMessageId(String cmd, String messageId) {
        if (StrUtil.isBlank(cmd) || StrUtil.isBlank(messageId)) {
            return null;
        }
        Query query = new Query();
        query.addCriteria(Criteria.where("cmd").is(cmd)
                .and("messageId").is(messageId)
                .and("type").is(1)
                .and("deleted").is(false));
        query.with(Sort.by(Sort.Direction.DESC, "create_time"));
        query.limit(1);

        List<Document> documents = mongoTemplate.find(query, Document.class, COLLECTION_NAME);
        if (documents.isEmpty()) {
            return null;
        }
        return toLogDO(documents.get(0));
    }

    public boolean updateByBusinessId(LogSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getId() == null) {
            return false;
        }

        Query query = buildBusinessIdQuery(reqVO.getId());
        Update update = new Update();
        Document document = toDocument(reqVO, nowStorageDate());
        document.remove("id");
        document.remove("mysql_id");
        document.remove("_id");

        document.forEach(update::set);
        update.set("update_time", nowStorageDate());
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
                .set("update_time", nowStorageDate())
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
                .set("update_time", nowStorageDate())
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
        addTimeRange(criteriaList, beginTime, endTime, "lock_event_time", "lockEventTime", "sendTime", "send_time", "create_time", "createTime");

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
        addTimeRange(criteriaList, beginTime, endTime, "lock_event_time", "lockEventTime", "sendTime", "send_time", "create_time", "createTime");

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
            add(criteriaList, eqAny(StrUtil.trimToNull(reqVO.getPlatformSource()), "platform_source", "platformSource"));
            addDateRange(criteriaList, reqVO.getLockEventTime(), "lock_event_time", "lockEventTime");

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
        // Narrow the common self-gateway channel in Mongo instead of filtering the whole table in Java.
        // Other legacy channels still use LockLogViewConverter for backward-compatible classification.
        if ("SELF_GATEWAY_UPLOAD".equalsIgnoreCase(reqVO.getDataChannel())) {
            add(criteriaList, eqAny("NEXLOKO_SELF_GATEWAY", "platform_source", "platformSource"));
            add(criteriaList, eqAny(2, "type"));
        } else if ("SELF_GATEWAY_SEND".equalsIgnoreCase(reqVO.getDataChannel())) {
            add(criteriaList, eqAny("NEXLOKO_SELF_GATEWAY", "platform_source", "platformSource"));
            add(criteriaList, eqAny(1, "type"));
        }
        add(criteriaList, eqAny(reqVO.getType(), "type"));
        add(criteriaList, eqAny(reqVO.getDeviceId(), "deviceId", "device_id"));

        add(criteriaList, likeAny(reqVO.getRoom(), "room"));
        add(criteriaList, likeAny(reqVO.getContentStr(), "contentStr", "content_str"));
        add(criteriaList, likeAny(reqVO.getCmd(), "cmd"));
        add(criteriaList, likeAny(reqVO.getSendCmd(), "sendCmd", "send_cmd"));
        add(criteriaList, likeAny(reqVO.getMessageId(), "messageId", "message_id"));
        add(criteriaList, likeAny(reqVO.getLogScene(), "log_scene", "logScene"));
        add(criteriaList, eqAny(StrUtil.trimToNull(reqVO.getPlatformSource()), "platform_source", "platformSource"));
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
        addDateRange(criteriaList, reqVO.getLockEventTime(), "lock_event_time", "lockEventTime");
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

        // 页面传入的是北京时间；MongoDB 时间字段统一按 BSON Date/Instant 保存，
        // 查询时必须把“北京时间 LocalDateTime”转换成真正的 UTC 瞬时时间。
        Date storageBeginTime = toStorageDate(beginTime);
        Date storageEndTime = toStorageDate(endTime);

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

    private Date nowStorageDate() {
        return Date.from(Instant.now());
    }

    private Date toStorageDate(LocalDateTime chinaTime) {
        return chinaTime == null ? null : Date.from(chinaTime.atZone(CHINA_ZONE_ID).toInstant());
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
        List<String> keywords = keywordAliases(keyword);
        if (keywords.size() == 1) {
            Pattern pattern = Pattern.compile(Pattern.quote(keywords.get(0)), Pattern.CASE_INSENSITIVE);
            return Criteria.where(field).regex(pattern);
        }
        List<Criteria> criteriaList = new ArrayList<>();
        for (String item : keywords) {
            Pattern pattern = Pattern.compile(Pattern.quote(item), Pattern.CASE_INSENSITIVE);
            criteriaList.add(Criteria.where(field).regex(pattern));
        }
        return new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    /**
     * 展示名称已从“翼数”改为“RCU”，但 Mongo 里还有旧文案。
     * 用户按 RCU 搜索时，同步兼容旧数据里的翼数关键词。
     */
    private List<String> keywordAliases(String keyword) {
        String value = StrUtil.trimToNull(keyword);
        if (StrUtil.isBlank(value)) {
            return Collections.emptyList();
        }
        Set<String> result = new LinkedHashSet<>();
        result.add(value);

        addAlias(result, value, "RCU网关", "翼数平台");
        addAlias(result, value, "RCU网关", "后台翼数开放平台");
        addAlias(result, value, "RCU网关", "翼数");
        addAlias(result, value, "RCU下发", "翼数下发");
        addAlias(result, value, "RCU上报", "翼数上报");
        addAlias(result, value, "RCU普通", "翼数普通");
        addAlias(result, value, "RCU应急", "翼数应急");
        return new ArrayList<>(result);
    }

    private void addAlias(Set<String> result, String value, String displayText, String legacyText) {
        if (StrUtil.containsIgnoreCase(value, displayText)) {
            result.add(value.replace(displayText, legacyText));
        }
        if (StrUtil.containsIgnoreCase(value, legacyText)) {
            result.add(value.replace(legacyText, displayText));
        }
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

    private Document toDocument(LogSaveReqVO reqVO, Date responseStorageTime) {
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
        put(document, "log_scene", reqVO.getLogScene());
        put(document, "platform_source", LockLogPlatformConstants.normalizePlatformSource(
                reqVO.getPlatformSource(), reqVO.getLogScene(), reqVO.getCmd(), reqVO.getSource(), reqVO.getDescription()));
        put(document, "source", reqVO.getSource());
        put(document, "executeResult", reqVO.getExecuteResult());
        put(document, "power", reqVO.getPower());
        put(document, "version", reqVO.getVersion());
        put(document, "sendTime", reqVO.getSendTime());
        LocalDateTime responseTime = toLocalDateTime(responseStorageTime);
        LocalDateTime lockEventTime = resolveLockEventTime(
                reqVO.getLockEventTime(), reqVO.getSendTime(), reqVO.getContentStr(), reqVO.getContent(),
                reqVO.getDescription(), reqVO.getCmd(), reqVO.getType(), responseTime);
        put(document, "lock_event_time", toStorageDate(lockEventTime));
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
        put(document, "phone", resolveUploadUser(reqVO));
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
        logDO.setLogScene(toStringValue(first(document, "log_scene", "logScene")));
        logDO.setPlatformSource(LockLogPlatformConstants.normalizePlatformSource(
                toStringValue(first(document, "platform_source", "platformSource")),
                logDO.getLogScene(), logDO.getCmd(), toStringValue(first(document, "source")),
                toStringValue(first(document, "description"))));
        logDO.setSource(toStringValue(first(document, "source")));
        logDO.setExecuteResult(toStringValue(first(document, "executeResult", "execute_result")));
        logDO.setPower(toStringValue(first(document, "power")));
        logDO.setVersion(toStringValue(first(document, "version")));
        logDO.setSendTime(toLocalDateTime(first(document, "sendTime", "send_time")));
        LocalDateTime createTime = toLocalDateTime(first(document, "create_time", "createTime"));
        LocalDateTime updateTime = toLocalDateTime(first(document, "update_time", "updateTime"));
        String contentValue = toStringValue(first(document, "content"));
        String descriptionValue = toStringValue(first(document, "description"));
        logDO.setLockEventTime(firstValidTime(
                normalizeEventTimeBeforeResponse(toLocalDateTime(first(document, "lock_event_time", "lockEventTime")), createTime),
                resolveLockEventTime(null, logDO.getSendTime(), logDO.getContentStr(), contentValue,
                        descriptionValue, logDO.getCmd(), logDO.getType(), createTime)));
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
        logDO.setContent(contentValue);
        logDO.setBaseId(toStringValue(first(document, "baseId", "base_id")));
        logDO.setPhone(toStringValue(first(document, "phone")));
        logDO.setDescription(descriptionValue);
        logDO.setCreator(toStringValue(first(document, "creator")));
        logDO.setUpdater(toStringValue(first(document, "updater")));
        logDO.setCreateTime(createTime);
        logDO.setUpdateTime(updateTime);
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


    /**
     * 门锁发生时间优先级：显式字段 > 报文 UTC 秒 > 描述中的 yyyy-MM-dd HH:mm:ss > 老字段 sendTime。
     * 老数据中 sendTime 有可能是 1970 或后台响应时间，所以只允许设备上报类日志使用 sendTime 兜底。
     */
    private LocalDateTime resolveLockEventTime(LocalDateTime explicitEventTime,
                                               LocalDateTime legacySendTime,
                                               String contentStr,
                                               String content,
                                               String description,
                                               String cmd,
                                               Integer type,
                                               LocalDateTime responseTime) {
        // 1. 显式字段优先。profileapi / RCU 回调已经解析好的 lockEventTime 会从这里直接入库。
        LocalDateTime eventTime = normalizeEventTimeBeforeResponse(firstValidTime(explicitEventTime), responseTime);
        if (eventTime != null) {
            return eventTime;
        }

        String text = joinText(contentStr, content, description);

        // 2. 只有真正带“门锁事件 UTC”的上报/回包包才从 HEX 里取时间。
        // A4 下发指令里的 validUtc 是有效期截止时间，不能当作门锁发生时间。
        eventTime = normalizeEventTimeBeforeResponse(parseEventTimeFromHex(text), responseTime);
        if (eventTime != null) {
            return eventTime;
        }

        // 3. 文本日期只允许明确的“发生时间/事件时间/utc时间”字段参与解析，
        // 防止把“有效期截止时间=当前+10秒”误当作门锁发生时间。
        if (isEventLogCommand(cmd) || type != null && type == 2) {
            eventTime = normalizeEventTimeBeforeResponse(parseEventTimeFromText(text), responseTime);
            if (eventTime != null) {
                return eventTime;
            }
        }

        // 4. 老数据兼容：只有设备上报类日志才允许 sendTime 兜底。
        if (isEventLogCommand(cmd) || type != null && type == 2) {
            return normalizeEventTimeBeforeResponse(firstValidTime(legacySendTime), responseTime);
        }

        // 5. C端小程序蓝牙开锁 / 对时 / 激活属于“下发类日志”。
        // 这类日志没有门锁回包中的真实 UTC 事件时间，但页面需要看到“本次指令触发时间”，
        // 所以用 profileapi 传来的 sendTime；老数据没有 sendTime 时，再用 lkl-admin 入库响应时间兜底。
        // 注意：这里不会解析 A4 报文中的 validUtc，避免把“有效期截止时间”误当成门锁发生时间。
        if (type != null && type == 1) {
            return normalizeEventTimeBeforeResponse(firstValidTime(legacySendTime, responseTime), responseTime);
        }
        return null;
    }

    private LocalDateTime firstValidTime(LocalDateTime... values) {
        if (values == null) {
            return null;
        }
        for (LocalDateTime value : values) {
            if (isValidTime(value)) {
                return value;
            }
        }
        return null;
    }

    private boolean isValidTime(LocalDateTime value) {
        return value != null && value.getYear() >= MIN_VALID_TIME_YEAR;
    }

    /**
     * 门锁发生时间必须早于或等于服务器响应/入库时间。
     *
     * <p>如果解析出的时间晚于响应时间，通常说明误取了 A4 的 validUtc（有效期截止时间）
     * 或设备时间异常；这类值不写入 lock_event_time，避免页面展示“发生时间晚于响应时间”。</p>
     */
    private LocalDateTime normalizeEventTimeBeforeResponse(LocalDateTime eventTime, LocalDateTime responseTime) {
        if (!isValidTime(eventTime)) {
            return null;
        }
        if (isValidTime(responseTime) && eventTime.isAfter(responseTime)) {
            long aheadSeconds = Duration.between(responseTime, eventTime).getSeconds();
            // 设备/RCU 时间偶尔会比服务器时间快几秒。为了满足“门锁发生时间必须早于响应时间”，
            // 小范围偏差直接压到响应时间前 1 秒；如果偏差很大，仍视为异常时间，不写入。
            if (aheadSeconds >= 0 && aheadSeconds <= 120) {
                return responseTime.minusSeconds(1);
            }
            return null;
        }
        return eventTime;
    }

    private boolean isEventLogCommand(String cmd) {
        if (StrUtil.isBlank(cmd)) {
            return false;
        }
        String value = cmd.trim().toUpperCase();
        return "B0".equals(value) || "B1".equals(value) || "B4".equals(value)
                || "B5".equals(value) || "BROADCAST".equals(value) || value.contains("物理记录");
    }

    private LocalDateTime parseEventTimeFromText(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        Matcher eventMatcher = EVENT_DATE_TIME_PATTERN.matcher(text);
        while (eventMatcher.find()) {
            LocalDateTime parsed = parsePlainDateTime(eventMatcher.group(1));
            if (isValidTime(parsed)) {
                return parsed;
            }
        }

        // 兼容极少量老描述没有字段名前缀的情况，但要排除 A4 有效期相关文本。
        if (StrUtil.containsAnyIgnoreCase(text, "有效期", "截止时间", "validUtc")) {
            return null;
        }
        Matcher matcher = PLAIN_DATE_TIME_PATTERN.matcher(text);
        while (matcher.find()) {
            LocalDateTime parsed = parsePlainDateTime(matcher.group(1));
            if (isValidTime(parsed)) {
                return parsed;
            }
        }
        return null;
    }

    private LocalDateTime parsePlainDateTime(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.replace('/', '-').replace('T', ' '), NORMAL_DATE_TIME_FORMATTER);
        } catch (Exception ex) {
            return null;
        }
    }

    private LocalDateTime parseEventTimeFromHex(String text) {
        String utcHex = extractEventUtcHex(text);
        if (StrUtil.isBlank(utcHex)) {
            return null;
        }
        try {
            long second = Long.parseUnsignedLong(utcHex, 16);
            if (second <= 0) {
                return null;
            }
            LocalDateTime beijingTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(second), CHINA_ZONE_ID);
            return isValidTime(beijingTime) ? beijingTime : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private String extractEventUtcHex(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        String clean = text.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .toUpperCase();
        Matcher matcher = HEX_PACKET_PATTERN.matcher(clean);
        while (matcher.find()) {
            String utcHex = eventUtcHexByPacket(matcher.group());
            if (StrUtil.isNotBlank(utcHex)) {
                return utcHex;
            }
        }
        return null;
    }

    private String eventUtcHexByPacket(String hex) {
        if (StrUtil.isBlank(hex)) {
            return null;
        }
        if (hex.startsWith("B0") && hex.length() >= 26) {
            return hex.substring(18, 26);
        }
        if ((hex.startsWith("B1") || hex.startsWith("B5")) && hex.length() >= 10) {
            return hex.substring(2, 10);
        }
        if (hex.startsWith("B4") && hex.length() >= 22) {
            return hex.substring(14, 22);
        }
        if ((hex.startsWith("0000") || hex.startsWith("0001")) && hex.length() >= 38) {
            return hex.substring(30, 38);
        }
        return null;
    }

    private String joinText(String... values) {
        if (values == null || values.length == 0) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String value : values) {
            if (StrUtil.isBlank(value)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('，');
            }
            sb.append(value);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    /**
     * 统一写入门锁日志“上传用户”。
     *
     * <p>如果调用方已明确传 phone/user，则原样保存；如果是后台 RCU 下发日志但调用方漏传，
     * 则兜底使用当前登录 username，避免页面“上传用户”为空。</p>
     */
    private String resolveUploadUser(LogSaveReqVO reqVO) {
        if (reqVO == null) {
            return null;
        }
        String uploadUser = StrUtil.trimToNull(reqVO.getPhone());
        if (StrUtil.isNotBlank(uploadUser)) {
            return uploadUser;
        }
        String platformSource = LockLogPlatformConstants.normalizePlatformSource(
                reqVO.getPlatformSource(), reqVO.getLogScene(), reqVO.getCmd(), reqVO.getSource(), reqVO.getDescription());
        boolean beancommSend = StrUtil.equalsIgnoreCase(reqVO.getLogScene(), "BEANCOMM_SEND")
                || ((StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_BEANCOMM)
                || StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_C_CLIENT_RCU)
                || StrUtil.equalsIgnoreCase(platformSource, LockLogPlatformConstants.PLATFORM_ADMIN_RCU))
                && Integer.valueOf(1).equals(reqVO.getType())
                && StrUtil.containsIgnoreCase(StrUtil.nullToDefault(reqVO.getSource(), ""), "RCU"));
        if (beancommSend) {
            return currentUsername();
        }
        return null;
    }

    private String currentUsername() {
        try {
            return SecurityFrameworkUtils.getLoginUsername();
        } catch (Exception ex) {
            return null;
        }
    }
}