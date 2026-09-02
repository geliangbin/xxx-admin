package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IoT 设备分类响应 VO
 *
 * 用于返回设备分类/品类的基本信息，
 * 支持通过 parentId 构建设备分类树。
 */
@Data
public class IotCategoryRespVO {

    /**
     * 分类 ID
     */
    private Long id;

    /**
     * 分类名称
     *
     * 例如：门锁、网关、传感器、智能开关等
     */
    private String name;

    /**
     * 父分类 ID
     *
     * 顶级分类通常为空或 0，
     * 子分类通过该字段关联父级分类。
     */
    private Long parentId;

    /**
     * 排序值
     *
     * 数值越小通常排序越靠前。
     */
    private Integer sort;

    /**
     * 状态
     *
     * 例如：
     * 0 - 禁用
     * 1 - 启用
     *
     * 具体值以项目中的状态枚举定义为准。
     */
    private Integer status;

    /**
     * 分类描述
     */
    private String description;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}