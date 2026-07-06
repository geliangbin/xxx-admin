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
        return selectPage(reqVO, new LambdaQueryWrapperX<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getPdfEnabledCodes())
                .eqIfPresent(AlertRuleDO::getStoreId, reqVO.getStoreId())
                .likeIfPresent(AlertRuleDO::getRuleName, reqVO.getRuleName())
                .eqIfPresent(AlertRuleDO::getEventType, reqVO.getEventType())
                .eqIfPresent(AlertRuleDO::getEnableStatus, reqVO.getEnableStatus())
                .eqIfPresent(AlertRuleDO::getEventLevel, reqVO.getEventLevel())
                .betweenIfPresent(AlertRuleDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AlertRuleDO::getId));
    }

    default List<AlertRuleDO> selectEnabledByStoreId(Long storeId) {
        LambdaQueryWrapper<AlertRuleDO> wrapper = new LambdaQueryWrapper<AlertRuleDO>()
                .in(AlertRuleDO::getEventType, AlertEventTypeEnum.getPdfEnabledCodes())
                .eq(AlertRuleDO::getEnableStatus, 1)
                .eq(AlertRuleDO::getDeleted, false)
                .and(storeId != null, w -> w.isNull(AlertRuleDO::getStoreId).or().eq(AlertRuleDO::getStoreId, storeId))
                .orderByDesc(AlertRuleDO::getStoreId)
                .orderByAsc(AlertRuleDO::getId);
        return selectList(wrapper);
    }
}
