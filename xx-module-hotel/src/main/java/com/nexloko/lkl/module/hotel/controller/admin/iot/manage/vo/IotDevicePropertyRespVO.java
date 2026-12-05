package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IoT 设备属性响应 VO
 *
 * 用于返回设备属性的当前值、更新时间
 * 以及对应物模型中的属性定义信息。
 */
@Data
public class IotDevicePropertyRespVO {

    /**
     * 属性标识符
     *
     * 对应物模型中的 identifier。
     */
    private String identifier;

    /**
     * 属性当前值
     *
     * 根据 dataType 不同，可能为数字、
     * 布尔值、字符串、对象等类型。
     */
    private Object value;

    /**
     * 属性最后更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 属性名称
     */
    private String name;

    /**
     * 属性数据类型
     *
     * 例如：
     * int、float、double、bool、
     * text、enum、struct、array 等。
     */
    private String dataType;

    /**
     * 属性数据规格
     *
     * 可用于描述最小值、最大值、步长、
     * 单位等属性约束。
     */
    private Object dataSpecs;

    /**
     * 属性数据规格列表
     *
     * 主要用于枚举、布尔或其他
     * 具有多个可选值的属性定义。
     */
    private Object dataSpecsList;

}
