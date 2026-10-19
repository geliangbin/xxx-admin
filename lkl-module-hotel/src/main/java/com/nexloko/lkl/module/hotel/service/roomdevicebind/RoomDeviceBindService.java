package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.*;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppLockDetailRespVO;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.GatewayStoreRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 房间设备当前绑定 Service 接口
 *
 * @author 耐克斯
 */
public interface RoomDeviceBindService {

    /**
     * 创建房间设备当前绑定
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createRoomDeviceBind(@Valid RoomDeviceBindSaveReqVO createReqVO);

    /**
     * 更新房间设备当前绑定
     *
     * @param updateReqVO 更新信息
     */
    void updateRoomDeviceBind(@Valid RoomDeviceBindSaveReqVO updateReqVO);

    /**
     * 删除房间设备当前绑定
     *
     * @param id 编号
     */
    void deleteRoomDeviceBind(Long id);

    /**
     * 批量删除房间设备当前绑定
     *
     * @param ids 编号
     */
    void deleteRoomDeviceBindListByIds(List<Long> ids);

    /**
     * 获得房间设备当前绑定
     *
     * @param id 编号
     * @return 房间设备当前绑定
     */
    RoomDeviceBindDO getRoomDeviceBind(Long id);

    /**
     * 获得房间设备当前绑定分页
     *
     * @param pageReqVO 分页查询
     * @return 房间设备当前绑定分页
     */
    PageResult<RoomDeviceBindDO> getRoomDeviceBindPage(RoomDeviceBindPageReqVO pageReqVO);

    void bindDevice(@Valid RoomBindDeviceReqVO reqVO);

    void unbindDevice(@Valid RoomUnbindDeviceReqVO reqVO);

    List<RoomDeviceBindInfoRespVO> getRoomDeviceBindList(Long storeId, Long roomId);

    /**
     * 根据设备 MAC 全局查询当前绑定位置。
     */
    RoomDeviceBindInfoRespVO getDeviceBindInfoByDeviceMac(String deviceMac);

    /**
     * 查询全局当前已绑定设备列表。
     */
    List<RoomDeviceBindInfoRespVO> getGlobalBoundDeviceList();

    List<RoomDeviceBindDO> listActiveByRoomId(Long roomId);

    /**
     * 根据门店ID和房间ID获取主门锁详情
     *
     * @param storeId 门店ID
     * @param roomId  房间ID
     * @return 门锁详情，包含设备信息
     */
    AppLockDetailRespVO getLockDetail(Long storeId, Long roomId);

    /**
     * 根据门店ID和房间ID获取设备详情
     *
     * @param storeId    门店ID
     * @param roomId     房间ID
     * @param deviceType 设备类型
     * @param subType    设备子类型
     * @return 设备详情，包含设备信息
     */
    AppLockDetailRespVO getDeviceDetail(Long storeId, Long roomId, Long deviceType, String subType);

    /**
     * 网关绑定门店
     *
     * @param storeId   门店ID
     * @param deviceId  设备ID
     * @param deviceMac 设备MAC
     * @param subType   子类型：BLE或WIFI
     */
    void bindGatewayToStore(Long storeId, Long deviceId, String deviceMac, String subType, String position);

    /**
     * 网关解绑门店
     *
     * @param bindId 绑定记录ID
     */
    void unbindGatewayFromStore(Long bindId);

    /**
     * 查询门店网关列表
     *
     * @param storeId 门店ID
     * @param subType 网关子类型：WIFI 或 BLE
     * @return 对应子类型的当前有效位置绑定网关列表
     */
    List<GatewayStoreRespVO> getStoreGatewayList(Long storeId, String subType);

}