package com.nexloko.lkl.module.infra.dal.mongo.job;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.infra.controller.admin.job.vo.log.JobLogPageReqVO;
import com.nexloko.lkl.module.infra.dal.dataobject.job.JobLogDO;
import org.bson.Document;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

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
 * 定时任务日志 MongoDB 仓储。
 *
 * <p>改造目标：任务执行日志不再写入 MySQL 的 infra_job_log 表，统一写入 MongoDB 的
 * infra_job_log 集合，避免分钟级定时任务持续膨胀 MySQL。</p>
 */
@Repository
public class JobLogMongoRepository {

    public static final String COLLECTION_NAME = "infra_job_log";

    /** 后台展示与历史 MySQL 时间一致，统一按东八区处理。 */
    private static final ZoneId CHINA_ZONE_ID = ZoneId.of("Asia/Shanghai");

    @Resource
    private MongoTemplate mongoTemplate;

    public Long insert(JobLogDO log) {
        if (log == null) {
            return null;
        }
        Long id = log.getId() != null ? log.getId() : IdUtil.getSnowflakeNextId();
        LocalDateTime now = LocalDateTime.now(CHINA_ZONE_ID);
        String operator = currentUsername("job");

        Document document = new Document();
        document.put("id", id);
        document.put("job_id", log.getJobId());
        document.put("handler_name", log.getHandlerName());
        document.put("handler_param", log.getHandlerParam());
        document.put("execute_index", log.getExecuteIndex());
        document.put("begin_time", toDate(log.getBeginTime()));
        document.put("end_time", toDate(log.getEndTime()));
        document.put("duration", log.getDuration());
        document.put("status", log.getStatus());
        document.put("result", log.getResult());
        document.put("creator", operator);
        document.put("updater", operator);
        document.put("create_time", toDate(now));
        document.put("update_time", toDate(now));
        document.put("deleted", false);

        mongoTemplate.insert(document, COLLECTION_NAME);
        return id;
    }

    public boolean updateResult(Long id, LocalDateTime endTime, Integer duration, Integer status, String result) {
        if (id == null) {
            return false;
        }
        Query query = buildBusinessIdQuery(id);
        Update update = new Update()
                .set("end_time", toDate(endTime))
                .set("duration", duration)
                .set("status", status)
                .set("result", result)
                .set("update_time", toDate(LocalDateTime.now(CHINA_ZONE_ID)))
                .set("updater", currentUsername("job"));
        return mongoTemplate.updateFirst(query, update, COLLECTION_NAME).getMatchedCount() > 0;
    }

    public Integer deleteByCreateTimeLt(LocalDateTime expireDate, Integer limit) {
        if (expireDate == null || limit == null || limit <= 0) {
            return 0;
        }
        Query findQuery = new Query(Criteria.where("create_time").lt(toDate(expireDate)))
                .with(Sort.by(Sort.Direction.ASC, "create_time"))
                .limit(limit);
        findQuery.fields().include("_id");
        List<Document> documents = mongoTemplate.find(findQuery, Document.class, COLLECTION_NAME);
        if (documents.isEmpty()) {
            return 0;
        }
        List<Object> objectIds = documents.stream()
                .map(document -> document.get("_id"))
                .collect(Collectors.toList());
        Query removeQuery = new Query(Criteria.where("_id").in(objectIds));
        return (int) mongoTemplate.remove(removeQuery, COLLECTION_NAME).getDeletedCount();
    }

    public JobLogDO selectById(Long id) {
        if (id == null) {
            return null;
        }
        Document document = mongoTemplate.findOne(buildBusinessIdQuery(id), Document.class, COLLECTION_NAME);
        return toJobLogDO(document);
    }

