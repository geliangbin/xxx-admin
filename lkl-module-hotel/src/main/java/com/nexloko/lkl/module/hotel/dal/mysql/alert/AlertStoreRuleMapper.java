package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertStoreRuleDO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AlertStoreRuleMapper extends BaseMapperX<AlertStoreRuleDO> {

    default List<AlertStoreRuleDO> selectByStoreId(Long storeId) {
        return selectList(new LambdaQueryWrapper<AlertStoreRuleDO>()
                .eq(AlertStoreRuleDO::getStoreId, storeId)
                .eq(AlertStoreRuleDO::getDeleted, false)
                .orderByAsc(AlertStoreRuleDO::getId));
    }

    @Select("SELECT id FROM h_store WHERE id = #{storeId} AND deleted = 0 FOR UPDATE")
    Long lockStore(@Param("storeId") Long storeId);

    @Delete("DELETE FROM h_alert_store_rule WHERE store_id = #{storeId}")
    int deleteAllByStoreId(@Param("storeId") Long storeId);
}
