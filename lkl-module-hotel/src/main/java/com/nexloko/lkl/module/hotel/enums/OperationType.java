package com.nexloko.lkl.module.hotel.enums;

import lombok.Getter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 入住订单操作类型。
 *
 * <p>设计原则：</p>
 * <ol>
 *     <li>数据库只保存稳定的英文 code，不保存中文名称；</li>
 *     <li>每一种真实业务动作使用独立 code，不能再把自动退房、手动退房、
 *         最后一位住客离店触发退房都混成 CHECKOUT；</li>
 *     <li>保留旧 code 的兼容映射，历史数据无需立即停机迁移也可以正确展示；</li>
 *     <li>中文名称、分组和前端标签类型统一由枚举维护，避免多个页面各写一套 switch。</li>
 * </ol>
 */
@Getter
public enum OperationType {

    CREATE_ORDER("CREATE_ORDER", "创建订单", "订单", "info", 10),

    CHECK_IN("CHECK_IN", "办理入住", "订单", "success", 20, "CREATE"),

    UPDATE_ORDER("UPDATE_ORDER", "修改订单", "订单", "info", 30),

    UPDATE_STAY_TIME("UPDATE_STAY_TIME", "修改入住时间", "订单", "warning", 40),

    ADD_GUEST("ADD_GUEST", "添加同住人", "住客", "primary", 50),

    REACTIVATE_GUEST("REACTIVATE_GUEST", "恢复同住人入住", "住客", "success", 60),

    GUEST_CHECK_OUT("GUEST_CHECK_OUT", "同住人离店", "住客", "warning", 70, "REMOVE_GUEST"),

    /**
     * 历史换房日志兼容类型。新产生的换房日志分别使用 CHANGE_ROOM_OUT 和 CHANGE_ROOM_IN。
     */
    CHANGE_ROOM("CHANGE_ROOM", "换房", "换房", "primary", 80, "TRANSFER"),

    CHANGE_ROOM_OUT("CHANGE_ROOM_OUT", "换出房间", "换房", "warning", 81),

    CHANGE_ROOM_IN("CHANGE_ROOM_IN", "换入房间", "换房", "success", 82),

    EXTEND_STAY("EXTEND_STAY", "续住", "订单", "success", 90, "EXTEND"),

    /**
     * 历史退房日志兼容类型。历史 CHECKOUT 无法可靠判断是手动还是自动，因此统一展示为“退房”。
     */
    CHECK_OUT("CHECK_OUT", "退房", "退房", "danger", 100, "CHECKOUT"),

    MANUAL_CHECK_OUT("MANUAL_CHECK_OUT", "手动退房", "退房", "danger", 101),

    AUTO_CHECK_OUT("AUTO_CHECK_OUT", "自动退房", "退房", "danger", 102),

    ALL_GUESTS_CHECK_OUT("ALL_GUESTS_CHECK_OUT", "全部住客离店退房", "退房", "danger", 103),

    DELETE_ORDER("DELETE_ORDER", "删除订单", "订单", "danger", 110);

    /** 稳定业务编码，保存到 h_operation_log.operation_type。 */
    private final String code;

    /** 前端显示名称。 */
    private final String name;

    /** 操作分组。 */
    private final String category;

    /** Element Plus el-tag type。 */
    private final String tagType;

    /** 前端排序值。 */
    private final int sort;

    /** 旧版本已经写入数据库的编码。 */
    private final Set<String> legacyCodes;

    OperationType(String code,
                  String name,
                  String category,
                  String tagType,
                  int sort,
                  String... legacyCodes) {
        this.code = code;
        this.name = name;
        this.category = category;
        this.tagType = tagType;
        this.sort = sort;

        LinkedHashSet<String> codes = new LinkedHashSet<String>();
        codes.add(normalize(code));
        if (legacyCodes != null) {
            for (String legacyCode : legacyCodes) {
                if (legacyCode != null && !legacyCode.trim().isEmpty()) {
                    codes.add(normalize(legacyCode));
                }
            }
        }
        this.legacyCodes = Collections.unmodifiableSet(codes);
    }

    /**
     * 根据当前编码或历史编码解析操作类型。
     */
    public static OperationType fromCode(String code) {
        String normalizedCode = normalize(code);
        if (normalizedCode == null) {
            return null;
        }

        for (OperationType type : values()) {
            if (type.legacyCodes.contains(normalizedCode)) {
                return type;
            }
        }
        return null;
    }

    /**
     * 根据历史日志的编码、描述和操作人信息推断更精确的当前类型。
     *
     * <p>旧版本把手动退房、自动退房都写成 CHECKOUT，也把恢复入住写成 ADD_GUEST。
     * 该方法用于历史数据未迁移时的展示兜底。新日志应始终直接写入精确编码。</p>
     */
    public static OperationType resolveForLog(String code,
                                              String operationDesc,
                                              String operatorName,
                                              String creator) {
        OperationType type = fromCode(code);
        if (type == null) {
            return null;
        }

        if (type == CHECK_OUT) {
            if (containsAny(operationDesc, "最后一位", "全部住客", "全部客人", "整单退房")) {
                return ALL_GUESTS_CHECK_OUT;
            }
            if (containsAny(operationDesc, "系统自动退房", "自动退房")
                    || isSystemOperator(operatorName)
                    || isSystemOperator(creator)) {
                return AUTO_CHECK_OUT;
            }
            return MANUAL_CHECK_OUT;
        }

        if (type == ADD_GUEST
                && containsAny(operationDesc, "重新入住", "恢复同住人", "恢复入住")) {
            return REACTIVATE_GUEST;
        }

        return type;
    }

    /**
     * 校验并转换为当前标准编码。
     */
    public static String normalizeCode(String code) {
        OperationType type = fromCode(code);
        return type == null ? null : type.getCode();
    }

    /**
     * 查询某个类型时需要同时匹配的当前编码和历史编码。
     */
    public List<String> getCompatibleCodes() {
        return new ArrayList<String>(legacyCodes);
    }

    /**
     * 按 sort 返回全部枚举。
     */
    public static List<OperationType> sortedValues() {
        List<OperationType> list = new ArrayList<OperationType>(Arrays.asList(values()));
        Collections.sort(list, (left, right) -> Integer.compare(left.getSort(), right.getSort()));
        return list;
    }

    private static boolean containsAny(String text, String... keywords) {
        if (text == null || keywords == null) {
            return false;
        }
        for (String keyword : keywords) {
            if (keyword != null && text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isSystemOperator(String value) {
        if (value == null) {
            return false;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        return "system".equals(normalized)
                || "系统".equals(normalized)
                || "系统自动任务".equals(normalized);
    }

    private static String normalize(String code) {
        if (code == null) {
            return null;
        }
        String value = code.trim();
        if (value.isEmpty()) {
            return null;
        }
        return value.toUpperCase(Locale.ROOT);
    }
}
