package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * IoT 设备保存请求 VO
 *
 * 用于新增或修改 IoT 设备信息。
 */
@Data
public class IotDeviceSaveReqVO {

    /**
     * 设备 ID
     *
     * 新增时为空，修改时必填。
     */
    private Long id;

    /**
     * 所属产品 ID
     */
    @NotNull(message = "产品不能为空")
    private Long productId;

    /**
     * 设备 MAC 地址
     */
    @NotBlank(message = "设备MAC不能为空")
    private String deviceMac;

    /**
     * 设备名称
     */
    private String deviceName;

    /**
     * 设备昵称
     */
    private String nickname;

    /**
     * 设备图片地址
     */
    private String picUrl;

    /**
     * 设备序列号
     */
    private String serialNumber;

    /**
     * 纬度
     */
    private BigDecimal latitude;

    /**
     * 经度
     */
    private BigDecimal longitude;

    /**
     * 区域 ID
     */
    private Long areaId;

    /**
     * 区域名称
     */
    private String area;

    /**
     * 详细地址
     */
    private String address;

    /**
     * 设备扩展配置
     *
     * 可用于保存产品或设备类型相关的动态配置。
     */
    private Object config;

    /**
     * 所属设备分组 ID 列表
     */
    private List<Long> groupIds;

}
