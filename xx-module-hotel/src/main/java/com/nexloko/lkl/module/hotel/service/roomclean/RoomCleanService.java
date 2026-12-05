package com.nexloko.lkl.module.hotel.service.roomclean;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.roomclean.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomclean.RoomCleanDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 酒店房间打扫记录 Service 接口
 *
 * @author 耐克斯
 */
public interface RoomCleanService {

    /**
     * 创建酒店房间打扫记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createRoomClean(@Valid RoomCleanSaveReqVO createReqVO);

    /**
     * 更新酒店房间打扫记录
     *
     * @param updateReqVO 更新信息
     */
    void updateRoomClean(@Valid RoomCleanSaveReqVO updateReqVO);

    /**
     * 删除酒店房间打扫记录
     *
     * @param id 编号
     */
    void deleteRoomClean(Long id);

    /**
    * 批量删除酒店房间打扫记录
    *
    * @param ids 编号
    */
    void deleteRoomCleanListByIds(List<Long> ids);

    /**
     * 获得酒店房间打扫记录
     *
     * @param id 编号
     * @return 酒店房间打扫记录
     */
    RoomCleanDO getRoomClean(Long id);

    /**
     * 获得酒店房间打扫记录分页
     *
     * @param pageReqVO 分页查询
     * @return 酒店房间打扫记录分页
     */
    PageResult<RoomCleanDO> getRoomCleanPage(RoomCleanPageReqVO pageReqVO);

}