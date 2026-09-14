package com.nexloko.lkl.module.erp.dal.dataobject.returnexchange;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * ERP 退换货 DO
 *
 * @author lkl
 */
@TableName("erp_return_exchange")
@KeySequence("erp_return_exchange_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpReturnExchangeDO extends BaseDO {

    /**
     * 退换货编号
     */
    @TableId
    private Long id;
    
    /**
     * 关联订单编号
     */
    private Long orderId;
    
    /**
     * 订单号
     */
    private String orderNo;
    
    /**
     * 退换货类型
     *
     * 1-退货 2-换货
     */
    private Integer type;
    
    /**
     * 申请日期
     */
    private LocalDate applyDate;
    
    /**
     * 退换货节点
     *
     * 1-发货后/签收前 2-安装中 3-安装后/验收前
     */
    private Integer node;
    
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
     * 单价
     */
    private BigDecimal price;
    
    /**
     * 设备金额
     */
    private BigDecimal amount;
    
    /**
     * 安装费处理方式
     *
     * 1-退还 2-补缴 3-分摊
     */
    private Integer installFeeHandleType;
    
    /**
     * 安装费处理金额
     */
    private BigDecimal installFeeAmount;
    
    /**
     * 原因
     */
    private String reason;
    
    /**
     * 图片URL
     */
    private String imageUrl;
    
    /**
     * 处理状态
     *
     * 1-待处理 2-处理中 3-已完成
     */
    private Integer status;
    
    /**
     * 备注
     */
    private String remark;

    /**
     * 附件列表（JSON数组）
     */
    private String attachments;

}