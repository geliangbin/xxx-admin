package com.nexloko.lkl.module.erp.dal.dataobject.finance.receipt;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ERP 收款单 DO
 *
 * @author lkl
 */
@TableName("erp_finance_receipt")
@KeySequence("erp_finance_receipt_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpFinanceReceiptDO extends BaseDO {

    /**
     * 收款单编号
     */
    @TableId
    private Long id;

    /**
     * 收款单号
     */
    private String no;

    /**
     * 客户编号
     */
    private Long customerId;

    /**
     * 收款账户编号
     */
    private Long accountId;

    /**
     * 收款日期
     */
    private LocalDate receiptDate;

    /**
     * 收款金额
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
