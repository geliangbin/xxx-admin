package com.nexloko.lkl.module.hotel.dal.mongo.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.PartialIndexFilter;
import org.springframework.data.mongodb.core.query.Criteria;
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

        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .named("idx_lock_log_unified_store_time"));

        // Current broadcast observations are read in store/MAC batches by inventory and room pages.
        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("deviceMac", Sort.Direction.ASC)
                .on("log_kind", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .partial(PartialIndexFilter.of(Criteria.where("log_kind").is("BROADCAST")))
                .named("idx_lock_log_broadcast_snapshot"));

        // Both branches of the store_id/storeId compatibility filter need an index.
        ensureIndex(new Index()
                .on("storeId", Sort.Direction.ASC)
                .on("createTime", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .named("idx_lock_log_legacy_store_time"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("log_kind", Sort.Direction.ASC)
                .on("source_client", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .partial(PartialIndexFilter.of(Criteria.where("log_kind").exists(true)))
                .named("idx_lock_log_kind_source_time"));

        // The default queries do not constrain source_client. Keep their sort keys adjacent.
        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("log_kind", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .named("idx_lock_log_store_kind_time_id"));

        // Narrow both the v2 list and the compatibility branch that reads older exchange formats.
        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("query_version", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .partial(PartialIndexFilter.of(Criteria.where("log_kind").is("EXCHANGE")))
                .named("idx_lock_log_exchange_version_time"));

        // Imports may mix snake_case timestamps with camelCase store IDs, and vice versa.
        ensureIndex(new Index()
                .on("storeId", Sort.Direction.ASC)
                .on("log_kind", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .named("idx_lock_log_legacy_store_kind_time_id"));

        ensureIndex(new Index()
                .on("store_id", Sort.Direction.ASC)
                .on("createTime", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC)
                .partial(PartialIndexFilter.of(Criteria.where("createTime").exists(true)))
                .named("idx_lock_log_store_legacy_time_id"));

        for (String frame : new String[]{"send", "reply", "reply_b2"}) {
            // A reply can arrive after the creation date of its exchange.
            String observedAt = frame + ".observed_at";
            ensureIndex(new Index()
                    .on("store_id", Sort.Direction.ASC)
                    .on("log_kind", Sort.Direction.ASC)
                    .on(observedAt, Sort.Direction.DESC)
                    .partial(PartialIndexFilter.of(Criteria.where(observedAt).exists(true)))
                    .named("idx_lock_log_store_" + frame + "_observed_at"));

            ensureIndex(new Index()
                    .on("store_id", Sort.Direction.ASC)
                    .on(frame + ".message_id", Sort.Direction.ASC)
                    .on(frame + ".observed_at", Sort.Direction.DESC)
                    .partial(PartialIndexFilter.of(Criteria.where(frame + ".message_id").exists(true)))
                    .named("idx_lock_log_" + frame + "_message_time"));
            ensureIndex(new Index()
                    .on("store_id", Sort.Direction.ASC)
                    .on(frame + ".prefixes", Sort.Direction.ASC)
                    .on(frame + ".observed_at", Sort.Direction.DESC)
                    .partial(PartialIndexFilter.of(Criteria.where(frame + ".prefixes").exists(true)))
                    .named("idx_lock_log_" + frame + "_prefix"));
        }

        // Prefix equality must be followed by the LIST sort keys. observed_at is a separate
        // range predicate and cannot stand in front of create_time/_id in this index.
        // One array per index: combining send.prefixes and reply.prefixes is illegal in MongoDB.
        for (String storeField : new String[]{"store_id", "storeId"}) {
            for (String frame : new String[]{"send", "reply", "reply_b2"}) {
                // Sequence equality and list ordering must share one compound index.
                // The older message_time index orders by observed_at, not create_time/_id.
                ensureIndex(new Index().on(storeField, Sort.Direction.ASC)
                        .on("log_kind", Sort.Direction.ASC)
                        .on(frame + ".message_id", Sort.Direction.ASC)
                        .on("create_time", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .partial(PartialIndexFilter.of(Criteria.where("log_kind").is("EXCHANGE")
                                .and(frame + ".message_id").exists(true)))
                        .named("idx_lock_log_" + storeField + "_" + frame + "_sequence_sort"));
                ensureIndex(new Index().on(storeField, Sort.Direction.ASC)
                        .on("log_kind", Sort.Direction.ASC)
                        .on(frame + ".prefixes", Sort.Direction.ASC)
                        .on("create_time", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .partial(PartialIndexFilter.of(Criteria.where("log_kind").is("EXCHANGE")
                                .and(frame + ".prefixes").exists(true)))
                        .named("idx_lock_log_" + storeField + "_" + frame + "_prefix_sort"));
            }
        }

        // Bound compatibility scans by store, kind and the actual legacy timestamp.
        for (String storeField : new String[]{"store_id", "storeId"}) {
            ensureIndex(new Index().on(storeField, Sort.Direction.ASC)
                    .on("log_kind", Sort.Direction.ASC).on("createTime", Sort.Direction.DESC)
                    .on("_id", Sort.Direction.DESC)
                    .partial(PartialIndexFilter.of(Criteria.where("createTime").exists(true)))
                    .named("idx_lock_log_" + storeField + "_kind_alias_time"));
        }
        // Imported storeId records need the same frame-time path as canonical stores.
        for (String frame : new String[]{"send", "reply", "reply_b2"}) {
            String at = frame + ".observed_at";
            ensureIndex(new Index().on("storeId", Sort.Direction.ASC).on("log_kind", Sort.Direction.ASC)
                    .on(at, Sort.Direction.DESC)
                    .partial(PartialIndexFilter.of(Criteria.where(at).exists(true)))
                    .named("idx_lock_log_alias_" + frame + "_observed_at"));
        }
        // An unconstrained tenant prefix cannot support the no-tenant source query sort.
        ensureIndex(new Index().on("store_id", Sort.Direction.ASC).on("log_kind", Sort.Direction.ASC)
                .on("source_client", Sort.Direction.ASC).on("create_time", Sort.Direction.DESC)
                .on("_id", Sort.Direction.DESC).named("idx_lock_log_store_kind_source_time_id"));

        ensureIndex(new Index()
                .on("tenant_id", Sort.Direction.ASC)
                .on("store_id", Sort.Direction.ASC)
                .on("deviceMac", Sort.Direction.ASC)
                .on("exchange_id", Sort.Direction.ASC)
                .on("send.observed_at", Sort.Direction.DESC)
                .partial(PartialIndexFilter.of(Criteria.where("exchange_id").exists(true)))
                .named("idx_lock_log_gateway_exchange"));

        ensureIndex(new Index()
                .on("physical_alert", Sort.Direction.ASC)
                .on("create_time", Sort.Direction.ASC)
                .partial(PartialIndexFilter.of(Criteria.where("physical_alert").is(true)))
                .named("idx_lock_log_physical_alert_retry"));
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
