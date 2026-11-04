package com.nexloko.lkl.module.hotel.dal.mysql.alert;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.mybatis.core.mapper.BaseMapperX;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface NotifyRecordMapper extends BaseMapperX<NotifyRecordDO> {

    default PageResult<NotifyRecordDO> selectPage(NotifyRecordPageReqVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<NotifyRecordDO>()
                .eqIfPresent(NotifyRecordDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(NotifyRecordDO::getAlertEventId, reqVO.getAlertEventId())
                .eqIfPresent(NotifyRecordDO::getChannel, reqVO.getChannel())
                .eqIfPresent(NotifyRecordDO::getReceiverPhone, reqVO.getReceiverPhone())
                .eqIfPresent(NotifyRecordDO::getSendStatus, reqVO.getSendStatus())
                .betweenIfPresent(NotifyRecordDO::getSendTime, reqVO.getSendTime())
                .betweenIfPresent(NotifyRecordDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(NotifyRecordDO::getId));
    }


    default PageResult<NotifyRecordDO> selectPageScoped(NotifyRecordPageReqVO reqVO, List<Long> stores) {
        if (stores == null || stores.isEmpty()) return PageResult.empty();
        return selectPage(reqVO, new LambdaQueryWrapperX<NotifyRecordDO>()
                .in(NotifyRecordDO::getStoreId, stores)
                .eqIfPresent(NotifyRecordDO::getStoreId, reqVO.getStoreId())
                .eqIfPresent(NotifyRecordDO::getAlertEventId, reqVO.getAlertEventId())
                .eqIfPresent(NotifyRecordDO::getChannel, reqVO.getChannel())
                .eqIfPresent(NotifyRecordDO::getReceiverPhone, reqVO.getReceiverPhone())
                .eqIfPresent(NotifyRecordDO::getSendStatus, reqVO.getSendStatus())
                .betweenIfPresent(NotifyRecordDO::getSendTime, reqVO.getSendTime())
                .betweenIfPresent(NotifyRecordDO::getCreateTime, reqVO.getCreateTime())
                .orderByDesc(NotifyRecordDO::getId));
    }

    default NotifyRecordDO selectByAlertEventIdAndOpenid(Long alertEventId, String openid) {
        if (alertEventId == null || openid == null || openid.trim().isEmpty()) {
            return null;
        }
        return selectOne(new LambdaQueryWrapper<NotifyRecordDO>()
                .eq(NotifyRecordDO::getAlertEventId, alertEventId)
                .eq(NotifyRecordDO::getChannel, "WECHAT_MP")
                .eq(NotifyRecordDO::getOpenid, openid.trim())
                .eq(NotifyRecordDO::getDeleted, false)
                .orderByDesc(NotifyRecordDO::getId)
                .last("LIMIT 1"));
    }

    default List<NotifyRecordDO> selectNeedRetry(LocalDateTime now, Integer limit) {
        return selectNeedRetryScoped(now, limit, null);
    }

    /** null stores = trusted Quartz job; non-null stores = explicit admin API scope. */
    default List<NotifyRecordDO> selectNeedRetryScoped(LocalDateTime now, Integer limit, List<Long> stores) {
        if (stores != null && stores.isEmpty()) return java.util.Collections.emptyList();
        return selectList(new LambdaQueryWrapper<NotifyRecordDO>()
                .in(stores != null, NotifyRecordDO::getStoreId, stores)
                .eq(NotifyRecordDO::getChannel, "WECHAT_MP")
                .eq(NotifyRecordDO::getSendStatus, 2)
                .lt(NotifyRecordDO::getRetryCount, 3)
                .le(NotifyRecordDO::getNextRetryTime, now == null ? LocalDateTime.now() : now)
                .eq(NotifyRecordDO::getDeleted, false)
                .orderByAsc(NotifyRecordDO::getNextRetryTime)
                .last("LIMIT " + (limit == null || limit <= 0 ? 100 : Math.min(limit, 500))));
    }

    default int updateSendResult(Long id,
                                 Integer sendStatus,
                                 LocalDateTime sendTime,
                                 String failReason,
                                 Integer retryCount,
                                 LocalDateTime nextRetryTime) {
        return update(null, new LambdaUpdateWrapper<NotifyRecordDO>()
                .set(NotifyRecordDO::getSendStatus, sendStatus)
                .set(NotifyRecordDO::getSendTime, sendTime)
                .set(NotifyRecordDO::getFailReason, failReason)
                .set(NotifyRecordDO::getRetryCount, retryCount)
                .set(NotifyRecordDO::getNextRetryTime, nextRetryTime)
                .eq(NotifyRecordDO::getId, id)
                .eq(NotifyRecordDO::getDeleted, false));
    }
}
