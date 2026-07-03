package com.nexloko.lkl.module.hotel.dal.mongo.log;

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
 * 门锁日志 MongoDB 索引初始化。
 *
 */
@Component
public class LogMongoIndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LogMongoIndexInitializer.class);

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_lock_log_tenant_store_time"));

        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("room", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_lock_log_store_room_time"));

        ensureIndex(new Index()
                .on("deviceMac", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_lock_log_device_mac_time"));

        ensureIndex(new Index()
                .on("messageId", Sort.Direction.ASC)
                .on("cmd", Sort.Direction.ASC)
                .named("idx_lock_log_message_cmd"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("platform_source", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .named("idx_lock_log_platform_time"));

        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("platform_source", Sort.Direction.ASC)
                .on("cmd", Sort.Direction.ASC)
                .on("messageId", Sort.Direction.ASC)
                .named("idx_lock_log_platform_cmd_msg"));

        ensureIndex(new Index()
                .on("mysql_id", Sort.Direction.ASC)
                .unique()
                .sparse()
                .named("uk_lock_log_mysql_id"));
    }

    private void ensureIndex(Index index) {
        try {
            mongoTemplate.indexOps(LogMongoRepository.COLLECTION_NAME).ensureIndex(index);
        } catch (Exception ex) {
            log.warn("[LogMongoIndexInitializer][MongoDB 门锁日志索引创建跳过，collection={}, index={}, reason={}]",
                    LogMongoRepository.COLLECTION_NAME, index.getIndexKeys(), ex.getMessage());
        }
    }
}
