package com.nexloko.lkl.module.erp.dal.dataobject.expense;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ERP 费用 DO
 *
 * @author lkl
 */
@TableName("erp_expense")
@KeySequence("erp_expense_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpExpenseDO extends BaseDO {

    /**
     * 费用编号
     */
    @TableId
    private Long id;
    
    /**
     * 关联订单编号
     */
    private Long orderId;
    
    /**
     * 订单号
     */
    private String orderNo;
    
    /**
     * 费用类型
     *
     * 1-安装费 2-运输费 3-其他费用
     */
    private Integer expenseType;
    
    /**
     * 费用金额
     */
    private BigDecimal amount;
    
    /**
     * 费用日期
     */
    private LocalDate expenseDate;
    
    /**
     * 费用说明
     */
    private String description;
    
    /**
     * 备注
     */
    private String remark;

}