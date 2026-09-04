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
    List<SelfIotMqttEventRespVO> listRecentMqttEvents(Long storeId, String gatewayMac, Long logId, Long afterId, Integer limit);
    List<SelfIotMqttEventRespVO> listRecentMqttEventsForDebug(String gatewayMac, Long logId, Long afterId, Integer limit);
    List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommands(Long storeId, String gatewayMac, String cmdType, String cmdSubType, Integer limit);
    List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommandsForDebug(String gatewayMac, String cmdType, String cmdSubType, Integer limit);
    SelfIotOtaTaskRespVO upgrade(SelfIotUpgradeReqVO reqVO);
    List<SelfIotFirmwareOptionRespVO> listCompatibleFirmwares(Long bindId);
    SelfIotOtaTaskRespVO getOtaTask(String taskNo);
    List<SelfIotOtaTaskRespVO> listOtaTasks(Long bindId, Integer limit);
}
