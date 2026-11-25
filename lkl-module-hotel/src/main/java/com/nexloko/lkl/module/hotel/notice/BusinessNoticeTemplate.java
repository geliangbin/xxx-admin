package com.nexloko.lkl.module.hotel.notice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import lombok.extern.slf4j.Slf4j;
import me.chanjar.weixin.mp.bean.template.WxMpTemplateData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.text.Normalizer;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.Event;

@Slf4j
@Component
class BusinessNoticeTemplate {
    private static final Pattern TEMPLATE_ID = Pattern.compile("[A-Za-z0-9_-]{10,128}");
    private static final Pattern LINKS = Pattern.compile("(?i)(?:https?://|www\\.)\\S+|[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}");
    private static final Pattern LONG_NUMBER = Pattern.compile("[0-9](?:[0-9 ()-]{5,}[0-9Xx])");
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{Cntrl}\\p{Z}]+");
    private static final DateTimeFormatter TEMPLATE_TIME = DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm");
    private static final DateTimeFormatter APPOINTMENT_TIME = DateTimeFormatter.ofPattern("M月d日HH:mm");
    private static final TypeReference<Map<String, String>> TEMPLATE_DATA = new TypeReference<>() {};

    private final ObjectMapper json;
    private final String templateId;
    private final URI detailRoute;

    BusinessNoticeTemplate(ObjectMapper json,
                           @Value("${lkl.business-notice.template-id:SQpjVE1eiJFSgFqXxKdaM-stYLDIdSZHC9PMAUVIE2w}") String configuredId,
                           @Value("${lkl.business-notice.detail-url:}") String route) {
        this.json = json;
        String trimmedId = configuredId.trim();
        templateId = TEMPLATE_ID.matcher(trimmedId).matches() ? trimmedId : null;
        detailRoute = parseRoute(route.trim());
    }

    String id() {
        return templateId;
    }

    boolean hasDetailRoute() {
        return detailRoute != null;
    }

    Map<String, String> fields() {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("thing5", "STORE_NAME");
        fields.put("thing6", "SERVICE_LOCATION");
        fields.put("thing4", "EVENT_SUMMARY");
        fields.put("character_string1", "SOURCE_NUMBER");
        fields.put("time2", "EVENT_TIME");
        return fields;
    }

    String payload(StoreDO store, Event event) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("thing5", limit(store.getName().strip(), 20));
        data.put("thing6", limit(location(event), 20));
        data.put("thing4", limit(summary(event), 20));
        data.put("character_string1", event.sourceNumber());
        data.put("time2", TEMPLATE_TIME.format(event.occurredAt()));
        try {
            return json.writeValueAsString(data);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法生成业务通知模板", ex);
        }
    }

    List<WxMpTemplateData> data(String payload) throws JsonProcessingException {
        Map<String, String> data = json.readValue(payload, TEMPLATE_DATA);
        if (data == null || !data.keySet().equals(fields().keySet()) || data.values().stream().anyMatch(
                value -> value == null || value.isBlank())) {
            throw new IllegalArgumentException("模板字段不完整");
        }
        return data.entrySet().stream().map(field -> new WxMpTemplateData(field.getKey(), field.getValue())).toList();
    }

    String detailUrl(Event event) {
        return detailRoute == null ? null : detailRoute.toASCIIString()
                + "?noticeStoreId=" + event.storeId() + "&noticeEventId=" + event.id();
    }

    String location(Event event) {
        if (event.roomNo() == null || event.roomNo().isBlank()) {
            return null;
        }
        String room = event.roomNo().strip();
        if (!room.endsWith("房") && !room.endsWith("室") && !room.endsWith("房间")) {
            room += "房";
        }
        String floor = event.floorName();
        if ((floor == null || floor.isBlank()) && event.floorNumber() != null) {
            floor = event.floorNumber() + "层";
        }
        String location = floor == null || floor.isBlank() ? room : floor.strip() + " " + room;
        if (event.buildName() != null && !event.buildName().isBlank()) {
            String withBuilding = event.buildName().strip() + " " + location;
            if (withBuilding.codePointCount(0, withBuilding.length()) <= 20) {
                return withBuilding;
            }
        }
        // Reserve room digits when an unusually long floor label is configured.
        return location.codePointCount(0, location.length()) <= 20 ? location : room;
    }

    String safeBrief(String value) {
        if (value == null) {
            return "";
        }
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC);
        String noLinks = LINKS.matcher(normalized).replaceAll("[已隐藏]");
        return WHITESPACE.matcher(LONG_NUMBER.matcher(noLinks).replaceAll("[已隐藏]")).replaceAll(" ").strip();
    }

    private String summary(Event event) {
        String time = event.appointmentAt() == null ? "" : APPOINTMENT_TIME.format(event.appointmentAt());
        return switch (event.eventType()) {
            case GUEST_REQUEST -> {
                String brief = safeBrief(event.brief());
                yield "客需—" + (brief.isBlank() ? "查看服务需求" : brief);
            }
            case ROOM_EXTENSION -> "续住—收到续住申请";
            case GUEST_REVIEW -> "评价处理—住宿评价回访";
            case SERVICE_WORK_ORDER -> switch (event.subtype() == null ? "" : event.subtype()) {
                case "CLEANING" -> time.isEmpty() ? "清洁—预约打扫" : "清洁—预约" + time + "打扫";
                case "INVOICE" -> "开票—收到开票申请";
                case "ROOM_CHANGE" -> "换房—需要更换房间";
                default -> "服务工单—" + safeBrief(event.brief());
            };
        };
    }

    private static String limit(String value, int limit) {
        int count = value.codePointCount(0, value.length());
        return count <= limit ? value : value.substring(0, value.offsetByCodePoints(0, limit));
    }

    private static URI parseRoute(String value) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            URI uri = URI.create(value);
            if ("https".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && uri.getUserInfo() == null && uri.getRawQuery() == null && uri.getRawFragment() == null
                    && uri.getPath() != null && uri.getPath().length() > 1) {
                return uri;
            }
        } catch (IllegalArgumentException ignored) {
            // A malformed link must not prevent sending messages.
        }
        log.warn("业务通知详情链接配置无效");
        return null;
    }
}
