package com.nexloko.lkl.module.hotel.dal.dataobject.storeproduct;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.nexloko.lkl.framework.mybatis.core.dataobject.BaseDO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 门店-可分配硬件产品 关联 DO
 *
 * 表：h_store_product
 *
 * 一个门店可分配多个硬件产品（iot_product），一个产品也可分配给多个门店，
 * 因此使用多对多中间表，而不是在 h_store 上加字段。
 */
@TableName("h_store_product")
@Data
@EqualsAndHashCode(callSuper = true)
public class StoreProductDO extends BaseDO {

    /** 主键 ID */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 门店 ID（h_store.id） */
    private Long storeId;

    /** 产品 ID（iot_product.id） */
    private Long productId;

}
