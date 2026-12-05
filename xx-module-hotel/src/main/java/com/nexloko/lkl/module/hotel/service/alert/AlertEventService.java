package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventHandleReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventPageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventDetailReqVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventDetailRespVO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.controller.app.alert.vo.AppAlertEventStatsRespVO;

import java.util.List;

public interface AlertEventService {
    PageResult<AlertEventDO> getEventPage(AlertEventPageReqVO reqVO);
    AlertEventDO getEvent(Long id);
    void handleEvent(AlertEventHandleReqVO reqVO);
    void detectByLockLog(LogDO logDO);
    void detectByLockLogStrict(LogDO logDO);
    Integer scanDisconnectedLocks(Integer minutes, Integer limit);
    Integer scanDisconnectedLocks(Long storeId, Integer minutes, Integer limit);
    
    List<AppAlertEventSummaryRespVO> getEventSummary(Long storeId);
    PageResult<AppAlertEventDetailRespVO> getEventDetailPage(AppAlertEventDetailReqVO reqVO);

    AppAlertEventStatsRespVO getEventStats(Long storeId);
}