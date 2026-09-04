package com.nexloko.lkl.module.hotel.controller.admin.version.vo;

import lombok.Data;

/**
 * 版本管理新增/修改时使用的“合法产品-型号组合”。
 * 前端只能从该列表级联选择，避免自由输入分类、协议、硬件型号造成脏数据。
 */
@Data
public class VersionProductOptionRespVO {
    private Long categoryId;
    private String categoryName;
    private Long productId;
    private String productName;
    private String productKey;
    private Long modelId;
    private String modelProductName;
    private Integer deviceType;
    private Integer connectType;
    private String protocolVersion;
    private String hardwareVersion;
}
