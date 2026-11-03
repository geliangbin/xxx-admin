package com.nexloko.lkl.module.hotel.controller.app.liveorder;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.liveorder.vo.*;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomCheckInReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.RoomExtensionApproveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.roomextension.vo.RoomExtensionRejectReqVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeReqVO;
import com.nexloko.lkl.module.hotel.controller.app.liveorder.vo.LiveOrderQrcodeRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.service.liveorder.LiveOrderService;
import com.nexloko.lkl.module.hotel.service.room.RoomService;
import com.nexloko.lkl.module.hotel.service.roomextension.RoomExtensionService;
import com.nexloko.lkl.module.system.api.social.SocialClientApi;
import com.nexloko.lkl.module.system.api.social.dto.SocialWxPhoneNumberInfoRespDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业端 - 订单管理")
@RestController
@RequestMapping("/hotel/live/order")
@Validated
@Slf4j
public class AppLiveOrderController {

    @Resource
    private LiveOrderService liveOrderService;

    @Resource
    private RoomService roomService;

    @Resource
    private RoomExtensionService roomExtensionService;

    @Resource
    private SocialClientApi socialClientApi;


    @PutMapping("/change-room")
    @Operation(summary = "换房")
    public CommonResult<Long> changeRoom(@Valid @RequestBody LiveOrderChangeRoomReqVO reqVO) {
        return success(liveOrderService.changeRoom(reqVO));
    }

    @PutMapping("/checkout/guest/{guestId}")
    @Operation(summary = "客人离店")
    @Parameter(name = "guestId", description = "客人ID", required = true, example = "1")
    public CommonResult<Boolean> checkOutGuest(@PathVariable("guestId") Long guestId,
                                               @RequestParam("storeId") Long storeId) {
        liveOrderService.checkOutGuest(guestId, storeId);
        return success(true);
    }

    @PostMapping("/checkin")
    @Operation(summary = "办理入住")
    public CommonResult<Long> checkInRoom(@Valid @RequestBody RoomCheckInReqVO reqVO) {
        log.info("[checkInRoom][开始办理入住，storeId={}, roomId={}, name={}, phone={}, liveInAt={}, liveOutAt={}]",
                reqVO.getStoreId(),
                reqVO.getRoomId(),
                reqVO.getName(),
                maskPhone(reqVO.getPhone()),
                reqVO.getLiveInAt(),
                reqVO.getLiveOutAt());

        try {
            Long liveOrderId = roomService.checkInRoom(reqVO);

            log.info("[checkInRoom][办理入住成功，storeId={}, roomId={}, liveOrderId={}]",
                    reqVO.getStoreId(),
                    reqVO.getRoomId(),
                    liveOrderId);

            return success(liveOrderId);
        } catch (Exception e) {
            log.error("[checkInRoom][办理入住失败，storeId={}, roomId={}, name={}, phone={}, liveInAt={}, liveOutAt={}]",
                    reqVO.getStoreId(),
                    reqVO.getRoomId(),
                    reqVO.getName(),
                    maskPhone(reqVO.getPhone()),
                    reqVO.getLiveInAt(),
                    reqVO.getLiveOutAt(),
                    e);
            throw e;
        }
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }


    @PostMapping("/add/guest")
    @Operation(summary = "新增入住人")
    public CommonResult<Long> addGuest(@Valid @RequestBody LiveOrderGuestAddReqVO reqVO) {
        return success(liveOrderService.addGuest(reqVO));
    }

