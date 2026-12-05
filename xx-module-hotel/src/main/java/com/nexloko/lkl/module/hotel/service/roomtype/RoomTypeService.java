package com.nexloko.lkl.module.hotel.service.roomtype;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomtype.vo.RoomTypeSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.roomtype.vo.RoomTypeWithRoomsRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 房型 Service 接口
 *
 * 所有查询、修改、删除都必须携带 storeId，
 * 避免不同门店之间的数据串查、串改、串删。
 */
public interface RoomTypeService {

    /**
     * 创建房型
     *
     * @param createReqVO 创建信息
     * @return 房型编号
     */
    Long createRoomType(@Valid RoomTypeSaveReqVO createReqVO);

    /**
     * 更新房型
     *
     * @param updateReqVO 更新信息，必须包含 id + storeId
     */
    void updateRoomType(@Valid RoomTypeSaveReqVO updateReqVO);

    /**
     * 删除房型
     *
     * @param id 房型编号
     * @param storeId 门店编号
     */
    void deleteRoomType(Long id, Long storeId);

    /**
     * 批量删除房型
     *
     * @param ids 房型编号
     * @param storeId 门店编号
     */
    void deleteRoomTypeListByIds(List<Long> ids, Long storeId);

    /**
     * 获得房型
     *
     * @param id 房型编号
     * @param storeId 门店编号
     * @return 房型
     */
    RoomTypeDO getRoomType(Long id, Long storeId);

    /**
     * 获得房型分页
     *
     * @param pageReqVO 分页查询
     * @return 房型分页
     */
    PageResult<RoomTypeDO> getRoomTypePage(RoomTypePageReqVO pageReqVO);

    /**
     * 根据门店ID查询房型列表
     *
     * @param storeId 门店ID
     * @return 房型列表
     */
    List<RoomTypeDO> getRoomTypeListByStoreId(Long storeId);

    /**
     * 获得当前门店房型列表
     *
     * @param storeId 门店ID
     * @return 房型列表
     */
    List<RoomTypeDO> getRoomTypeList(Long storeId);

    /**
     * 获得房型分页列表（包含房间信息）
     *
     * @param pageReqVO 分页查询
     * @return 房型列表（包含房间信息）
     */
    List<RoomTypeWithRoomsRespVO> getRoomTypePageWithRooms(RoomTypePageReqVO pageReqVO);

}