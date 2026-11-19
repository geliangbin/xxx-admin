package com.nexloko.lkl.module.hotel.dal.mongo.log;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.UnifiedLockLogWindowRespVO;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.util.CloseableIterator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.function.Function;

import static com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository.COLLECTION_NAME;

final class BroadcastLockLogReader {

    private static final List<String> DISPLAY_FIELDS = List.of("_id", "store_id", "storeId", "room", "deviceMac",
            "device_mac", "create_time", "createTime", "log_kind", "protocol", "hardware", "firmware", "power");
    private static final List<String> CURRENT_FIELDS = List.of("raw_hex", "source_client", "transport", "rssi",
            "scan_session_id", "entrypoint", "exchange_id");
    private static final List<String> LEGACY_FIELDS = List.of("cmd", "contentStr", "content_str", "content",
            "description", "sendCmd", "send_cmd", "platform_source", "platformSource", "log_scene", "logScene",
            "source");

    private final MongoTemplate mongoTemplate;
    private final LogMongoRepository legacy;
    private final long queryMaxTimeMs;
    private final long countMaxTimeMs;

    BroadcastLockLogReader(MongoTemplate mongoTemplate, LogMongoRepository legacy,
                           long queryMaxTimeMs, long countMaxTimeMs) {
        this.mongoTemplate = mongoTemplate;
        this.legacy = legacy;
        this.queryMaxTimeMs = queryMaxTimeMs;
        this.countMaxTimeMs = countMaxTimeMs;
    }

    long count(List<Branch> branches) {
        long total = 0;
        for (Branch branch : branches) {
            total += mongoTemplate.count(Query.query(branch.criteria()).maxTimeMsec(countMaxTimeMs), COLLECTION_NAME);
        }
        return total;
    }

    UnifiedLockLogWindowRespVO window(UnifiedLockLogPageReqVO req, List<Branch> branches,
                                     Function<Document, UnifiedLockLogRespVO> toView) {
        int size = req.getPageSize();
        long offset = (req.getPageNo() - 1L) * size;
        return UnifiedLockLogWindowRespVO.from(merge(branches, offset, size + 1, toView), size);
    }

    PageResult<UnifiedLockLogRespVO> page(UnifiedLockLogPageReqVO req, List<Branch> branches, int exportLimit,
                                         Function<Document, UnifiedLockLogRespVO> toView) {
        long total = 0;
        List<Branch> matching = new ArrayList<>();
        for (Branch branch : branches) {
            Query countQuery = Query.query(branch.criteria()).maxTimeMsec(countMaxTimeMs);
            if (exportLimit > 0) {
                countQuery.limit((int) (exportLimit - total + 1));
            }
            long count = mongoTemplate.count(countQuery, COLLECTION_NAME);
            total += count;
            if (total > exportLimit && exportLimit > 0) {
                return new PageResult<>(List.of(), total);
            }
            if (count > 0) {
                matching.add(branch);
            }
        }

        boolean paginated = !PageParam.PAGE_SIZE_NONE.equals(req.getPageSize());
        long offset = paginated ? (req.getPageNo() - 1L) * req.getPageSize() : 0L;
        if (offset >= total) {
            return new PageResult<>(List.of(), total);
        }
        int size = paginated ? req.getPageSize() : exportLimit > 0 ? exportLimit : Integer.MAX_VALUE;
        if (matching.size() == 1) {
            Branch branch = matching.get(0);
            List<UnifiedLockLogRespVO> rows = mongoTemplate.find(readQuery(branch).skip(offset).limit(size),
                            Document.class, COLLECTION_NAME).stream()
                    .map(doc -> render(branch, doc, toView)).toList();
            return new PageResult<>(rows, total);
        }
        return new PageResult<>(merge(matching, offset, size, toView), total);
    }

    private Query readQuery(Branch branch) {
        Query query = Query.query(branch.criteria()).maxTimeMsec(queryMaxTimeMs)
                .with(Sort.by(Sort.Order.desc(branch.dateField()), Sort.Order.desc("_id")));
        DISPLAY_FIELDS.forEach(query.fields()::include);
        CURRENT_FIELDS.forEach(query.fields()::include);
        if (branch.legacy()) LEGACY_FIELDS.forEach(query.fields()::include);
        return query;
    }

