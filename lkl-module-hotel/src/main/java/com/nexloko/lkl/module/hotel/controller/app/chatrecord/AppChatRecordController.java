package com.nexloko.lkl.module.hotel.controller.app.chatrecord;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;
import com.nexloko.lkl.module.hotel.controller.app.chatrecord.dto.WorkOrderRoomLocationRespDTO;
import com.nexloko.lkl.module.hotel.controller.app.chatrecord.dto.WorkOrderSessionRespDTO;
import com.nexloko.lkl.module.hotel.controller.app.chatrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.service.app.chatrecord.AppChatRecordService;
import com.nexloko.lkl.module.hotel.service.app.chatrecord.AppWorkOrderRoomLocationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.util.List;

import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.EXPORT;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "企业小程序 - 送物聊天记录")
@RestController
@RequestMapping("/hotel/chat-record")
@Validated
public class AppChatRecordController {

    @Resource
    private AppChatRecordService chatRecordService;



    @Resource
    private AppWorkOrderRoomLocationService workOrderRoomLocationService;

    // ========================= 基础 CRUD =========================

    @PostMapping("/create")
    @Operation(summary = "创建送物聊天记录")
    public CommonResult<Long> createChatRecord(@Valid @RequestBody ChatRecordSaveReqVO createReqVO) {
        // storeId 已经在 ChatRecordSaveReqVO 中
        return success(chatRecordService.createChatRecord(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新送物聊天记录")
    public CommonResult<Boolean> updateChatRecord(@RequestBody ChatRecordSaveReqVO updateReqVO) {
        // storeId 已经在 ChatRecordSaveReqVO 中
        chatRecordService.updateChatRecord(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除送物聊天记录")
    @Parameter(name = "id", description = "编号", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
   // @PreAuthorize("@ss.hasPermission('hotel:chat-record:delete')")
    public CommonResult<Boolean> deleteChatRecord(
            @RequestParam("id") @NotNull(message = "编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        chatRecordService.deleteChatRecord(id, storeId);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Operation(summary = "批量删除送物聊天记录")
    @Parameter(name = "ids", description = "编号列表", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:delete')")
    public CommonResult<Boolean> deleteChatRecordList(
            @RequestParam("ids") @NotEmpty(message = "编号列表不能为空") List<Long> ids,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        chatRecordService.deleteChatRecordListByIds(ids, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得送物聊天记录")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<ChatRecordRespVO> getChatRecord(
            @RequestParam("id") @NotNull(message = "编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        ChatRecordDO chatRecord = chatRecordService.getChatRecord(id, storeId);
        return success(BeanUtils.toBean(chatRecord, ChatRecordRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得送物聊天记录分页")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<PageResult<ChatRecordRespVO>> getChatRecordPage(ChatRecordPageReqVO pageReqVO) {
        // storeId 已经在 ChatRecordPageReqVO 中
        PageResult<ChatRecordDO> pageResult = chatRecordService.getChatRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, ChatRecordRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出送物聊天记录 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:chat-record:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportChatRecordExcel(@Valid ChatRecordPageReqVO pageReqVO,
                                      HttpServletResponse response) throws IOException {
        // storeId 已经在 ChatRecordPageReqVO 中
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);

        List<ChatRecordDO> list = chatRecordService.getChatRecordPage(pageReqVO).getList();

        ExcelUtils.write(response, "送物聊天记录.xls", "数据",
                ChatRecordRespVO.class, BeanUtils.toBean(list, ChatRecordRespVO.class));
    }

    // ========================= 聊天业务接口 =========================

    @GetMapping({"/unread-count", "/unreadCount"})
    @Operation(summary = "获取未读消息数量")
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<Integer> getUnreadCount(
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        return success(chatRecordService.getUnreadCount(storeId));
    }

    @GetMapping({"/total-unread-count", "/totalUnreadCount"})
    @Operation(summary = "获取客流未读数+工单未读数")
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    public CommonResult<UnreadCountRespVO> getTotalUnreadCount(
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        return success(chatRecordService.getUnreadCountTotal(storeId));
    }

//    @PostMapping("/pending")
//    @Operation(summary = "获取待处理消息列表")
//    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
//    public CommonResult<List<ChatRecordChatRespVO>> getPendingRequests(@Valid @RequestBody ChatPendingReqVO reqVO) {
//        // storeId 已经在 ChatPendingReqVO 中
//        return success(chatRecordService.getPendingRequests(reqVO));
//    }

    /**
     * 单条消息标记为已读
     *
     * 说明：
     * 1. id 是消息 ID
     * 2. storeId 是当前门店 ID
     * 3. 更新时必须同时根据 id + storeId 更新，防止跨门店误更新
     */
    @RequestMapping(value = {"/mark-read", "/markRead"}, method = {RequestMethod.PUT, RequestMethod.GET})
    @Operation(summary = "单条消息标记已读")
    @Parameter(name = "id", description = "消息编号", required = true)
    @Parameter(name = "storeId", description = "门店 ID", required = true)
    public CommonResult<Boolean> markMessageAsRead(
            @RequestParam("id") @NotNull(message = "消息编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        chatRecordService.markMessageAsRead(id, storeId);
        return success(true);
    }

    

    @PostMapping({"/stat-by-phone", "/statbyphone"})
    @Operation(summary = "按手机号统计会话与未读数")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<List<AppChatPhoneStatRespVO>> statChatByPhoneWithUnread(@Valid @RequestBody AppChatSessionReqVO reqVO) {
        // storeId 已经在 ChatSessionReqVO 中
        return success(chatRecordService.statChatByPhoneWithUnread(reqVO));
    }

    @GetMapping("/sessions")
    @Operation(summary = "获取会话列表（按手机号聚合，支持分页）")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<PageResult<AppChatPhoneStatRespVO>> getSessions(@Valid AppChatSessionReqVO reqVO) {
        return success(chatRecordService.getSessionsPage(reqVO));
    }

    @GetMapping("/messages")
    @Operation(summary = "获取聊天记录（分页）")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<PageResult<ChatRecordChatRespVO>> getMessages(@Valid ChatMessagePageReqVO reqVO) {
        // storeId 已经在 ChatMessagePageReqVO 中
        return success(chatRecordService.getChatMessagesPage(reqVO));
    }

    @PostMapping("/send")
    @Operation(summary = "前台发送消息")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:update')")
    public CommonResult<Long> sendMessage(@Valid @RequestBody ChatSendReqVO reqVO) {
        // storeId 已经在 ChatSendReqVO 中
        return success(chatRecordService.sendStaffMessage(reqVO));
    }

    @PostMapping("/read")
    @Operation(summary = "按条件批量标记已读")
    //@PreAuthorize("@ss.hasPermission('hotel:chat-record:update')")
    public CommonResult<Integer> markAsRead(@Valid @RequestBody ChatMarkReadReqVO reqVO) {
        // storeId 已经在 ChatMarkReadReqVO 中
        return success(chatRecordService.markMessagesAsRead(reqVO));
    }

    /**
     * 获取待处理消息列表
     *
     * 说明：
     * 1. 查询未处理消息时，前端传 status = 0
     * 2. 查询某个门店的消息时，必须传 storeId
     * 3. 支持按照手机号、订单号、房间号、消息类型、时间范围过滤
     */
    @PostMapping("/pending")
    @Operation(summary = "获取待处理消息列表")
    // @PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<List<ChatRecordChatRespVO>> getPendingRequests(
            @Valid @RequestBody ChatPendingReqVO reqVO
    ) {
        return success(chatRecordService.getPendingRequests(reqVO));
    }


    /**
     * 查询工单会话列表，直接返回楼栋、楼层、房间。
     *
     * 前端左侧手机号列表建议调用这个接口。
     *
     * 示例：
     * GET /hotel/chat-record/work-order-sessions?storeId=1
     * GET /hotel/chat-record/work-order-sessions?storeId=1&keyword=186
     */
    @GetMapping("/work-order-sessions")
    @Operation(summary = "查询工单会话列表，携带楼栋楼层房间")
    public CommonResult<List<WorkOrderSessionRespDTO>> getWorkOrderSessionList(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "keyword", required = false) String keyword
    ) {
        return success(workOrderRoomLocationService.getWorkOrderSessionList(storeId, keyword));
    }

    /**
     * 根据手机号查询该客人的所有工单房间位置。
     *
     * 示例：
     * GET /hotel/chat-record/work-order-room-location?storeId=1&phone=18679232128
     */
    @GetMapping("/work-order-room-location")
    @Operation(summary = "根据手机号查询工单对应的楼栋楼层房间")
    public CommonResult<List<WorkOrderRoomLocationRespDTO>> getWorkOrderRoomLocationByPhone(
            @RequestParam("storeId") Long storeId,
            @RequestParam("phone") String phone
    ) {
        return success(workOrderRoomLocationService.getRoomLocationByPhone(storeId, phone));
    }

    /**
     * 根据聊天记录ID查询工单房间位置。
     *
     * 示例：
     * GET /hotel/chat-record/work-order-room-location/100
     */
    @GetMapping("/work-order-room-location/{chatId}")
    @Operation(summary = "根据聊天记录ID查询工单对应的楼栋楼层房间")
    public CommonResult<WorkOrderRoomLocationRespDTO> getWorkOrderRoomLocationByChatId(
            @PathVariable("chatId") Long chatId
    ) {
        return success(workOrderRoomLocationService.getRoomLocationByChatId(chatId));
    }


}