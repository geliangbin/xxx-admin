package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;

/**
 * IoT 物模型保存请求 VO
 *
 * 用于新增或修改产品物模型功能定义，
 * 支持属性、服务、事件三类功能。
 */
@Data
public class IotThingModelSaveReqVO {

    /**
     * 物模型功能 ID
     *
     * 新增时为空，修改时必填。
     */
    private Long id;

    /**
     * 功能标识符
     *
     * 同一产品下应保持唯一。
     */
    @NotBlank(message = "标识符不能为空")
    private String identifier;

    /**
     * 功能名称
     */
    @NotBlank(message = "功能名称不能为空")
    private String name;

    /**
     * 功能描述
     */
    private String description;

    /**
     * 所属产品 ID
     */
    @NotNull(message = "产品不能为空")
    private Long productId;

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
    @NotNull(message = "功能类型不能为空")
    private Integer type;

    /**
     * 数据类型
     *
     * 主要用于属性类型物模型，例如：
     * int、float、double、bool、text、enum、struct、array 等。
     */
    private String dataType;

    /**
     * 属性定义
     *
     * 当 type 为属性类型时使用。
     */
    private Object property;

    /**
     * 服务定义
     *
     * 当 type 为服务类型时使用。
     */
    private Object service;

    /**
     * 事件定义
     *
     * 当 type 为事件类型时使用。
     */
    private Object event;

}
