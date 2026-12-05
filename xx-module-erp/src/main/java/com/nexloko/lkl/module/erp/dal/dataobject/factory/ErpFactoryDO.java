package com.nexloko.lkl.module.erp.dal.dataobject.factory;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;

/**
 * ERP 工厂 DO
 *
 * @author lkl
 */
@TableName("erp_factory")
@KeySequence("erp_factory_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpFactoryDO extends TenantBaseDO {

    /**
     * 工厂编号
     */
    @TableId
    private Long id;
    
    /**
     * 工厂名称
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