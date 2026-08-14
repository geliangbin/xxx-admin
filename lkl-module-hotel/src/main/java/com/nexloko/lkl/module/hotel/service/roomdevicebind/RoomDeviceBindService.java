package com.nexloko.lkl.module.hotel.service.roomdevicebind;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.*;
import com.nexloko.lkl.module.hotel.controller.app.device.vo.AppLockDetailRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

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
     * @param roomId 房间ID
     * @return 门锁详情，包含设备信息
     */
    AppLockDetailRespVO getLockDetail(Long storeId, Long roomId);

    /**
     * 根据门店ID和房间ID获取主门锁详情
     *
     * @param storeId 门店ID
     * @param roomId 房间ID
     * @return 门锁详情，包含设备信息
     */
    AppLockDetailRespVO getDeviceDetail(Long storeId, Long roomId);

}