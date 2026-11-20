package com.nexloko.lkl.module.hotel.dal.mongo.log;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.service.log.LockLogTenantPolicy;
import com.nexloko.lkl.module.hotel.service.log.UnifiedLockLogProtocol;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.util.CloseableIterator;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Always uses a disposable database; never point the test URI at an application database. */
@EnabledIfEnvironmentVariable(named = "NEXLOKO_TEST_MONGO_URI", matches = ".+")
class UnifiedLockLogSequenceSearchIntegrationTest {
    private static final Date AT = Date.from(Instant.parse("2026-11-19T09:23:29Z"));
    private MongoClient client;
    private MongoTemplate mongo;
    private UnifiedLockLogRepository repository;
    private final List<Document> inserted = new ArrayList<>();

    @BeforeEach void start() {
        client = MongoClients.create(System.getenv("NEXLOKO_TEST_MONGO_URI"));
        mongo = new MongoTemplate(client, "nexloko_sequence_test_" + UUID.randomUUID().toString().replace("-", ""));
        repository = new UnifiedLockLogRepository();
        ReflectionTestUtils.setField(repository, "mongoTemplate", mongo);
        ReflectionTestUtils.setField(repository, "legacy", new LogMongoRepository());
        ReflectionTestUtils.setField(repository, "tenantPolicy", new LockLogTenantPolicy());
        LogMongoIndexInitializer indexes = new LogMongoIndexInitializer();
        ReflectionTestUtils.setField(indexes, "mongoTemplate", mongo);
        indexes.run(null);
    }

    @AfterEach void stop() { mongo.getDb().drop(); client.close(); }

    @Test void exactAndPartialSequencesAgreeWithDecodedPacketsAcrossHistoricalLayouts() {
        int number = 0;
        for (String serial : List.of("001321", "A01321", "001322")) {
            for (String raw : packets(serial)) {
                insert(exchange("old-" + number++, raw, false));
                insert(exchange("current-" + number++, raw, true));
                for (String field : List.of("contentStr", "content_str", "description", "sendCmd", "send_cmd", "content")) {
                    insert(base("legacy-" + number++).append("cmd", raw.substring(0, 2))
                            .append("type", raw.startsWith("A") ? 1 : 2)
                            .append(field, raw.toLowerCase().replaceAll("(..)", "0x$1 ： ")));
                }
            }
        }
        // A physical record counter is not a command ID. A packet wins over a stale stored ID.
        String physical = put(packet("B1", 40, "001321", 2), 28, "0100");
        insert(base("physical-counter").append("cmd", "B1").append("type", 2)
                .append("contentStr", physical).append("messageId", "001321").append("recordMessageId", "001321"));
        insert(base("stale-id").append("cmd", "A2").append("type", 1)
                .append("contentStr", packet("A2", 38, "001322", 2)).append("messageId", "001321"));
        insert(base("stored-only").append("cmd", "A2").append("type", 1).append("message_id", "001321"));
        Document alias = exchange("alias", packet("A2", 38, "001321", 2), false);
        alias.put("storeId", alias.remove("store_id")); insert(alias);
        Document dateAlias = base("date-alias").append("cmd", "A2").append("type", 1).append("messageId", "001321");
        dateAlias.put("createTime", dateAlias.remove("create_time")); insert(dateAlias);

        assertReference(request("001321", true)); // Same parameters as the reported request.
        assertReference(request("001321", false));
        assertReference(request("1321", true));
        assertReference(request("A0", true));
        assertReference(request("1", true));
        assertReference(request("FFFFFF", true));
        UnifiedLockLogPageReqVO combined = request("001321", true);
        combined.setSendCommandPrefix("A2"); assertReference(combined);
        combined.setSendCommandPrefix(null); combined.setReplyCommandPrefix("B0"); assertReference(combined);
    }

    @Test void pairedFramesCountOnceAndPaginationDoesNotDuplicateOrLoseGroups() {
        for (int i = 0; i < 7; i++) {
            Document doc = exchange("paired-" + i, packet("A2", 38, "001321", 2), true);
            doc.put("reply", frame(packet("B0", 38, "001321", 4), true));
            doc.put("reply_b2", frame(put(packet("B2", 32, "001321", 12), 10, "A2"), true));
            if (i == 6) doc.put("storeId", doc.remove("store_id"));
            insert(doc);
        }
        UnifiedLockLogPageReqVO req = request("001321", true); req.setPageSize(3);
        req.setPairStatus("PAIRED"); req.setReplyCommandPrefix("B0");
        assertEquals(7, repository.count(req, 1L, List.of(7L), null));
        assertEquals(7, repository.page(req, 1L, List.of(7L), null, 0).getTotal());
        List<String> ids = new ArrayList<>();
        for (int page = 1; page <= 3; page++) {
            req.setPageNo(page);
            var window = repository.window(req, 1L, List.of(7L), null);
            ids.addAll(window.list().stream().map(UnifiedLockLogRespVO::getId).toList());
            assertEquals(page < 3, window.hasMore());
        }
        assertEquals(7, ids.size()); assertEquals(7, new HashSet<>(ids).size());
        req.setPageNo(4); assertTrue(repository.window(req, 1L, List.of(7L), null).list().isEmpty());
        req.setPageNo(1); req.setReplyCommandPrefix("B2");
        assertEquals(7, repository.count(req, 1L, List.of(7L), null));
    }

