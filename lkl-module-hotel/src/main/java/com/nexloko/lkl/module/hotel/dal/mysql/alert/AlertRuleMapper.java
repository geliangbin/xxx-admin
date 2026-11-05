package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import org.apache.ibatis.annotations.Mapper;

import java.util.Collections;
import java.util.List;

@Mapper
public interface AlertRuleMapper extends BaseMapperX<AlertRuleDO> {


    /**
     * 分页查询全局预警规则。
     * 全局规则不受顶部当前酒店切换影响。
     */
    default PageResult<AlertRuleDO> selectGlobalPage(AlertRulePageReqVO reqVO) {

        LambdaQueryWrapperX<AlertRuleDO> wrapper =
                new LambdaQueryWrapperX<AlertRuleDO>()
                        .likeIfPresent(
                                AlertRuleDO::getRuleName,
                                reqVO.getRuleName())
                        .eqIfPresent(
                                AlertRuleDO::getEventType,
                                reqVO.getEventType())
                        .eqIfPresent(
                                AlertRuleDO::getEnableStatus,
                                reqVO.getEnableStatus())
                        .eqIfPresent(
                                AlertRuleDO::getEventLevel,
                                reqVO.getEventLevel())
                        .betweenIfPresent(
                                AlertRuleDO::getCreateTime,
                                reqVO.getCreateTime());

        // 只查询全局规则：store_id IS NULL 或 store_id = 0
        wrapper.and(w -> w
                .isNull(AlertRuleDO::getStoreId)
                .or()
                .eq(AlertRuleDO::getStoreId, 0L));

        // 未删除的数据
        wrapper.eq(AlertRuleDO::getDeleted, false);

        // 按 ID 升序
        wrapper.orderByAsc(AlertRuleDO::getId);

        return selectPage(reqVO, wrapper);
    }


    default List<AlertRuleDO> selectGlobalList() {
        return selectList(new LambdaQueryWrapper<AlertRuleDO>()
                .and(w -> w.isNull(AlertRuleDO::getStoreId).or().eq(AlertRuleDO::getStoreId, 0L))
                .eq(AlertRuleDO::getDeleted, false)
                .orderByAsc(AlertRuleDO::getId));
    }

    default List<AlertRuleDO> selectGlobalByEventType(String eventType) {
        return selectList(new LambdaQueryWrapper<AlertRuleDO>()
                .eq(AlertRuleDO::getEventType, eventType)
                .eq(AlertRuleDO::getDeleted, false)
                .and(w -> w.isNull(AlertRuleDO::getStoreId).or().eq(AlertRuleDO::getStoreId, 0L)));
    }


    default List<AlertRuleDO> selectApplicableByStoreId(Long storeId) {
        if (storeId == null || storeId <= 0) return Collections.emptyList();
        return selectList(new LambdaQueryWrapper<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .eq(AlertRuleDO::getDeleted, false)
                .and(w -> w.isNull(AlertRuleDO::getStoreId).or().eq(AlertRuleDO::getStoreId, 0L))
                .inSql(AlertRuleDO::getId,
                        "SELECT rule_id FROM h_alert_store_rule WHERE store_id = " + storeId + " AND deleted = 0")
                .orderByAsc(AlertRuleDO::getId));
    }

    default List<AlertRuleDO> selectEnabledByStoreId(Long storeId) {
        if (storeId == null || storeId <= 0) return Collections.emptyList();
        return selectList(new LambdaQueryWrapper<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .eq(AlertRuleDO::getEnableStatus, 1)
                .eq(AlertRuleDO::getDeleted, false)
                .and(w -> w.isNull(AlertRuleDO::getStoreId).or().eq(AlertRuleDO::getStoreId, 0L))
                .inSql(AlertRuleDO::getId,
                        "SELECT rule_id FROM h_alert_store_rule WHERE store_id = " + storeId + " AND deleted = 0")
                .orderByAsc(AlertRuleDO::getId));
    }
}
