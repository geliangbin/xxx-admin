package com.nexloko.lkl.module.erp.dal.dataobject.customer;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.*;

/**
 * ERP 客户 DO
 *
 * @author lkl
 */
@TableName("erp_customer")
@KeySequence("erp_customer_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpCustomerDO extends TenantBaseDO {

    /**
     * 客户编号
     */
    @TableId
    private Long id;
    
    /**
     * 客户名称
     */
    private String name;
    
    /**
     * 联系人
     */
    private String contact;
    
    /**
     * 联系电话
     */
    private String phone;
    
    /**
     * 地址
     */
    private String address;
    
    /**
     * 所属酒店编号
     *
     * 关联 h_store.id，用于按门店维度查询出库单等业务数据
     */
    private Long storeId;

    /**
     * 所属门店名称
     *
     * 冗余 h_store.name，便于列表展示
     */
    private String storeName;
    
    /**
     * 状态
     *
     * 枚举 {@link com.nexloko.lkl.framework.common.enums.CommonStatusEnum}
     */
    private Integer status;
    
    /**
     * 备注
     */
    private String remark;

}