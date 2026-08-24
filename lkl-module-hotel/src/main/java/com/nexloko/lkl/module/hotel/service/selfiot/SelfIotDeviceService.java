package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;

import java.util.List;

public interface SelfIotDeviceService {
    List<SelfIotRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId);
    SelfIotBindRespVO bindDevice(SelfIotBindReqVO reqVO);
    Boolean unbindDevice(SelfIotUnbindReqVO reqVO);
    SelfIotCommandRespVO control(SelfIotControlReqVO reqVO);
    SelfIotRoomDeviceRespVO getStatus(Long bindId);
    SelfIotCommandRespVO applyConfig(SelfIotConfigApplyReqVO reqVO);
    SelfIotMqttCommandRespVO sendMqttCommand(SelfIotMqttCommandReqVO reqVO);
    SelfIotOtaTaskRespVO upgrade(SelfIotUpgradeReqVO reqVO);
}
