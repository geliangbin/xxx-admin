package com.nexloko.lkl.module.system.dal.mongo.logger;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.biz.system.logger.dto.OperateLogCreateReqDTO;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.framework.tenant.core.context.TenantContextHolder;
import com.nexloko.lkl.module.system.api.logger.dto.OperateLogPageReqDTO;
import com.nexloko.lkl.module.system.controller.admin.logger.vo.operatelog.OperateLogPageReqVO;
import com.nexloko.lkl.module.system.dal.dataobject.logger.OperateLogDO;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 操作日志 MongoDB 仓储。
 *
 * <p>改造目标：后台操作日志不再写入 MySQL 的 system_operate_log 表，统一写入 MongoDB 的
 * system_operate_log 集合，避免高频后台查询/操作日志持续膨胀 MySQL。</p>
 *
 * <p>字段命名说明：MongoDB 内部使用 snake_case，返回给业务层时再转换成原来的 OperateLogDO，
 * 这样 Controller、VO、前端列表、详情、导出都可以保持原接口不变。</p>
 */
@Repository
public class OperateLogMongoRepository {

    public static final String COLLECTION_NAME = "system_operate_log";
    private static final Logger log = LoggerFactory.getLogger(OperateLogMongoRepository.class);
    private static final long SLOW_QUERY_MS = 500L;

    /** 后台展示与历史 MySQL create_time 一致，统一按东八区处理。 */
    private static final ZoneId CHINA_ZONE_ID = ZoneId.of("Asia/Shanghai");

    @Resource
    private MongoTemplate mongoTemplate;

    /**
     * 写入操作日志。
     *
     * @param createReqDTO 操作日志创建参数
     * @return Mongo 业务日志 ID
     */
    public Long insert(OperateLogCreateReqDTO createReqDTO) {
        if (createReqDTO == null) {
            return null;
        }

        Long id = IdUtil.getSnowflakeNextId();
        LocalDateTime now = LocalDateTime.now(CHINA_ZONE_ID);
        String creator = currentUsername(String.valueOf(createReqDTO.getUserId()));

        Document document = new Document();
        document.put("id", id);
        document.put("trace_id", createReqDTO.getTraceId());
        document.put("operation_id", createReqDTO.getOperationId());
        document.put("store_id", createReqDTO.getStoreId());
        document.put("scope_type", createReqDTO.getScopeType());
        document.put("operation_type", createReqDTO.getOperationType());
        document.put("operation_result", createReqDTO.getOperationResult());
        document.put("user_id", createReqDTO.getUserId());
        document.put("user_type", createReqDTO.getUserType());
        document.put("type", createReqDTO.getType());
        document.put("sub_type", createReqDTO.getSubType());
        document.put("biz_id", createReqDTO.getBizId());
        document.put("action", createReqDTO.getAction());
        document.put("extra", createReqDTO.getExtra());
        document.put("request_method", createReqDTO.getRequestMethod());
        document.put("request_url", createReqDTO.getRequestUrl());
        document.put("user_ip", createReqDTO.getUserIp());
        document.put("user_agent", createReqDTO.getUserAgent());
        document.put("tenant_id", createReqDTO.getTenantId() != null ? createReqDTO.getTenantId() : TenantContextHolder.getTenantId());
        document.put("creator", creator);
        document.put("updater", creator);
        document.put("create_time", toDate(now));
        document.put("update_time", toDate(now));
        document.put("deleted", false);

        mongoTemplate.insert(document, COLLECTION_NAME);
        return id;
    }

    public OperateLogDO selectById(Long id) {
        throw new UnsupportedOperationException("操作日志详情查询必须指定门店");
    }

    /** User-facing details require an explicit authorized store ID. */
    public OperateLogDO selectById(Long id, Long storeId) {
        return selectById(id, storeId, false);
    }

