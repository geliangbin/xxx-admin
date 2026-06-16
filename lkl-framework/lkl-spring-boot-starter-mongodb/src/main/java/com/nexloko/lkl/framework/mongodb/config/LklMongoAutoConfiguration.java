package com.nexloko.lkl.framework.mongodb.config;

import com.nexloko.lkl.framework.mongodb.core.MongoTemplateUtil;
import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.MongoTemplate;

/**
 * MongoDB 自动配置。
 *
 * 说明：
 * 1. spring-boot-starter-data-mongodb 负责根据 spring.data.mongodb.uri 创建 MongoTemplate。
 * 2. 本配置只在 MongoTemplate 存在时注册项目公共 MongoTemplateUtil。
 * 3. 应用启动完成后主动检测 MongoTemplate 和 MongoDB ping。
 * 4. 即使 MongoTemplate 不存在，也会打印明确日志，方便排查 MongoDB 是否真正启用。
 */
@AutoConfiguration(after = {MongoAutoConfiguration.class, MongoDataAutoConfiguration.class})
@ConditionalOnClass(MongoTemplate.class)
public class LklMongoAutoConfiguration {

    private static final Logger log = LoggerFactory.getLogger(LklMongoAutoConfiguration.class);

    public LklMongoAutoConfiguration() {
        log.info("[MongoDB] 自动配置类已加载");
    }

    /**
     * 注册 MongoTemplateUtil。
     */
    @Bean
    @ConditionalOnBean(MongoTemplate.class)
    @ConditionalOnMissingBean
    public MongoTemplateUtil mongoTemplateUtil(MongoTemplate mongoTemplate) {
        return new MongoTemplateUtil(mongoTemplate);
    }

    /**
     * MongoDB 启动连接检查日志。
     */
    @Bean
    public ApplicationRunner mongoConnectionStartupLogger(ObjectProvider<MongoTemplate> mongoTemplateProvider) {
        return new ApplicationRunner() {

            @Override
            public void run(ApplicationArguments args) {
                MongoTemplate mongoTemplate = mongoTemplateProvider.getIfAvailable();

                if (mongoTemplate == null) {
                    log.warn("[MongoDB] 启动检测跳过：未检测到 MongoTemplate Bean。请检查 spring.data.mongodb.uri、spring-boot-starter-data-mongodb、mongodb-driver-sync、自动配置导入文件是否正确");
                    return;
                }

                long startTime = System.currentTimeMillis();
                String databaseName = "unknown";

                try {
                    databaseName = mongoTemplate.getDb().getName();

                    Document result = mongoTemplate.getDb().runCommand(new Document("ping", 1));
                    long cost = System.currentTimeMillis() - startTime;

                    log.info("[MongoDB] 连接启动成功，database={}, ping={}, cost={}ms",
                            databaseName, result.get("ok"), cost);
                } catch (Exception ex) {
                    long cost = System.currentTimeMillis() - startTime;

                    log.error("[MongoDB] 连接启动失败，database={}, cost={}ms, error={}",
                            databaseName, cost, ex.getMessage(), ex);
                }
            }

        };
    }

}