    @Test void frameTimeBoundariesAndTenantStoreDeletionFiltersRemainEffective() {
        for (boolean current : List.of(false, true)) {
            Document boundary = exchange("boundary-" + current, packet("A2", 38, "001321", 2), current);
            boundary.put("create_time", Date.from(Instant.parse("2026-11-01T00:00:00Z")));
            insert(boundary); // The frame is inside the range although the group was created earlier.
            Document wrongStore = exchange("store-" + current, packet("A2", 38, "001321", 2), current);
            wrongStore.put("store_id", 8L); insert(wrongStore);
            Document wrongTenant = exchange("tenant-" + current, packet("A2", 38, "001321", 2), current);
            wrongTenant.put("tenant_id", 2L); insert(wrongTenant);
            Document deleted = exchange("deleted-" + current, packet("A2", 38, "001321", 2), current);
            deleted.put("deleted", true); insert(deleted);
        }
        var req = request("001321", true);
        assertEquals(2, repository.count(req, 1L, List.of(7L), null));
        assertEquals(2, repository.window(req, 1L, List.of(7L), null).list().size());
    }

    @Test void sparseAndAbsentSequencesDoNotDecodeUnrelatedHistory() {
        List<Document> noise = new ArrayList<>();
        String raw = packet("A2", 38, "999999", 2);
        for (int i = 0; i < 6000; i++) {
            noise.add(exchange("noise-old-" + i, raw, false));
            noise.add(base("noise-legacy-" + i).append("cmd", "A2").append("type", 1).append("contentStr", raw));
        }
        mongo.insert(noise, LogMongoRepository.COLLECTION_NAME);
        insert(exchange("hit-old", packet("A2", 38, "001321", 2), false));
        insert(base("hit-legacy").append("cmd", "A2").append("type", 1)
                .append("contentStr", packet("A2", 38, "001321", 2)));
        AtomicInteger consumed = new AtomicInteger();
        MongoTemplate observed = spy(mongo);
        doAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            CloseableIterator<Document> delegate = (CloseableIterator<Document>) invocation.callRealMethod();
            return new CloseableIterator<Document>() {
                public boolean hasNext() { return delegate.hasNext(); }
                public Document next() {
                    Document doc = delegate.next();
                    assertFalse(doc.getString("_id").startsWith("noise-"), "Unrelated history reached Java decoding");
                    consumed.incrementAndGet(); return doc;
                }
                public void close() { delegate.close(); }
            };
        }).when(observed).stream(any(Query.class), eq(Document.class), eq(LogMongoRepository.COLLECTION_NAME));
        ReflectionTestUtils.setField(repository, "mongoTemplate", observed);
        long start = System.nanoTime();
        var req = request("001321", true);
        assertEquals(2, repository.count(req, 1L, List.of(7L), null));
        assertEquals(2, repository.window(req, 1L, List.of(7L), null).list().size());
        assertEquals(4, consumed.get());
        req.setMessageId("FFFFFF");
        assertEquals(0, repository.count(req, 1L, List.of(7L), null));
        assertTrue(repository.window(req, 1L, List.of(7L), null).list().isEmpty());
        assertEquals(4, consumed.get());
        System.out.println("SEQUENCE_HISTORY: 12000 unrelated records, four operations ms=" + (System.nanoTime() - start) / 1_000_000);
    }

    @Test void canonicalSequenceArmUsesSequenceSortIndexForSparseResults() {
        List<Document> noise = new ArrayList<>();
        for (int i = 0; i < 6000; i++) noise.add(exchange("noise-" + i, packet("A2", 38, "999999", 2), true));
        mongo.insert(noise, LogMongoRepository.COLLECTION_NAME);
        insert(exchange("hit", packet("A2", 38, "001321", 2), true));
        AtomicInteger inspected = new AtomicInteger();
        MongoTemplate observed = spy(mongo);
        doAnswer(invocation -> {
            Query query = invocation.getArgument(0);
            if (query.getQueryObject().toJson().contains("send.message_id") && inspected.getAndIncrement() == 0) {
                Document plan = mongo.executeCommand(new Document("explain", new Document("find", LogMongoRepository.COLLECTION_NAME)
                        .append("filter", query.getQueryObject()).append("sort", query.getSortObject()).append("limit", 21))
                        .append("verbosity", "executionStats"));
                String winning = plan.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
                assertTrue(winning.contains("_sequence_sort"), winning);
                Number examined = (Number) plan.get("executionStats", Document.class).get("totalDocsExamined");
                assertTrue(examined.longValue() <= 2, plan.toJson());
                System.out.println("SEQUENCE_PLAN: sequence_sort, docsExamined=" + examined);
            }
            return invocation.callRealMethod();
        }).when(observed).stream(any(Query.class), eq(Document.class), eq(LogMongoRepository.COLLECTION_NAME));
        ReflectionTestUtils.setField(repository, "mongoTemplate", observed);
        assertEquals(1, repository.window(request("001321", true), 1L, List.of(7L), null).list().size());
        assertTrue(inspected.get() > 0);
    }

    private void assertReference(UnifiedLockLogPageReqVO req) {
        long expected = 0;
        for (Document doc : inserted) {
            List<UnifiedLockLogRespVO> groups = ReflectionTestUtils.invokeMethod(repository, "historicalGroups", doc, false);
            for (var group : groups) {
                if (Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(repository, "matchesGroup", group, req, null))) expected++;
            }
        }
        assertEquals(expected, repository.count(req, 1L, List.of(7L), null), "count " + req);
        assertEquals(expected, repository.page(req, 1L, List.of(7L), null, 0).getTotal());
        var window = repository.window(req, 1L, List.of(7L), null);
        assertEquals(Math.min(req.getPageSize(), expected), window.list().size());
        assertEquals(expected > req.getPageSize(), window.hasMore());
    }

    private UnifiedLockLogPageReqVO request(String serial, boolean fuzzy) {
        var req = new UnifiedLockLogPageReqVO(); req.setLogKind("EXCHANGE");
        req.setPageNo(1); req.setPageSize(20); req.setMessageId(serial); req.setFuzzy(fuzzy);
        req.setCreateTime(new LocalDateTime[]{LocalDateTime.parse("2026-11-09T00:00:00"), LocalDateTime.parse("2026-11-19T23:59:59")});
        return req;
    }

    private Document base(String id) {
        return new Document("_id", id).append("tenant_id", 1L).append("store_id", 7L).append("deleted", false)
                .append("create_time", AT).append("room", "801").append("deviceMac", "000000000000");
    }
    private Document exchange(String id, String raw, boolean current) {
        return base(id).append("log_kind", "EXCHANGE").append("query_version", current ? 2 : 1)
                .append(raw.startsWith("A") ? "send" : "reply", frame(raw, current));
    }
    private Document frame(String raw, boolean current) {
        Document frame = new Document("cmd", raw.substring(0, 2)).append("raw_hex", raw).append("observed_at", AT);
        if (current) {
            frame.put("message_id", UnifiedLockLogProtocol.sequence(raw));
            String code = UnifiedLockLogProtocol.commandCode(raw);
            List<String> prefixes = new ArrayList<>();
            for (int i = 1; i <= code.length(); i++) prefixes.add(code.substring(0, i));
            frame.put("prefixes", prefixes);
        }
        return frame;
    }
    private List<String> packets(String serial) {
        List<String> packets = new ArrayList<>();
        packets.add(packet("A0", 18, serial, 2)); packets.add(packet("A0", 24, serial, 2));
        packets.add(packet("A1", 26, serial, 2)); packets.add(packet("A2", 24, serial, 2));
        packets.add(packet("A2", 38, serial, 2)); packets.add(packet("A4", 20, serial, 2));
        packets.add(packet("A4", 40, serial, 2)); packets.add(packet("B0", 38, serial, 4));
        packets.add(packet("B0", 40, serial, 4)); packets.add(packet("B4", 22, serial, 2));
        packets.add(put(packet("B2", 32, serial, 12), 10, "A2"));
        packets.add(put(packet("B1", 40, serial, 32), 28, "1500"));
        packets.add(put(packet("B5", 40, serial, 32), 28, "1500"));
        return packets;
    }
    private String packet(String head, int length, String serial, int offset) {
        return put(head + "0".repeat(length - 2), offset, serial);
    }
    private String put(String raw, int offset, String value) {
        return raw.substring(0, offset) + value + raw.substring(offset + value.length());
    }
    private void insert(Document doc) { inserted.add(doc); mongo.insert(doc, LogMongoRepository.COLLECTION_NAME); }
}
