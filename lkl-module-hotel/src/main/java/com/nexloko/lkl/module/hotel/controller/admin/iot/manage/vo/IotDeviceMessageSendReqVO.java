package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * IoT 设备消息发送请求 VO
 *
 * 用于向指定设备发送物模型服务、属性设置
 * 或其他设备控制消息。
 */
@Data
public class IotDeviceMessageSendReqVO {

    /**
     * 设备 ID
     */
    @NotNull(message = "设备不能为空")
    private Long deviceId;

    /**
     * 消息方法
     *
     * 例如：
     * thing.service.xxx
     * thing.property.set
     *
     * 具体值以项目协议定义为准。
     */
    @NotBlank(message = "method不能为空")
    private String method;

    /**
     * 消息参数
     *
     * 根据 method 不同，参数结构可以动态变化。
     */
    private Object params;

}
