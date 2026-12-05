package com.nexloko.lkl.module.hotel.controller.admin.alert;

import com.nexloko.lkl.framework.common.pojo.CommonResult;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleSilenceUpdateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleStatusUpdateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertStoreRuleSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import com.nexloko.lkl.module.hotel.service.alert.AlertRuleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.nexloko.lkl.framework.common.pojo.CommonResult.success;

@Tag(name = "管理后台 - 飞房/异常预警规则")
@RestController
@RequestMapping("/hotel/alert-rule")
@Validated
public class AlertRuleController {

    @Resource
    private AlertRuleService alertRuleService;

    @PostMapping("/create")
    @Operation(summary = "创建飞房/异常预警规则")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:create')")
    public CommonResult<Long> createRule(@Valid @RequestBody AlertRuleSaveReqVO createReqVO) {
        return success(alertRuleService.createRule(createReqVO));
    }

    @PutMapping("/update")
    @Operation(summary = "更新飞房/异常预警规则")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:update')")
    public CommonResult<Boolean> updateRule(@Valid @RequestBody AlertRuleSaveReqVO updateReqVO) {
        alertRuleService.updateRule(updateReqVO);
        return success(true);
    }

    @PutMapping("/update-silence-minutes")
    @Operation(summary = "列表内联修改预警规则重复提醒间隔")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:update')")
    public CommonResult<Boolean> updateSilenceMinutes(@Valid @RequestBody AlertRuleSilenceUpdateReqVO reqVO) {
        alertRuleService.updateSilenceMinutes(reqVO.getId(), reqVO.getStoreId(), reqVO.getSilenceMinutes());
        return success(true);
    }

    @PutMapping("/update-status")
    @Operation(summary = "列表内联切换预警规则启用状态")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:update')")
    public CommonResult<Boolean> updateEnableStatus(@Valid @RequestBody AlertRuleStatusUpdateReqVO reqVO) {
        alertRuleService.updateEnableStatus(reqVO.getId(), reqVO.getStoreId(), reqVO.getEnableStatus());
        return success(true);
    }

    @DeleteMapping("/delete")
    @Operation(summary = "删除飞房/异常预警规则")
    @Parameter(name = "id", description = "规则ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:delete')")
    public CommonResult<Boolean> deleteRule(@RequestParam("id") Long id,
                                            @RequestParam(value = "storeId", required = false) Long storeId) {
        alertRuleService.deleteRule(id, storeId);
        return success(true);
    }

    @GetMapping("/get")
    @Operation(summary = "获得飞房/异常预警规则")
    @Parameter(name = "id", description = "规则ID", required = true)
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:query')")
    public CommonResult<AlertRuleRespVO> getRule(@RequestParam("id") Long id) {
        AlertRuleDO rule = alertRuleService.getRule(id);
        return success(BeanUtils.toBean(rule, AlertRuleRespVO.class));
    }

    @GetMapping("/page")
    @Operation(summary = "获得飞房/异常预警规则分页")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:query')")
    public CommonResult<PageResult<AlertRuleRespVO>> getRulePage(@Valid AlertRulePageReqVO pageReqVO) {
        PageResult<AlertRuleDO> pageResult = alertRuleService.getRulePage(pageReqVO);
        return success(BeanUtils.toBean(pageResult, AlertRuleRespVO.class));
    }

    @GetMapping("/list")
    @Operation(summary = "获取全部全局预警规则（不分页，用于酒店勾选）")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:query')")
    public CommonResult<List<AlertRuleRespVO>> getGlobalRuleList() {
        return success(BeanUtils.toBean(alertRuleService.getGlobalRuleList(), AlertRuleRespVO.class));
    }

    @GetMapping("/store-config")
    @Operation(summary = "读取当前授权酒店勾选的全局规则ID")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:query')")
    public CommonResult<List<Long>> getStoreConfig(@RequestParam("storeId") Long storeId) {
        return success(alertRuleService.getSelectedStoreRuleIds(storeId));
    }

    @PutMapping("/store-config")
    @Operation(summary = "管理员为授权酒店勾选全局规则，提交的是完整规则ID集合")
    @PreAuthorize("@ss.hasPermission('hotel:alert-rule:update')")
    public CommonResult<Boolean> saveStoreConfig(@Valid @RequestBody AlertStoreRuleSaveReqVO reqVO) {
        alertRuleService.saveSelectedStoreRuleIds(reqVO.getStoreId(), reqVO.getRuleIds());
        return success(true);
    }

    @GetMapping("/enabled-event-type-list")
    @Operation(summary = "接收人可订阅的当前酒店已启用规则事件列表")
    @PreAuthorize("@ss.hasAnyPermissions('hotel:alert-rule:query', 'hotel:alert-receiver:query')")
    public CommonResult<List<Map<String, Object>>> getStoreEnabledEventTypes(@RequestParam("storeId") Long storeId) {
        List<Map<String, Object>> list = new ArrayList<>();
        alertRuleService.getStoreEnabledRulesScoped(storeId).forEach(rule -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", rule.getEventType());
            row.put("name", rule.getRuleName());
            list.add(row);
        });
        return success(list);
    }

    @GetMapping("/event-type-list")
    @Operation(summary = "获得当前已经接入告警识别的7种事件类型")
    public CommonResult<List<Map<String, Object>>> getEventTypeList() {
        return success(toEventTypeOptions(AlertEventTypeEnum.getEnabledTypes()));
    }

    @GetMapping("/global-event-type-list")
    @Operation(summary = "维护全局规则时列出全部已注册事件类型，未接入识别的事件不能启用")
    public CommonResult<List<Map<String, Object>>> getGlobalEventTypeList() {
        return success(toEventTypeOptions(java.util.Arrays.asList(AlertEventTypeEnum.values())));
    }

    private List<Map<String, Object>> toEventTypeOptions(List<AlertEventTypeEnum> types) {
        List<Map<String, Object>> list = new ArrayList<Map<String, Object>>();
        for (AlertEventTypeEnum item : types) {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("code", item.getCode());
            row.put("name", item.getName());
            row.put("supported", AlertEventTypeEnum.isEnabled(item.getCode()));
            list.add(row);
        }
        return list;
    }
}
