package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;

public interface SelfIotGatewayService {
    Boolean heartbeat(SelfIotHeartbeatReqDTO reqDTO);
    Boolean reportProperty(SelfIotPropertyReportReqDTO reqDTO);
    Boolean reportEvent(SelfIotEventReportReqDTO reqDTO);
    Boolean ack(SelfIotCommandAckReqDTO reqDTO);
    Boolean otaProgress(SelfIotOtaProgressReqDTO reqDTO);
    Boolean otaReply(SelfIotOtaReplyReqDTO reqDTO);
}
