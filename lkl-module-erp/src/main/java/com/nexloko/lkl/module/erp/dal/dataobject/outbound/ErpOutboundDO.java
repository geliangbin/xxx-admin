package com.nexloko.lkl.module.erp.dal.dataobject.outbound;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.time.LocalDate;

/**
 * ERP 出库单 DO
 *
 * @author lkl
 */
@TableName("erp_outbound")
@KeySequence("erp_outbound_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpOutboundDO extends BaseDO {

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
     * 1-待发货 2-已发货
     */
    private Integer status;
    
    /**
     * 备注
     */
    private String remark;

}