    @PostMapping("/add/guest/qrcode")
    @Operation(summary = "扫码新增入住人")
    @PermitAll
    public CommonResult<Long> addGuestQrcode(@Valid @RequestBody LiveOrderGuestAddReqVO reqVO) {
        String phoneCode = reqVO.getPhoneCode();
        if (StrUtil.isBlank(phoneCode)) {
            throw exception(LIVE_ORDER_GUEST_PHONE_REQUIRED);
        }

        SocialWxPhoneNumberInfoRespDTO phoneInfo = socialClientApi.getWxMaPhoneNumberInfo(2, phoneCode);
        if (phoneInfo == null || StrUtil.isBlank(phoneInfo.getPhoneNumber())) {
            throw exception(LIVE_ORDER_SCAN_ADD_GUEST_FAILED, "获取手机号失败");
        }

        String phone = phoneInfo.getPhoneNumber();
        String name = phone.substring(phone.length() - 4);

        reqVO.setPhone(phone);
        reqVO.setName(name);
        // A public scan adds a co-guest; the caller cannot promote their own primary flag.
        reqVO.setIsMain(0);

        log.info("[addGuestQrcode][扫码添加同住人，storeId={}, orderId={}, phone={}, name={}]",
                reqVO.getStoreId(),
                reqVO.getOrderId(),
                maskPhone(phone),
                name);

        return success(liveOrderService.addGuestFromQrcode(reqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新入住单")
    public CommonResult<Boolean> updateLiveOrder(@Valid @RequestBody LiveOrderSaveReqVO updateReqVO) {
        liveOrderService.updateLiveOrder(updateReqVO);
        return success(true);
    }


    @GetMapping("/get")
    @Operation(summary = "获得入住单")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    public CommonResult<LiveOrderRespVO> getLiveOrder(@RequestParam("id") Long id) {
        LiveOrderDO liveOrder = liveOrderService.getLiveOrder(id);
        return success(BeanUtils.toBean(liveOrder, LiveOrderRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得入住单分页")
    public CommonResult<PageResult<LiveOrderRespVO>> getLiveOrderPage(@Valid LiveOrderPageReqVO pageReqVO) {
        PageResult<LiveOrderDO> pageResult = liveOrderService.getLiveOrderPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, LiveOrderRespVO.class));
    }


    @GetMapping("/detail/{id}")
    @Operation(summary = "获取入住单详细信息")
    public CommonResult<LiveOrderDetailVO> getDetailInfo(@PathVariable("id") Long id,
                                                         @RequestParam("storeId") Long storeId) {
        LiveOrderDetailVO detailVO = liveOrderService.getDetailInfo(id, storeId);
        return success(detailVO);
    }

    /**
     * 续住
     * /relay
     */
    @PutMapping("/continue")
    @Operation(summary = "续住")
    public CommonResult<Boolean> continueStay(@Valid @RequestBody LiveOrderContinueStayReqVO reqVO) {
        liveOrderService.continueStay(reqVO);
        return success(Boolean.TRUE);
    }

    /**
     * 根据入住单ID执行退房
     *
     * @param orderId 入住单ID
     * @param storeId 当前门店ID
     * @return 退房结果
     */
    @PutMapping("/checkout/{orderId}")
    @Operation(summary = "根据入住单ID执行退房")
    @Parameters({
            @Parameter(name = "orderId", description = "入住单ID", required = true),
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
    public CommonResult<String> checkOut(@PathVariable("orderId") Long orderId,
                                         @RequestParam("storeId") Long storeId) {
        liveOrderService.checkOut(orderId, storeId);
        return success("退房成功");
    }

    /**
     * 根据入住单ID分页查询房间门锁日志
     *
     * @param id 入住单ID
     * @param reqVO 查询条件
     * @return 门锁日志分页
     */
    @GetMapping("/locklog/page/{id}")
    @Operation(summary = "根据入住单ID分页查询房间门锁日志")
    @Parameters({
            @Parameter(name = "id", description = "入住单ID", required = true),
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
    public CommonResult<PageResult<RoomLockLogPageRespVO>> getRoomLockLogPage(@PathVariable("id") Long id,
                                                                              @Valid RoomLockLogPageReqVO reqVO) {
        return success(liveOrderService.getRoomLockLogPage(id, reqVO));
    }

    /**
     * 根据mac查询房间门锁日志
     *
     * @param reqVO 查询条件
     * @return 门锁日志分页
     */
    @GetMapping("/locklog/page")
    @Operation(summary = "根据入mac分页查询房间门锁日志")
    @Parameters({
            @Parameter(name = "storeId", description = "当前门店ID", required = true)
    })
    public CommonResult<PageResult<RoomLockLogPageRespVO>> getRoomLockLogPage(@Valid RoomLockLogPageReqVO reqVO) {
        return success(liveOrderService.getRoomLockLogPage(reqVO));
    }

    @PostMapping("/addGuestQrcode")
    @Operation(summary = "生成入住单二维码用于添加同住人")
    public CommonResult<LiveOrderQrcodeRespVO> addGuestQrcode(@Valid @RequestBody LiveOrderQrcodeReqVO reqVO) {
        return success(liveOrderService.addGuestQrcode(reqVO));
    }

    /**
     * 完结续房申请
     *
     * 同时更改：
     * 1. 续房申请表状态
     * 2. 聊天消息表状态
     *
     * @param approveReqVO 完结续房申请参数
     * @return 操作结果
     */
    @PostMapping("/approve")
    @Operation(summary = "完结续房申请")
//    @PreAuthorize("@ss.hasPermission('hotel:room-extension:approve')")
    public CommonResult<Boolean> approveRoomExtension(@Valid @RequestBody RoomExtensionApproveReqVO approveReqVO) {
        roomExtensionService.approve(
                approveReqVO.getRequestId(),
                approveReqVO.getChatId(),
                approveReqVO.getStoreId()
        );
        return success(true);
    }


    /**
     * 拒绝续房申请
     *
     * @param rejectReqVO 拒绝续房申请参数
     * @return 是否成功
     */
    @PostMapping("/reject")
    @Operation(summary = "拒绝续房申请")
//    @PreAuthorize("@ss.hasPermission('hotel:room-extension:reject')")
    public CommonResult<Boolean> rejectRoomExtension(@Valid @RequestBody RoomExtensionRejectReqVO rejectReqVO) {
        roomExtensionService.rejectRequest(
                rejectReqVO.getRequestId(),
                rejectReqVO.getChatId(),
                rejectReqVO.getStoreId(),
                rejectReqVO.getReason()
        );
        return success(true);
    }
}