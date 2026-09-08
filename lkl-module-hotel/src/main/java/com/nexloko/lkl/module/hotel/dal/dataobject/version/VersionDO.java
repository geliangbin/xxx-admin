package com.nexloko.lkl.module.hotel.dal.dataobject.version;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * 产品统一固件/版本仓库 DO。
 *
 * <p>关键原则：硬件型号 deviceModel 必须能在 h_device_model.hardware_version 中匹配到启用型号；
 * productName/modelId/deviceType 由后端根据型号主数据回填。protocol 是版本包自身协议版本，可以随固件变化。</p>
 */
@TableName("version")
@KeySequence("version_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VersionDO extends BaseDO {

    @TableId
    private Long id;

    /** 1=产品固件包，2=设备驱动/配套包，3=升级工具/APP */
    @TableField("file_type")
    private Integer fileType;

    /** iot_product_category.id */
    private Long categoryId;
    /** iot_product.id */
    private Long productId;
    /** h_device_model.id */
    private Long modelId;
    /** 设备类型快照：1门锁、7网关等 */
    private Integer deviceType;
    /** 产品名称快照 */
    private String productName;
    /** 产品分类名称快照 */
    private String categoryName;

    /** 版本包别名 */
    private String alias;
    /** 版本包协议版本；允许同一硬件型号存在多个不同协议版本。 */
    private String protocol;
    /** 固定硬件型号；必须来源 h_device_model.hardware_version。 */
    @TableField("deviceModel")
    private String deviceModel;
    /** 固件/软件展示版本，例如 V1.2.3。 */
    private String version;

    /**
     * OTA 协议版本码（0~255）。
     *
     * <p>当前网关协议 PDF 的 F1/09 OTA content 长度固定为 1B，不能直接拿 V1.2.3 之类展示版本
     * 去猜协议字节，因此在版本主数据中显式保存 OTA 版本码。</p>
     */
    private Integer otaVersionCode;
    /** 版本标记：test=测试版本，release=正式版本 */
    private String releaseType;

    /** 人类可读文件大小，兼容旧数据 */
    @TableField("fileSize")
    private String fileSize;
    /** 精确字节数，供 OTA payload 使用 */
    private Long fileSizeBytes;
    /** 文件摘要，当前约定 MD5，可为空 */
    private String fileMd5;

    /** OTA 固件元数据的唯一下载 URL 来源；是否随下行帧发送由具体设备协议决定，PDF F1/09 不携带 URL。 */
    private String url;
    /** 原始文件名 */
    private String original;
    /** OTA 模式，当前统一 gateway/mqtt */
    private String upgradeMode;
    /** 备注 */
    private String remark;
    /** 1=启用，0=禁用 */
    private Integer status;
}
