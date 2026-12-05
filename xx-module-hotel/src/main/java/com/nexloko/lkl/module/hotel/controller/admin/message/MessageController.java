package com.nexloko.lkl.module.hotel.controller.admin.message;

import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.security.access.prepost.PreAuthorize;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;

import javax.validation.constraints.*;
import javax.validation.*;
import javax.servlet.http.*;
import java.util.*;
import java.io.IOException;

import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

import com.nexloko.lkl.framework.excel.core.util.ExcelUtils;

import com.nexloko.lkl.framework.apilog.core.annotation.ApiAccessLog;
import static com.nexloko.lkl.framework.apilog.core.enums.OperateTypeEnum.*;

import com.nexloko.lkl.module.hotel.controller.admin.message.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.service.message.MessageService;

@Tag(name = "管理后台 - 消息列")
@RestController
@RequestMapping("/hotel/message")
@Validated
public class MessageController {

    @Resource
    private MessageService messageService;

    @PostMapping("/create")
    @Operation(summary = "创建消息列")
    @PreAuthorize("@ss.hasPermission('hotel:message:create')")
    public CommonResult<Long> createMessage(@Valid @RequestBody MessageSaveReqVO createReqVO) {
        return success(messageService.createMessage(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新消息列")
    @PreAuthorize("@ss.hasPermission('hotel:message:update')")
    public CommonResult<Boolean> updateMessage(@Valid @RequestBody MessageSaveReqVO updateReqVO) {
        messageService.updateMessage(updateReqVO);
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除消息列")
    @Parameter(name = "id", description = "编号", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:message:delete')")
    public CommonResult<Boolean> deleteMessage(@RequestParam("id") Long id) {
        messageService.deleteMessage(id);
        return success(true);
    }

    @DeleteMapping("/delete-list")
    @Parameter(name = "ids", description = "编号", required = true)
    @Operation(summary = "批量删除消息列")
                @PreAuthorize("@ss.hasPermission('hotel:message:delete')")
    public CommonResult<Boolean> deleteMessageList(@RequestParam("ids") List<Long> ids) {
        messageService.deleteMessageListByIds(ids);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得消息列")
    @Parameter(name = "id", description = "编号", required = true, example = "1024")
    @PreAuthorize("@ss.hasPermission('hotel:message:query')")
    public CommonResult<MessageRespVO> getMessage(@RequestParam("id") Long id) {
        MessageDO message = messageService.getMessage(id);
        return success(BeanUtils.toBean(message, MessageRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得消息列分页")
    @PreAuthorize("@ss.hasPermission('hotel:message:query')")
    public CommonResult<PageResult<MessageRespVO>> getMessagePage(@Valid MessagePageReqVO pageReqVO) {
        PageResult<MessageDO> pageResult = messageService.getMessagePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, MessageRespVO.class));
    }

    @GetMapping("/export-excel")
    @Operation(summary = "导出消息列 Excel")
    @PreAuthorize("@ss.hasPermission('hotel:message:export')")
    @ApiAccessLog(operateType = EXPORT)
    public void exportMessageExcel(@Valid MessagePageReqVO pageReqVO,
              HttpServletResponse response) throws IOException {
        pageReqVO.setPageSize(PageParam.PAGE_SIZE_NONE);
        List<MessageDO> list = messageService.getMessagePage(pageReqVO).getList();
        // 导出 Excel
        ExcelUtils.write(response, "消息列.xls", "数据", MessageRespVO.class,
                        BeanUtils.toBean(list, MessageRespVO.class));
    }

}