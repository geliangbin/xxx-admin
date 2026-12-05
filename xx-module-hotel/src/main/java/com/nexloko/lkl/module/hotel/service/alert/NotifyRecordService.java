package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyMockAlertSendReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyRecordPageReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;

public interface NotifyRecordService {
    PageResult<NotifyRecordDO> getNotifyRecordPage(NotifyRecordPageReqVO reqVO);

    /**
     * 推送告警事件，并返回本次推送最终状态。
     *
     * @return NotifyStatusEnum.SUCCESS / FAILED / SKIPPED / WAITING
     */
    Integer notifyAlertEvent(AlertEventDO eventDO, AlertRuleDO ruleDO);

    Long mockAlertSend(NotifyMockAlertSendReqVO reqVO);
    void retry(Long notifyRecordId);
    Integer retryWaiting(Integer limit); // Quartz-only trusted entry
    Integer retryWaitingForCurrentUser(Integer limit); // Explicit admin scope

}
