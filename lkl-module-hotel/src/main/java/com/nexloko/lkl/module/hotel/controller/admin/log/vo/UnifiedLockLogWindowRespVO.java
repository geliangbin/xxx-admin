package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import java.util.List;

/** A page of groups or broadcasts, with a look-ahead flag for the next page. */
public record UnifiedLockLogWindowRespVO(List<UnifiedLockLogRespVO> list, boolean hasMore) {

    public static UnifiedLockLogWindowRespVO from(List<UnifiedLockLogRespVO> rows, int pageSize) {
        boolean hasMore = rows.size() > pageSize;
        return new UnifiedLockLogWindowRespVO(hasMore ? rows.subList(0, pageSize) : rows, hasMore);
    }
}
