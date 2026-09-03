package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IoT 物模型响应 VO
 *
 * 用于返回产品物模型功能定义，
 * 包括属性、服务、事件等信息。
 */
@Data
public class IotThingModelRespVO {

    /**
     * 物模型功能 ID
     */
    private Long id;

    /**
     * 功能标识符
     *
     * 同一产品下应保持唯一。
     */
    private String identifier;

    /**
     * 功能名称
     */
    private String name;

    /**
     * 功能描述
     */
    private String description;

    /**
     * 所属产品 ID
     */
    private Long productId;

    /**
     * 产品 Key
     */
    private String productKey;

    /**
     * 数据类型
     *
     * 例如：
     * int、float、double、bool、text、enum、struct、array 等。
     */
    private String dataType;

    /**
     * 功能类型
     *
     * 例如：
     * 1 - 属性
     * 2 - 服务
     * 3 - 事件
     *
     * 具体取值以项目中的枚举定义为准。
     */
    private Integer type;

    /**
     * 属性定义
     *
     * 当功能类型为属性时使用。
     */
    private Object property;

    /**
     * 服务定义
     *
     * 当功能类型为服务时使用。
     */
    private Object service;

    /**
     * 事件定义
     *
     * 当功能类型为事件时使用。
     */
    private Object event;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}
