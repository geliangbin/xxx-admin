package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;

@Mapper
public interface AlertEventMapper extends BaseMapperX<AlertEventDO> {


    default PageResult<AlertEventDO> selectPage(AlertEventPageReqVO reqVO) {
        String excludeEventType = reqVO.getExcludeEventType();
        if (excludeEventType != null) {
            excludeEventType = excludeEventType.trim();
            if (excludeEventType.isEmpty()) {
                excludeEventType = null;
            }
        }

        return selectPage(reqVO, new LambdaQueryWrapperX<AlertEventDO>()
                .eqIfPresent(AlertEventDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(AlertEventDO::getRoomId, reqVO.getRoomId())
                .likeIfPresent(AlertEventDO::getRoomNo, reqVO.getRoomNo())
                .likeIfPresent(AlertEventDO::getDeviceMac, reqVO.getDeviceMac())
                .eqIfPresent(AlertEventDO::getEventType, reqVO.getEventType())
                .neIfPresent(AlertEventDO::getEventType, excludeEventType)
                .eqIfPresent(AlertEventDO::getEventLevel, reqVO.getEventLevel())
                .eqIfPresent(AlertEventDO::getStatus, reqVO.getStatus())
                .eqIfPresent(AlertEventDO::getNotifyStatus, reqVO.getNotifyStatus())
                .betweenIfPresent(AlertEventDO::getEventTime, reqVO.getEventTime())
                .betweenIfPresent(AlertEventDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AlertEventDO::getEventTime)
                .orderByDesc(AlertEventDO::getId));
    }


    /** SQL-side data scope: always filter before pagination, never filter a paged result in memory. */
    default PageResult<AlertEventDO> selectPageScoped(AlertEventPageReqVO reqVO, java.util.List<Long> stores) {
        if (stores == null || stores.isEmpty()) return PageResult.empty();
        String excluded = reqVO.getExcludeEventType();
        if (excluded != null) excluded = excluded.trim();
        if (excluded != null && excluded.isEmpty()) excluded = null;
        return selectPage(reqVO, new LambdaQueryWrapperX<AlertEventDO>()
                .in(AlertEventDO::getStoreId, stores)
                .eqIfPresent(AlertEventDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(AlertEventDO::getRoomId, reqVO.getRoomId())
                .likeIfPresent(AlertEventDO::getRoomNo, reqVO.getRoomNo())
                .likeIfPresent(AlertEventDO::getDeviceMac, reqVO.getDeviceMac())
                .eqIfPresent(AlertEventDO::getEventType, reqVO.getEventType())
                .neIfPresent(AlertEventDO::getEventType, excluded)
                .eqIfPresent(AlertEventDO::getEventLevel, reqVO.getEventLevel())
                .eqIfPresent(AlertEventDO::getStatus, reqVO.getStatus())
                .eqIfPresent(AlertEventDO::getNotifyStatus, reqVO.getNotifyStatus())
                .betweenIfPresent(AlertEventDO::getEventTime, reqVO.getEventTime())
                .betweenIfPresent(AlertEventDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(AlertEventDO::getEventTime)
                .orderByDesc(AlertEventDO::getId));
    }

    default AlertEventDO selectRecentDuplicate(Long storeId,
                                               String roomNo,
                                               String deviceMac,
                                               String eventType,
                                               LocalDateTime afterTime) {
        LambdaQueryWrapper<AlertEventDO> wrapper = new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getStoreId, storeId)
                .eq(AlertEventDO::getEventType, eventType)
                .eq(AlertEventDO::getDeleted, false)
                .ge(afterTime != null, AlertEventDO::getEventTime, afterTime)
                .orderByDesc(AlertEventDO::getId)
                .last("LIMIT 1");
        if (roomNo != null && !roomNo.trim().isEmpty()) {
            wrapper.eq(AlertEventDO::getRoomNo, roomNo.trim());
        } else if (deviceMac != null && !deviceMac.trim().isEmpty()) {
            wrapper.eq(AlertEventDO::getDeviceMac, deviceMac.trim());
        }
        return selectOne(wrapper);
    }

    /** Same Mongo source row and same alert type are idempotent across retries. */
    default boolean existsBySourceLogAndType(Long sourceId, String eventType) {
        if (sourceId == null || eventType == null) return false;
        Long count = selectCount(new LambdaQueryWrapper<AlertEventDO>()
                .eq(AlertEventDO::getSourceLogId, sourceId)
                .eq(AlertEventDO::getEventType, eventType)
                .eq(AlertEventDO::getDeleted, false));
        return count != null && count > 0L;
    }

    default int updateNotifyStatus(Long eventId, Integer notifyStatus) {
        return update(null, new LambdaUpdateWrapper<AlertEventDO>()
                .set(AlertEventDO::getNotifyStatus, notifyStatus)
                .eq(AlertEventDO::getId, eventId)
                .eq(AlertEventDO::getDeleted, false));
    }
}
