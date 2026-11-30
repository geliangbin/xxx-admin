package com.nexloko.lkl.module.hotel.notice;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import javax.validation.constraints.Positive;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BusinessNoticeModels {
    private BusinessNoticeModels() {
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class PageQuery extends PageParam {
        @NotNull
        @Positive
        private Long storeId;
        private BusinessNoticeType eventType;
        @Size(max = 50)
        private String roomNo;
        @Positive
        private Long sourceId;
        @Size(max = 16)
        private String status;
        @Size(min = 2, max = 2)
        @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
        private LocalDateTime[] createTime;
    }

    public record RuleChange(@NotNull @Positive Long storeId, @NotNull BusinessNoticeType eventType,
                             @NotNull Boolean enabled) {
    }

    public record ReceiverChange(@NotNull @Positive Long storeId, @NotNull @Positive Long userId,
                                 @NotNull BusinessNoticeType eventType, @NotNull Boolean enabled) {
    }

    @Data
    @EqualsAndHashCode(callSuper = true)
    public static class ReceiverPreferenceQuery extends PageQuery {
        @Positive
        private Long userId;
    }

    public record PreferenceChange(@NotNull @Positive Long storeId, @NotNull @Positive Long userId,
                                   @NotNull Set<@NotNull BusinessNoticeType> eventTypes) {
    }

    public record PreferenceView(String storeId, String userId, String userName,
                                 List<BusinessNoticeType> eventTypes, boolean activeBind, LocalDateTime bindTime) {
    }

    record PreferenceRow(long userId, List<BusinessNoticeType> eventTypes, LocalDateTime bindTime) {
    }

    public record RuleView(BusinessNoticeType eventType, String eventName, boolean enabled,
                           String templateId, String templateNumber, boolean templateConfigured,
                           Map<String, String> templateFields, boolean canConfigureTemplate, boolean detailConfigured,
                           Long enabledReceiverCount) {
    }

    public record EventView(String id, String storeId, BusinessNoticeType eventType, String eventName,
                            String sourceType, String sourceId, String sourceNumber, String roomId,
                            String orderId, String roomNo, String serviceLocation, String subtype,
                            String title, String brief, String status, LocalDateTime occurredAt,
                            LocalDateTime createTime, LocalDateTime appointmentAt, Integer rating,
                            String detailContent) {
    }

    public record ReceiverView(String id, String storeId, String userId, String userName,
                               BusinessNoticeType eventType, boolean enabled, boolean activeBind) {
    }

    public record DeliveryView(String id, String eventId, String storeId, BusinessNoticeType eventType,
                               String eventName, String roomNo, String sourceType, String sourceId,
                               String receiverUserId, String userName, String templateId, String status,
                               int attempts, String reason, String wechatMsgId, LocalDateTime createTime,
                               LocalDateTime sentTime) {
    }

    record StoreScope(long tenantId, long storeId) {
    }

    record Event(long id, long tenantId, long storeId, BusinessNoticeType eventType, String sourceType,
                 long sourceId, Long roomId, Long orderId, String roomNo, String floorName,
                 Integer floorNumber, String buildName, String subtype, String title, String brief,
                 String status, LocalDateTime occurredAt, LocalDateTime createTime,
                 LocalDateTime appointmentAt, Integer rating) {
        StoreScope scope() {
            return new StoreScope(tenantId, storeId);
        }

        String sourceNumber() {
            return switch (sourceType) {
                case "CHAT" -> "C" + sourceId;
                case "EVALUATE" -> "E" + sourceId;
                default -> Long.toString(sourceId);
            };
        }
    }

    record Receiver(long id, long userId, BusinessNoticeType eventType, boolean enabled) {
    }

    record Delivery(long id, long eventId, long tenantId, long storeId, Long receiverUserId,
                    String destinationKey, String templateId, String templatePayload, int attempts) {
        StoreScope scope() {
            return new StoreScope(tenantId, storeId);
        }
    }

    record WorkItem(long id, long tenantId, long storeId) {
    }

    static String id(Long value) {
        return value == null ? null : Long.toString(value);
    }
}
