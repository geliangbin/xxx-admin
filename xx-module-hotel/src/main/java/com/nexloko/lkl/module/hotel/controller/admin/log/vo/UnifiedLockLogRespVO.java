package com.nexloko.lkl.module.hotel.controller.admin.log.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class UnifiedLockLogRespVO {
    private String id;
    private Long storeId;
    private String room;
    private String deviceMac;
    private String logKind;
    private String sourceClient;
    private String transport;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
    private LocalDateTime observedAt;
    private String rawHex;
    private String firmware;
    private String hardware;
    private String protocol;
    private Integer power;
    private Integer rssi;
    private String scanSessionId;
    private String entrypoint;
    private String exchangeId;
    private String pairStatus;
    private Frame send;
    private Frame reply;
    private List<Frame> additionalReplies;

    @Data
    public static class Frame {
        private String eventId;
        private String rawHex;
        private String cmd;
        private String commandCode;
        private String messageId;
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
        private LocalDateTime observedAt;
        private String resultCode;
        private String resultName;
        private String commandName;
        private String entrypoint;
    }
}
