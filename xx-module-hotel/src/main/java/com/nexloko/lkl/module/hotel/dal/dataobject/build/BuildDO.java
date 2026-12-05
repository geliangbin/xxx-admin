package com.nexloko.lkl.module.hotel.dal.dataobject.build;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 楼栋 DO
 *
 * @author jack
 */
@TableName("h_build")
@KeySequence("h_build_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BuildDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Long id;
    /**
     * 所属门店
     */
    private Long storeId;
    /**
     * 名称
     */
    private String name;
    /**
     * 系统唯一编码：固定 6 位十进制数字，协议层可按 BCD 编码为 3 字节
     *
     * 创建后禁止通过 MyBatis-Plus 通用更新修改。
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String code;
    /**
     * 楼栋关系映射（对应门锁的，只能1-8栋）
     */
    private String bitNumber;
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