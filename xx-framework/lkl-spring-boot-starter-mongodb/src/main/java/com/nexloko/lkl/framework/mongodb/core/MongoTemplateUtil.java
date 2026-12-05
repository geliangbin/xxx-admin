package com.nexloko.lkl.framework.mongodb.core;

import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.query.BasicQuery;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.lang.reflect.Modifier;
import java.util.*;

/**
 * MongoDB 通用 CRUD 工具组件。
 *
 * <p>设计目的：</p>
 * <ul>
 *     <li>统一封装 MongoTemplate，业务层不用到处写重复 CRUD 代码。</li>
 *     <li>同时支持实体集合和动态集合名，方便后续做日志按月分表，例如 lock_log_202606。</li>
 *     <li>兼容 Spring Boot 2.5.x / Java 8。</li>
 * </ul>
 */
public class MongoTemplateUtil {

    private static final int DEFAULT_PAGE_NO = 1;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 500;

    private final MongoTemplate mongoTemplate;

    public MongoTemplateUtil(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /**
     * 获取原生 MongoTemplate，复杂聚合或特殊操作可以直接使用。
     */
    public MongoTemplate getMongoTemplate() {
        return mongoTemplate;
    }

    // =========================
    // 新增 / 保存
    // =========================

    /**
     * 保存文档：有 _id 则覆盖保存，没有 _id 则新增。
     */
    public <T> T save(T entity) {
        checkEntity(entity);
        return mongoTemplate.save(entity);
    }

    /**
     * 保存到指定集合：适合动态集合名。
     */
    public <T> T save(T entity, String collectionName) {
        checkEntity(entity);
        checkCollectionName(collectionName);
        return mongoTemplate.save(entity, collectionName);
    }

    /**
     * 批量 save：逐条 upsert，适合可能存在 _id 的数据。
     */
    public <T> List<T> saveBatch(Collection<T> entities) {
        if (CollectionUtils.isEmpty(entities)) {
            return Collections.emptyList();
        }
        List<T> result = new ArrayList<T>(entities.size());
        for (T entity : entities) {
            result.add(save(entity));
        }
        return result;
    }

    /**
     * 批量 save 到指定集合：逐条 upsert。
     */
    public <T> List<T> saveBatch(Collection<T> entities, String collectionName) {
        if (CollectionUtils.isEmpty(entities)) {
            return Collections.emptyList();
        }
        checkCollectionName(collectionName);
        List<T> result = new ArrayList<T>(entities.size());
        for (T entity : entities) {
            result.add(save(entity, collectionName));
        }
        return result;
    }

    /**
     * insert 新增：如果 _id 已存在会抛 DuplicateKeyException。
     */
    public <T> T insert(T entity) {
        checkEntity(entity);
        return mongoTemplate.insert(entity);
    }

    /**
     * insert 新增到指定集合：如果 _id 已存在会抛 DuplicateKeyException。
     */
    public <T> T insert(T entity, String collectionName) {
        checkEntity(entity);
        checkCollectionName(collectionName);
        return mongoTemplate.insert(entity, collectionName);
    }

    /**
     * 批量 insert：性能高，但要求数据都是新数据。
     */
    public <T> Collection<T> insertBatch(Collection<T> entities, Class<T> entityClass) {
        if (CollectionUtils.isEmpty(entities)) {
            return Collections.emptyList();
        }
        checkClass(entityClass);
        return mongoTemplate.insert(entities, entityClass);
    }

    /**
     * 批量 insert 到指定集合：性能高，但要求数据都是新数据。
     */
    public <T> Collection<T> insertBatch(Collection<T> entities, String collectionName) {
        if (CollectionUtils.isEmpty(entities)) {
            return Collections.emptyList();
        }
        checkCollectionName(collectionName);
        return mongoTemplate.insert(entities, collectionName);
    }

    /**
     * 批量插入，走 BulkOperations，适合日志类高频写入。
     */
    public <T> void bulkInsert(Collection<T> entities, Class<T> entityClass) {
        if (CollectionUtils.isEmpty(entities)) {
            return;
        }
        checkClass(entityClass);
        BulkOperations bulkOperations = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, entityClass);
        bulkOperations.insert(new ArrayList<T>(entities));
        bulkOperations.execute();
    }