    public PageResult<JobLogDO> selectPage(JobLogPageReqVO reqVO) {
        Query countQuery = buildPageQuery(reqVO);
        long total = mongoTemplate.count(countQuery, COLLECTION_NAME);
        if (total <= 0) {
            return PageResult.empty();
        }

        Query pageQuery = buildPageQuery(reqVO).with(defaultSort());
        applyPage(pageQuery, reqVO == null ? null : reqVO.getPageNo(), reqVO == null ? null : reqVO.getPageSize());

        List<Document> documents = mongoTemplate.find(pageQuery, Document.class, COLLECTION_NAME);
        List<JobLogDO> list = documents.stream()
                .map(this::toJobLogDO)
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

    private Query buildPageQuery(JobLogPageReqVO reqVO) {
        List<Criteria> criteriaList = baseCriteriaList();
        if (reqVO != null) {
            add(criteriaList, eqAny(reqVO.getJobId(), "job_id", "jobId"));
            add(criteriaList, regexAny(reqVO.getHandlerName(), "handler_name", "handlerName"));
            add(criteriaList, timeGte(reqVO.getBeginTime(), "begin_time", "beginTime"));
            add(criteriaList, timeLte(reqVO.getEndTime(), "end_time", "endTime"));
            add(criteriaList, eqAny(reqVO.getStatus(), "status"));
        }
        return toQuery(criteriaList);
    }

    private List<Criteria> baseCriteriaList() {
        List<Criteria> criteriaList = new ArrayList<>();
        criteriaList.add(new Criteria().orOperator(
                Criteria.where("deleted").exists(false),
                Criteria.where("deleted").is(false)
        ));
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

    private Criteria timeGte(LocalDateTime value, String... fieldNames) {
        if (value == null) {
            return null;
        }
        Date date = toDate(value);
        List<Criteria> criteriaList = new ArrayList<>();
        for (String fieldName : fieldNames) {
            criteriaList.add(Criteria.where(fieldName).gte(date));
        }
        return criteriaList.size() == 1 ? criteriaList.get(0)
                : new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
    }

    private Criteria timeLte(LocalDateTime value, String... fieldNames) {
        if (value == null) {
            return null;
        }
        Date date = toDate(value);
        List<Criteria> criteriaList = new ArrayList<>();
        for (String fieldName : fieldNames) {
            criteriaList.add(Criteria.where(fieldName).lte(date));
        }
        return criteriaList.size() == 1 ? criteriaList.get(0)
                : new Criteria().orOperator(criteriaList.toArray(new Criteria[0]));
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
        return Sort.by(Sort.Direction.DESC, "begin_time", "id");
    }

    private void applyPage(Query query, Integer pageNo, Integer pageSize) {
        if (query == null || PageParam.PAGE_SIZE_NONE.equals(pageSize)) {
            return;
        }
        int safePageNo = pageNo == null || pageNo < 1 ? 1 : pageNo;
        int safePageSize = pageSize == null || pageSize < 1 ? 10 : pageSize;
        query.skip((long) (safePageNo - 1) * safePageSize).limit(safePageSize);
    }

    private JobLogDO toJobLogDO(Document document) {
        if (document == null) {
            return null;
        }
        JobLogDO log = new JobLogDO();
        log.setId(getLong(document, "id", "mysql_id", "mysqlId"));
        log.setJobId(getLong(document, "job_id", "jobId"));
        log.setHandlerName(getString(document, "handler_name", "handlerName"));
        log.setHandlerParam(getString(document, "handler_param", "handlerParam"));
        log.setExecuteIndex(getInteger(document, "execute_index", "executeIndex"));
        log.setBeginTime(toLocalDateTime(getFirst(document, "begin_time", "beginTime")));
        log.setEndTime(toLocalDateTime(getFirst(document, "end_time", "endTime")));
        log.setDuration(getInteger(document, "duration"));
        log.setStatus(getInteger(document, "status"));
        log.setResult(getString(document, "result"));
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
        return StrUtil.blankToDefault(username, StrUtil.blankToDefault(defaultValue, "job"));
    }
}
