package com.nexloko.lkl.module.erp.dal.dataobject.sign;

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
import java.time.LocalDateTime;
import java.util.List;

/**
 * ERP 签收 DO
 *
 * @author lkl
 */
@TableName(value = "erp_sign", autoResultMap = true)
@KeySequence("erp_sign_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpSignDO extends TenantBaseDO {

    /**
     * 签收编号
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
     * 所属酒店编号
     */
    private Long storeId;

    /**
     * 所属酒店名称
     */
    private String storeName;

    /**
     * 关联发货单编号
     */
    private Long deliveryId;
    
    /**
     * 发货单号
     */
    private String deliveryNo;
    
    /**
     * 签收日期
     */
    private LocalDate signDate;
    
    /**
     * 签收状态
     *
     * 1-正常签收 2-异常签收
     */
    private Integer status;
    
    /**
     * 签收单照片URL
     */
    private String signImageUrl;
    
    /**
     * 预约安装日期
     */
    private LocalDate expectedInstallDate;
    
    /**
     * 安装师傅编号
     */
    private Long installerId;
    
    /**
     * 安装师傅姓名
     */
    private String installerName;
    
    /**
     * 备注
     */
    private String remark;

    /**
     * 附件列表（JSON数组）
     */
    @TableField(typeHandler = JacksonTypeHandler.class)
    private List<String> attachments;

    private String signPerson;

}