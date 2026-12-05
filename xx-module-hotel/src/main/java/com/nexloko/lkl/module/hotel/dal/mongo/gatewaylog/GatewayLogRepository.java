package com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog;

import static com.nexloko.lkl.module.hotel.exception.HotelExceptionSupport.exceptionWithCause;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import java.time.Instant;
import java.util.Date;
import org.springframework.stereotype.Repository;

import java.util.Map;

/** Gateway audit uses ONE collection only; never writes domain command/event state. */
@Slf4j
@Repository
@RequiredArgsConstructor
public class GatewayLogRepository {
    public static final String COLLECTION = "iot_gateway_logs";
    private final MongoTemplate mongoTemplate;

    /** Returns false on persistence failure; GatewayLogCaptureService converts it to a fail-closed control decision. */
    public boolean append(Document document) {
        try {
            mongoTemplate.insert(document, COLLECTION);
            return true;
        } catch (DuplicateKeyException duplicate) {
            log.warn("[gateway-audit][duplicate ingestId={}]", document.getString("ingestId"));
            return true;
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][APPEND_FAILED][ingestId={},direction={},kind={}]",
                    document.getString("ingestId"), document.getString("direction"), document.getString("logKind"), failure);
            return false;
        }
    }


    /** Atomically claims the exact simulator publish identified by an MQTT5 user property. */
    public Document claimSimulationById(String environment, String topic, String payloadSha256,
                                        String simulationIngestId, String uplinkIngestId, String mqttIngressId) {
        if (environment == null || topic == null || payloadSha256 == null
                || simulationIngestId == null || uplinkIngestId == null) return null;
        try {
            Query query = Query.query(new Criteria().andOperator(
                    Criteria.where("environment").is(environment),
                    Criteria.where("logKind").is("SIMULATED_UPLINK"),
                    Criteria.where("ingestId").is(simulationIngestId),
                    Criteria.where("topic").is(topic),
                    Criteria.where("payloadSha256").is(payloadSha256),
                    Criteria.where("simulationMatched").ne(true)
            ));
            Update update = new Update()
                    .set("simulationMatched", true)
                    .set("matchedUplinkIngestId", uplinkIngestId)
                    .set("matchedMqttIngressId", mqttIngressId)
                    .set("matchedAt", Date.from(Instant.now()));
            Document claimed = mongoTemplate.findAndModify(query, update,
                    FindAndModifyOptions.options().returnNew(true), Document.class, COLLECTION);
            if (claimed != null) return claimed;
            // QoS1 redelivery / retained replay may arrive after the first matching ingress.
            // It is still simulation traffic; return the exact simulator row without replacing
            // the first matched uplink id, so it can never fall through into real business flow.
            Query existingQuery = Query.query(new Criteria().andOperator(
                    Criteria.where("environment").is(environment),
                    Criteria.where("logKind").is("SIMULATED_UPLINK"),
                    Criteria.where("ingestId").is(simulationIngestId),
                    Criteria.where("topic").is(topic),
                    Criteria.where("payloadSha256").is(payloadSha256)
            ));
            return mongoTemplate.findOne(existingQuery, Document.class, COLLECTION);
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][SIMULATION_MATCH_FAILED][topic={},simulationIngestId={},ingestId={}]",
                    topic, simulationIngestId, uplinkIngestId, failure);
            throw exceptionWithCause(HOTEL_GATEWAY_LOG_090, failure);
        }
    }

    public Document findCommandRequest(String environment, String commandNo) {
        if (commandNo == null) return null;
        try {
            return mongoTemplate.findOne(Query.query(Criteria.where("environment").is(environment)
                    .and("commandNo").is(commandNo).and("logKind").is("COMMAND_REQUEST")),
                    Document.class, COLLECTION);
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][COMMAND_REQUEST_READ_FAILED][commandNo={}]", commandNo, failure);
            return null;
        }
    }

    public boolean existsCommandRequest(String environment, String commandNo) {
        if (commandNo == null) return false;
        try {
            return mongoTemplate.findOne(Query.query(Criteria.where("environment").is(environment)
                    .and("commandNo").is(commandNo).and("logKind").is("COMMAND_REQUEST")),
                    Document.class, COLLECTION) != null;
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][COMMAND_REQUEST_LOOKUP_FAILED][commandNo={}]", commandNo, failure);
            return false;
        }
    }

    public void patch(String ingestId, Map<String, Object> values) {
        if (ingestId == null || values == null || values.isEmpty()) return;
        Update update = new Update();
        values.forEach((key, value) -> { if (value != null) update.set(key, value); });
        try {
            mongoTemplate.updateFirst(Query.query(Criteria.where("ingestId").is(ingestId)), update, COLLECTION);
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][PATCH_FAILED][ingestId={}]", ingestId, failure);
        }
    }

    public void assignRelatedAck(String uplinkIngestId, Long storeId, Long roomId) {
        if (uplinkIngestId == null || storeId == null) return;
        try {
            Update update = new Update().set("storeId", storeId).set("scopeType", "ASSIGNED");
            if (roomId != null) update.set("roomId", roomId);
            mongoTemplate.updateMulti(Query.query(Criteria.where("relatedIngestId").is(uplinkIngestId)),
                    update, COLLECTION);
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][ACK_SCOPE_FAILED][relatedIngestId={}]", uplinkIngestId, failure);
        }
    }

    public Document related(String ingestId) {
        if (ingestId == null) return null;
        try {
            Query query = Query.query(Criteria.where("ingestId").is(ingestId));
            query.fields().include("storeId").include("roomId").include("tenantId");
            return mongoTemplate.findOne(query, Document.class, COLLECTION);
        } catch (RuntimeException failure) {
            log.error("[gateway-audit][RELATED_FAILED][ingestId={}]", ingestId, failure);
            return null;
        }
    }
}
