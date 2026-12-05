package com.nexloko.lkl.module.hotel.notice;

import com.nexloko.lkl.framework.tenant.core.util.TenantUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.StoreScope;
import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.WorkItem;

@Slf4j
@Component
@ConditionalOnProperty(prefix = "lkl.business-notice", name = "dispatch-enabled", havingValue = "true",
        matchIfMissing = true)
class BusinessNoticeSchedule {
    private static final int BATCH_SIZE = 30;

    private final BusinessNoticeRepository repo;
    private final BusinessNoticeDispatcher dispatcher;

    BusinessNoticeSchedule(BusinessNoticeRepository repo, BusinessNoticeDispatcher dispatcher) {
        this.repo = repo;
        this.dispatcher = dispatcher;
    }

    @Scheduled(fixedDelayString = "${lkl.business-notice.dispatch-delay-ms:5000}", initialDelay = 5000)
    public void dispatch() {
        repo.markUnknownDeliveries(BATCH_SIZE);
        handle(repo.pendingEvents(BATCH_SIZE), dispatcher::fanout);
        handle(repo.readyDeliveries(BATCH_SIZE), dispatcher::deliver);
        handle(repo.completedFanouts(BATCH_SIZE), item ->
                repo.refreshEventStatus(new StoreScope(item.tenantId(), item.storeId()), item.id()));
    }

    private void handle(List<WorkItem> items, Consumer<WorkItem> action) {
        for (WorkItem item : items) {
            try {
                TenantUtils.execute(item.tenantId(), () -> action.accept(item));
            } catch (RuntimeException ex) {
                log.error("业务通知处理失败 id={}, storeId={}, exceptionType={}", item.id(), item.storeId(),
                        ex.getClass().getSimpleName());
            }
        }
    }
}
