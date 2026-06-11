package com.nexloko.lkl.module.hotel.controller.admin.chatrecord;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto.GuestMessageDTO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatRecordRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.service.chatrecord.ChatRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.annotation.security.PermitAll;
import javax.servlet.http.HttpServletRequest;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 内部聊天接口。
 *
 * 调用链路：
 * 小程序后端 profileapi 保存客人消息 -> 调用本接口 -> PC 后台推送 WebSocket -> 管理端弹出待处理消息。
 */

@Tag(name = "管理后台 - 客需服务")
@PermitAll
@Validated
@RestController
@RequestMapping("/internal/chat")
public class InternalChatController {

    private static final Logger log = LoggerFactory.getLogger(InternalChatController.class);

    @Resource
    private ChatRecordService chatRecordService;

    /**
     * 接收客人聊天消息。
     *
     * 实际访问地址会被后台框架自动加上 /admin-api 前缀：
     * POST /admin-api/internal/chat/guest/message
     *
     * 兼容两种部署方式：
     * 1. profileapi 和 lkl-admin 共用同一张 h_chat_record 表：
     *    dto.id 有值时，PC 后台不再重复 insert，只根据 id 查询并推送。
     * 2. profileapi 和 lkl-admin 使用不同库：
     *    如果 PC 库查不到 dto.id，则降级为在 PC 库插入一条消息后再推送。
     */
    @PostMapping("/guest/message")
    @Operation(summary = "接收客人聊天消息")
    public CommonResult<Boolean> receiveGuestMessage(@RequestBody GuestMessageDTO dto,
                                                     HttpServletRequest request) {
        try {
            log.info("【内部聊天接口】收到客人消息推送请求，dto={}", dto);

            if (dto == null) {
                return CommonResult.error(400, "请求参数不能为空");
            }
            if (dto.getStoreId() == null || dto.getStoreId() <= 0) {
                return CommonResult.error(400, "门店ID不能为空");
            }
            if (dto.getOrderId() == null || dto.getOrderId() <= 0) {
                return CommonResult.error(400, "订单ID不能为空");
            }
            if (dto.getPhone() == null || dto.getPhone().trim().length() == 0) {
                return CommonResult.error(400, "手机号不能为空");
            }
            if (dto.getText() == null || dto.getText().trim().length() == 0) {
                return CommonResult.error(400, "聊天内容不能为空");
            }

            // 方式一：共库场景，直接推送已存在的消息，避免重复插入。
            if (dto.getId() != null && dto.getId() > 0) {
                try {
                    chatRecordService.getGuestMessage(dto.getId(), dto.getStoreId());
                    log.info("【内部聊天接口】已按原始 chatId 推送客人消息，chatId={}, storeId={}", dto.getId(), dto.getStoreId());
                    return success(true);
                } catch (Exception ex) {
                    log.warn("【内部聊天接口】按原始 chatId 查询失败，准备降级插入PC聊天表，chatId={}, storeId={}",
                            dto.getId(), dto.getStoreId(), ex);
                }
            }

            // 方式二：分库场景，PC 侧落库一份，再推送给管理端。
            ChatRecordDO record = new ChatRecordDO();
            record.setRequestId(dto.getRequestId());
            record.setStoreId(dto.getStoreId());
            record.setOrderId(dto.getOrderId());
            record.setPhone(dto.getPhone());
            record.setText(dto.getText().trim());
            record.setStatus(0);
            record.setMessageType(dto.getMessageType() != null ? dto.getMessageType() : 0);
            record.setType(1); // 1 = 客人发给酒店
            record.setCreateTime(LocalDateTime.now());

            chatRecordService.saveGuestMessage(record, dto.getStoreId());

            log.info("【内部聊天接口】PC侧保存并推送成功，pcChatId={}, originChatId={}, storeId={}, orderId={}, phone={}",
                    record.getId(), dto.getId(), record.getStoreId(), record.getOrderId(), record.getPhone());

            return success(true);
        } catch (Exception e) {
            log.error("【内部聊天接口】接收客人消息失败", e);
            return CommonResult.error(500, "接收客人消息失败");
        }
    }

    @GetMapping("/guest/get")
    @Operation(summary = "获得客人聊天记录")
    @Parameter(name = "id", description = "聊天记录编号", required = true, example = "1024")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "36")
    public CommonResult<ChatRecordRespVO> getGuestMessage(
            @RequestParam("id") @NotNull(message = "编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        ChatRecordDO chatRecord = chatRecordService.getGuestMessageExt(id, storeId);
        if (chatRecord == null) {
            return CommonResult.error(404, "客人聊天记录不存在");
        }
        return success(BeanUtils.toBean(chatRecord, ChatRecordRespVO.class));
    }
}
