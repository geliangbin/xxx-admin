package com.nexloko.lkl.module.erp.dal.dataobject.delivery;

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
 * ERP 工厂发货 DO
 *
 * @author lkl
 */
@TableName(value = "erp_delivery", autoResultMap = true)
@KeySequence("erp_delivery_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpDeliveryDO extends TenantBaseDO {

    /**
     * 发货单编号
     */
    @TableId
    private Long id;
    
    /**
     * 发货单号
     */
    private String deliveryNo;
    
    /**
     * 关联出库单编号
     */
    private Long outboundId;
    
    /**
     * 出库单号
     */
    private String outboundNo;
    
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
     * 物流单号
     */
    private String logisticsNo;
    
    /**
     * 物流公司
     */
    private String logisticsCompany;
    
    /**
     * 发货日期
     */
    private LocalDate deliveryDate;
    
    /**
     * 发货状态
     *
     * 1-待发货 2-已发货 3-已签收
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