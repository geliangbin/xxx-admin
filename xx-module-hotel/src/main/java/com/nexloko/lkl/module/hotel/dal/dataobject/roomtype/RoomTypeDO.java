package com.nexloko.lkl.module.hotel.dal.dataobject.roomtype;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 房型 DO
 *
 * @author 耐克斯
 */
@TableName("h_room_type")
@KeySequence("h_room_type_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeDO extends BaseDO {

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
     * 后端生成的房型唯一编码
     */
    private String code;
    /**
     * 房间类型字典值（与唯一编码和可编辑别名分离）
     */
    @TableField("room_type")
    private String roomType;
    /**
     * 床位数
     */
    private Integer bedCount;
    /**
     * 面积
     */
    private Integer area;
    /**
     * 房间序号
     */
    private String maxPeople;
    /**
     * 描述
     */
    private String description;

    /**
     * 备注
     */
    private String remark;


}
