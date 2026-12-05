package com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * Gateway audit query indexes. Existing large production collections MUST be indexed with
 * sql/mongodb/20261107_gateway_log_query_indexes.js during a maintenance window first.
 * Automatic DDL is opt-in: lkl.iot.gateway.audit.auto-create-indexes=true.
 * Never block the business MQTT processing path on index builds.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "lkl.iot.gateway.audit", name = "auto-create-indexes", havingValue = "true")
public class GatewayLogMongoIndexInitializer implements ApplicationRunner {

    private final MongoTemplate mongoTemplate;

    /** Index key ordering matches environment + authorized store + bounded time range + cursor sort. */
    static List<Index> requiredIndexes() {
        return Arrays.asList(
                new Index().on("environment", Sort.Direction.ASC).on("storeId", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .named("idx_gw_audit_env_store_time_id"),
                new Index().on("environment", Sort.Direction.ASC).on("storeId", Sort.Direction.ASC)
                        .on("roomId", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .named("idx_gw_audit_env_store_room_time_id"),
                new Index().on("environment", Sort.Direction.ASC).on("storeId", Sort.Direction.ASC)
                        .on("direction", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .named("idx_gw_audit_env_store_direction_time_id"),
                new Index().on("environment", Sort.Direction.ASC).on("scopeType", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .named("idx_gw_audit_env_scope_time_id"),
                new Index().on("ingestId", Sort.Direction.ASC)
                        .named("idx_gw_audit_ingest_id"),
                new Index().on("relatedIngestId", Sort.Direction.ASC)
                        .named("idx_gw_audit_related_ingest_id"),
                new Index().on("environment", Sort.Direction.ASC).on("sourceChannel", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC).on("_id", Sort.Direction.DESC)
                        .named("idx_gw_audit_env_channel_time_id"),
                new Index().on("environment", Sort.Direction.ASC).on("topic", Sort.Direction.ASC)
                        .on("payloadSha256", Sort.Direction.ASC).on("simulationMatched", Sort.Direction.ASC)
                        .on("createdAt", Sort.Direction.DESC)
                        .named("idx_gw_audit_simulation_fingerprint"),
                new Index().on("environment", Sort.Direction.ASC).on("commandNo", Sort.Direction.ASC)
                        .on("logKind", Sort.Direction.ASC).named("idx_gw_audit_command_no_kind")
        );
    }

    @Override
    public void run(ApplicationArguments args) {
        for (Index index : requiredIndexes()) {
            try {
                mongoTemplate.indexOps(GatewayLogRepository.COLLECTION).ensureIndex(index);
                log.info("[gateway-audit][INDEX_READY][name={}]", index.getIndexOptions().getString("name"));
            } catch (RuntimeException ex) {
                log.error("[gateway-audit][INDEX_CREATE_FAILED][name={}][action=run-mongodb-migration]",
                        index.getIndexOptions().getString("name"), ex);
            }
        }
    }
}
