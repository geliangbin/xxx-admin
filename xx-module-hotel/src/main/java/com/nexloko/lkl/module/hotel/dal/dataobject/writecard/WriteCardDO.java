package com.nexloko.lkl.module.hotel.dal.dataobject.writecard;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

/**
 * 酒店写卡器 DO
 *
 * @author 耐克斯
 */
@TableName("h_write_card")
@KeySequence("h_write_card_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WriteCardDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 酒店id
     */
    private Long storeId;
    /**
     * 发卡器mac
     */
    @TableField("deviceMac")
    private String deviceMac;
    /**
     * 硬件版本
     */
    @TableField("hardwareVersion")
    private String hardwareVersion;
    /**
     * 软件版本
     */
    @TableField("softwareVersion")
    private String softwareVersion;


}
