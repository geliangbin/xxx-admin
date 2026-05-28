package com.nexloko.lkl.module.hotel.dal.dataobject.operationlog;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

/**
 * 入住订单操作日志 DO
 *
 * @author 耐克斯
 */
@TableName("h_operation_log")
@KeySequence("h_operation_log_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperationLogDO extends BaseDO {

    /**
     * 主键ID
     */
    @TableId
    private Long id;
    /**
     * 关联订单ID
     */
    private Long orderId;


    /**
     * 店铺Id
     */
    private Long  storeId;
    /**
     * 操作人ID
     */
    private Long operatorId;
    /**
     * 操作人姓名
     */
    @TableField("operator_name")
    private String operatorName;
    /**
     * 操作类型: CREATE/ADD_GUEST/TRANSFER/EXTEND/CHECKOUT
     */
    private String operationType;
    /**
     * 操作描述（含关键信息）
     */
    private String operationDesc;
    /**
     * 业务快照（可选）
     */
    private String businessData;
    /**
     * 关联的服务申请ID
     */
    private Long requestId;
    /**
     * 审批状态：1=通过，2=拒绝（仅用于申请类操作）
     */
    private Integer approvalStatus;


}
