package com.nexloko.lkl.module.erp.dal.dataobject.product;

import com.baomidou.mybatisplus.annotation.KeySequence;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import com.nexloko.lkl.framework.tenant.core.db.TenantBaseDO;
import lombok.*;

/**
 * ERP 产品分类 DO
 *
 * @author lkl
 */
@TableName("erp_product_category")
@KeySequence("erp_product_category_seq")
@Data
@EqualsAndHashCode(callSuper = true)
@ToString(callSuper = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErpProductCategoryDO extends TenantBaseDO {

    /**
     * 分类编号
     */
    @TableId
    private Long id;
    
    /**
     * 分类名称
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
     * 父分类编号
     */
    private Long parentId;
    
    /**
     * 排序
     */
    private Integer sort;
    
    /**
     * 状态
     *
     * 枚举 {@link com.nexloko.lkl.framework.common.enums.CommonStatusEnum}
     */
    private Integer status;

}