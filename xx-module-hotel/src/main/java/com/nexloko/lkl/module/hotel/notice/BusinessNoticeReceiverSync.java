package com.nexloko.lkl.module.hotel.notice;

import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.StoreScope;

@Repository
public class BusinessNoticeReceiverSync {
    private final JdbcTemplate jdbc;

    BusinessNoticeReceiverSync(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Both scan and preference writes acquire this lock in their transaction, even before the first receiver exists. */
    public boolean lockUser(long userId) {
        return !jdbc.queryForList("SELECT id FROM system_users WHERE id=? AND deleted=0 FOR UPDATE",
                Long.class, userId).isEmpty();
    }

    public void recordScan(StoreDO store, long userId, LocalDateTime scanTime) {
        StoreScope scope = new StoreScope(BusinessNoticeService.tenantOf(store), store.getId());
        // A partial legacy configuration also represents an explicit choice. Test for *any* row, including disabled.
        if (!jdbc.queryForList("""
                SELECT id FROM h_business_notice_receiver WHERE tenant_id=? AND store_id=? AND user_id=?
                LIMIT 1 FOR UPDATE
                """, Long.class, scope.tenantId(), scope.storeId(), userId).isEmpty()) {
            jdbc.update("""
                    UPDATE h_business_notice_receiver SET update_time=GREATEST(update_time, ?)
                    WHERE tenant_id=? AND store_id=? AND user_id=?
                    """, scanTime, scope.tenantId(), scope.storeId(), userId);
            return;
        }
        for (BusinessNoticeType type : BusinessNoticeType.values()) {
            jdbc.update("""
                    INSERT INTO h_business_notice_receiver
                        (tenant_id,store_id,user_id,event_type,enabled,update_user_id,update_time)
                    VALUES(?,?,?,?,1,0,?)
                    """, scope.tenantId(), scope.storeId(), userId, type.name(), scanTime);
        }
    }
}
