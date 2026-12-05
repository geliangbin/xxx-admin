package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.SelfIotMqttEventRespVO;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MQTT 调试台“一条下发 + 0..N 条真实设备回复”聚合视图。
 *
 * <p>注意：这不是把上行强制成一一对应。一个 commandId 下面允许存在多条过程/结果事件，
 * 例如 F0/04 可能依次出现 C3/02、C3/05、C5/02、C5/01。页面按真实落库顺序展示。</p>
 */
@Data
public class LklGatewayMqttDebugCommandTraceRespVO {

    private Long commandId;
    private String commandNo;
    private String cmdType;
    private String cmdSubType;
    private String commandName;
    private String payloadHex;
    private Integer status;
    private String statusName;
    private LocalDateTime sendTime;

    /**
     * 与本次下发严格关联的设备回复数量。
     *
     * <p>replyCount 是给调试台“下发详情 -> 对应回复”使用的明确语义字段；
     * reportCount 暂时保留用于兼容旧前端。</p>
     */
    private Integer replyCount = 0;

    /** @deprecated 兼容旧调试前端，请优先使用 replyCount。 */
    @Deprecated
    private Integer reportCount = 0;

    /**
     * 与本次下发关联的全部真实设备回复，按事件ID升序。
     * 字段名 reports 为兼容既有 API 保留，但这里不会混入 DEVICE_REPORT 主动上报。
     */
    private List<SelfIotMqttEventRespVO> reports = new ArrayList<>();
}
