package com.nexloko.lkl.module.hotel.controller.admin.chatmessage;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.module.hotel.controller.admin.dashboard.vo.DashboardDetailsRespVO;
import com.nexloko.lkl.module.hotel.service.dashboard.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import org.springframework.format.annotation.DateTimeFormat;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/** 统一聊天消息台账：h_chat_record + h_message，非客需服务页面的附属视图。 */
@Tag(name = "管理后台 - 聊天消息管理")
@RestController
@RequestMapping("/hotel/chat-message")
public class ChatMessageManagementController {
    @Resource
    private DashboardService dashboardService;

    @GetMapping("/page")
    @Operation(summary = "按门店分页查询聊天消息与客需沟通记录")
    @PreAuthorize("@ss.hasPermission('hotel:chat-message:query')")
    public CommonResult<DashboardDetailsRespVO> page(
            @RequestParam("storeId") Long storeId,
            @RequestParam(value = "unreadOnly", required = false) Boolean unreadOnly,
            @RequestParam(value = "status", required = false) Integer status,
            @RequestParam(value = "source", required = false) String source,
            @RequestParam(value = "senderType", required = false) Integer senderType,
            @RequestParam(value = "orderCode", required = false) String orderCode,
            @RequestParam(value = "roomNo", required = false) String roomNo,
            @RequestParam(value = "recordId", required = false) Long recordId,
            @RequestParam(value = "beginTime", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
            // endTime 是排他上界，例如查询 10 月 20 日需传 10 月 21 日 00:00:00。
            @RequestParam(value = "endTime", required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") Integer pageSize,
            @RequestParam(value = "keyword", required = false) String keyword) {
        // 兼容旧页面 unreadOnly=1；明确指定 status 时优先按 status 查询。
        Integer effectiveStatus = status != null ? status : (Boolean.TRUE.equals(unreadOnly) ? 0 : null);
        // Service 必须复查当前用户对 storeId 的门店访问权限。
        return success(dashboardService.getChatMessagePage(storeId, pageNo, pageSize, keyword,
                effectiveStatus, source, orderCode, roomNo, recordId, beginTime, endTime, senderType));
    }
}
