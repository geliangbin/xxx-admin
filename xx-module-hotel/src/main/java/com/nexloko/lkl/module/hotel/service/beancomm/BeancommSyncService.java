package com.nexloko.lkl.module.hotel.service.beancomm;

import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.*;

import java.util.List;

/**
 * 翼数开放平台数据同步服务。
 *
 * 同步边界：
 * 1. 我方 h_store / h_room / h_room_device_bind 仍然是主数据；
 * 2. RCU网关提供 hotel_id、room_uuid、device_list 等外部控制映射；
 * 3. 同步失败不能删除我方数据，只更新匹配状态和错误信息。
 */
public interface BeancommSyncService {

    /** 查询翼数酒店列表，用于门店绑定下拉框 */
    List<BeancommHotelSimpleRespVO> listRemoteHotels();

    /** 查询当前门店的翼数绑定状态 */
    BeancommStoreBindingRespVO getStoreBinding(Long storeId);

    /** 查询当前门店下我方房间列表，用于人工绑定 */
    List<BeancommLocalRoomSimpleRespVO> listLocalRooms(Long storeId);

    /** 绑定我方门店与翼数酒店 */
    Boolean bindHotel(BeancommHotelBindReqVO reqVO);

    /** 修改/保存翼数酒店绑定，并立即执行房间与设备全量同步 */
    BeancommRebindSyncResultVO rebindHotelAndSync(BeancommHotelBindReqVO reqVO);

    /** 同步翼数房间映射到我方房间 */
    BeancommRoomSyncResultVO syncRooms(BeancommRoomSyncReqVO reqVO);

    /** 手工绑定单个房间 */
    Boolean bindRoom(BeancommRoomManualBindReqVO reqVO);

    /** 同步房间下的全部翼数设备 */
    BeancommDeviceSyncResultVO syncRoomDevices(BeancommRoomSyncReqVO reqVO);

    /** 兼容旧入口：同步全部翼数设备。实际会同步全部带有效 MAC 的翼数设备。 */
    BeancommDeviceSyncResultVO syncPlugCardDevices(BeancommRoomSyncReqVO reqVO);

    /** 查询我方房间已同步的翼数设备 */
    List<BeancommRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId, Boolean refreshStatus);
}
