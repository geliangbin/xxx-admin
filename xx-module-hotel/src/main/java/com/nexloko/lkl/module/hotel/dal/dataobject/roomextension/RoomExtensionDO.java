package com.nexloko.lkl.module.hotel.dal.dataobject.roomextension;

import lombok.*;
import java.util.*;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.*;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;

/**
 * 续房 DO
 *
 * @author 耐克斯
 */
@TableName("h_room_extension")
@KeySequence("h_room_extension_seq") 
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomExtensionDO extends BaseDO {

    /**
     * 序号
     */
    @TableId
    private Long id;
    /**
     * 类型（1=续住，2=预约清洁，3=换房，4=送物，5=开发票，6=退房）
     */
    private Integer type;
    /**
     * 酒店id
     */
    private Long storeId;
    /**
     * 入住订单id
     */
    private Long orderId;
    /**
     * 房间id
     */
    private Long roomId;
    /**
     * 提交人手机号码
     */

    @TableField("submitPhone")
    private String submitPhone;
    /**
     * 入住时间
     */

    @TableField("beginTime")
    private LocalDateTime beginTime;
    /**
     * 结束入住时间
     */
    @TableField("endTime")
    private LocalDateTime endTime;
    /**
     * 续住时间
     */
    @TableField("extendStayTime")
    private LocalDateTime extendStayTime;
    /**
     * 备注
     */
    private String remark;
    /**
     * 续住状态（0=待处理, 1=已通过, 2=已拒绝, 3=已取消）
     */
    private Integer status;
    /**
     * 处理人
     */
    @TableField("updateBy")
    private String updateBy;
    /**
     * 原因
     */
    private String reason;
    /**
     * 存储各类型特有参数
     */
    private String arguments;
    /**
     * 发票id
     */

    @TableField("billId")
    private Long billId;


}