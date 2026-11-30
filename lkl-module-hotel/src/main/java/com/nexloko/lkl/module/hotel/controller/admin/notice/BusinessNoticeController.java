package com.nexloko.lkl.module.hotel.controller.admin.notice;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.notice.BusinessNoticeService;
import com.nexloko.lkl.module.hotel.notice.StaffNotificationDetailLink;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.validation.Valid;
import javax.validation.constraints.Positive;
import java.util.List;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;
import static com.nexloko.lkl.module.hotel.notice.BusinessNoticeModels.*;

@Tag(name = "管理后台 - 酒店业务通知")
@Validated
@RestController
@RequestMapping("/hotel/business-notice")
public class BusinessNoticeController {
    private final BusinessNoticeService service;
    private final StaffNotificationDetailLink staffNotificationDetailLink;

    public BusinessNoticeController(BusinessNoticeService service, StaffNotificationDetailLink staffNotificationDetailLink) {
        this.service = service;
        this.staffNotificationDetailLink = staffNotificationDetailLink;
    }

    @GetMapping("/event/page")
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    public CommonResult<PageResult<EventView>> events(@Valid PageQuery query) {
        return success(service.events(query));
    }

    @GetMapping("/event/get")
    @PreAuthorize("@ss.hasPermission('hotel:alert-event:query')")
    public CommonResult<EventView> event(@RequestParam("storeId") @Positive long storeId,
            @RequestParam("id") @Positive long id,
            @RequestParam(value = "notificationProfile", required = false) String notificationProfile) {
        staffNotificationDetailLink.requireSameProfile(notificationProfile);
        return success(service.event(storeId, id));
    }

    @GetMapping("/rule/list")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:query')")
    public CommonResult<List<RuleView>> rules(@RequestParam("storeId") @Positive long storeId) {
        return success(service.rules(storeId));
    }

    @PutMapping("/rule/store-config")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:update')")
    public CommonResult<Boolean> changeRule(@Valid @RequestBody RuleChange change) {
        service.changeRule(change);
        return success(true);
    }

    @GetMapping("/receiver/page")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:query')")
    public CommonResult<PageResult<ReceiverView>> receivers(@Valid PageQuery query) {
        return success(service.receivers(query));
    }

    @PutMapping("/receiver/save")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:create') || @ss.hasPermission('hotel:alert-receiver:update')")
    public CommonResult<Boolean> saveReceiver(@Valid @RequestBody ReceiverChange change) {
        service.saveReceiver(change);
        return success(true);
    }

    @GetMapping("/receiver/preference-page")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:query')")
    public CommonResult<PageResult<PreferenceView>> preferencePage(@Valid ReceiverPreferenceQuery query) {
        return success(service.preferencePage(query));
    }

    @PutMapping("/receiver/preferences")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:create') || @ss.hasPermission('hotel:alert-receiver:update')")
    public CommonResult<Boolean> savePreferences(@Valid @RequestBody PreferenceChange change) {
        service.savePreferences(change);
        return success(true);
    }

    @DeleteMapping("/receiver/preferences")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:delete')")
    public CommonResult<Boolean> deletePreferences(@RequestParam("storeId") @Positive long storeId,
                                                  @RequestParam("userId") @Positive long userId) {
        service.deletePreferences(storeId, userId);
        return success(true);
    }

    @DeleteMapping("/receiver/delete")
    @PreAuthorize("@ss.hasPermission('hotel:alert-receiver:delete')")
    public CommonResult<Boolean> deleteReceiver(@RequestParam("storeId") @Positive long storeId,
                                                  @RequestParam("id") @Positive long id) {
        service.deleteReceiver(storeId, id);
        return success(true);
    }

    @GetMapping("/record/page")
    @PreAuthorize("@ss.hasPermission('hotel:notify-record:query')")
    public CommonResult<PageResult<DeliveryView>> deliveries(@Valid PageQuery query) {
        return success(service.deliveries(query));
    }
}
