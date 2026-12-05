package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * IoT 物模型 TSL 响应 VO
 *
 * 用于返回产品对应的物模型定义，
 * 包括属性、事件和服务。
 */
@Data
public class IotThingModelTslRespVO {

    /**
     * 产品 ID
     */
    private Long productId;

    /**
     * 产品 Key
     */
    private String productKey;

    /**
     * 属性定义列表
     */
    private List<Map<String, Object>> properties = new ArrayList<>();

    /**
     * 事件定义列表
     */
    private List<Map<String, Object>> events = new ArrayList<>();

    /**
     * 服务定义列表
     */
    private List<Map<String, Object>> services = new ArrayList<>();

}
