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

    /**
     * 设备管理发起“网关解绑 BLE 直连子设备”。
     * 下行使用 F0/04 + 00 + 目标门锁真实 MAC(6B)；平台关系必须等 C5/02 成功回执后再解除。
     */
    SelfIotCommandRespVO requestGatewayUnbind(Long childBindId, Long gatewayDeviceId,
                                               Map<String, Object> payload, Integer expireSeconds);
    SelfIotMqttCommandRespVO sendMqttCommand(SelfIotMqttCommandReqVO reqVO);
    List<SelfIotMqttEventRespVO> listRecentMqttEvents(Long storeId, String gatewayMac, Long logId, Long afterId, Integer limit);
    List<SelfIotMqttEventRespVO> listRecentMqttEventsForDebug(String gatewayMac, Long logId, Long afterId, Integer limit);

    /**
     * 调试台查询网关主动上报。
     *
     * <p>只返回 debug 读模型判定为 DEVICE_REPORT 的事件，不把其它指令的历史回复混入主动上报列表。
     * afterId 仍用于实时增量轮询；实现会扩大候选查询窗口后再按 sourceType 过滤，避免大量命令回复把
     * 真正主动上报挤出当前页。</p>
     */
    List<SelfIotMqttEventRespVO> listRecentMqttReportsForDebug(String gatewayMac, Long afterId, Integer limit);

    /**
     * 调试台按一组 commandId 精确补偿查询设备回复。
     * 普通回复按 logId=commandId 关联；F0/04 异步 C5 终态按 matchedCommandNo 反查原 commandId。
     * 同时修复仅依赖 afterId 高水位轮询时，由并发事务“ID先分配、后提交”导致的永久漏读。
     */
    List<SelfIotMqttEventRespVO> listMqttRepliesForDebug(String gatewayMac, List<Long> commandIds, Integer limit);
    List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommands(Long storeId, String gatewayMac, String cmdType, String cmdSubType, Integer limit);
    List<SelfIotMqttCommandHistoryRespVO> listRecentMqttCommandsForDebug(String gatewayMac, String cmdType, String cmdSubType, Integer limit);
    SelfIotUpgradeRespVO upgrade(SelfIotUpgradeReqVO reqVO);
    /** 查询设备按 hardwareVersion 匹配到的最新启用 release 固件，保留旧接口兼容。 */
    SelfIotFirmwareOptionRespVO getLatestReleaseFirmware(Long deviceId);
    /** OTA 弹窗固件候选：prod 仅返回最终 release；非 prod 返回全部兼容 test 版本。 */
    List<SelfIotFirmwareOptionRespVO> listUpgradeFirmwareOptions(Long deviceId);
    List<SelfIotFirmwareOptionRespVO> listCompatibleFirmwares(Long bindId);
    SelfIotOtaTaskRespVO getOtaTask(String taskNo);
    List<SelfIotOtaTaskRespVO> listOtaTasks(Long bindId, Integer limit);
}
