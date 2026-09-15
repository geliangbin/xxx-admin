package com.nexloko.lkl.module.erp.dal.dataobject.order;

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
 * ERP 客户订单 DO
 *
 * @author lkl
 */
@TableName(value = "erp_order", autoResultMap = true)
@KeySequence("erp_order_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpOrderDO extends TenantBaseDO {

    /**
     * 订单编号
     */
    @TableId
    private Long id;
    
    /**
     * 订单号
     */
    private String orderNo;
    
    /**
     * 客户编号
     */
    private Long customerId;
    
    /**
     * 客户名称
     */
    private String customerName;
    
    /**
     * 所属门店编号
     */
    private Long storeId;
    
    /**
     * 所属门店名称
     */
    private String storeName;
    
    /**
     * 订单日期
     */
    private LocalDate orderDate;
    
    /**
     * 预计安装日期
     */
    private LocalDate expectedInstallDate;
    
    /**
     * 订单金额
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
     * 订单状态
     *
     * 1-待采购 2-采购中 3-待出库 4-待发货 5-待签收 6-待安装 7-安装中 8-已安装 9-待验收 10-已完成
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