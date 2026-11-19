package com.nexloko.lkl.module.hotel.dal.mongo.log;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.service.log.LockLogTenantPolicy;
import org.bson.Document;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Uses a dedicated disposable database; never point this at a business database. */
@EnabledIfEnvironmentVariable(named = "NEXLOKO_TEST_MONGO_URI", matches = ".+")
class UnifiedLockLogQueryIntegrationTest {
    private static final String MAC = "CDC4D63D55E0";
    private static final String SEND = "A0001302" + "00".repeat(8);
    private static final String REPLY = "B0A0001302" + "00".repeat(8) + MAC;
    private MongoClient client;
    private MongoTemplate mongo;
    private UnifiedLockLogRepository repository;

    @BeforeEach
    void start() {
        client = MongoClients.create(System.getenv("NEXLOKO_TEST_MONGO_URI"));
        mongo = new MongoTemplate(client, "nexloko_patch_test_" + java.util.UUID.randomUUID().toString().replace("-", ""));
        repository = new UnifiedLockLogRepository();
        ReflectionTestUtils.setField(repository, "mongoTemplate", mongo);
        ReflectionTestUtils.setField(repository, "legacy", new LogMongoRepository());
        ReflectionTestUtils.setField(repository, "tenantPolicy", new LockLogTenantPolicy());
        LogMongoIndexInitializer indexes = new LogMongoIndexInitializer();
        ReflectionTestUtils.setField(indexes, "mongoTemplate", mongo);
        indexes.run(null);
    }

    @AfterEach
    void stop() {
        mongo.getDb().drop();
        client.close();
    }

