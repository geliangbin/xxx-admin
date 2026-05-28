package com.nexloko.lkl.module.hotel.service.orderguest;

import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.orderguest.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.orderguest.OrderGuestDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 入住单-客人关联 Service 接口
 *
 * @author 耐克斯
 */
public interface OrderGuestService {

    /**
     * 创建入住单-客人关联
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createOrderGuest(@Valid OrderGuestSaveReqVO createReqVO);

    /**
     * 更新入住单-客人关联
     *
     * @param updateReqVO 更新信息
     */
    void updateOrderGuest(@Valid OrderGuestSaveReqVO updateReqVO);

    /**
     * 删除入住单-客人关联
     *
     * @param id 编号
     */
    void deleteOrderGuest(Long id);

    /**
    * 批量删除入住单-客人关联
    *
    * @param ids 编号
    */
    void deleteOrderGuestListByIds(List<Long> ids);

    /**
     * 获得入住单-客人关联
     *
     * @param id 编号
     * @return 入住单-客人关联
     */
    OrderGuestDO getOrderGuest(Long id);

    /**
     * 获得入住单-客人关联分页
     *
     * @param pageReqVO 分页查询
     * @return 入住单-客人关联分页
     */
    PageResult<OrderGuestDO> getOrderGuestPage(OrderGuestPageReqVO pageReqVO);

}