    public OperateLogDO selectById(Long id, Long storeId, boolean global) {
        if (id == null || (!global && storeId == null)) return null;
        Query query = buildBusinessIdQuery(id);
        if (global) {
            query.addCriteria(Criteria.where("scope_type").is("GLOBAL"));
        } else {
            query.addCriteria(Criteria.where("store_id").is(storeId));
        }
        return toOperateLogDO(mongoTemplate.findOne(query, Document.class, COLLECTION_NAME));
    }

    public PageResult<OperateLogDO> selectPage(OperateLogPageReqVO reqVO) {
        long startNs = System.nanoTime();
        Query countQuery = buildPageQuery(reqVO);
        long total = mongoTemplate.count(countQuery, COLLECTION_NAME);
        long countMs = (System.nanoTime() - startNs) / 1_000_000;
        if (total <= 0) {
            return PageResult.empty();
        }

        Query pageQuery = buildPageQuery(reqVO).with(defaultSort());
        pageQuery.fields().exclude("extra").exclude("user_agent").exclude("userAgent").exclude("request_url").exclude("requestUrl");
        long findStartNs = System.nanoTime();
        applyPage(pageQuery, reqVO == null ? null : reqVO.getPageNo(), reqVO == null ? null : reqVO.getPageSize());

        List<Document> documents = mongoTemplate.find(pageQuery, Document.class, COLLECTION_NAME);
        long findMs = (System.nanoTime() - findStartNs) / 1_000_000;
        if (countMs + findMs >= SLOW_QUERY_MS) {
            log.warn("[operate-log][slow-page] scope={} storeId={} countMs={} findMs={} total={} pageNo={} pageSize={}",
                    reqVO.getScopeType(), reqVO.getStoreId(), countMs, findMs, total, reqVO.getPageNo(), reqVO.getPageSize());
        }
        List<OperateLogDO> list = documents.stream()
                .map(this::toOperateLogDO)
                .collect(Collectors.toList());
        return new PageResult<>(list, total);
    }

    public PageResult<OperateLogDO> selectPage(OperateLogPageReqDTO reqDTO) {
        Query countQuery = buildPageQuery(reqDTO);
        long total = mongoTemplate.count(countQuery, COLLECTION_NAME);
        if (total <= 0) {
            return PageResult.empty();
        }

        Query pageQuery = buildPageQuery(reqDTO).with(defaultSort());
        applyPage(pageQuery, reqDTO == null ? null : reqDTO.getPageNo(), reqDTO == null ? null : reqDTO.getPageSize());

        List<Document> documents = mongoTemplate.find(pageQuery, Document.class, COLLECTION_NAME);
        List<OperateLogDO> list = documents.stream()
                .map(this::toOperateLogDO)
                .collect(Collectors.toList());
        return new PageResult<>(list, total);
    }

    private Query buildBusinessIdQuery(Long id) {
        List<Criteria> criteriaList = baseCriteriaList();
        criteriaList.add(new Criteria().orOperator(
                Criteria.where("id").is(id),
                Criteria.where("mysql_id").is(id),
                Criteria.where("mysqlId").is(id)
        ));
        return toQuery(criteriaList);
    }

    private Query buildPageQuery(OperateLogPageReqVO reqVO) {
        List<Criteria> criteriaList = baseCriteriaList();
        if (reqVO != null) {
            // Only explicit platform-audit queries can see global audit events.
            if ("GLOBAL".equals(reqVO.getScopeType())) {
                add(criteriaList, Criteria.where("scope_type").is("GLOBAL"));
            } else {
                // Fail closed for a missing store context or legacy unassigned records.
                add(criteriaList, Criteria.where("store_id").is(reqVO.getStoreId() == null ? -1L : reqVO.getStoreId()));
            }
            add(criteriaList, eqAny(reqVO.getOperationType(), "operation_type", "operationType"));
            add(criteriaList, eqAny(reqVO.getRequestMethod(), "request_method", "requestMethod"));
            add(criteriaList, eqAny(reqVO.getUserId(), "user_id", "userId"));
            add(criteriaList, eqAny(reqVO.getBizId(), "biz_id", "bizId"));
            add(criteriaList, regexAny(reqVO.getType(), "type"));
            add(criteriaList, regexAny(reqVO.getSubType(), "sub_type", "subType"));
            add(criteriaList, regexAny(reqVO.getAction(), "action"));
            addTimeRange(criteriaList, reqVO.getCreateTime(), "create_time", "createTime");
        }
        return toQuery(criteriaList);
    }

