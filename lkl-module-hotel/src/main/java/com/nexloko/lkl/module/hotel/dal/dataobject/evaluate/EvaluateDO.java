package com.nexloko.lkl.module.hotel.dal.dataobject.evaluate;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * 酒店评价 DO
 *
 * <p>注意：历史表 h_evaluate 使用了 submitPhone、createTime、updateTime、updateBy 等驼峰字段，
 * 所以这里继续用显式 @TableField 做兼容，不强制改库。</p>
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

    @TableField("store_id")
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

    /** 是否评价：1=已评价，0=未评价/无效 */
    private Integer status;

    /** 评分：1-5 */
    private Integer score;

    /** 历史表字段为 createTime，不是 create_time */
    @TableField("createTime")
    private LocalDateTime createTime;

    /** 历史表字段为 updateBy，不是 update_by */
    @TableField("updateBy")
    private String updateBy;

    /** 历史表字段为 updateTime，不是 update_time */
    @TableField("updateTime")
    private LocalDateTime updateTime;

    private String creator;

    private String updater;

    @TableLogic
    private Boolean deleted;

    @TableField("tenant_id")
    private Long tenantId;

    // ==================== 管理后台展示扩展字段（不入库） ====================

    @TableField(exist = false)
    private String storeName;

    @TableField(exist = false)
    private String storeCode;

    @TableField(exist = false)
    private String orderCode;

    @TableField(exist = false)
    private LocalDateTime liveInAt;

    @TableField(exist = false)
    private LocalDateTime liveOutAt;

    @TableField(exist = false)
    private String roomName;

    @TableField(exist = false)
    private String roomNum;

    @TableField(exist = false)
    private String roomNickNum;
}
