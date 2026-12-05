package com.nexloko.lkl.module.hotel.dal.dataobject.roomclean;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 酒店房间打扫记录 DO
 *
 * @author 耐克斯
 */
@TableName("h_room_clean")
@KeySequence("h_room_clean_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomCleanDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 门店ID
     */
    private Long storeId;
    /**
     * 房间ID
     */
    private Long roomId;
    /**
     * 打扫状态 0:未知 1:未打扫 2:已打扫
     */
    private Integer status;
    /**
     * 备注
     */
    private String remark;


}