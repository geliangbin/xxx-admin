package com.nexloko.lkl.module.erp.dal.dataobject.product;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;
import com.baomidou.mybatisplus.annotation.TableField;

import java.math.BigDecimal;

/**
 * ERP 产品 DO
 *
 * @author lkl
 */
@TableName("erp_product")
@KeySequence("erp_product_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpProductDO extends TenantBaseDO {

    /**
     * 产品编号
     */
    @TableId
    private Long id;
    
    /**
     * 产品名称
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
     * MAC地址
     */
    @TableField(exist = false)
    private String mac;
    
    /**
     * 产品分类编号
     */
    private Long categoryId;
    
    /**
     * 采购价
     */
    private BigDecimal purchasePrice;
    
    /**
     * 销售价
     */
    private BigDecimal salePrice;
    
    /**
     * 状态
     *
     * 枚举 {@link com.nexloko.lkl.framework.common.enums.CommonStatusEnum}
     */
    private Integer status;
    
    /**
     * 备注
     */
    private String remark;

}