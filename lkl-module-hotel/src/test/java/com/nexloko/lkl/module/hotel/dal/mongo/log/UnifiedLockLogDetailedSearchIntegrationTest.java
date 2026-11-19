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
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.util.CloseableIterator;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Disposable synthetic database only. Includes exact sparse, empty, and historical-format searches. */
@EnabledIfEnvironmentVariable(named = "NEXLOKO_TEST_MONGO_URI", matches = ".+")
class UnifiedLockLogDetailedSearchIntegrationTest {
    private MongoClient client;
    private MongoTemplate mongo;
    private UnifiedLockLogRepository repository;
    private final List<Document> inserted = new ArrayList<>();
    private static final Date AT = Date.from(Instant.parse("2026-11-10T04:00:00Z"));

    @BeforeEach void start() {
        client = MongoClients.create(System.getenv("NEXLOKO_TEST_MONGO_URI"));
        mongo = new MongoTemplate(client, "nexloko_detail_test_" + UUID.randomUUID().toString().replace("-", ""));
        repository = new UnifiedLockLogRepository();
        ReflectionTestUtils.setField(repository, "mongoTemplate", mongo);
        ReflectionTestUtils.setField(repository, "legacy", new LogMongoRepository());
        ReflectionTestUtils.setField(repository, "tenantPolicy", new LockLogTenantPolicy());
        LogMongoIndexInitializer indexes = new LogMongoIndexInitializer();
        ReflectionTestUtils.setField(indexes, "mongoTemplate", mongo); indexes.run(null);
    }
    @AfterEach void stop() { mongo.getDb().drop(); client.close(); }

    @Test void detailedSearchPreservesAllSupportedHistoricalLayoutsAndFallbackFields() {
        int n = 0;
        for (String raw : List.of(packet("A1",26,16,"0C"), packet("A2",38,16,"09"), packet("A2",24,8,"09"),
                packet("A4",40,30,"0D"), packet("A4",20,16,"0D"), packet("B0",38,2,"A2"), packet("B0",40,2,"A2"),
                packet("B1",40,16,"01"), packet("B2",32,18,"09"), "B2A209" + "00".repeat(6))) {
            insert(oldFrame("old-" + n++, raw));
            for (String field : List.of("contentStr","content_str","description","sendCmd","send_cmd","content")) {
                Document legacy = base("legacy-" + n++).append("cmd", "0x" + raw.substring(0, 2)).append("type", raw.startsWith("A") ? 1 : 2);
                legacy.put(field, "原始数据: " + raw.toLowerCase().replaceAll("(..)", "0x$1 ： "));
                insert(legacy);
            }
        }
        insert(base("mode-alias").append("cmd","a2").append("function_mode","0x09").append("content", "01020304").append("type",1));
        insert(base("stored-code").append("cmd"," A209 ").append("type",1));
        insert(base("reply-stale-cmd").append("cmd","A2").append("type",2).append("description",packet("B0",38,2,"A2")));
        insert(base("send-cmd-mode").append("cmd","B0").append("send_cmd","0xA2").append("type",2));
        insert(base("numeric-mode").append("cmd","A2").append("functionMode",10).append("type",1));
        insert(base("numeric-send-cmd").append("cmd","B0").append("sendCmd",10).append("type",2));
        // Alias store and timestamps must remain visible through the compatibility branch.
        Document alias = base("store-time-alias").append("cmd","A2").append("functionMode","09").append("type",1);
        alias.remove("store_id"); alias.put("storeId",7L); alias.remove("create_time"); alias.put("createTime",AT); insert(alias);
        for (String code : List.of("A1","A10","A10C","A2","A20","A209","A210","A4","A40D","B0","B0A","B0A2","B010","B1","B101","B2","B209","A2FF","B0FF")) {
            UnifiedLockLogPageReqVO req = request();
            if (code.startsWith("A")) req.setSendCommandPrefix(code); else req.setReplyCommandPrefix(code);
            assertReference(req, null);
        }
        UnifiedLockLogPageReqVO generic = request(); assertReference(generic,"A209"); assertReference(generic,"B0A2");
    }

    @Test void irrelevantSubmodesNeverReachHistoricalJavaDecoding() {
        List<Document> data = new ArrayList<>();
        for (int i=0;i<1200;i++) {
            data.add(oldFrame("noise-old-"+i,packet("A2",38,16,"10")));
            data.add(base("noise-legacy-"+i).append("cmd","A2").append("functionMode","10").append("contentStr",packet("A2",38,16,"10")).append("type",1));
        }
        mongo.insert(data,LogMongoRepository.COLLECTION_NAME);
        insert(oldFrame("hit-old",packet("A2",38,16,"09")));
        insert(base("hit-legacy").append("cmd","A2").append("functionMode","09").append("type",1));
        MongoTemplate observed = spy(mongo); AtomicInteger consumed = new AtomicInteger();
        doAnswer(invocation -> {
            CloseableIterator<Document> delegate = (CloseableIterator<Document>) invocation.callRealMethod();
            return new CloseableIterator<Document>() {
                public boolean hasNext() {return delegate.hasNext();}
                public Document next() {Document doc=delegate.next(); assertFalse(doc.getString("_id").startsWith("noise-")); consumed.incrementAndGet(); return doc;}
                public void close() {delegate.close();}
            };
        }).when(observed).stream(any(Query.class),eq(Document.class),eq(LogMongoRepository.COLLECTION_NAME));
        ReflectionTestUtils.setField(repository,"mongoTemplate",observed);
        UnifiedLockLogPageReqVO req=request(); req.setSendCommandPrefix("A209");
        assertEquals(2,repository.count(req,1L,List.of(7L),null));
        assertEquals(2,repository.window(req,1L,List.of(7L),null).list().size());
        assertEquals(4,consumed.get());
        req.setSendCommandPrefix("A2FF");
        assertEquals(0,repository.count(req,1L,List.of(7L),null));
        assertTrue(repository.window(req,1L,List.of(7L),null).list().isEmpty());
        assertEquals(4,consumed.get());
    }

