package com.nexloko.lkl.module.hotel.controller.admin.iot.vo;

import lombok.Data;

/**
 * MQTT 调试台 - F1/09 固件下载地址预检结果。
 *
 * <p>注意：该结果检测的是 version.url 本身能否通过 HTTP(S) 读取，
 * 用来把“MQTT 下发成功”和“设备实际能下载固件”拆成两个可观测阶段。</p>
 */
@Data
public class LklGatewayOtaFirmwareProbeRespVO {

    private Long versionId;
    private String firmwareVersion;
    private String protocolVersion;
    private String fileUrl;

    private Boolean reachable;
    private Integer httpStatus;
    private String finalUrl;
    private String contentType;
    private Long contentLength;
    private Long elapsedMs;
    private String message;
}
