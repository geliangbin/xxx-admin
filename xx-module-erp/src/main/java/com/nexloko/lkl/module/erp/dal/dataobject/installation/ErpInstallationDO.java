package com.nexloko.lkl.module.erp.dal.dataobject.installation;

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
import java.time.LocalDateTime;
import java.util.List;

/**
 * ERP 安装 DO
 *
 * @author lkl
 */
@TableName(value = "erp_installation", autoResultMap = true)
@KeySequence("erp_installation_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpInstallationDO extends BaseDO {

    /**
     * 安装编号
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
     * 安装师傅编号
     */
    private Long installerId;
    
    /**
     * 安装师傅姓名
     */
    private String installerName;
    
    /**
     * 安装日期
     */
    private LocalDate installationDate;
    
    /**
     * 安装状态
     *
     * 1-待安装 2-安装中 3-已安装
     */
    private Integer status;
    
    /**
     * 安装费用
     */
    private BigDecimal installFee;
    
    /**
     * 安装完成时间
     */
    private LocalDateTime completeTime;
    
    /**
     * 安装地址
     */
    private String installAddress;
    
    /**
     * 安装照片URL
     */
    private String installImageUrl;
    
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