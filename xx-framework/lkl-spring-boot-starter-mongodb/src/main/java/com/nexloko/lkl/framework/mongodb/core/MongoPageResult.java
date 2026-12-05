package com.nexloko.lkl.framework.mongodb.core;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * MongoDB 分页结果对象。
 *
 * @param <T> 文档类型
 */
public class MongoPageResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页码，从 1 开始 */
    private int pageNo;

    /** 每页条数 */
    private int pageSize;

    /** 总条数 */
    private long total;

    /** 总页数 */
    private long pages;

    /** 当前页数据 */
    private List<T> records;

    public MongoPageResult() {
        this.records = Collections.emptyList();
    }

    public MongoPageResult(int pageNo, int pageSize, long total, List<T> records) {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.total = total;
        this.pages = pageSize <= 0 ? 0 : (total + pageSize - 1) / pageSize;
        this.records = records == null ? Collections.<T>emptyList() : records;
    }

    public static <T> MongoPageResult<T> empty(int pageNo, int pageSize) {
        return new MongoPageResult<T>(pageNo, pageSize, 0L, Collections.<T>emptyList());
    }

    public boolean isEmpty() {
        return records == null || records.isEmpty();
    }

    public boolean isHasNext() {
        return pageNo < pages;
    }

    public int getPageNo() {
        return pageNo;
    }

    public MongoPageResult<T> setPageNo(int pageNo) {
        this.pageNo = pageNo;
        return this;
    }

    public int getPageSize() {
        return pageSize;
    }

    public MongoPageResult<T> setPageSize(int pageSize) {
        this.pageSize = pageSize;
        return this;
    }

    public long getTotal() {
        return total;
    }

    public MongoPageResult<T> setTotal(long total) {
        this.total = total;
        this.pages = pageSize <= 0 ? 0 : (total + pageSize - 1) / pageSize;
        return this;
    }

    public long getPages() {
        return pages;
    }

    public MongoPageResult<T> setPages(long pages) {
        this.pages = pages;
        return this;
    }

    public List<T> getRecords() {
        return records;
    }

    public MongoPageResult<T> setRecords(List<T> records) {
        this.records = records == null ? Collections.<T>emptyList() : records;
        return this;
    }
}
