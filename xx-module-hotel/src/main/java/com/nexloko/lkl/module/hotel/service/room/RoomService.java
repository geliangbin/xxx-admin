package com.nexloko.lkl.module.hotel.service.room;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 房间 Service 接口
 *
 * @author jack
 */
public interface RoomService {


    String messageCode(Long id);

    /**
     * 创建房间
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createRoom(@Valid RoomSaveReqVO createReqVO);




    RoomBatchAddRespVO batchAddRoom(RoomBatchSaveReqVO batchReqVO);

    /**
     * 更新房间
     *
     * @param updateReqVO 更新信息
     */
    void updateRoom(@Valid RoomSaveReqVO updateReqVO);

    /**
     * 删除房间
     *
     * @param id 编号
     */
    /**
     * 删除房间
     *
     * @param id 房间 ID
     * @param storeId 门店 ID
     */
    void deleteRoom(Long id, Long storeId);

    /**
     * 批量删除房间
     *
     * @param ids 房间 ID 集合
     * @param storeId 门店 ID
     */
    void deleteRoomListByIds(List<Long> ids, Long storeId);

    /**
     * 获得房间详情
     *
     * @param id      房间 ID
     * @param storeId 门店 ID
     * @return 房间信息
     */
    RoomDO getRoom(Long id, Long storeId);

    /**
     * 获得房间分页
     *
     * @param pageReqVO 分页查询
     * @return 房间分页
     */
    PageResult<RoomDO> getRoomPage(RoomPageReqVO pageReqVO);


    String importRoomList(List<RoomImportExcelVO> list, Long storeId, Boolean updateSupport);

    /**
     * 根据门锁ID查询房间
     *
     * @param deviceId 门锁ID
     * @return 房间信息
     */
    RoomDO getRoomByDeviceId(String deviceId);


    /**
     * 办理入住
     *
     * @param reqVO 入住请求
     * @return 入住单ID
     */
    Long checkInRoom(RoomCheckInReqVO reqVO);



    /**
     * 根据门店ID获取房间列表
     *
     * @param storeId 门店ID
     * @return 房间列表
     */
    List<RoomDO> getRoomListByStoreId(Long storeId);


    /**
     * 根据门店ID获取房态列表
     *
     * @param storeId 门店ID
     * @return 房态列表
     */
    List<RoomStatusRespVO> getRoomStatusListByStoreId(Long storeId);

    /**
     * 分页查询房态列表
     *
     * @param pageReqVO 房态分页查询参数
     * @return 房态分页结果
     */
    PageResult<RoomStatusRespVO> getRoomStatusPage(RoomStatusPageReqVO pageReqVO);

    /**
     * 查询 B 端小程序换房时可选择的目标房间列表。
     * @param storeId 门店 ID
     * @param oldRoomId 当前原房间 ID，可为空
     * @param oldOrderId 当前原入住单 ID，可为空；oldRoomId 为空时会尝试从订单解析原房间
     * @return 可换房目标房间列表
     */
    List<RoomStatusRespVO> getChangeRoomTargetList(Long storeId, Long oldRoomId, Long oldOrderId);



    /**
     * 根据设备ID全局查询绑定房间信息
     *
     * 注意：
     * 这里不能根据当前门店过滤。
     *
     * @param deviceId 设备ID
     * @return 绑定信息；未绑定返回 null
     */
    RoomDeviceBindInfoRespVO getDeviceBindInfoByDeviceId(String deviceId);

    /**
     * 房间绑定设备
     *
     * @param reqVO 绑定请求
     */
    void bindDevice(RoomBindDeviceReqVO reqVO);

    /**
     * 房间绑定设备
     *
     * @param reqVO 绑定请求
     */
    void bindDeviceNew(RoomBindDeviceReqVO reqVO);

    /**
     * 房间解绑设备
     *
     * @param reqVO 解绑请求
     */
    void unbindDevice(RoomUnbindDeviceReqVO reqVO);

    /**
     * 房间解绑设备新
     *
     * @param reqVO 解绑请求
     */
    void unbindDeviceNew(RoomUnbindDeviceReqVO reqVO);

    /**
     * 房间换绑设备（先解绑当前房间该角色位置的现有设备，再绑定目标设备）
     *
     * @param reqVO 绑定请求
     */
    void rebindDeviceNew(RoomBindDeviceReqVO reqVO);



    /**
     * 查询全局已绑定设备列表
     *
     * @return 已绑定设备列表
     */
    List<RoomDeviceBindInfoRespVO> getGlobalBoundDeviceList();


    /**
     * 房间清洁
     * @param reqVO
     */
    void cleaned(RoomCleanedReqVO reqVO);

    /**
     * 获得房态统计
     *
     * @param storeId 门店ID
     * @param period 统计周期：today/yesterday/last7days/last30days/thisMonth/lastMonth
     * @return 房态统计数据
     */
    RoomStatusStatsRespVO getRoomStatusStats(Long storeId, String period);

    /**
     * 按设备类型统计房间绑定情况
     *
     * 返回 5 种设备类型（门锁 / 取电开关 / 网关 / 蓝牙485模块 / 干接点模块）各自的
     * 已绑定房间列表、未绑定房间列表及计数，均限定当前门店。
     *
     * @param storeId 门店 ID
     * @return 各设备类型绑定统计
     */
    List<DeviceBindStatRespVO> getDeviceBindStat(Long storeId);

    List<RoomRespVO> getBoundLockTargets(Long storeId, Collection<Long> roomIds);

}