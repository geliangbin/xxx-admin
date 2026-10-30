package com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

import java.util.Map;

/** Gateway audit uses ONE collection only; never writes domain command/event state. */
@Slf4j
@Repository
@RequiredArgsConstructor
public class GatewayLogRepository {
    public static final String COLLECTION = "iot_gateway_logs";
    private final MongoTemplate mongoTemplate;

    /** Fail-open for business path, but never swallow an audit failure without observable ERROR. */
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
