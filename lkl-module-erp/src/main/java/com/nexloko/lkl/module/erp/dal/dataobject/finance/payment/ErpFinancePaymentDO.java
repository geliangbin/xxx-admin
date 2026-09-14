package com.nexloko.lkl.module.erp.dal.dataobject.finance.payment;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ERP 付款单 DO
 *
 * @author lkl
 */
@TableName("erp_finance_payment")
@KeySequence("erp_finance_payment_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpFinancePaymentDO extends BaseDO {

    /**
     * 付款单编号
     */
    @TableId
    private Long id;

    /**
     * 付款单号
     */
    private String no;

    /**
     * 供应商编号
     */
    private Long supplierId;

    /**
     * 付款账户编号
     */
    private Long accountId;

    /**
     * 付款日期
     */
    private LocalDate paymentDate;

    /**
     * 付款金额
     */
    private BigDecimal price;

    /**
     * 备注
     */
    private String remark;

    /**
     * 状态
     *
     * 0-待审核 1-已审核 2-已作废
     */
    private Integer status;

}
