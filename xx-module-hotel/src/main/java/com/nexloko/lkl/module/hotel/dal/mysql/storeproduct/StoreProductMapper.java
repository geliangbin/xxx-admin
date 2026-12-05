package com.nexloko.lkl.module.hotel.dal.mysql.storeproduct;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.storeproduct.StoreProductDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 门店-可分配硬件产品 关联 Mapper
 */
@Mapper
public interface StoreProductMapper extends BaseMapperX<StoreProductDO> {

    /** 查询门店已分配的产品 ID 列表 */
    default List<Long> selectProductIdsByStoreId(Long storeId) {
        if (storeId == null) {
            return Collections.emptyList();
        }
        List<StoreProductDO> list = selectList(new LambdaQueryWrapper<StoreProductDO>()
                .eq(StoreProductDO::getStoreId, storeId)
                .eq(StoreProductDO::getDeleted, false));
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        return list.stream().map(StoreProductDO::getProductId).collect(Collectors.toList());
    }

    /**
     * 物理删除门店的全部分配关系（用于重新分配 / 删除门店）。
     *
     * 注意：不能用 BaseMapper.delete()，因为 DO 带 @TableLogic，delete() 会走逻辑删除，
     * 物理行仍在，重新插入相同 (store_id, product_id) 会撞 uk_store_product 唯一索引。
     * 这里用 @Delete 原生 SQL 做真正的物理删除。
     */
    @Delete("DELETE FROM h_store_product WHERE store_id = #{storeId}")
    int deletePhysicalByStoreId(@Param("storeId") Long storeId);

    /** 物理删除多个门店的全部分配关系（用于批量删除门店） */
    @Delete("<script>" +
            "DELETE FROM h_store_product WHERE store_id IN " +
            "<foreach collection='storeIds' item='id' open='(' separator=',' close=')'>" +
            "#{id}" +
            "</foreach>" +
            "</script>")
    int deletePhysicalByStoreIds(@Param("storeIds") Collection<Long> storeIds);

    /** 统计某产品被多少个门店分配（用于产品删除时判断引用） */
    default Long selectCountByProductId(Long productId) {
        if (productId == null) {
            return 0L;
        }
        return selectCount(new LambdaQueryWrapper<StoreProductDO>()
                .eq(StoreProductDO::getProductId, productId)
                .eq(StoreProductDO::getDeleted, false));
    }
}
