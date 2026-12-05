package com.nexloko.lkl.module.erp.dal.dataobject.installer;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;

/**
 * ERP 安装师傅 DO
 *
 * @author lkl
 */
@TableName("erp_installer")
@KeySequence("erp_installer_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpInstallerDO extends TenantBaseDO {

    /**
     * 师傅编号
     */
    @TableId
    private Long id;
    
    /**
     * 师傅姓名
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
     * 联系电话
     */
    private String phone;
    
    /**
     * 身份证号
     */
    private String idCard;
    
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