package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface AlertRuleMapper extends BaseMapperX<AlertRuleDO> {

    default PageResult<AlertRuleDO> selectPage(AlertRulePageReqVO reqVO) {
        LambdaQueryWrapperX<AlertRuleDO> wrapper = new LambdaQueryWrapperX<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .likeIfPresent(AlertRuleDO::getRuleName, reqVO.getRuleName())
                .eqIfPresent(AlertRuleDO::getEventType, reqVO.getEventType())
                .eqIfPresent(AlertRuleDO::getEnableStatus, reqVO.getEnableStatus())
                .eqIfPresent(AlertRuleDO::getEventLevel, reqVO.getEventLevel())
                .betweenIfPresent(AlertRuleDO::getCreateTime, reqVO.getCreateTime());

        /*
         * 预警规则支持两类：
         * 1. store_id 为空或历史脏值 0：全局规则，所有酒店都应该能看到并生效；
         * 2. store_id 等于当前酒店：当前酒店自己的覆盖/补充规则。
         *
         * 页面顶部切换酒店后仍会传当前 storeId。这里不能简单使用 store_id = storeId，
         * 否则全局规则会被过滤掉，导致某些酒店进入“预警规则”页时显示空数据。
         */
        if (reqVO.getStoreId() != null) {
            wrapper.and(w -> w.isNull(AlertRuleDO::getStoreId)
                    .or()
                    .eq(AlertRuleDO::getStoreId, 0L)
                    .or()
                    .eq(AlertRuleDO::getStoreId, reqVO.getStoreId()));
        }

        wrapper.orderByDesc(AlertRuleDO::getStoreId)
                .orderByDesc(AlertRuleDO::getId);
        return selectPage(reqVO, wrapper);
    }


    default PageResult<AlertRuleDO> selectPageScoped(AlertRulePageReqVO reqVO, List<Long> authorizedStores) {
        if (authorizedStores == null || authorizedStores.isEmpty()) return PageResult.empty();
        LambdaQueryWrapperX<AlertRuleDO> wrapper = new LambdaQueryWrapperX<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .likeIfPresent(AlertRuleDO::getRuleName, reqVO.getRuleName())
                .eqIfPresent(AlertRuleDO::getEventType, reqVO.getEventType())
                .eqIfPresent(AlertRuleDO::getEnableStatus, reqVO.getEnableStatus())
                .eqIfPresent(AlertRuleDO::getEventLevel, reqVO.getEventLevel())
                .betweenIfPresent(AlertRuleDO::getCreateTime, reqVO.getCreateTime());
        List<Long> scoped = reqVO.getStoreId() == null ? authorizedStores
                : java.util.Collections.singletonList(reqVO.getStoreId());
        wrapper.and(w -> w.isNull(AlertRuleDO::getStoreId)
                .or().eq(AlertRuleDO::getStoreId, 0L)
                .or().in(AlertRuleDO::getStoreId, scoped));
        wrapper.orderByDesc(AlertRuleDO::getStoreId).orderByDesc(AlertRuleDO::getId);
        return selectPage(reqVO, wrapper);
    }

    default AlertRuleDO selectByStoreIdAndEventType(Long storeId, String eventType) {
        if (storeId == null || eventType == null) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<AlertRuleDO>()
                .eq(AlertRuleDO::getStoreId, storeId)
                .eq(AlertRuleDO::getEventType, eventType)
                .eq(AlertRuleDO::getDeleted, false)
                .last("LIMIT 1"));
    }

    default List<AlertRuleDO> selectEnabledByStoreId(Long storeId) {
        LambdaQueryWrapper<AlertRuleDO> wrapper = new LambdaQueryWrapper<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .eq(AlertRuleDO::getEnableStatus, 1)
                .eq(AlertRuleDO::getDeleted, false)
                .and(storeId != null, w -> w.isNull(AlertRuleDO::getStoreId)
                        .or()
                        .eq(AlertRuleDO::getStoreId, 0L)
                        .or()
                        .eq(AlertRuleDO::getStoreId, storeId))
                .orderByDesc(AlertRuleDO::getStoreId)
                .orderByAsc(AlertRuleDO::getId);
        return selectList(wrapper);
    }
    /**
     * 查询当前门店可参与“有效规则决策”的全部规则（包含启用和停用）。
     *
     * <p>必须把停用的门店覆盖规则查出来：若门店规则被停用，它应该覆盖全局启用规则，
     * 而不是因为先过滤 enable_status=1 又退回全局规则继续推送。</p>
     */
    default List<AlertRuleDO> selectApplicableByStoreId(Long storeId) {
        LambdaQueryWrapper<AlertRuleDO> wrapper = new LambdaQueryWrapper<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getEnabledCodes())
                .eq(AlertRuleDO::getDeleted, false)
                .and(storeId != null, w -> w.isNull(AlertRuleDO::getStoreId)
                        .or()
                        .eq(AlertRuleDO::getStoreId, 0L)
                        .or()
                        .eq(AlertRuleDO::getStoreId, storeId))
                .orderByDesc(AlertRuleDO::getStoreId)
                .orderByDesc(AlertRuleDO::getId);
        return selectList(wrapper);
    }

}
