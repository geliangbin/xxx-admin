package com.nexloko.lkl.module.hotel.service.selfiot.impl;
import java.time.LocalDateTime;
public final class MqttDebugReplyGuardTest {
    private static int count;
    private static void check(boolean actual, boolean expected) { count++; if(actual!=expected) throw new AssertionError("case "+count); }
    public static void main(String[] args) {
        check(MqttDebugReplyGuard.matches("F0","06","01","C3","02","F0060101"),true);
        check(MqttDebugReplyGuard.matches("F0","06","01","C3","02","F0070101"),false);
        check(MqttDebugReplyGuard.matches("F0","06","01","C3","02","F00601FF"),false);
        check(MqttDebugReplyGuard.matches("F0","01","41","C3","02",""),true);
        check(MqttDebugReplyGuard.matches("F3","01","CDC4D63D55E0A4","C4","01","CDC4D63D55E0A4"),false);
        check(MqttDebugReplyGuard.matches("F3","02","0000","C2","08","F302020000"),true);
        check(MqttDebugReplyGuard.matches("F3","02","0000","C2","08","F302020001"),false);
        check(MqttDebugReplyGuard.matches("F3","02","0000","C1","01","F302020000"),false);
        check(MqttDebugReplyGuard.matches("F1","09","01","C2","04","F1090101"),true);
        check(MqttDebugReplyGuard.matches("F1","09","01","C2","04","F1090102"),false);
        check(MqttDebugReplyGuard.matches("F0","05","01CDC4D63D55E0","C3","03","112233445566C0"),false);
        check(MqttDebugReplyGuard.matches("F0","05","01CDC4D63D55E0","C3","04","CDC4D63D55E0FF"),true);
        check(MqttDebugReplyGuard.matches("F0","05","02AABBCCDDEEFF","C3","03","AABBCCDDEEFFC2A102"),true);
        check(MqttDebugReplyGuard.matches("F0","05","02AABBCCDDEEFF","C3","03","CDC4D63D55E0C2A102"),false);
        check(MqttDebugReplyGuard.matches("F0","04","01CDC4D63D55E0","C5","01","F00402CDC4D63D55E001"),false);
        check(MqttDebugReplyGuard.matches("F0","04","00CDC4D63D55E0","C5","02","F00402CDC4D63D55E000"),true);
        check(MqttDebugReplyGuard.matches("F1","0A","6ACECE32","C2","03","6ACECE31"),false);
        check(MqttDebugReplyGuard.matches("F1","0A","6ACECE32","C2","03","6ACECE32"),true);
        check(MqttDebugReplyGuard.matches("F1","07","01","C2","08","F1070101"),true);
        check(MqttDebugReplyGuard.matches("F1","07","01","C2","08","F1060101"),false);
        check(MqttDebugReplyGuard.matches("F1","07","01","C1","01","F1070101"),false);
        check(MqttDebugReplyGuard.matches("F2","10","01","C1","01",""),true);
        check(MqttDebugReplyGuard.matches("F2","10","01","C3","01",""),true);
        check(MqttDebugReplyGuard.matches("F2","10","01","C2","01","F2100101"),true);
        check(MqttDebugReplyGuard.matches("F2","03","FF","C3","02",""),false);
        LocalDateTime sent=LocalDateTime.of(2026,9,23,12,0);
        check(MqttDebugReplyGuard.inWindow(sent,sent.plusSeconds(10),null),true);
        check(MqttDebugReplyGuard.inWindow(sent,sent.minusDays(1),null),false);
        check(MqttDebugReplyGuard.inWindow(sent,sent.plusHours(1),null),false);
        check(MqttDebugReplyGuard.inWindow(null,sent,null),false);
        System.out.println("PASS "+count+" reply guard checks");
    }
}
