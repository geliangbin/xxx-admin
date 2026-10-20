package com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo;

import lombok.Data;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 首页统一钻取明细；仅包含展示需要的字段，禁止输出住客电话等敏感数据。 */
@Data
public class DashboardDetailsRespVO {
    private String type;
    private Long total = 0L;
    private Integer pageNo;
    private Integer pageSize;
    private List<ItemVO> list = new ArrayList<>();

    @Data
    public static class ItemVO {
        private Long id;
        private Long roomId;
        private String roomNo;
        private String title;
        private String description;
        private String status;
        private String deviceMac;
        private Integer power;
        private Integer score;
        /** CHAT/CHAT_ALL: CHAT_RECORD or MESSAGE */
        private String source;
        private Long orderId;
        /** 真实业务订单编号，来自 h_live_order.code */
        private String orderCode;
        private LocalDateTime occurredAt;
    }
}