    private Query buildPageQuery(OperateLogPageReqDTO reqDTO) {
        List<Criteria> criteriaList = baseCriteriaList();
        if (reqDTO != null) {
            add(criteriaList, eqAny(reqDTO.getUserId(), "user_id", "userId"));
            add(criteriaList, eqAny(reqDTO.getBizId(), "biz_id", "bizId"));
            add(criteriaList, eqAny(reqDTO.getType(), "type"));
        }
        return toQuery(criteriaList);
    }

    private List<Criteria> baseCriteriaList() {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(new Criteria().orOperator(
                Criteria.where("deleted").exists(false),
                Criteria.where("deleted").is(false)
        ));

        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId != null && !TenantContextHolder.isIgnore()) {
            criteriaList.add(new Criteria().orOperator(
                    Criteria.where("tenant_id").is(tenantId),
                    Criteria.where("tenantId").is(tenantId)
            ));
        }
        return criteriaList;
    }

    private Criteria eqAny(Object value, String... fieldNames) {
        if (value == null) {
            return null;
        }
        List<Criteria> criteriaList = new ArrayList<>();
        for (String fieldName : fieldNames) {
            criteriaList.add(Criteria.where(fieldName).is(value));
        }
        return criteriaList.size() == 1 ? criteriaList.get(0)
                : new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    private Criteria regexAny(String value, String... fieldNames) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        Pattern pattern = Pattern.compile(Pattern.quote(value.trim()), Pattern.CASE_INSENSITIVE);
        List<Criteria> criteriaList = new ArrayList<>();
        for (String fieldName : fieldNames) {
            criteriaList.add(Criteria.where(fieldName).regex(pattern));
        }
        return criteriaList.size() == 1 ? criteriaList.get(0)
                : new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    private void addTimeRange(List<Criteria> criteriaList, LocalDateTime[] range, String... fieldNames) {
        if (range == null || range.length == 0 || (range[0] == null && (range.length < 2 || range[1] == null))) {
            return;
        }

        Date beginDate = range[0] == null ? null : toDate(range[0]);
        Date endDate = range.length < 2 || range[1] == null ? null : toDate(range[1]);
        List<Criteria> orList = new ArrayList<>();
        for (String fieldName : fieldNames) {
            Criteria criteria = Criteria.where(fieldName);
            if (beginDate != null) {
                criteria = criteria.gte(beginDate);
            }
            if (endDate != null) {
                criteria = criteria.lte(endDate);
            }
            orList.add(criteria);
        }
        add(criteriaList, orList.size() == 1 ? orList.get(0) : new Criteria().orOperator(orList.toArray(new Criteria[0])));
    }

    private Query toQuery(List<Criteria> criteriaList) {
        List<Criteria> realCriteriaList = criteriaList == null ? Collections.emptyList() : criteriaList.stream()
                .filter(item -> item != null)
                .collect(Collectors.toList());
        if (realCriteriaList.isEmpty()) {
            return new Query();
        }
        return new Query(new Criteria().andOperator(realCriteriaList.toArray(new Criteria[0])));
    }

    private void add(List<Criteria> criteriaList, Criteria criteria) {
        if (criteria != null) {
            criteriaList.add(criteria);
        }
    }

    private Sort defaultSort() {
        return Sort.by(Sort.Direction.DESC, "create_time", "id");
    }

    private void applyPage(Query query, Integer pageNo, Integer pageSize) {
        if (query == null || PageParam.PAGE_SIZE_NONE.equals(pageSize)) {
            return;
        }
        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        query.skip((long) (safePageNo - 1) * safePageSize).limit(safePageSize);
    }

    private OperateLogDO toOperateLogDO(Document document) {
        if (document == null) {
            return null;
        }
        OperateLogDO log = new OperateLogDO();
        log.setId(getLong(document, "id", "mysql_id", "mysqlId"));
        log.setTraceId(getString(document, "trace_id", "traceId"));
        log.setOperationId(getString(document, "operation_id", "operationId"));
        log.setStoreId(getLong(document, "store_id", "storeId"));
        log.setScopeType(getString(document, "scope_type", "scopeType"));
        log.setOperationType(getString(document, "operation_type", "operationType"));
        log.setOperationResult(getString(document, "operation_result", "operationResult"));
        log.setUserId(getLong(document, "user_id", "userId"));
        log.setUserType(getInteger(document, "user_type", "userType"));
        log.setType(getString(document, "type"));
        log.setSubType(getString(document, "sub_type", "subType"));
        log.setBizId(getLong(document, "biz_id", "bizId"));
        log.setAction(getString(document, "action"));
        log.setExtra(getString(document, "extra"));
        log.setRequestMethod(getString(document, "request_method", "requestMethod"));
        log.setRequestUrl(getString(document, "request_url", "requestUrl"));
        log.setUserIp(getString(document, "user_ip", "userIp"));
        log.setUserAgent(getString(document, "user_agent", "userAgent"));
        log.setCreator(getString(document, "creator"));
        log.setUpdater(getString(document, "updater"));
        log.setCreateTime(toLocalDateTime(getFirst(document, "create_time", "createTime")));
        log.setUpdateTime(toLocalDateTime(getFirst(document, "update_time", "updateTime")));
        Boolean deleted = getBoolean(document, "deleted");
        log.setDeleted(Boolean.TRUE.equals(deleted));
        return log;
    }

    private Object getFirst(Document document, String... keys) {
        for (String key : keys) {
            if (document.containsKey(key)) {
                return document.get(key);
            }
        }
        return null;
    }

    private String getString(Document document, String... keys) {
        Object value = getFirst(document, keys);
        return value == null ? null : String.valueOf(value);
    }

    private Long getLong(Document document, String... keys) {
        Object value = getFirst(document, keys);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return value == null || StrUtil.isBlank(String.valueOf(value)) ? null : Long.valueOf(String.valueOf(value));
    }

    private Integer getInteger(Document document, String... keys) {
        Object value = getFirst(document, keys);
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return value == null || StrUtil.isBlank(String.valueOf(value)) ? null : Integer.valueOf(String.valueOf(value));
    }

    private Boolean getBoolean(Document document, String key) {
        Object value = getFirst(document, key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return value == null ? null : Boolean.valueOf(String.valueOf(value));
    }

    private Date toDate(LocalDateTime localDateTime) {
        return localDateTime == null ? null : Date.from(localDateTime.atZone(CHINA_ZONE_ID).toInstant());
    }

    private LocalDateTime toLocalDateTime(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof LocalDateTime) {
            return (LocalDateTime) value;
        }
        if (value instanceof Date) {
            return LocalDateTime.ofInstant(((Date) value).toInstant(), CHINA_ZONE_ID);
        }
        String text = String.valueOf(value);
        if (StrUtil.isBlank(text)) {
            return null;
        }
        return LocalDateTime.parse(text.replace(' ', 'T'));
    }

    private String currentUsername(String defaultValue) {
        String username = SecurityFrameworkUtils.getLoginUsername();
        return StrUtil.blankToDefault(username, StrUtil.blankToDefault(defaultValue, "system"));
    }
}
