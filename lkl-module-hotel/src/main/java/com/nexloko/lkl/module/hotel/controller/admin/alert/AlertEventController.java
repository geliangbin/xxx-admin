package com.nexloko.lkl.module.hotel.controller.admin.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventHandleReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertEventRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertEventDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.notice.StaffNotificationDetailLink;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 飞房/异常告警事件")
@RestController
@RequestMapping("/hotel/alert-event")
@Validated
public class AlertEventController {

    @Resource
    private AlertEventService alertEventService;
    @Resource
    private LogMongoRepository logMongoRepository;

    @Resource
    private com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard flyRoomAccessGuard;
    @Resource
    private StaffNotificationDetailLink staffNotificationDetailLink;

    @GetMapping("/page")
    @Operation(summary = "获得告警事件分页")
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    public CommonResult<PageResult<AlertEventRespVO>> getEventPage(@Valid AlertEventPageReqVO pageReqVO) {
        PageResult<AlertEventDO> pageResult = alertEventService.getEventPage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, AlertEventRespVO.class));
    }

    @GetMapping("/get")
    @Operation(summary = "获得告警事件详情")
    @Parameter(name = "id", description = "告警事件ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    public CommonResult<AlertEventRespVO> getEvent(@RequestParam("id") Long id,
            @RequestParam(value = "storeId", required = false) Long storeId,
            @RequestParam(value = "notificationProfile", required = false) String notificationProfile) {
        staffNotificationDetailLink.requireSameProfile(notificationProfile);
        AlertEventDO event = alertEventService.getEvent(id);
        if (storeId != null && (event == null || !storeId.equals(event.getStoreId()))) {
            throw com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard.forbidden();
        }
        return success(BeanUtils.toBean(event, AlertEventRespVO.class));
    }

    @PutMapping("/handle")
    @Operation(summary = "处理/忽略告警事件")
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:handle')")
    public CommonResult<Boolean> handleEvent(@Valid @RequestBody AlertEventHandleReqVO reqVO) {
        alertEventService.handleEvent(reqVO);
        return success(true);
    }

    @PostMapping("/manual-detect")
    @Operation(summary = "根据指定门锁日志手动触发一次飞房识别")
    @Parameter(name = "logId", description = "Mongo 中的业务日志ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:create')")
    public CommonResult<Boolean> manualDetect(@RequestParam("logId") Long logId) {
        LogDO log = logMongoRepository.selectByBusinessId(logId);
        if (log == null) throw com.nexloko.lkl.module.hotel.service.alert.FlyRoomAccessGuard.forbidden();
        flyRoomAccessGuard.assertStore(log.getStoreId());
        alertEventService.detectByLockLog(log);
        return success(true);
    }
    @PostMapping("/scan-disconnected-locks")
    @Operation(summary = "扫描门锁长期未连接并生成告警")
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:create')")
    public CommonResult<Integer> scanDisconnectedLocks(@RequestParam("storeId") Long storeId,
                                                       @RequestParam(value = "minutes", required = false, defaultValue = "1440") Integer minutes,
                                                       @RequestParam(value = "limit", required = false, defaultValue = "200") Integer limit) {
        flyRoomAccessGuard.assertStore(storeId);
        return success(alertEventService.scanDisconnectedLocks(storeId, minutes, limit));
    }

}
