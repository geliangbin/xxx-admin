package com.nexloko.lkl.module.hotel.dal.dataobject.evaluate;

import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.time.LocalDateTime;

/**
 * 酒店评价 DO
 *
 * @author 耐克斯
 */
@TableName("h_evaluate")
@KeySequence("h_evaluate_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EvaluateDO extends BaseDO {

     @TableId(type = IdType.AUTO)
     private Long id;

     private Long storeId;

     @TableField("order_id")
     private Long orderId;

     @TableField("room_id")
     private Long roomId;

     @TableField("submitPhone")
     private String submitPhone;

     private String image;

     private String name;

     private String content;

     private Integer status;

     private Integer score;

     @TableField("createTime")
     private LocalDateTime createTime;

     @TableField("updateBy")
     private String updateBy;

     private String creator;

     private String updater;

     @TableField("update_time")
     private LocalDateTime updateTime;

     @TableLogic
     private Boolean deleted;

     @TableField("tenant_id")
     private Long tenantId;


}