    @Test
    void crossBoundaryFramesAndAliasStoresAreCountedOnce() {
        insert(exchange("current", 2, "2026-11-10T12:00:00", "2026-11-10T12:00:00", "2026-11-10T12:01:00"));
        Document late = exchange("late", 2, "2026-11-08T12:00:00", "2026-11-08T12:00:00", "2026-11-09T00:00:00");
        insert(late);
        insert(exchange("out-of-order", 2, "2026-11-20T00:00:00", "2026-11-19T23:59:59", "2026-11-20T00:00:00"));
        insert(exchange("both-in-window", 2, "2026-11-08T00:00:00", "2026-11-09T00:00:00", "2026-11-10T00:00:00"));
        Document alias = exchange("alias", 2, "2026-11-11T00:00:00", "2026-11-11T00:00:00", null);
        alias.remove("store_id"); alias.put("storeId", 7L); insert(alias);
        Document both = exchange("both-store-fields", 2, "2026-11-12T00:00:00", "2026-11-12T00:00:00", null);
        both.put("storeId", 7L); insert(both);
        insert(exchange("too-late", 2, "2026-11-20T00:00:00", "2026-11-20T00:00:00", null));
        UnifiedLockLogPageReqVO req = request("EXCHANGE");
        assertEquals(6, repository.count(req, 1L, List.of(7L), null));
        assertConsistent(req);
        req.setPairStatus("PAIRED"); assertEquals(4, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setPairStatus(null); req.setMatchSide("SEND"); assertEquals(5, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setMatchSide("REPLY"); assertEquals(3, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
    }

    @Test
    void historicalGroupsKeepVerifiedPairingAndExactBusinessTotal() {
        insert(exchange("old-paired", 1, "2026-11-10T12:00:00", "2026-11-10T12:00:00", "2026-11-10T12:01:00"));
        Document bad = exchange("old-mismatch", 1, "2026-11-11T12:00:00", "2026-11-11T12:00:00", "2026-11-11T12:01:00");
        bad.get("reply", Document.class).put("raw_hex", REPLY.replace("001302", "001303")); insert(bad);
        insert(legacy("legacy-send", "2026-11-12T00:00:00", false, false));
        insert(legacy("legacy-alias-time", "2026-11-12T00:00:00", true, true));
        UnifiedLockLogPageReqVO req = request("EXCHANGE");
        assertEquals(5, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setPairStatus("PAIRED"); assertEquals(1, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setPairStatus("UNMATCHED_REPLY"); assertEquals(1, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setPairStatus(null); req.setSendCommandPrefix("A0"); req.setReplyCommandPrefix("B0");
        assertEquals(1, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setSendCommandPrefix(null); req.setReplyCommandPrefix(null); req.setMessageId("1303"); req.setFuzzy(true);
        assertEquals(1, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
    }

    @Test
    void broadcastCompatibilityBranchesAreDisjointAndBounded() {
        Document current = base("adv-current", "2026-11-10T00:00:00").append("log_kind", "BROADCAST")
                .append("hardware", "A3").append("firmware", "10").append("power", 90).append("raw_hex", "0001");
        insert(current);
        Document old = legacy("adv-legacy", "2026-11-11T00:00:00", false, false);
        old.put("cmd", "BROADCAST"); old.put("hardware", "A3"); old.put("power", "89%"); insert(old);
        Document alias = legacy("adv-alias", "2026-11-12T00:00:00", true, true);
        alias.put("cmd", "broadcast"); alias.put("store_id", 7L); alias.put("hardware", "A3"); insert(alias);
        UnifiedLockLogPageReqVO req = request("BROADCAST");
        assertEquals(3, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setHardware("A3"); req.setFuzzy(true); assertConsistent(req);
        req.setPowerMin(89); req.setPowerMax(100);
        assertEquals(2, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setSourceClient("C"); assertConsistent(req);
    }

    @Test
    void storeTenantDeletedAndTimeLimitsApplyToCountsAndWindows() {
        Document valid = exchange("valid", 2, "2026-11-19T23:59:59", "2026-11-19T23:59:59", null); insert(valid);
        Document wrongStore = exchange("wrong-store", 2, "2026-11-10T00:00:00", "2026-11-10T00:00:00", null);
        wrongStore.put("store_id", 8L); insert(wrongStore);
        Document wrongTenant = exchange("wrong-tenant", 2, "2026-11-10T00:00:00", "2026-11-10T00:00:00", null);
        wrongTenant.put("tenant_id", 2L); insert(wrongTenant);
        Document deleted = exchange("deleted", 2, "2026-11-10T00:00:00", "2026-11-10T00:00:00", null);
        deleted.put("deleted", true); insert(deleted);
        UnifiedLockLogPageReqVO req = request("EXCHANGE");
        assertEquals(1, repository.count(req, 1L, List.of(7L), null)); assertConsistent(req);
        req.setDeviceMac("CD C4 D6 3D 55 E0"); assertEquals(1, repository.count(req, 1L, List.of(7L), null));
        assertEquals(0, repository.count(req, 1L, List.of(), null));
    }

    @Test
    void emptyAndBeyondLastPagesStillHaveAccurateTotal() {
        UnifiedLockLogPageReqVO req = request("BROADCAST");
        assertConsistent(req);
        assertEquals(0, repository.count(req, 1L, List.of(7L), null));
        req.setPageNo(100);
        assertTrue(repository.window(req, 1L, List.of(7L), null).list().isEmpty());
        assertFalse(repository.window(req, 1L, List.of(7L), null).hasMore());
    }

    @Test
    void disabledTenantModeDoesNotDuplicateCanonicalExchanges() {
        LockLogTenantPolicy policy = new LockLogTenantPolicy();
        ReflectionTestUtils.setField(policy, "enabled", false);
        ReflectionTestUtils.setField(repository, "tenantPolicy", policy);
        insert(exchange("one-business-group", 2, "2026-11-10T00:00:00", "2026-11-10T00:00:00", null));
        UnifiedLockLogPageReqVO req = request("EXCHANGE");
        assertEquals(1, repository.count(req, null, List.of(7L), null));
        assertEquals(1, repository.window(req, null, List.of(7L), null).list().size());
        assertEquals(1, repository.page(req, null, List.of(7L), null, 0).getTotal());
    }

    @Test
    void pageFloorKeepsCompetingLegacyRowsEqualTimestampsAndLaterPages() {
        for (String kind : List.of("EXCHANGE", "BROADCAST")) {
            mongo.getCollection(LogMongoRepository.COLLECTION_NAME).deleteMany(new Document());
            for (int i = 0; i < 12; i++) {
                Document doc = exchange("current-" + i, 2, "2026-11-10T12:00:00", "2026-11-10T12:00:00", null);
                if ("BROADCAST".equals(kind)) {
                    doc.put("log_kind", kind); doc.put("hardware", "A3"); doc.put("power", 90); doc.remove("send");
                }
                insert(doc);
            }
            for (int i = 0; i < 4; i++) {
                Document doc = legacy("legacy-" + i, "2026-11-10T12:00:00", false, false);
                if ("BROADCAST".equals(kind)) doc.put("cmd", "broadcast");
                if (i == 0) doc.put("_id", new org.bson.types.ObjectId());
                insert(doc);
            }
            Document older = legacy("older", "2026-11-09T12:00:00", true, true);
            if ("BROADCAST".equals(kind)) older.put("cmd", "broadcast");
            insert(older);
            UnifiedLockLogPageReqVO req = request(kind);
            assertEquals(17, repository.count(req, 1L, List.of(7L), null));
            assertConsistent(req);
            assertTrue(repository.window(req, 1L, List.of(7L), null).list().get(0).getId().matches("[0-9a-f]{24}"));
        }
    }

    @Test
    void pageFloorRetriesWhenCandidatesDisappearBetweenProbeAndRead() {
        for (String kind : List.of("EXCHANGE", "BROADCAST")) {
            mongo.getCollection(LogMongoRepository.COLLECTION_NAME).deleteMany(new Document());
            for (int i = 0; i < 6; i++) {
                Document doc = exchange("current-" + i, 2, "2026-11-10T12:00:00", "2026-11-10T12:00:00", null);
                if ("BROADCAST".equals(kind)) {doc.put("log_kind", kind); doc.remove("send");}
                insert(doc);
                Document old = legacy("legacy-" + i, "2026-11-09T12:00:00", false, false);
                if ("BROADCAST".equals(kind)) old.put("cmd", "broadcast");
                insert(old);
            }
            MongoTemplate changing = org.mockito.Mockito.spy(mongo);
            java.util.concurrent.atomic.AtomicBoolean removed = new java.util.concurrent.atomic.AtomicBoolean();
            org.mockito.Mockito.doAnswer(invocation -> {
                Object keys = invocation.callRealMethod();
                org.springframework.data.mongodb.core.query.Query query = invocation.getArgument(0);
                if (query.getFieldsObject().size() == 2 && removed.compareAndSet(false, true)) {
                    mongo.getCollection(LogMongoRepository.COLLECTION_NAME).deleteMany(new Document("_id", new Document("$regex", "^current-")));
                }
                return keys;
            }).when(changing).find(org.mockito.ArgumentMatchers.any(org.springframework.data.mongodb.core.query.Query.class),
                    org.mockito.ArgumentMatchers.eq(Document.class), org.mockito.ArgumentMatchers.eq(LogMongoRepository.COLLECTION_NAME));
            ReflectionTestUtils.setField(repository, "mongoTemplate", changing);
            var result = repository.window(request(kind), 1L, List.of(7L), null);
            assertTrue(removed.get());
            assertEquals(2, result.list().size());
            assertTrue(result.list().stream().allMatch(row -> row.getId().startsWith("legacy-")));
            assertTrue(result.hasMore());
            ReflectionTestUtils.setField(repository, "mongoTemplate", mongo);
        }
    }

    private void assertConsistent(UnifiedLockLogPageReqVO req) {
        long total = repository.count(req, 1L, List.of(7L), null);
        List<String> all = new ArrayList<>();
        for (int page = 1; page <= total / req.getPageSize() + 1; page++) {
            req.setPageNo(page);
            var window = repository.window(req, 1L, List.of(7L), null);
            var standard = repository.page(req, 1L, List.of(7L), null, 0);
            assertEquals(total, standard.getTotal());
            assertEquals(standard.getList().stream().map(this::fingerprint).toList(), window.list().stream().map(this::fingerprint).toList());
            assertEquals(page * req.getPageSize() < total, window.hasMore());
            all.addAll(window.list().stream().map(this::fingerprint).toList());
        }
        assertEquals(total, all.size());
        assertEquals(all.size(), new HashSet<>(all).size());
        req.setPageNo(1);
    }

    private String fingerprint(UnifiedLockLogRespVO row) {
        return row.getId() + "/" + (row.getSend() == null ? "" : row.getSend().getRawHex())
                + "/" + (row.getReply() == null ? "" : row.getReply().getRawHex());
    }
    private UnifiedLockLogPageReqVO request(String kind) {
        UnifiedLockLogPageReqVO req = new UnifiedLockLogPageReqVO(); req.setPageNo(1); req.setPageSize(2); req.setLogKind(kind);
        req.setCreateTime(new LocalDateTime[]{LocalDateTime.parse("2026-11-09T00:00:00"),LocalDateTime.parse("2026-11-19T23:59:59")});
        return req;
    }
    private Document base(String id, String time) {
        return new Document("_id", id).append("store_id", 7L).append("tenant_id", 1L).append("deleted", false)
                .append("create_time", date(time)).append("room", "801").append("deviceMac", MAC).append("source_client", "C").append("transport", "BLE");
    }
    private Document exchange(String id, int version, String created, String sent, String replied) {
        Document doc = base(id, created).append("log_kind", "EXCHANGE").append("query_version", version);
        if (sent != null) doc.put("send", frame("A0", SEND, sent, List.of("A", "A0")));
        if (replied != null) doc.put("reply", frame("B0", REPLY, replied, List.of("B", "B0", "B0A", "B0A0")));
        return doc;
    }
    private Document legacy(String id, String time, boolean aliasStore, boolean aliasTime) {
        Document doc = base(id, time).append("cmd", "A0").append("type", 1).append("contentStr", SEND).append("platform_source", "C_CLIENT");
        if (aliasStore) {doc.remove("store_id"); doc.put("storeId", 7L);}
        if (aliasTime) {doc.remove("create_time"); doc.put("createTime", date(time));}
        return doc;
    }
    private Document frame(String cmd, String raw, String time, List<String> prefixes) {
        return new Document("cmd", cmd).append("raw_hex", raw).append("message_id", "001302")
                .append("prefixes", prefixes).append("event_id", time).append("observed_at", date(time));
    }
    private Date date(String text) {return Date.from(LocalDateTime.parse(text).atZone(ZoneId.of("Asia/Shanghai")).toInstant());}
    private void insert(Document doc) {mongo.insert(doc, LogMongoRepository.COLLECTION_NAME);}
}
