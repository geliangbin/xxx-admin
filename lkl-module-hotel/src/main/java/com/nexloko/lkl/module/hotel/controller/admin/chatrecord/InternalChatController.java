package com.nexloko.lkl.module.hotel.controller.admin.chatrecord;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto.GuestMessageDTO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.vo.ChatRecordRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.service.chatrecord.ChatRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

/**
 * 内部聊天接口
 *
 * 说明：
 * 1. 这个接口主要给小程序后端调用
 * 2. 小程序端保存聊天记录后，可以通过 chatId + storeId 通知 PC 后台
 * 3. PC 后台根据 chatId + storeId 获取聊天记录，并推送给前台页面
 */
@Validated
@RestController
@RequestMapping("/internal/chat")
public class InternalChatController {

    private static final Logger log = LoggerFactory.getLogger(InternalChatController.class);

    @Resource
    private ChatRecordService chatRecordService;

    /**
     * 【内部接口】供小程序后端调用，推送客人消息到酒店前台
     *
     * 请求地址：
     * POST /internal/chat/guest/message
     */
    @PostMapping("/guest/message")
    @Operation(summary = "接收客人聊天消息")
    public CommonResult<Boolean> receiveGuestMessage(@RequestBody GuestMessageDTO dto,
                                                     HttpServletRequest request) {
        try {
            log.info("【内部聊天接口】收到客人消息推送请求，dto={}", dto);

            if (dto == null) {
                log.warn("【内部聊天接口】请求参数为空");
                return CommonResult.error(400, "请求参数不能为空");
            }

            if (dto.getStoreId() == null || dto.getStoreId() <= 0) {
                log.warn("【内部聊天接口】门店ID为空，dto={}", dto);
                return CommonResult.error(400, "门店ID不能为空");
            }

            if (dto.getOrderId() == null || dto.getOrderId() <= 0) {
                log.warn("【内部聊天接口】订单ID为空，dto={}", dto);
                return CommonResult.error(400, "订单ID不能为空");
            }

            if (dto.getPhone() == null || dto.getPhone().trim().length() == 0) {
                log.warn("【内部聊天接口】手机号为空，dto={}", dto);
                return CommonResult.error(400, "手机号不能为空");
            }

            if (dto.getText() == null || dto.getText().trim().length() == 0) {
                log.warn("【内部聊天接口】聊天内容为空，dto={}", dto);
                return CommonResult.error(400, "聊天内容不能为空");
            }

            /*
             * 如果后续需要内部接口鉴权，可以打开下面逻辑。
             *
             * String token = request.getHeader("X-Internal-Token");
             * if (!"your-secret-token".equals(token)) {
             *     log.warn("【内部聊天接口】内部接口Token错误，token={}", token);
             *     return CommonResult.error(403, "无权访问内部接口");
             * }
             */

            ChatRecordDO record = new ChatRecordDO();

            record.setRequestId(dto.getRequestId());
            record.setStoreId(dto.getStoreId());
            record.setOrderId(dto.getOrderId());
            record.setPhone(dto.getPhone());
            record.setText(dto.getText().trim());
            record.setStatus(0);
            record.setMessageType(dto.getMessageType());

            /*
             * type = 1 表示客人消息
             */
            record.setType(1);
            record.setCreateTime(LocalDateTime.now());

            log.info("【内部聊天接口】准备保存客人消息，storeId={}, orderId={}, phone={}, text={}",
                    dto.getStoreId(), dto.getOrderId(), dto.getPhone(), dto.getText());

            chatRecordService.saveGuestMessage(record);

            log.info("【内部聊天接口】客人消息保存成功，chatId={}, storeId={}, orderId={}, phone={}",
                    record.getId(), record.getStoreId(), record.getOrderId(), record.getPhone());

            return success(true);

        } catch (Exception e) {
            log.error("【内部聊天接口】接收客人消息失败", e);
            return CommonResult.error(500, "接收客人消息失败");
        }
    }

    /**
     * 【内部接口】根据聊天记录ID和门店ID获取客人聊天记录
     *
     * 请求地址：
     * GET /internal/chat/guest/get?id=xxx&storeId=xxx
     */
    @GetMapping("/guest/get")
    @Operation(summary = "获得客人聊天记录")
    @Parameter(name = "id", description = "聊天记录编号", required = true, example = "1024")
    @Parameter(name = "storeId", description = "门店 ID", required = true, example = "36")
    // @PreAuthorize("@ss.hasPermission('hotel:chat-record:query')")
    public CommonResult<ChatRecordRespVO> getGuestMessage(
            @RequestParam("id") @NotNull(message = "编号不能为空") Long id,
            @RequestParam("storeId") @NotNull(message = "门店ID不能为空") Long storeId) {

        log.info("【内部聊天接口】获取客人聊天记录，id={}, storeId={}", id, storeId);

        ChatRecordDO chatRecord = chatRecordService.getGuestMessageExt(id, storeId);

        if (chatRecord == null) {
            log.warn("【内部聊天接口】客人聊天记录不存在，id={}, storeId={}", id, storeId);
            return CommonResult.error(404, "客人聊天记录不存在");
        }

        log.info("【内部聊天接口】获取客人聊天记录成功，id={}, storeId={}, orderId={}, phone={}",
                chatRecord.getId(), chatRecord.getStoreId(), chatRecord.getOrderId(), chatRecord.getPhone());

        return success(BeanUtils.toBean(chatRecord, ChatRecordRespVO.class));
    }

}