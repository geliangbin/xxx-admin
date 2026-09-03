package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * IoT 设备分组响应 VO
 *
 * 用于返回设备分组的基本信息、
 * 关联设备数量及创建时间。
 */
@Data
public class IotDeviceGroupRespVO {

    /**
     * 分组 ID
     */
    private Long id;

    /**
     * 分组名称
     */
    private String name;

    /**
     * 分组状态
     *
     * 具体取值以项目中的状态枚举定义为准。
     */
    private Integer status;

    /**
     * 分组描述
     */
    private String description;

    /**
     * 分组关联的设备数量
     */
    private Long deviceCount;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

}
