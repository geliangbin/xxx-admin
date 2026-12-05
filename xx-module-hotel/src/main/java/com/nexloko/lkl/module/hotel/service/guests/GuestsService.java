package com.nexloko.lkl.module.hotel.service.guests;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.guests.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 入住人（客人） Service 接口
 *
 * @author 耐克斯
 */
public interface GuestsService {

    /**
     * 创建入住人（客人）
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createGuests(@Valid GuestsSaveReqVO createReqVO);

    /**
     * 更新入住人（客人）
     *
     * @param updateReqVO 更新信息
     */
    void updateGuests(@Valid GuestsSaveReqVO updateReqVO);

    /**
     * 删除入住人（客人）
     *
     * @param id 编号
     */
    void deleteGuests(Long id);

    /**
    * 批量删除入住人（客人）
    *
    * @param ids 编号
    */
    void deleteGuestsListByIds(List<Long> ids);

    /**
     * 获得入住人（客人）
     *
     * @param id 编号
     * @return 入住人（客人）
     */
    GuestsDO getGuests(Long id);

    /**
     * 获得入住人（客人）分页
     *
     * @param pageReqVO 分页查询
     * @return 入住人（客人）分页
     */
    PageResult<GuestsDO> getGuestsPage(GuestsPageReqVO pageReqVO);

}