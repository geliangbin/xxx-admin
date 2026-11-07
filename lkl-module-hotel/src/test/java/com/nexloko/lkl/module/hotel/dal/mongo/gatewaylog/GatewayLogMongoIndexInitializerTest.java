package com.nexloko.lkl.module.hotel.dal.mongo.gatewaylog;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.index.Index;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GatewayLogMongoIndexInitializerTest {
    @Test
    void requiredPageIndexHasStoreTimeAndCursorOrder() {
        List<Index> indexes = GatewayLogMongoIndexInitializer.requiredIndexes();
        assertEquals(6, indexes.size());
        Document keys = indexes.get(0).getIndexKeys();
        assertEquals(List.of("environment", "storeId", "createdAt", "_id"),
                List.copyOf(keys.keySet()));
        assertEquals(1, keys.get("environment"));
        assertEquals(1, keys.get("storeId"));
        assertEquals(-1, keys.get("createdAt"));
        assertEquals(-1, keys.get("_id"));
    }

    @Test
    void secondaryIndexesSupportRoomDirectionScopeAndDetail() {
        List<Index> indexes = GatewayLogMongoIndexInitializer.requiredIndexes();
        assertTrue(indexes.get(1).getIndexKeys().containsKey("roomId"));
        assertTrue(indexes.get(2).getIndexKeys().containsKey("direction"));
        assertTrue(indexes.get(3).getIndexKeys().containsKey("scopeType"));
        assertTrue(indexes.get(4).getIndexKeys().containsKey("ingestId"));
        assertTrue(indexes.get(5).getIndexKeys().containsKey("relatedIngestId"));
    }
}
