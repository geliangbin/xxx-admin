package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import lombok.Data;

/**
 * IoT 产品分页查询请求 VO
 *
 * 用于根据产品名称、ProductKey、分类、型号、
 * 设备类型及状态等条件进行分页查询。
 */
@Data
public class IotProductPageReqVO extends PageParam {

    /**
     * 产品名称
     *
     * 通常用于模糊查询。
     */
    private String name;

    /**
     * 产品唯一标识 Key
     */
    private String productKey;

    /**
     * 产品分类 ID
     */
    private Long categoryId;

    /**
     * 硬件型号 ID
     */
    private Long modelId;

    /**
     * 设备类型
     *
     * 具体取值以项目中的设备类型枚举定义为准。
     */
    private Integer deviceType;

    /**
     * 产品状态
     *
     * 具体取值以项目中的状态枚举定义为准。
     */
    private Integer status;

}
