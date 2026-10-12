package com.nexloko.lkl.module.hotel.service.selfiot.impl;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Locale;

/** Debug展示关联防护。仅做查询分类，不修改命令终态或业务拓扑。 */
final class MqttDebugReplyGuard {
    private MqttDebugReplyGuard() { }
    private static String hex(String value) {
        return value == null ? "" : value.replaceAll("(?i)0x|[\\s:-]", "").toUpperCase(Locale.ROOT);
    }
    private static boolean oneOf(String value, String... values) { return Arrays.asList(values).contains(value); }
    private static String[] config(String value) {
        String raw = value.startsWith("F0") ? value.substring(2) : value;
        if (raw.length() < 2) return null;
        String sub = raw.substring(0, 2);
        raw = raw.substring(2);
        if (raw.length() >= 2 && Integer.parseInt(raw.substring(0, 2), 16) == (raw.length()-2)/2) raw = raw.substring(2);
        return new String[]{sub, raw};
    }
    static boolean matches(String type, String subType, String content, String logType, String logSubType, String eventContent) {
        String t=hex(type), s=hex(subType), c=hex(content), lt=hex(logType), ls=hex(logSubType), r=hex(eventContent);
        if (!t.matches("[0-9A-F]{2}") || !s.matches("[0-9A-F]{2}") || !lt.matches("[0-9A-F]{2}") || !ls.matches("[0-9A-F]{2}")
                || !c.matches("(?:[0-9A-F]{2})*") || !r.matches("(?:[0-9A-F]{2})*")) return false;
        String e=lt+"/"+ls;
        // 门锁日志使用独立logId，永不以碰巧相同的ID建立一对一回复。
        // F3/02 在PDF中没有固定的MESH回执；仅把完整F302指令原样回显的C2/08
        // 作为调试观察事件关联展示（不推进业务ACK，不宣称串口/MESH执行成功）。
        if ("F3".equals(t) && "02".equals(s)) {
            String expectedEcho = "F302" + String.format(Locale.ROOT, "%02X", c.length() / 2) + c;
            return "C2/08".equals(e) && expectedEcho.equals(r);
        }
        if ("F3".equals(t) || "C4/01".equals(e)) return false;
        if ("F0".equals(t)) {
            if ("C3/02".equals(e)) {
                String[] cfg=config(r);
                return r.isEmpty() || cfg != null && s.equals(cfg[0]) && c.equals(cfg[1]);
            }
            if ("05".equals(s)) return oneOf(e,"C3/03","C3/04") && c.length()==14 && r.length()>=14 && r.substring(0,12).equals(c.substring(2,14));
            if ("04".equals(s)) {
                if (!oneOf(e,"C3/05","C3/06","C5/01","C5/02") || c.length()!=14 || r.length()<18 || !r.startsWith("F004")) return false;
                if (!r.substring(6,18).equals(c.substring(2,14))) return false;
                if (c.startsWith("00")) return "C5/02".equals(e);
                return r.substring(4,6).equals(c.substring(0,2));
            }
            return false;
        }
        if ("F1".equals(t) && "0A".equals(s)) return "C2/03".equals(e) && r.length()==8 && r.equals(c);
        if ("F1".equals(t) && "09".equals(s)) return oneOf(e,"C2/04","C2/05","C2/06","C2/07") && c.length()==2 && r.equals("F10901"+c);
        // 下发协议对 F1/01~08 只约定“产生日志”，上传日志协议没有为 F1/07 等定义唯一 C2 子类。
        // 调试查询层仅在设备日志完整回显 F1 + 子类型 + 长度 + 内容时建立本次命令关联；
        // 不把“时间接近”的其它 C2 日志误判成回复，也不修改业务 ACK/命令终态。
        if ("F1".equals(t)) {
            int subNo = Integer.parseInt(s, 16);
            if (subNo >= 0x01 && subNo <= 0x08) {
                String expectedEcho = "F1" + s + String.format(Locale.ROOT, "%02X", c.length() / 2) + c;
                return "C2".equals(lt) && expectedEcho.equals(r);
            }
        }
        if ("F2".equals(t)) {
            if ("01".equals(s)) return "C3/01".equals(e);
            if ("02".equals(s)) {
                String[] cfg=config(r);
                return "C3/02".equals(e) && c.length()==4 && c.startsWith("F0") && cfg!=null && cfg[0].equals(c.substring(2,4));
            }
            if ("03".equals(s)) return "C1/01".equals(e);
            if (oneOf(s,"10","11")) return oneOf(e,"C1/01","C3/01") || e.equals("C2/"+("10".equals(s)?"01":"02")) && r.startsWith("F2"+s);
        }
        return false;
    }
    /** 仅供缺少持久化关联的ID兜底：使用服务器接收时间，不依赖浏览器或设备时钟。 */
    static boolean inWindow(LocalDateTime sendTime, LocalDateTime receiveTime, LocalDateTime expireTime) {
        if (sendTime==null || receiveTime==null) return false;
        LocalDateTime end=expireTime==null ? sendTime.plusMinutes(3) : expireTime;
        return !receiveTime.isBefore(sendTime.minusSeconds(2)) && !receiveTime.isAfter(end.plusSeconds(30));
    }
}
