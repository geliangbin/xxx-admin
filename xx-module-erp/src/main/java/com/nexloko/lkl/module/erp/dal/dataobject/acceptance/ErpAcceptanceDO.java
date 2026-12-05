package com.nexloko.lkl.module.erp.dal.dataobject.acceptance;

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
 * ERP 验收 DO
 *
 * @author lkl
 */
@TableName(value = "erp_acceptance", autoResultMap = true)
@KeySequence("erp_acceptance_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpAcceptanceDO extends TenantBaseDO {

    /**
     * 验收编号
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
     * 验收日期
     */
    private LocalDate acceptanceDate;
    
    /**
     * 验收人
     */
    private String acceptancePerson;
    
    /**
     * 验收状态
     *
     * 1-已通过
     */
    private Integer status;
    
    /**
     * 验收照片URL
     */
    private String imageUrl;
    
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