package com.nexloko.lkl.module.erp.dal.dataobject.purchase;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;

/**
 * ERP 采购明细 DO
 *
 * @author lkl
 */
@TableName("erp_purchase_item")
@KeySequence("erp_purchase_item_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpPurchaseItemDO extends TenantBaseDO {

    /**
     * 明细编号
     */
    @TableId
    private Long id;
    
    /**
     * 采购单编号
     */
    private Long purchaseId;
    
    /**
     * 产品编号
     */
    private Long productId;
    
    /**
     * 产品名称
     */
    private String productName;
    
    /**
     * 数量
     */
    private Integer quantity;
    
    /**
     * 采购价
     */
    private BigDecimal price;
    
    /**
     * 金额
     */
    private BigDecimal amount;
    
    /**
     * 备注
     */
    private String remark;

}