    /**
     * 批量插入到指定集合，走 BulkOperations。
     */
    public <T> void bulkInsert(Collection<T> entities, String collectionName) {
        if (CollectionUtils.isEmpty(entities)) {
            return;
        }
        checkCollectionName(collectionName);
        BulkOperations bulkOperations = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, collectionName);
        bulkOperations.insert(new ArrayList<T>(entities));
        bulkOperations.execute();
    }

    // =========================
    // 查询
    // =========================

    public <T> T findById(Object id, Class<T> entityClass) {
        checkId(id);
        checkClass(entityClass);
        return mongoTemplate.findById(id, entityClass);
    }

    public <T> T findById(Object id, Class<T> entityClass, String collectionName) {
        checkId(id);
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.findById(id, entityClass, collectionName);
    }

    public <T> List<T> findAll(Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.findAll(entityClass);
    }

    public <T> List<T> findAll(Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.findAll(entityClass, collectionName);
    }

    public <T> T findOne(Query query, Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.find(safeQuery(query).limit(1), entityClass).stream().findFirst().orElse(null);
    }

    public <T> T findOne(Query query, Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.find(safeQuery(query).limit(1), entityClass, collectionName).stream().findFirst().orElse(null);
    }

    public <T> List<T> findList(Query query, Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.find(safeQuery(query), entityClass);
    }

    public <T> List<T> findList(Query query, Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.find(safeQuery(query), entityClass, collectionName);
    }

    public <T> long count(Query query, Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.count(safeCountQuery(query), entityClass);
    }

    public <T> long count(Query query, Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.count(safeCountQuery(query), entityClass, collectionName);
    }

    public <T> boolean existsById(Object id, Class<T> entityClass) {
        return exists(Query.query(Criteria.where("_id").is(id)), entityClass);
    }

    public <T> boolean existsById(Object id, Class<T> entityClass, String collectionName) {
        return exists(Query.query(Criteria.where("_id").is(id)), entityClass, collectionName);
    }

    public <T> boolean exists(Query query, Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.exists(safeQuery(query), entityClass);
    }

    public <T> boolean exists(Query query, Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.exists(safeQuery(query), entityClass, collectionName);
    }

    public <T> MongoPageResult<T> page(Query query, Class<T> entityClass, Integer pageNo, Integer pageSize) {
        checkClass(entityClass);
        int safePageNo = safePageNo(pageNo);
        int safePageSize = safePageSize(pageSize);
        long total = count(query, entityClass);
        if (total <= 0) {
            return MongoPageResult.empty(safePageNo, safePageSize);
        }
        Query pageQuery = safePageQuery(query, safePageNo, safePageSize);
        List<T> records = mongoTemplate.find(pageQuery, entityClass);
        return new MongoPageResult<T>(safePageNo, safePageSize, total, records);
    }

    public <T> MongoPageResult<T> page(Query query, Class<T> entityClass, String collectionName,
                                       Integer pageNo, Integer pageSize) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        int safePageNo = safePageNo(pageNo);
        int safePageSize = safePageSize(pageSize);
        long total = count(query, entityClass, collectionName);
        if (total <= 0) {
            return MongoPageResult.empty(safePageNo, safePageSize);
        }
        Query pageQuery = safePageQuery(query, safePageNo, safePageSize);
        List<T> records = mongoTemplate.find(pageQuery, entityClass, collectionName);
        return new MongoPageResult<T>(safePageNo, safePageSize, total, records);
    }

    // =========================
    // 修改
    // =========================

    public UpdateResult updateById(Object id, Map<String, Object> updateValues, Class<?> entityClass) {
        return updateFirst(Query.query(Criteria.where("_id").is(id)), updateValues, entityClass);
    }

    public UpdateResult updateById(Object id, Map<String, Object> updateValues, Class<?> entityClass, String collectionName) {
        return updateFirst(Query.query(Criteria.where("_id").is(id)), updateValues, entityClass, collectionName);
    }

    public UpdateResult updateById(Object id, Object updateEntity, Class<?> entityClass) {
        Map<String, Object> updateValues = entityToUpdateMap(updateEntity, true);
        return updateById(id, updateValues, entityClass);
    }

    public UpdateResult updateById(Object id, Object updateEntity, Class<?> entityClass, String collectionName) {
        Map<String, Object> updateValues = entityToUpdateMap(updateEntity, true);
        return updateById(id, updateValues, entityClass, collectionName);
    }

    public UpdateResult updateFirst(Query query, Map<String, Object> updateValues, Class<?> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.updateFirst(safeQuery(query), buildUpdate(updateValues, true), entityClass);
    }

    public UpdateResult updateFirst(Query query, Map<String, Object> updateValues, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.updateFirst(safeQuery(query), buildUpdate(updateValues, true), entityClass, collectionName);
    }

    public UpdateResult updateFirst(Query query, Update update, Class<?> entityClass) {
        checkClass(entityClass);
        checkUpdate(update);
        return mongoTemplate.updateFirst(safeQuery(query), update, entityClass);
    }

    public UpdateResult updateFirst(Query query, Update update, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        checkUpdate(update);
        return mongoTemplate.updateFirst(safeQuery(query), update, entityClass, collectionName);
    }

    public UpdateResult updateMulti(Query query, Map<String, Object> updateValues, Class<?> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.updateMulti(safeQuery(query), buildUpdate(updateValues, true), entityClass);
    }

    public UpdateResult updateMulti(Query query, Map<String, Object> updateValues, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.updateMulti(safeQuery(query), buildUpdate(updateValues, true), entityClass, collectionName);
    }

    public UpdateResult updateMulti(Query query, Update update, Class<?> entityClass) {
        checkClass(entityClass);
        checkUpdate(update);
        return mongoTemplate.updateMulti(safeQuery(query), update, entityClass);
    }

    public UpdateResult updateMulti(Query query, Update update, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        checkUpdate(update);
        return mongoTemplate.updateMulti(safeQuery(query), update, entityClass, collectionName);
    }

    public UpdateResult upsert(Query query, Map<String, Object> updateValues, Class<?> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.upsert(safeQuery(query), buildUpdate(updateValues, true), entityClass);
    }

    public UpdateResult upsert(Query query, Map<String, Object> updateValues, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.upsert(safeQuery(query), buildUpdate(updateValues, true), entityClass, collectionName);
    }

    public UpdateResult upsert(Query query, Update update, Class<?> entityClass) {
        checkClass(entityClass);
        checkUpdate(update);
        return mongoTemplate.upsert(safeQuery(query), update, entityClass);
    }

    public UpdateResult upsert(Query query, Update update, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        checkUpdate(update);
        return mongoTemplate.upsert(safeQuery(query), update, entityClass, collectionName);
    }

    public <T> T findAndModify(Query query, Update update, Class<T> entityClass, boolean returnNew) {
        checkClass(entityClass);
        checkUpdate(update);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(returnNew);
        return mongoTemplate.findAndModify(safeQuery(query), update, options, entityClass);
    }

    public <T> T findAndModify(Query query, Update update, Class<T> entityClass, String collectionName, boolean returnNew) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        checkUpdate(update);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(returnNew);
        return mongoTemplate.findAndModify(safeQuery(query), update, options, entityClass, collectionName);
    }

    // =========================
    // 删除
    // =========================

    public DeleteResult removeById(Object id, Class<?> entityClass) {
        checkId(id);
        checkClass(entityClass);
        return remove(Query.query(Criteria.where("_id").is(id)), entityClass);
    }

    public DeleteResult removeById(Object id, Class<?> entityClass, String collectionName) {
        checkId(id);
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return remove(Query.query(Criteria.where("_id").is(id)), entityClass, collectionName);
    }

    public DeleteResult remove(Query query, Class<?> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.remove(safeQuery(query), entityClass);
    }

    public DeleteResult remove(Query query, Class<?> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.remove(safeQuery(query), entityClass, collectionName);
    }

    public <T> T findAndRemove(Query query, Class<T> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.findAndRemove(safeQuery(query), entityClass);
    }

    public <T> T findAndRemove(Query query, Class<T> entityClass, String collectionName) {
        checkClass(entityClass);
        checkCollectionName(collectionName);
        return mongoTemplate.findAndRemove(safeQuery(query), entityClass, collectionName);
    }

    /**
     * 删除集合。高危操作，只建议在测试环境或明确清理临时集合时使用。
     */
    public void dropCollection(Class<?> entityClass) {
        checkClass(entityClass);
        mongoTemplate.dropCollection(entityClass);
    }

    /**
     * 删除指定集合。高危操作，只建议在测试环境或明确清理临时集合时使用。
     */
    public void dropCollection(String collectionName) {
        checkCollectionName(collectionName);
        mongoTemplate.dropCollection(collectionName);
    }

    // =========================
    // 索引 / 集合
    // =========================

    public boolean collectionExists(Class<?> entityClass) {
        checkClass(entityClass);
        return mongoTemplate.collectionExists(entityClass);
    }

    public boolean collectionExists(String collectionName) {
        checkCollectionName(collectionName);
        return mongoTemplate.collectionExists(collectionName);
    }

    public void createCollectionIfAbsent(Class<?> entityClass) {
        checkClass(entityClass);
        if (!mongoTemplate.collectionExists(entityClass)) {
            mongoTemplate.createCollection(entityClass);
        }
    }

    public void createCollectionIfAbsent(String collectionName) {
        checkCollectionName(collectionName);
        if (!mongoTemplate.collectionExists(collectionName)) {
            mongoTemplate.createCollection(collectionName);
        }
    }

    public void ensureAscendingIndex(Class<?> entityClass, String field) {
        ensureAscendingIndex(entityClass, field, false);
    }

    public void ensureAscendingIndex(Class<?> entityClass, String field, boolean unique) {
        checkClass(entityClass);
        if (!StringUtils.hasText(field)) {
            throw new IllegalArgumentException("索引字段不能为空");
        }
        Index index = new Index().on(field, Sort.Direction.ASC);
        if (unique) {
            index.unique();
        }
        mongoTemplate.indexOps(entityClass).ensureIndex(index);
    }

    public void ensureDescendingIndex(Class<?> entityClass, String field) {
        checkClass(entityClass);
        if (!StringUtils.hasText(field)) {
            throw new IllegalArgumentException("索引字段不能为空");
        }
        mongoTemplate.indexOps(entityClass).ensureIndex(new Index().on(field, Sort.Direction.DESC));
    }

    public void ensureAscendingIndex(String collectionName, String field) {
        ensureAscendingIndex(collectionName, field, false);
    }

    public void ensureAscendingIndex(String collectionName, String field, boolean unique) {
        checkCollectionName(collectionName);
        if (!StringUtils.hasText(field)) {
            throw new IllegalArgumentException("索引字段不能为空");
        }
        Index index = new Index().on(field, Sort.Direction.ASC);
        if (unique) {
            index.unique();
        }
        mongoTemplate.indexOps(collectionName).ensureIndex(index);
    }

    public void ensureDescendingIndex(String collectionName, String field) {
        checkCollectionName(collectionName);
        if (!StringUtils.hasText(field)) {
            throw new IllegalArgumentException("索引字段不能为空");
        }
        mongoTemplate.indexOps(collectionName).ensureIndex(new Index().on(field, Sort.Direction.DESC));
    }

    // =========================
    // 内部工具方法
    // =========================

    private Update buildUpdate(Map<String, Object> updateValues, boolean ignoreNull) {
        if (updateValues == null || updateValues.isEmpty()) {
            throw new IllegalArgumentException("更新内容不能为空");
        }
        Update update = new Update();
        boolean hasUpdateField = false;
        for (Map.Entry<String, Object> entry : updateValues.entrySet()) {
            String fieldName = entry.getKey();
            Object value = entry.getValue();
            if (isIdField(fieldName)) {
                continue;
            }
            if (value == null && ignoreNull) {
                continue;
            }
            update.set(fieldName, value);
            hasUpdateField = true;
        }
        if (!hasUpdateField) {
            throw new IllegalArgumentException("没有可更新字段，请检查是否只传了 id 或 null 字段");
        }
        return update;
    }

    private Map<String, Object> entityToUpdateMap(Object updateEntity, boolean ignoreNull) {
        checkEntity(updateEntity);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        Class<?> currentClass = updateEntity.getClass();
        while (currentClass != null && currentClass != Object.class) {
            java.lang.reflect.Field[] fields = currentClass.getDeclaredFields();
            for (java.lang.reflect.Field field : fields) {
                if (shouldSkipUpdateField(field)) {
                    continue;
                }
                field.setAccessible(true);
                try {
                    Object value = field.get(updateEntity);
                    if (value == null && ignoreNull) {
                        continue;
                    }
                    result.put(resolveMongoFieldName(field), value);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException("读取更新对象字段失败：" + field.getName(), e);
                }
            }
            currentClass = currentClass.getSuperclass();
        }
        return result;
    }

    private boolean shouldSkipUpdateField(java.lang.reflect.Field field) {
        int modifiers = field.getModifiers();
        if (Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers)) {
            return true;
        }
        if ("serialVersionUID".equals(field.getName())) {
            return true;
        }
        if (isIdField(field.getName())) {
            return true;
        }
        if (field.isAnnotationPresent(Id.class) || field.isAnnotationPresent(Transient.class)) {
            return true;
        }
        return field.isAnnotationPresent(org.springframework.data.mongodb.core.mapping.Field.class)
                && isIdField(field.getAnnotation(org.springframework.data.mongodb.core.mapping.Field.class).value());
    }

    private String resolveMongoFieldName(java.lang.reflect.Field field) {
        org.springframework.data.mongodb.core.mapping.Field mongoField =
                field.getAnnotation(org.springframework.data.mongodb.core.mapping.Field.class);
        if (mongoField != null && StringUtils.hasText(mongoField.value())) {
            return mongoField.value();
        }
        return field.getName();
    }

    private Query safeQuery(Query query) {
        return query == null ? new Query() : query;
    }

    /**
     * count 不能带 skip / limit，因此复制查询条件即可。
     */
    private Query safeCountQuery(Query query) {
        if (query == null) {
            return new Query();
        }
        return new BasicQuery(query.getQueryObject(), query.getFieldsObject());
    }

    private Query safePageQuery(Query query, int pageNo, int pageSize) {
        Query pageQuery;
        if (query == null) {
            pageQuery = new Query();
        } else {
            pageQuery = query;
        }
        long skip = (long) (pageNo - 1) * pageSize;
        return pageQuery.skip(skip).limit(pageSize);
    }

    private int safePageNo(Integer pageNo) {
        return pageNo == null || pageNo <= 0 ? DEFAULT_PAGE_NO : pageNo;
    }

    private int safePageSize(Integer pageSize) {
        if (pageSize == null || pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private boolean isIdField(String fieldName) {
        return "id".equals(fieldName) || "_id".equals(fieldName);
    }

    private void checkEntity(Object entity) {
        if (entity == null) {
            throw new IllegalArgumentException("文档对象不能为空");
        }
    }

    private void checkId(Object id) {
        if (id == null) {
            throw new IllegalArgumentException("文档 ID 不能为空");
        }
    }

    private void checkClass(Class<?> entityClass) {
        if (entityClass == null) {
            throw new IllegalArgumentException("文档类型不能为空");
        }
    }

    private void checkCollectionName(String collectionName) {
        if (!StringUtils.hasText(collectionName)) {
            throw new IllegalArgumentException("MongoDB 集合名不能为空");
        }
    }

    private void checkUpdate(Update update) {
        if (update == null || update.getUpdateObject() == null || update.getUpdateObject().isEmpty()) {
            throw new IllegalArgumentException("更新内容不能为空");
        }
    }
}
