package com.nexloko.lkl.module.infra.dal.mongo.job;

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
 * 定时任务日志 MongoDB 索引初始化。
 */
@Component
public class JobLogMongoIndexInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(JobLogMongoIndexInitializer.class);

    @Resource
    private MongoTemplate mongoTemplate;

    @Override
    public void run(ApplicationArguments args) {
        ensureIndex(new Index()
                .on("id", Sort.Direction.ASC)
                .unique()
                .sparse()
                .named("uk_infra_job_log_id"));

        ensureIndex(new Index()
                .on("job_id", Sort.Direction.ASC)
                .on("begin_time", Sort.Direction.DESC)
                .named("idx_infra_job_log_job_begin"));

        ensureIndex(new Index()
                .on("handler_name", Sort.Direction.ASC)
                .on("begin_time", Sort.Direction.DESC)
                .named("idx_infra_job_log_handler_begin"));

        ensureIndex(new Index()
                .on("status", Sort.Direction.ASC)
                .on("begin_time", Sort.Direction.DESC)
                .named("idx_infra_job_log_status_begin"));

        ensureIndex(new Index()
                .on("create_time", Sort.Direction.ASC)
                .named("idx_infra_job_log_create_time"));
    }

    private void ensureIndex(Index index) {
        try {
            mongoTemplate.indexOps(JobLogMongoRepository.COLLECTION_NAME).ensureIndex(index);
        } catch (Exception ex) {
            log.warn("[JobLogMongoIndexInitializer][定时任务日志 MongoDB 索引创建跳过，collection={}, index={}, reason={}]",
                    JobLogMongoRepository.COLLECTION_NAME, index.getIndexKeys(), ex.getMessage());
        }
    }
}