    @Test void currentDetailedFiltersKeepPairingCountsAndLaterPages() {
        for(int i=0;i<7;i++) {
            Document doc=oldFrame("paired-"+i,packet("A2",38,16,"09")); doc.put("query_version",2);
            doc.get("send",Document.class).put("prefixes",List.of("A","A2","A20","A209"));
            String raw=packet("B0",38,2,"A2");
            doc.put("reply",new Document("cmd","B0").append("raw_hex",raw).append("observed_at",AT).append("prefixes",List.of("B","B0","B0A","B0A2")));
            insert(doc);
        }
        UnifiedLockLogPageReqVO req=request();req.setPageSize(3);req.setSendCommandPrefix("A209");req.setReplyCommandPrefix("B0A2");req.setPairStatus("PAIRED");
        assertEquals(7,repository.count(req,1L,List.of(7L),null));
        List<String> ids=new ArrayList<>();
        for(int page=1;page<=3;page++) {req.setPageNo(page);var w=repository.window(req,1L,List.of(7L),null);ids.addAll(w.list().stream().map(UnifiedLockLogRespVO::getId).toList());assertEquals(page<3,w.hasMore());}
        assertEquals(7,new HashSet<>(ids).size());
    }

    @Test void compatibilityBranchesShareOneOperationDeadline() {
        MongoTemplate slow=mock(MongoTemplate.class);
        when(slow.count(any(Query.class),eq(LogMongoRepository.COLLECTION_NAME))).thenAnswer(inv -> {Thread.sleep(40);return 0L;});
        ReflectionTestUtils.setField(repository,"mongoTemplate",slow);ReflectionTestUtils.setField(repository,"countMaxTimeMs",5L);
        assertThrows(QueryTimeoutException.class,()->repository.count(request(),1L,List.of(7L),null));
        verify(slow,atMostOnce()).count(any(Query.class),eq(LogMongoRepository.COLLECTION_NAME));
    }

    @Test void additionalReplyUsesItsOwnIndexArmAndOverlappingRepliesAreCountedOnce() {
        for (int i=0;i<2;i++) {
            Document doc=oldFrame("additional-"+i,packet("A2",38,16,"0C"));doc.put("query_version",2);
            doc.get("send",Document.class).put("prefixes",List.of("A","A2","A20","A20C"));
            Document b2=new Document("cmd","B2").append("raw_hex",packet("B2",32,18,"09"))
                    .append("observed_at",AT).append("prefixes",List.of("B","B2","B20","B209"));
            doc.put("reply_b2",b2);
            if(i==1) {doc.put("reply",new Document(b2));doc.remove("store_id");doc.put("storeId",7L);}
            insert(doc);
        }
        for(String code:List.of("B2","B20","B209")) {
            UnifiedLockLogPageReqVO req=request();req.setReplyCommandPrefix(code);
            assertEquals(2,repository.count(req,1L,List.of(7L),null));
            var window=repository.window(req,1L,List.of(7L),null);
            assertEquals(2,window.list().size());
            assertEquals(2,window.list().stream().map(UnifiedLockLogRespVO::getId).distinct().count());
            assertEquals(2,repository.page(req,1L,List.of(7L),null,0).getTotal());
        }
    }

    @SuppressWarnings("unchecked") private void assertReference(UnifiedLockLogPageReqVO req,String prefix) {
        long expected=0;
        for(Document doc:inserted) {
            List<UnifiedLockLogRespVO> groups=ReflectionTestUtils.invokeMethod(repository,"historicalGroups",doc,false);
            for(var group:groups) if(Boolean.TRUE.equals(ReflectionTestUtils.invokeMethod(repository,"matchesGroup",group,req,prefix))) expected++;
        }
        assertEquals(expected,repository.count(req,1L,List.of(7L),prefix),"count "+req+" / "+prefix);
        assertEquals(expected,repository.page(req,1L,List.of(7L),prefix,0).getTotal());
        var window=repository.window(req,1L,List.of(7L),prefix);
        assertEquals(Math.min(req.getPageSize(),expected),window.list().size());
        assertEquals(expected>req.getPageSize(),window.hasMore());
    }
    private UnifiedLockLogPageReqVO request() {
        var req=new UnifiedLockLogPageReqVO();req.setLogKind("EXCHANGE");req.setPageNo(1);req.setPageSize(20);
        req.setCreateTime(new LocalDateTime[]{LocalDateTime.parse("2026-11-09T00:00:00"),LocalDateTime.parse("2026-11-19T23:59:59")}); return req;
    }
    private Document base(String id) {return new Document("_id",id).append("store_id",7L).append("tenant_id",1L).append("deleted",false).append("create_time",AT).append("deviceMac","000000000000").append("room","805");}
    private Document oldFrame(String id,String raw) {
        String side=raw.startsWith("A")?"send":"reply";
        return base(id).append("log_kind","EXCHANGE").append("query_version",1).append(side,new Document("cmd",raw.substring(0,2)).append("raw_hex",raw).append("observed_at",AT));
    }
    private void insert(Document doc) {inserted.add(doc);mongo.insert(doc,LogMongoRepository.COLLECTION_NAME);}
    private String packet(String head,int length,int offset,String mode) {String raw=head+"0".repeat(length-2);return raw.substring(0,offset)+mode+raw.substring(offset+2);}
}
