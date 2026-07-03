package com.nexloko.lkl.module.hotel.dal.dataobject.version;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 版本升级 DO
 *
 * @author jack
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

    /**
     * 序号
     */
    @TableId
    private Long id;

    /**
     * 文件类型（1=智能门锁固件包，2=发卡器驱动包，3=固件升级包）
     */
    @TableField("file_type")
    private Integer fileType;

    /**
     * 别名
     */
    private String alias;
    /**
     * 协议版本
     */
    private String protocol;
    /**
     * 硬件型号
     */
    @TableField("deviceModel")
    private String deviceModel;
    /**
     * 固件版本
     */
    private String version;
    /**
     * 文件大小
     */

    @TableField("fileSize")
    private String fileSize;
    /**
     * url地址
     */
    private String url;
    /**
     * 文件名
     */
    private String original;
    /**
     * 备注
     */
    private String remark;
    /**
     * 状态（1=开启，0=关闭）
     */
    private Integer status;


}