package com.nexloko.lkl.framework.mongodb.core;

import com.mongodb.client.result.DeleteResult;
import com.mongodb.client.result.UpdateResult;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * MongoDB 泛型 CRUD 操作接口。
 *
 * <p>业务侧只需要指定实体类型 T 和主键类型 ID，就能获得完整的 MongoDB 增删改查能力。</p>
 *
 * <pre>
 * public interface LockLogMongoService extends MongoCrudOperations&lt;LockLogMongoDO, String&gt; {
 * }
 * </pre>
 *
 * @param <T>  MongoDB 文档实体类型
 * @param <ID> 文档主键类型，常见为 String、Long、ObjectId
 */
public interface MongoCrudOperations<T, ID> {

    // =========================
    // 元信息
    // =========================

    /**
     * 当前泛型组件管理的文档实体类型。
     */
    Class<T> getEntityClass();

    /**
     * 当前组件使用的集合名。
     *
     * <p>返回 null 或空字符串时，使用实体类 @Document(collection = "xxx") 指定的集合。</p>
     */
    String getCollectionName();

    // =========================
    // 新增 / 保存
    // =========================

    T save(T entity);

    T save(T entity, String collectionName);

    List<T> saveBatch(Collection<T> entities);

    List<T> saveBatch(Collection<T> entities, String collectionName);

    T insert(T entity);

    T insert(T entity, String collectionName);

    Collection<T> insertBatch(Collection<T> entities);

    Collection<T> insertBatch(Collection<T> entities, String collectionName);

    void bulkInsert(Collection<T> entities);

    void bulkInsert(Collection<T> entities, String collectionName);

    // =========================
    // 查询
    // =========================

    T findById(ID id);

    T findById(ID id, String collectionName);

    List<T> findAll();

    List<T> findAll(String collectionName);

    T findOne(Query query);

    T findOne(Query query, String collectionName);

    List<T> findList(Query query);

    List<T> findList(Query query, String collectionName);

    MongoPageResult<T> page(Query query, Integer pageNo, Integer pageSize);

    MongoPageResult<T> page(Query query, String collectionName, Integer pageNo, Integer pageSize);

    long count(Query query);

    long count(Query query, String collectionName);

    boolean existsById(ID id);

    boolean existsById(ID id, String collectionName);

    boolean exists(Query query);

    boolean exists(Query query, String collectionName);

    // =========================
    // 修改
    // =========================

    UpdateResult updateById(ID id, Map<String, Object> updateValues);

    UpdateResult updateById(ID id, Map<String, Object> updateValues, String collectionName);

    UpdateResult updateById(ID id, T updateEntity);

    UpdateResult updateById(ID id, T updateEntity, String collectionName);

    UpdateResult updateFirst(Query query, Map<String, Object> updateValues);

    UpdateResult updateFirst(Query query, Map<String, Object> updateValues, String collectionName);

    UpdateResult updateFirst(Query query, Update update);

    UpdateResult updateFirst(Query query, Update update, String collectionName);

    UpdateResult updateMulti(Query query, Map<String, Object> updateValues);

    UpdateResult updateMulti(Query query, Map<String, Object> updateValues, String collectionName);

    UpdateResult updateMulti(Query query, Update update);

    UpdateResult updateMulti(Query query, Update update, String collectionName);

    UpdateResult upsert(Query query, Map<String, Object> updateValues);

    UpdateResult upsert(Query query, Map<String, Object> updateValues, String collectionName);

    UpdateResult upsert(Query query, Update update);

    UpdateResult upsert(Query query, Update update, String collectionName);

    T findAndModify(Query query, Update update, boolean returnNew);

    T findAndModify(Query query, Update update, String collectionName, boolean returnNew);

    // =========================
    // 删除
    // =========================

    DeleteResult removeById(ID id);

    DeleteResult removeById(ID id, String collectionName);

    DeleteResult remove(Query query);

    DeleteResult remove(Query query, String collectionName);

    T findAndRemove(Query query);

    T findAndRemove(Query query, String collectionName);

    // =========================
    // 集合 / 索引
    // =========================

    boolean collectionExists();

    boolean collectionExists(String collectionName);

    void createCollectionIfAbsent();

    void createCollectionIfAbsent(String collectionName);

    void ensureAscendingIndex(String field);

    void ensureAscendingIndex(String field, boolean unique);

    void ensureDescendingIndex(String field);

    void ensureAscendingIndexForCollection(String collectionName, String field);

    void ensureAscendingIndexForCollection(String collectionName, String field, boolean unique);

    void ensureDescendingIndexForCollection(String collectionName, String field);
}
