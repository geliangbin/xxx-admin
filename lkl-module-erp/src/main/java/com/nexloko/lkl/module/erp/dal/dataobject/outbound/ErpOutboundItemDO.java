package com.nexloko.lkl.module.erp.dal.dataobject.outbound;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

/**
 * ERP 出库明细 DO
 *
 * @author lkl
 */
@TableName("erp_outbound_item")
@KeySequence("erp_outbound_item_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpOutboundItemDO extends TenantBaseDO {

    /**
     * 明细编号
     */
    @TableId
    private Long id;
    
    /**
     * 出库单编号
     */
    private Long outboundId;
    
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
     * 备注
     */
    private String remark;

}