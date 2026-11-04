package com.nexloko.lkl.module.hotel.controller.admin.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyMockAlertSendReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.NotifyRecordRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.NotifyRecordDO;
import com.nexloko.lkl.module.hotel.service.alert.NotifyRecordService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 微信服务号消息推送记录")
@RestController
@RequestMapping("/hotel/notify-record")
@Validated
public class NotifyRecordController {

    @Resource
    private NotifyRecordService notifyRecordService;

    @GetMapping("/page")
    @Operation(summary = "获得消息推送记录分页")
    @PreAuthorize("@ss.hasPermission('hotel:notify-record:query')")
    public CommonResult<PageResult<NotifyRecordRespVO>> getNotifyRecordPage(@Valid NotifyRecordPageReqVO pageReqVO) {
        PageResult<NotifyRecordDO> pageResult = notifyRecordService.getNotifyRecordPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, NotifyRecordRespVO.class));
    }


    @PostMapping("/mock-alert-send")
    @Operation(summary = "Postman测试：模拟飞房/门锁告警并发送微信模板消息")
    @PreAuthorize("@ss.hasPermission('hotel:notify-record:retry') || @ss.hasPermission('hotel:alert-event:create')")
    public CommonResult<Long> mockAlertSend(@Valid @RequestBody NotifyMockAlertSendReqVO reqVO) {
        return success(notifyRecordService.mockAlertSend(reqVO));
    }

    @PostMapping("/retry")
    @Operation(summary = "重试单条微信服务号推送")
    @Parameter(name = "id", description = "推送记录ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:notify-record:retry')")
    public CommonResult<Boolean> retry(@RequestParam("id") Long id) {
        notifyRecordService.retry(id);
        return success(true);
    }

    @PostMapping("/retry-waiting")
    @Operation(summary = "批量重试待重试/失败的微信服务号推送")
    @PreAuthorize("@ss.hasPermission('hotel:notify-record:retry')")
    public CommonResult<Integer> retryWaiting(@RequestParam(value = "limit", required = false, defaultValue = "50") Integer limit) {
        return success(notifyRecordService.retryWaitingForCurrentUser(limit));
    }
}
