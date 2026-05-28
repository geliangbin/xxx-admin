package com.nexloko.lkl.module.hotel.dal.dataobject.bedtype;

import lombok.*;
import java.util.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 床位类型 DO
 *
 * @author 耐克斯
 */
@TableName("h_bed_type")
@KeySequence("h_bed_type_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BedTypeDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Long id;
    /**
     * 床位名称（如：单人床、双人床)
     */
    private String name;
    /**
     * 床位宽度
     */
    private BigDecimal width;
    /**
     * 描述
     */
    private String description;
    /**
     * 删除标志（0代表存在 2代表删除）
     */
    private String delFlag;
    /**
     * 创建者
     */
    private String createBy;
    /**
     * 更新者
     */
    private String updateBy;
    /**
     * 备注
     */
    private String remark;


}