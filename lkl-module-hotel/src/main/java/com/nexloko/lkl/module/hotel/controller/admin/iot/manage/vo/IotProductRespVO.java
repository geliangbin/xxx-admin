package com.nexloko.lkl.module.hotel.controller.admin.iot.manage.vo;
import lombok.Data;
import java.time.LocalDateTime;
@Data public class IotProductRespVO {
    private Long id;
    private String name;
    private Long modelId;
    private String modelName;
    private Integer businessDeviceType;
    private String productKey;
    private String productSecret;
    private Boolean registerEnabled;
    private Long protocolId;
    private Long categoryId;
    private String categoryName;
    private String icon;
    private String picUrl;
    private String description;
    private Integer status;
    private Integer deviceType;
    private Integer netType;
    private String protocolType;
    private String serializeType;
    private Long deviceCount;
    private LocalDateTime createTime;
}
