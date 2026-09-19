package com.nexloko.lkl.module.erp.dal.dataobject.finance.account;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;

/**
 * ERP 账户 DO
 *
 * @author lkl
 */
@TableName("erp_finance_account")
@KeySequence("erp_finance_account_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpFinanceAccountDO extends TenantBaseDO {

    /**
     * 账户编号
     */
    @TableId
    private Long id;

    /**
     * 账户名称
     */
    private String name;

    /**
     * 所属酒店编号
     */
    private Long storeId;

    /**
     * 所属酒店名称
     */
    private String storeName;

    /**
     * 账户编号
     */
    private String no;

    /**
     * 备注
     */
    private String remark;

    /**
     * 状态
     *
     * 0-开启 1-关闭
     */
    private Integer status;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 是否默认
     */
    private Boolean defaultStatus;

}