package com.nexloko.lkl.module.erp.dal.dataobject.supplier;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;

/**
 * ERP 供应商 DO
 *
 * @author lkl
 */
@TableName("erp_supplier")
@KeySequence("erp_supplier_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpSupplierDO extends TenantBaseDO {

    /**
     * 供应商编号
     */
    @TableId
    private Long id;
    
    /**
     * 供应商名称
     */
    private String name;

    /**
     * 所属酒店编号
     */
    private Long storeId;

    /**
     * 所属酒店名称
     */
    private String storeName;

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