    private List<UnifiedLockLogRespVO> merge(List<Branch> branches, long offset, int size,
                                             Function<Document, UnifiedLockLogRespVO> toView) {
        return merge(branches, offset, size, toView, true);
    }

    private List<UnifiedLockLogRespVO> merge(List<Branch> branches, long offset, int size,
                                             Function<Document, UnifiedLockLogRespVO> toView, boolean useFloor) {
        PriorityQueue<Head> heads = new PriorityQueue<>((left, right) -> compare(right, left));
        List<CloseableIterator<Document>> cursors = new ArrayList<>();
        List<UnifiedLockLogRespVO> rows = new ArrayList<>();
        Date floor = useFloor ? pageFloor(branches, offset + size) : null;
        try {
            for (Branch branch : branches) {
                Query query = readQuery(branch).cursorBatchSize(Math.min(128, size));
                if (floor != null) query.addCriteria(Criteria.where(branch.dateField()).gte(floor));
                long branchLimit = offset + size;
                if (branchLimit <= Integer.MAX_VALUE) {
                    query.limit((int) branchLimit);
                }
                CloseableIterator<Document> cursor = mongoTemplate.stream(query, Document.class, COLLECTION_NAME);
                cursors.add(cursor);
                if (cursor.hasNext()) {
                    heads.add(new Head(branch, cursor, cursor.next()));
                }
            }
            long scanned = 0;
            while (!heads.isEmpty() && rows.size() < size) {
                Head head = heads.remove();
                if (scanned++ >= offset) {
                    rows.add(render(head.branch(), head.document(), toView));
                }
                if (rows.size() < size && head.cursor().hasNext()) {
                    heads.add(new Head(head.branch(), head.cursor(), head.cursor().next()));
                }
            }
        } finally {
            cursors.forEach(CloseableIterator::close);
        }
        if (floor != null && rows.size() < size) return merge(branches, offset, size, toView, false);
        return rows;
    }

    private Date pageFloor(List<Branch> branches, long needed) {
        if (branches.isEmpty() || needed < 1 || needed > 2000) return null;
        Branch first = branches.get(0);
        Query probe = Query.query(first.criteria()).with(Sort.by(Sort.Order.desc(first.dateField()), Sort.Order.desc("_id")))
                .limit((int) needed).maxTimeMsec(queryMaxTimeMs);
        probe.fields().include("_id").include(first.dateField());
        List<Document> keys = mongoTemplate.find(probe, Document.class, COLLECTION_NAME);
        if (keys.size() < needed) return null;
        Object value = keys.get(keys.size() - 1).get(first.dateField());
        return value instanceof Date date ? date : null;
    }

    private UnifiedLockLogRespVO render(Branch branch, Document doc, Function<Document, UnifiedLockLogRespVO> toView) {
        UnifiedLockLogRespVO row = toView.apply(doc);
        if ("createTime".equals(branch.dateField())) {
            row.setObservedAt(legacy.toLocalDateTime(doc.get("createTime")));
        }
        return row;
    }

    private static int compare(Head left, Head right) {
        int byTime = compareValue(left.document().get(left.branch().dateField()),
                right.document().get(right.branch().dateField()));
        return byTime != 0 ? byTime : compareValue(left.document().get("_id"), right.document().get("_id"));
    }

    // Match MongoDB simple-collation ordering for the Date and ID types used by lock_log.
    static int compareValue(Object left, Object right) {
        int byType = Integer.compare(typeOrder(left), typeOrder(right));
        if (byType != 0) return byType;
        if (left instanceof Date a && right instanceof Date b) return a.compareTo(b);
        if (left instanceof ObjectId a && right instanceof ObjectId b) return a.compareTo(b);
        if (left instanceof Number a && right instanceof Number b) return Long.compare(a.longValue(), b.longValue());
        return Arrays.compareUnsigned(Objects.toString(left, "").getBytes(StandardCharsets.UTF_8),
                Objects.toString(right, "").getBytes(StandardCharsets.UTF_8));
    }

    private static int typeOrder(Object value) {
        if (value == null) return 0;
        if (value instanceof Number) return 1;
        if (value instanceof ObjectId) return 3;
        if (value instanceof Date) return 4;
        return 2;
    }

    record Branch(Criteria criteria, String dateField, boolean legacy) { }

    private record Head(Branch branch, CloseableIterator<Document> cursor, Document document) { }
}
