package com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

@Schema(description = "自有IoT - 绑定设备请求")
@Data
public class SelfIotBindReqVO {
    @NotNull private Long storeId;
    @NotNull private Long roomId;
    private Long buildId;
    private Long floorId;

    /** 已存在 h_device 时可传；不传则按 deviceMac 查。设备不存在不再自动创建，必须先进入设备主表。 */
    private Long deviceId;
    @NotBlank private String deviceMac;
    private String deviceSn;
    private String deviceName;

    /** 必须和 h_device_model 匹配，不能前端随意乱填。 */
    @NotNull private Integer deviceType;
    @NotBlank private String protocolVersion;
    @NotBlank private String hardwareVersion;
    private String firmwareVersion;
    private Long modelId;

    /** 可不传，后端会从 h_device_model.product_name 回填。 */
    private String productName;

    /** GATEWAY / MASTER_LOCK / POWER_SWITCH / DRY_CONTACT / DOOR_LOCK_MODULE / BLE_485 / ACCESS_CONTROL / ELEVATOR / OTHER */
    private String bindRole;
    private Integer positionNo = 1;
    private Integer primaryFlag = 0;

    /** 子设备必须传，或让后端自动选择当前房间唯一网关。网关设备自身不允许传。 */
    private Long gatewayBindId;
    private Long gatewayDeviceId;
    private String gatewayMac;

    /** false 默认不允许抢绑；true 才允许从原房间换绑过来。 */
    private Boolean forceRebind = false;

    /** 绑定成功后是否立即向网关下发 F004 直连子设备配置；默认只落库，避免网关离线导致绑定失败。 */
    private Boolean sendConfigCommand = false;
    private String remark;
}
