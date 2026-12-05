package com.nexloko.lkl.module.hotel.service.liveorder;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;

import javax.validation.Valid;
import java.util.List;

/**
 * 入住单 Service 接口
 *
 * @author 耐克斯
 */
public interface LiveOrderService {

    /**
     * 创建入住单
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createLiveOrder(@Valid LiveOrderSaveReqVO createReqVO);



    /**
     * 换房
     *
     * @param reqVO 换房请求
     * @return 新入住单ID
     */
    Long changeRoom(LiveOrderChangeRoomReqVO reqVO);



    /**
     * 更新入住单
     *
     * @param updateReqVO 更新信息
     */
    void updateLiveOrder(@Valid LiveOrderSaveReqVO updateReqVO);

    /**
     * 删除入住单
     *
     * @param id 编号
     */
    void deleteLiveOrder(Long id);

    /**
    * 批量删除入住单
    *
    * @param ids 编号
    */
    void deleteLiveOrderListByIds(List<Long> ids);

    /**
     * 获得入住单
     *
     * @param id 编号
     * @return 入住单
     */
    LiveOrderDO getLiveOrder(Long id);

    /**
     * 获得入住单分页
     *
     * @param pageReqVO 分页查询
     * @return 入住单分页
     */
    PageResult<LiveOrderDO> getLiveOrderPage(LiveOrderPageReqVO pageReqVO);



    /**
     * 获取入住单详情
     *
     * @param id 入住单ID
     * @param storeId 门店ID
     * @return 入住单详情
     */
    LiveOrderDetailVO getDetailInfo(Long id, Long storeId);


    /**
     * 根据入住单ID + 门店ID 查询房间详情、写卡记录、日志记录
     *
     * @param liveOrderId 入住单ID
     * @param storeId 当前门店ID
     * @return 房间详情
     */
    RoomDetailRespVO getRoomDetailByLiveOrderId(Long liveOrderId, Long storeId);

    /**
     * 根据入住单 ID 分页查询房间门锁日志。
     *
     * @param liveOrderId 入住单 ID
     * @param reqVO 查询条件
     * @return 门锁日志分页
     */
    PageResult<RoomLockLogPageRespVO> getRoomLockLogPage(Long liveOrderId, RoomLockLogPageReqVO reqVO);


    /**
     * 根据门锁mac查询房间门锁日志。
     *
     * @param reqVO 查询条件
     * @return 门锁日志分页
     */
    PageResult<RoomLockLogPageRespVO> getRoomLockLogPage(RoomLockLogPageReqVO reqVO);


    /**
     * 退房
     *
     * @param orderId 入住单ID
     */
    void checkOut(Long orderId, Long storeId);

    /**
     * 定时任务自动退房。
     *
     * <p>与人工退房使用相同业务流程，但记录为 AUTO_CHECK_OUT，不能再混成普通 CHECKOUT。</p>
     */
    void autoCheckOut(Long orderId, Long storeId);



    /**
     * 新增入住人
     */
    Long addGuest(LiveOrderGuestAddReqVO reqVO);

    /** Legacy public QR-only entry: caller must first verify the WeChat phone code.
     *  This boundary still needs a signed invitation capability; do not use for B/admin APIs. */
    Long addGuestFromQrcode(LiveOrderGuestAddReqVO reqVO);

    /**
     * 查询入住单下的入住人列表
     */
    List<LiveOrderGuestRespVO> getGuestList(Long orderId);



    /**
     * 续住
     */
    void continueStay(LiveOrderContinueStayReqVO reqVO);



    /**
     * 客人离店
     *
     * @param guestId 客人ID
     */
    void checkOutGuest(Long guestId, Long storeId);



    /**
     * 生成入住单二维码-b端小程序
     *
     * @param reqVO 二维码请求参数
     * @return 二维码响应
     */
    LiveOrderQrcodeRespVO addGuestQrcode(LiveOrderQrcodeReqVO reqVO);
}