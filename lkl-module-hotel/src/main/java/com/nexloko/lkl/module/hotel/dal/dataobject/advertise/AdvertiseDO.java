package com.nexloko.lkl.module.hotel.dal.dataobject.advertise;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 广告管理 DO
 *
 * @author 耐克斯
 */
@TableName("h_advertise")
@KeySequence("h_advertise_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdvertiseDO extends BaseDO {

    /**
     * 主键 ID
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 酒店 ID
     */
    private Long storeId;

    /**
     * 广告标题
     */
    @TableField("title")
    private String title;

    /**
     * 广告类型
     */
    @TableField("type")
    private Integer type;

    /**
     * 图片地址
     */
    @TableField("imageUrl")
    private String imageUrl;

    /**
     * 图片跳转地址
     */
    @TableField("imagePath")
    private String imagePath;

    /**
     * 开始时间
     */
    @TableField("beginTime")
    private LocalDateTime beginTime;

    /**
     * 结束时间
     */
    @TableField("endTime")
    private LocalDateTime endTime;


    /**
     * 创建时间
     */
    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 物业编号
     */
    @TableField("tenant_id")
    private Long tenantId;


}
