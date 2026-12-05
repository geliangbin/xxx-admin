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



    default PageResult<NotifyRecordDO> selectPageScoped(
            NotifyRecordPageReqVO reqVO,
            List<Long> stores) {

        // 1. 门店权限校验：没有授权门店直接返回空
        if (stores == null || stores.isEmpty()) {
            return PageResult.empty();
        }

        // 2. 使用增强型 QueryWrapper
        LambdaQueryWrapperX<NotifyRecordDO> wrapper =
                new LambdaQueryWrapperX<>();

        // 3. 门店权限过滤：必须限制在授权范围内
        wrapper.in(NotifyRecordDO::getStoreId, stores);

        // 4. 推送记录基础查询条件
        wrapper.eqIfPresent(
                NotifyRecordDO::getStoreId,
                reqVO.getStoreId());

        wrapper.eqIfPresent(
                NotifyRecordDO::getAlertEventId,
                reqVO.getAlertEventId());

        wrapper.eqIfPresent(
                NotifyRecordDO::getChannel,
                reqVO.getChannel());

        wrapper.eqIfPresent(
                NotifyRecordDO::getReceiverPhone,
                reqVO.getReceiverPhone());

        wrapper.eqIfPresent(
                NotifyRecordDO::getSendStatus,
                reqVO.getSendStatus());

        // 5. 推送时间、创建时间范围
        wrapper.betweenIfPresent(
                NotifyRecordDO::getSendTime,
                reqVO.getSendTime());

        wrapper.betweenIfPresent(
                NotifyRecordDO::getCreateTime,
                reqVO.getCreateTime());

        // 6. 房间号模糊查询
        if (reqVO.getRoomNo() != null
                && !reqVO.getRoomNo().trim().isEmpty()) {

            wrapper.apply(
                    "EXISTS (SELECT 1 FROM h_alert_event e "
                            + "WHERE e.id = h_notify_record.alert_event_id "
                            + "AND e.store_id = h_notify_record.store_id "
                            + "AND e.deleted = 0 "
                            + "AND e.room_no LIKE CONCAT('%', {0}, '%'))",
                    reqVO.getRoomNo().trim());
        }

        // 7. 告警事件类型
        if (reqVO.getEventType() != null
                && !reqVO.getEventType().trim().isEmpty()) {

            wrapper.apply(
                    "EXISTS (SELECT 1 FROM h_alert_event e "
                            + "WHERE e.id = h_notify_record.alert_event_id "
                            + "AND e.store_id = h_notify_record.store_id "
                            + "AND e.deleted = 0 "
                            + "AND e.event_type = {0})",
                    reqVO.getEventType().trim());
        }

        // 8. 告警等级
        if (reqVO.getEventLevel() != null) {

            wrapper.apply(
                    "EXISTS (SELECT 1 FROM h_alert_event e "
                            + "WHERE e.id = h_notify_record.alert_event_id "
                            + "AND e.store_id = h_notify_record.store_id "
                            + "AND e.deleted = 0 "
                            + "AND e.event_level = {0})",
                    reqVO.getEventLevel());
        }

        // 9. 告警事件状态
        if (reqVO.getEventStatus() != null) {

            wrapper.apply(
                    "EXISTS (SELECT 1 FROM h_alert_event e "
                            + "WHERE e.id = h_notify_record.alert_event_id "
                            + "AND e.store_id = h_notify_record.store_id "
                            + "AND e.deleted = 0 "
                            + "AND e.status = {0})",
                    reqVO.getEventStatus());
        }

        // 10. 告警发生时间
        if (reqVO.getEventTime() != null
                && reqVO.getEventTime().length == 2
                && reqVO.getEventTime()[0] != null
                && reqVO.getEventTime()[1] != null) {

            wrapper.apply(
                    "EXISTS (SELECT 1 FROM h_alert_event e "
                            + "WHERE e.id = h_notify_record.alert_event_id "
                            + "AND e.store_id = h_notify_record.store_id "
                            + "AND e.deleted = 0 "
                            + "AND e.event_time BETWEEN {0} AND {1})",
                    reqVO.getEventTime()[0],
                    reqVO.getEventTime()[1]);
        }

        // 11. 按记录 ID 倒序
        wrapper.orderByDesc(NotifyRecordDO::getId);

        // 12. 执行分页查询
        return selectPage(reqVO, wrapper);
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
