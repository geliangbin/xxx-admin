package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

import java.util.List;

/**
 * MQTT 联调：WiFi 名称 + WiFi 密码组合下发结果。
 *
 * <p>注意：MQTT 发布是不可回滚的。若 F0/01 已成功投递而 F0/02 失败，
 * complete=false，同时保留 wifiNameCommand，便于前端明确提示“部分下发”。</p>
 */
@Data
public class LklGatewayMqttDebugWifiConfigRespVO {

    /** 本次组合动作的批次号，同时写入两条命令的 businessMetadata。 */
    private String batchId;

    /** 两条真实协议命令是否都已完成服务端投递。 */
    private Boolean complete;

    /** 已成功进入公共 GatewayCommandService 并完成投递的条数，取值 0~2。 */
    private Integer successCount;

    /** 固定顺序说明。 */
    private String dispatchOrder;

    /** 部分失败时标识失败步骤，例如 F0/02。 */
    private String failedStep;

    /** 部分失败错误说明；不会包含 WiFi 密码明文。 */
    private String errorMessage;

    /**
     * 本批次已经成功投递、前端需要继续监听 C3/02 回读的真实 commandId。
     *
     * <p>组合指令实际拆成 F0/01 与 F0/02 两条 0x50，因此正常情况下这里有 2 个 ID。
     * 该字段避免前端只监听最后一步 F0/02 而漏掉 F0/01 的回复。</p>
     */
    private List<Long> replyCommandIds;

    /** 预期需要收齐的回复条数；正常为 2，部分投递失败时等于已成功投递条数。 */
    private Integer expectedReplyCount;

    private LklGatewayMqttDebugPublishRespVO wifiNameCommand;

    private LklGatewayMqttDebugPublishRespVO wifiPasswordCommand;
}
