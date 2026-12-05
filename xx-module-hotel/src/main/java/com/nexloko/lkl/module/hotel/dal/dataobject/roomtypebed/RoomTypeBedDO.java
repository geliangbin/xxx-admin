package com.nexloko.lkl.module.hotel.dal.dataobject.roomtypebed;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 房间类型-床位类型关联 DO
 *
 * @author 耐克斯
 */
@TableName("h_room_type_bed")
@KeySequence("h_room_type_bed_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeBedDO extends BaseDO {

    /**
     * id
     */
    @TableId
    private Long id;
    /**
     * 房间类型关联id
     */
    private Long roomTypeId;
    /**
     * 床位类型id
     */
    private Long bedTypeId;
    /**
     * 床位数
     */
    private Integer quantity;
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