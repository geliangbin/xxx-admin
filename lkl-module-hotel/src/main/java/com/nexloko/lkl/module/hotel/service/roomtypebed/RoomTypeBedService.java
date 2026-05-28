package com.nexloko.lkl.module.hotel.service.roomtypebed;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.roomtypebed.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtypebed.RoomTypeBedDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 房间类型-床位类型关联 Service 接口
 *
 * @author 耐克斯
 */
public interface RoomTypeBedService {

    /**
     * 创建房间类型-床位类型关联
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createRoomTypeBed(@Valid RoomTypeBedSaveReqVO createReqVO);

    /**
     * 更新房间类型-床位类型关联
     *
     * @param updateReqVO 更新信息
     */
    void updateRoomTypeBed(@Valid RoomTypeBedSaveReqVO updateReqVO);

    /**
     * 删除房间类型-床位类型关联
     *
     * @param id 编号
     */
    void deleteRoomTypeBed(Long id);

    /**
    * 批量删除房间类型-床位类型关联
    *
    * @param ids 编号
    */
    void deleteRoomTypeBedListByIds(List<Long> ids);

    /**
     * 获得房间类型-床位类型关联
     *
     * @param id 编号
     * @return 房间类型-床位类型关联
     */
    RoomTypeBedDO getRoomTypeBed(Long id);



    /**
     * 获得房间类型-床位类型关联列表（非分页）
     *
     * @return 房间类型-床位类型关联列表
     */
    List<RoomTypeBedDO> getRoomTypeBedList();

    /**
     * 获得房间类型-床位类型关联分页
     *
     * @param pageReqVO 分页查询
     * @return 房间类型-床位类型关联分页
     */
    PageResult<RoomTypeBedDO> getRoomTypeBedPage(RoomTypeBedPageReqVO pageReqVO);

}