package com.nexloko.lkl.framework.mongodb.core;

import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * MongoDB 泛型 CRUD 抽象服务。
 *
 * <p>这是对 MongoTemplateUtil 的类级泛型封装，业务模块只需要继承一次：</p>
 *
 * <pre>
 * @Service
 * public class LockLogMongoService extends AbstractMongoCrudService&lt;LockLogMongoDO, String&gt; {
 *
 *     public LockLogMongoService(MongoTemplateUtil mongoTemplateUtil) {
 *         super(mongoTemplateUtil, LockLogMongoDO.class);
 *     }
 * }
 * </pre>
 *
 * <p>如果要固定使用某个集合名：</p>
 *
 * <pre>
 * super(mongoTemplateUtil, LockLogMongoDO.class, "lock_log_202606");
 * </pre>
 *
 * <p>如果要按月动态分集合，可以重写 getCollectionName()：</p>
 *
 * <pre>
 * @Override
 * public String getCollectionName() {
 *     return "lock_log_" + DateTimeFormatter.ofPattern("yyyyMM").format(LocalDate.now());
 * }
 * </pre>
 *
 * @param <T>  MongoDB 文档实体类型
 * @param <ID> MongoDB 文档主键类型
 */
public abstract class AbstractMongoCrudService<T, ID> implements MongoCrudOperations<T, ID> {

    private final MongoTemplateUtil mongoTemplateUtil;
    private final Class<T> entityClass;
    private final String collectionName;

    protected AbstractMongoCrudService(MongoTemplateUtil mongoTemplateUtil, Class<T> entityClass) {
        this(mongoTemplateUtil, entityClass, null);
    }

    protected AbstractMongoCrudService(MongoTemplateUtil mongoTemplateUtil,
                                       Class<T> entityClass,
                                       String collectionName) {
        if (mongoTemplateUtil == null) {
            throw new IllegalArgumentException("MongoTemplateUtil 不能为空");
        }
        if (entityClass == null) {
            throw new IllegalArgumentException("MongoDB 文档实体类型不能为空");
        }
        this.mongoTemplateUtil = mongoTemplateUtil;
        this.entityClass = entityClass;
        this.collectionName = collectionName;
    }

    protected MongoTemplateUtil getMongoTemplateUtil() {
        return mongoTemplateUtil;
    }

    @Override
    public Class<T> getEntityClass() {
        return entityClass;
    }

    @Override
    public String getCollectionName() {
        return collectionName;
    }

    protected boolean hasCollectionName(String targetCollectionName) {
        return StringUtils.hasText(targetCollectionName);
    }

    protected String currentCollectionName() {
        return getCollectionName();
    }

    // =========================
    // 新增 / 保存
    // =========================

