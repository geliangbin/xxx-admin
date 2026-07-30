package com.nexloko.lkl.module.hotel.dal.dataobject.floor;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 楼层 DO
 *
 * @author 耐克斯
 */
@TableName("h_floor")
@KeySequence("h_floor_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FloorDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Long id;
    /**
     * 系统唯一编码：固定 6 位十进制数字，协议层可按 BCD 编码为 3 字节
     *
     * 创建后禁止通过 MyBatis-Plus 通用更新修改。
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private String code;

    /**
     * 所属楼栋id
     */
    private Long buildId;

    /**
     * 门店Id
     */
    private Long storeId;
    /**
     * 楼层号
     */
    private Integer floorNumber;
    /**
     * 楼层关系映射（对应门锁的，1栋楼下面只能添加16个楼层）
     */
    private String bitNumber;
    /**
     * 名称
     */
    private String name;

    /**
     * 楼层编码
     */
    private String code;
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
