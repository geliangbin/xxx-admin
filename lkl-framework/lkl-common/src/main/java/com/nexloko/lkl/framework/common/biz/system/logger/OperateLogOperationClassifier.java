package com.nexloko.lkl.framework.common.biz.system.logger;

import java.util.Locale;

/** HTTP verb is transport, operation type is business semantics. */
public final class OperateLogOperationClassifier {
    private OperateLogOperationClassifier() { }

    public static String classify(String method, String url, String title) {
        String http = lower(method);
        String path = lower(url);
        String summary = lower(title);
        if (path.matches(".*(?:/|^)(?:page|list|simple-list|get|query|search|count|statistics|stats|options|preview)(?:/.*)?$")) {
            return "QUERY";
        }
        if (has(path, summary, "unbind", "解绑", "解除绑定", "取消绑定")) return "UNBIND";
        if (has(path, summary, "bind", "绑定")) return "BIND";
        if (has(path, summary, "export", "导出")) return "EXPORT";
        if (has(path, summary, "import", "导入")) return "IMPORT";
        if (has(path, summary, "approve", "approval", "审核", "审批")) return "APPROVE";
        if (has(path, summary, "unlock", "开锁", "指令下发", "下发指令", "下发", "mqtt-command", "remote-lock",
                "execute", "执行", "重启", "checkout", "checkin", "check-out", "check-in", "入住", "退房", "续住", "换房")) return "EXECUTE";
        if (has(path, summary, "delete", "remove", "删除", "清除")) return "DELETE";
        if (has(path, summary, "update", "modify", "set-", "enable", "disable", "reset", "assign", "grant", "revoke", "authorize", "修改", "更新", "设置", "调整", "编辑", "启用", "停用", "分配", "授权")) return "UPDATE";
        if (has(path, summary, "create", "add", "save", "register", "新增", "创建", "添加", "保存", "登记")) return "CREATE";
        if ("get".equals(http) || "head".equals(http)) return "QUERY";
        if ("delete".equals(http)) return "DELETE";
        if ("put".equals(http) || "patch".equals(http)) return "UPDATE";
        // Unknown POSTs are NOT automatically treated as creation: POST also carries queries.
        return "OTHER";
    }

    private static String lower(String text) { return text == null ? "" : text.toLowerCase(Locale.ROOT); }
    private static boolean has(String path, String title, String... keywords) {
        for (String keyword : keywords) {
            if (path.contains(keyword) || title.contains(keyword)) return true;
        }
        return false;
    }
}
