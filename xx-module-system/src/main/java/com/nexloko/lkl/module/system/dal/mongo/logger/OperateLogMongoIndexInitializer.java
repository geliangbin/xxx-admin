package com.nexloko.lkl.module.system.dal.mongo.logger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 操作日志 MongoDB 索引初始化。
 */
@Component
public class OperateLogMongoIndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OperateLogMongoIndexInitializer.class);

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureIndex(new Index()
                .on("id", Sort.Direction.ASC)
                .unique()
                .sparse()
                .named("uk_system_operate_log_id"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("user_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_user_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("biz_id", Sort.Direction.ASC)
                .on("type", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_biz_type_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("type", Sort.Direction.ASC)
                .on("sub_type", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_type_sub_time"));

        // Platform audit scope: equal tenant/scope then recent-first paging.
        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("scope_type", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_scope_time_id"));

        // Store-scoped recent-first paging: stable sort on create_time + id.
        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_store_time_id"));

        // Supports recent-first paging even while legacy tenantId/deleted OR compatibility is enabled.
        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_store_time_id_fast"));

        ensureIndex(new Index()
                .on("scope_type", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_scope_time_id_fast"));

        // For post-migration canonical-only queries (equality prefix + stable descending sort).
        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("deleted", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_store_deleted_time_id"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("scope_type", Sort.Direction.ASC)
                .on("deleted", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("id", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_scope_deleted_time_id"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_tenant_store_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("operation_type", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_store_operation_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("request_method", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_store_method_time"));

        ensureIndex(new Index()
                .on("request_url", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_system_operate_log_url_time"));
    }

    private void ensureIndex(Index index) {
        try {
            mongoTemplate.indexOps(OperateLogMongoRepository.COLLECTION_NAME).ensureIndex(index);
        } catch (Exception ex) {
            log.warn("[OperateLogMongoIndexInitializer][操作日志 MongoDB 索引创建跳过，collection={}, index={}, reason={}]",
                    OperateLogMongoRepository.COLLECTION_NAME, index.getIndexKeys(), ex.getMessage());
        }
    }
}
