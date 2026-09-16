package com.nexloko.lkl.module.erp.dal.dataobject.outbound;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDate;
import java.util.List;

/**
 * ERP 出库单 DO
 *
 * @author lkl
 */
@TableName(value = "erp_outbound", autoResultMap = true)
@KeySequence("erp_outbound_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpOutboundDO extends TenantBaseDO {

    /**
     * 出库单编号
     */
    @TableId
    private Long id;
    
    /**
     * 出库单号
     */
    private String outboundNo;
    
    /**
     * 关联采购单编号
     */
    private Long purchaseId;
    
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
     *
     * 关联 h_store.id，从关联销售订单冗余，用于按门店维度查询出库单
     */
    private Long storeId;

    /**
     * 所属酒店名称
     *
     * 冗余 h_store.name
     */
    private String storeName;

    /**
     * 出库日期
     */
    private LocalDate outboundDate;
    
    /**
     * 出库去向（工厂编号）
     */
    private Long factoryId;
    
    /**
     * 工厂名称
     */
    private String factoryName;
    
    /**
     * 出库状态
     *
     * 1-待出库 2-已出库 3-已取消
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