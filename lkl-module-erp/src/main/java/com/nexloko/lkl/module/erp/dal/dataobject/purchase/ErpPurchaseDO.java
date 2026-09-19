package com.nexloko.lkl.module.erp.dal.dataobject.purchase;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * ERP 采购单 DO
 *
 * @author lkl
 */
@TableName(value = "erp_purchase", autoResultMap = true)
@KeySequence("erp_purchase_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpPurchaseDO extends TenantBaseDO {

    /**
     * 采购单编号
     */
    @TableId
    private Long id;
    
    /**
     * 采购单号
     */
    private String purchaseNo;
    
    /**
     * 关联订单编号
     */
    private Long orderId;
    
    /**
     * 订单号
     */
    private String orderNo;

    /**
     * 所属酒店编号
     */
    private Long storeId;

    /**
     * 所属酒店名称
     */
    private String storeName;

    /**
     * 供应商（工厂）编号
     */
    private Long factoryId;
    
    /**
     * 供应商名称
     */
    private String factoryName;
    
    /**
     * 采购日期
     */
    private LocalDate purchaseDate;
    
    /**
     * 预计交货日期
     */
    private LocalDate expectedDeliveryDate;
    
    /**
     * 采购金额
     */
    private BigDecimal totalAmount;
    
    /**
     * 付款方式
     *
     * 1-全款 2-预付+尾款
     */
    private Integer paymentType;
    
    /**
     * 预付金额
     */
    private BigDecimal prepaidAmount;
    
    /**
     * 尾款金额
     */
    private BigDecimal finalAmount;
    
    /**
     * 已付金额
     */
    private BigDecimal paidAmount;
    
    /**
     * 付款状态
     *
     * 1-未付款 2-已付预付 3-已付全款 4-已收齐
     */
    private Integer paymentStatus;
    
    /**
     * 采购状态
     *
     * 1-待采购 2-采购中 3-已完成 4-已取消
     */
    private Integer status;
    
    /**
     * 备注
     */
    private String remark;

    /**
     * 附件列表（JSON数组）
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> attachments;

}