    @Override
    public T save(T entity) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.save(entity, targetCollectionName);
        }
        return mongoTemplateUtil.save(entity);
    }

    @Override
    public T save(T entity, String collectionName) {
        return mongoTemplateUtil.save(entity, collectionName);
    }

    @Override
    public List<T> saveBatch(Collection<T> entities) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.saveBatch(entities, targetCollectionName);
        }
        return mongoTemplateUtil.saveBatch(entities);
    }

    @Override
    public List<T> saveBatch(Collection<T> entities, String collectionName) {
        return mongoTemplateUtil.saveBatch(entities, collectionName);
    }

    @Override
    public T insert(T entity) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.insert(entity, targetCollectionName);
        }
        return mongoTemplateUtil.insert(entity);
    }

    @Override
    public T insert(T entity, String collectionName) {
        return mongoTemplateUtil.insert(entity, collectionName);
    }

    @Override
    public Collection<T> insertBatch(Collection<T> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.insertBatch(entities, targetCollectionName);
        }
        return mongoTemplateUtil.insertBatch(entities, entityClass);
    }

    @Override
    public Collection<T> insertBatch(Collection<T> entities, String collectionName) {
        return mongoTemplateUtil.insertBatch(entities, collectionName);
    }

    @Override
    public void bulkInsert(Collection<T> entities) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            mongoTemplateUtil.bulkInsert(entities, targetCollectionName);
            return;
        }
        mongoTemplateUtil.bulkInsert(entities, entityClass);
    }

    @Override
    public void bulkInsert(Collection<T> entities, String collectionName) {
        mongoTemplateUtil.bulkInsert(entities, collectionName);
    }

    // =========================
    // 查询
    // =========================

    @Override
    public T findById(ID id) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findById(id, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.findById(id, entityClass);
    }

    @Override
    public T findById(ID id, String collectionName) {
        return mongoTemplateUtil.findById(id, entityClass, collectionName);
    }

    @Override
    public List<T> findAll() {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findAll(entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.findAll(entityClass);
    }

    @Override
    public List<T> findAll(String collectionName) {
        return mongoTemplateUtil.findAll(entityClass, collectionName);
    }

    @Override
    public T findOne(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findOne(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.findOne(query, entityClass);
    }

    @Override
    public T findOne(Query query, String collectionName) {
        return mongoTemplateUtil.findOne(query, entityClass, collectionName);
    }

    @Override
    public List<T> findList(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findList(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.findList(query, entityClass);
    }

    @Override
    public List<T> findList(Query query, String collectionName) {
        return mongoTemplateUtil.findList(query, entityClass, collectionName);
    }

    @Override
    public MongoPageResult<T> page(Query query, Integer pageNo, Integer pageSize) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.page(query, entityClass, targetCollectionName, pageNo, pageSize);
        }
        return mongoTemplateUtil.page(query, entityClass, pageNo, pageSize);
    }

    @Override
    public MongoPageResult<T> page(Query query, String collectionName, Integer pageNo, Integer pageSize) {
        return mongoTemplateUtil.page(query, entityClass, collectionName, pageNo, pageSize);
    }

    @Override
    public long count(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.count(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.count(query, entityClass);
    }

    @Override
    public long count(Query query, String collectionName) {
        return mongoTemplateUtil.count(query, entityClass, collectionName);
    }

    @Override
    public boolean existsById(ID id) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.existsById(id, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.existsById(id, entityClass);
    }

    @Override
    public boolean existsById(ID id, String collectionName) {
        return mongoTemplateUtil.existsById(id, entityClass, collectionName);
    }

    @Override
    public boolean exists(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.exists(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.exists(query, entityClass);
    }

    @Override
    public boolean exists(Query query, String collectionName) {
        return mongoTemplateUtil.exists(query, entityClass, collectionName);
    }

    // =========================
    // 修改
    // =========================

    @Override
    public UpdateResult updateById(ID id, Map<String, Object> updateValues) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateById(id, updateValues, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateById(id, updateValues, entityClass);
    }

    @Override
    public UpdateResult updateById(ID id, Map<String, Object> updateValues, String collectionName) {
        return mongoTemplateUtil.updateById(id, updateValues, entityClass, collectionName);
    }

    @Override
    public UpdateResult updateById(ID id, T updateEntity) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateById(id, updateEntity, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateById(id, updateEntity, entityClass);
    }

    @Override
    public UpdateResult updateById(ID id, T updateEntity, String collectionName) {
        return mongoTemplateUtil.updateById(id, updateEntity, entityClass, collectionName);
    }

    @Override
    public UpdateResult updateFirst(Query query, Map<String, Object> updateValues) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateFirst(query, updateValues, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateFirst(query, updateValues, entityClass);
    }

    @Override
    public UpdateResult updateFirst(Query query, Map<String, Object> updateValues, String collectionName) {
        return mongoTemplateUtil.updateFirst(query, updateValues, entityClass, collectionName);
    }

    @Override
    public UpdateResult updateFirst(Query query, Update update) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateFirst(query, update, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateFirst(query, update, entityClass);
    }

    @Override
    public UpdateResult updateFirst(Query query, Update update, String collectionName) {
        return mongoTemplateUtil.updateFirst(query, update, entityClass, collectionName);
    }

    @Override
    public UpdateResult updateMulti(Query query, Map<String, Object> updateValues) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateMulti(query, updateValues, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateMulti(query, updateValues, entityClass);
    }

    @Override
    public UpdateResult updateMulti(Query query, Map<String, Object> updateValues, String collectionName) {
        return mongoTemplateUtil.updateMulti(query, updateValues, entityClass, collectionName);
    }

    @Override
    public UpdateResult updateMulti(Query query, Update update) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.updateMulti(query, update, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.updateMulti(query, update, entityClass);
    }

    @Override
    public UpdateResult updateMulti(Query query, Update update, String collectionName) {
        return mongoTemplateUtil.updateMulti(query, update, entityClass, collectionName);
    }

    @Override
    public UpdateResult upsert(Query query, Map<String, Object> updateValues) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.upsert(query, updateValues, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.upsert(query, updateValues, entityClass);
    }

    @Override
    public UpdateResult upsert(Query query, Map<String, Object> updateValues, String collectionName) {
        return mongoTemplateUtil.upsert(query, updateValues, entityClass, collectionName);
    }

    @Override
    public UpdateResult upsert(Query query, Update update) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.upsert(query, update, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.upsert(query, update, entityClass);
    }

    @Override
    public UpdateResult upsert(Query query, Update update, String collectionName) {
        return mongoTemplateUtil.upsert(query, update, entityClass, collectionName);
    }

    @Override
    public T findAndModify(Query query, Update update, boolean returnNew) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findAndModify(query, update, entityClass, targetCollectionName, returnNew);
        }
        return mongoTemplateUtil.findAndModify(query, update, entityClass, returnNew);
    }

    @Override
    public T findAndModify(Query query, Update update, String collectionName, boolean returnNew) {
        return mongoTemplateUtil.findAndModify(query, update, entityClass, collectionName, returnNew);
    }

    // =========================
    // 删除
    // =========================

    @Override
    public DeleteResult removeById(ID id) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.removeById(id, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.removeById(id, entityClass);
    }

    @Override
    public DeleteResult removeById(ID id, String collectionName) {
        return mongoTemplateUtil.removeById(id, entityClass, collectionName);
    }

    @Override
    public DeleteResult remove(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.remove(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.remove(query, entityClass);
    }

    @Override
    public DeleteResult remove(Query query, String collectionName) {
        return mongoTemplateUtil.remove(query, entityClass, collectionName);
    }

    @Override
    public T findAndRemove(Query query) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.findAndRemove(query, entityClass, targetCollectionName);
        }
        return mongoTemplateUtil.findAndRemove(query, entityClass);
    }

    @Override
    public T findAndRemove(Query query, String collectionName) {
        return mongoTemplateUtil.findAndRemove(query, entityClass, collectionName);
    }

    // =========================
    // 集合 / 索引
    // =========================

    @Override
    public boolean collectionExists() {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            return mongoTemplateUtil.collectionExists(targetCollectionName);
        }
        return mongoTemplateUtil.collectionExists(entityClass);
    }

    @Override
    public boolean collectionExists(String collectionName) {
        return mongoTemplateUtil.collectionExists(collectionName);
    }

    @Override
    public void createCollectionIfAbsent() {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            mongoTemplateUtil.createCollectionIfAbsent(targetCollectionName);
            return;
        }
        mongoTemplateUtil.createCollectionIfAbsent(entityClass);
    }

    @Override
    public void createCollectionIfAbsent(String collectionName) {
        mongoTemplateUtil.createCollectionIfAbsent(collectionName);
    }

    @Override
    public void ensureAscendingIndex(String field) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            mongoTemplateUtil.ensureAscendingIndex(targetCollectionName, field);
            return;
        }
        mongoTemplateUtil.ensureAscendingIndex(entityClass, field);
    }

    @Override
    public void ensureAscendingIndex(String field, boolean unique) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            mongoTemplateUtil.ensureAscendingIndex(targetCollectionName, field, unique);
            return;
        }
        mongoTemplateUtil.ensureAscendingIndex(entityClass, field, unique);
    }

    @Override
    public void ensureDescendingIndex(String field) {
        String targetCollectionName = currentCollectionName();
        if (hasCollectionName(targetCollectionName)) {
            mongoTemplateUtil.ensureDescendingIndex(targetCollectionName, field);
            return;
        }
        mongoTemplateUtil.ensureDescendingIndex(entityClass, field);
    }

    @Override
    public void ensureAscendingIndexForCollection(String collectionName, String field) {
        mongoTemplateUtil.ensureAscendingIndex(collectionName, field);
    }

    @Override
    public void ensureAscendingIndexForCollection(String collectionName, String field, boolean unique) {
        mongoTemplateUtil.ensureAscendingIndex(collectionName, field, unique);
    }

    @Override
    public void ensureDescendingIndexForCollection(String collectionName, String field) {
        mongoTemplateUtil.ensureDescendingIndex(collectionName, field);
    }
}
