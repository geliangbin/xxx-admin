package com.nexloko.lkl.module.hotel.service.selfiot;

import com.nexloko.lkl.module.hotel.controller.admin.selfiot.vo.*;

import java.util.List;
import java.util.Map;

public interface SelfIotDeviceService {
    List<SelfIotRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId);
    SelfIotBindRespVO bindDevice(SelfIotBindReqVO reqVO);
    Boolean unbindDevice(SelfIotUnbindReqVO reqVO);
    SelfIotCommandRespVO control(SelfIotControlReqVO reqVO);
    SelfIotRoomDeviceRespVO getStatus(Long bindId);
    SelfIotCommandRespVO applyConfig(SelfIotConfigApplyReqVO reqVO);

    /**
     * 设备管理发起“网关绑定子设备”物理配置。此方法显式指定网关，
     * 不要求 h_room_device_bind 已经写入 gateway_* 字段，因此可以做到：
     * 先下发 -> 等设备业务回执 -> 再提交平台关系。
     */
    SelfIotCommandRespVO requestGatewayBind(Long childBindId, Long gatewayDeviceId,
                                             Map<String, Object> payload, Integer expireSeconds);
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
