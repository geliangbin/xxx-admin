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
            @RequestParam(value = "unreadOnly", defaultValue = "false") Boolean unreadOnly,
            @RequestParam(value = "pageNo", defaultValue = "1") Integer pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") Integer pageSize,
            @RequestParam(value = "keyword", required = false) String keyword) {
        // DashboardService 内再次验证当前用户的门店访问权限，严禁跨店读取。
        return success(dashboardService.getDetails(storeId,
                Boolean.TRUE.equals(unreadOnly) ? "CHAT" : "CHAT_ALL", pageNo, pageSize, keyword));
    }
}
