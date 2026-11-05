package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertStoreRuleDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertRuleMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertStoreRuleMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;

/** Global templates are the only editable definitions. Stores subscribe by rule id. */
@Service
@Validated
public class AlertRuleServiceImpl implements AlertRuleService {
    @Resource private AlertRuleMapper alertRuleMapper;
    @Resource private AlertStoreRuleMapper alertStoreRuleMapper;
    @Resource private FlyRoomAccessGuard flyRoomAccessGuard;

    private void requireGlobalEditor() {
        if (!flyRoomAccessGuard.isSuperAdministrator()) throw FlyRoomAccessGuard.forbidden();
    }

    private AlertRuleDO requireGlobalRule(Long id) {
        AlertRuleDO rule = id == null ? null : alertRuleMapper.selectById(id);
        if (rule == null || Boolean.TRUE.equals(rule.getDeleted())
                || (rule.getStoreId() != null && rule.getStoreId() > 0)) {
            throw exception0(1_002_120_004, "全局预警规则不存在，或所选记录是历史酒店覆盖规则");
        }
        return rule;
    }

    private void prepareGlobalRule(AlertRuleDO rule) {
        if (rule == null || !AlertEventTypeEnum.exists(rule.getEventType())) {
            throw exception0(1_002_120_001, "事件类型不存在，需先在告警事件枚举中定义和实现检测逻辑");
        }
        // Only the seven deployed detectors can be turned on. Others may be prepared as disabled templates.
        if (Integer.valueOf(1).equals(rule.getEnableStatus())
                && !AlertEventTypeEnum.isEnabled(rule.getEventType())) {
            throw exception0(1_002_120_011, "该事件类型尚未实现告警识别，不能启用；请先补齐检测与推送逻辑");
        }
        if (StrUtil.isBlank(rule.getRuleName())) rule.setRuleName(AlertEventTypeEnum.getName(rule.getEventType()));
        if (rule.getEnableStatus() == null) rule.setEnableStatus(0);
        if (rule.getEventLevel() == null) rule.setEventLevel(2);
        if (rule.getTimeWindowMinutes() == null || rule.getTimeWindowMinutes() <= 0) rule.setTimeWindowMinutes(5);
        if (rule.getThresholdCount() == null || rule.getThresholdCount() <= 0) rule.setThresholdCount(1);
        if (rule.getSilenceMinutes() == null || rule.getSilenceMinutes() < 1 || rule.getSilenceMinutes() > 1440)
            throw exception0(1_002_120_008, "重复提醒间隔必须为1至1440分钟");
        if (rule.getNotifyWechat() == null) rule.setNotifyWechat(1);
        if (rule.getNotifySms() == null) rule.setNotifySms(0);
        // Use 0 as global sentinel for schemas that declare store_id NOT NULL.
        rule.setStoreId(0L);
    }

    private void validateUniqueEventType(String eventType, Long exceptId) {
        List<AlertRuleDO> matches = alertRuleMapper.selectGlobalByEventType(eventType);
        if (matches.stream().anyMatch(r -> !Objects.equals(r.getId(), exceptId))) {
            throw exception0(1_002_120_007, "全局规则中已有该事件类型，请修改已有规则，不能重复新增");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(AlertRuleSaveReqVO reqVO) {
        requireGlobalEditor();
        if (reqVO.getStoreId() != null && reqVO.getStoreId() > 0)
            throw exception0(1_002_120_003, "新增只允许建立全局规则，酒店规则请使用勾选配置");
        AlertRuleDO rule = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        rule.setId(null);
        prepareGlobalRule(rule);
        validateUniqueEventType(rule.getEventType(), null);
        alertRuleMapper.insert(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRule(AlertRuleSaveReqVO reqVO) {
        requireGlobalEditor();
        AlertRuleDO old = requireGlobalRule(reqVO.getId());
        if (reqVO.getStoreId() != null && reqVO.getStoreId() > 0)
            throw exception0(1_002_120_003, "修改全局规则时不能指定酒店ID");
        AlertRuleDO patch = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        prepareGlobalRule(patch);
        if (!Objects.equals(old.getEventType(), patch.getEventType())) {
            // Event codes are identities used in stores and receiver subscriptions: never silently remap.
            throw exception0(1_002_120_012, "全局规则的事件类型不能更改，请新增对应事件类型的全局规则");
        }
        validateUniqueEventType(patch.getEventType(), old.getId());
        alertRuleMapper.updateById(patch);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSilenceMinutes(Long id, Long storeId, Integer silenceMinutes) {
        requireGlobalEditor();
        if (silenceMinutes == null || silenceMinutes < 1 || silenceMinutes > 1440)
            throw exception0(1_002_120_008, "重复提醒间隔必须为1至1440分钟");
        AlertRuleDO old = requireGlobalRule(id);
        AlertRuleDO patch = new AlertRuleDO();
        patch.setId(old.getId());
        patch.setSilenceMinutes(silenceMinutes);
        alertRuleMapper.updateById(patch);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateEnableStatus(Long id, Long storeId, Integer enableStatus) {
        requireGlobalEditor();
        if (enableStatus == null || (enableStatus != 0 && enableStatus != 1))
            throw exception0(1_002_120_009, "规则状态只能为启用或停用");
        AlertRuleDO old = requireGlobalRule(id);
        if (enableStatus == 1 && !AlertEventTypeEnum.isEnabled(old.getEventType()))
            throw exception0(1_002_120_011, "该事件类型暂未实现识别，不能启用");
        AlertRuleDO patch = new AlertRuleDO();
        patch.setId(old.getId());
        patch.setEnableStatus(enableStatus);
        alertRuleMapper.updateById(patch);
    }

    /** No global rule is deletable through the UI or direct HTTP calls. */
    @Override
    public void deleteRule(Long id, Long storeId) {
        throw exception0(1_002_120_013, "全局规则禁止删除；酒店取消勾选即可停用");
    }

    @Override
    public AlertRuleDO getRule(Long id) {
        if (flyRoomAccessGuard.scopedStoreIds(null).isEmpty()) throw FlyRoomAccessGuard.forbidden();
        return requireGlobalRule(id);
    }

    @Override
    public PageResult<AlertRuleDO> getRulePage(AlertRulePageReqVO reqVO) {
        if (flyRoomAccessGuard.scopedStoreIds(reqVO.getStoreId()).isEmpty()) return PageResult.empty();
        return alertRuleMapper.selectGlobalPage(reqVO);
    }

    @Override
    public List<AlertRuleDO> getGlobalRuleList() {
        if (flyRoomAccessGuard.scopedStoreIds(null).isEmpty()) return Collections.emptyList();
        return alertRuleMapper.selectGlobalList();
    }

    @Override
    public List<AlertRuleDO> getEnabledRules(Long storeId) {
        return alertRuleMapper.selectEnabledByStoreId(storeId);
    }

    @Override
    public List<AlertRuleDO> getApplicableRules(Long storeId) {
        return alertRuleMapper.selectApplicableByStoreId(storeId);
    }

    @Override
    public List<Long> getSelectedStoreRuleIds(Long storeId) {
        flyRoomAccessGuard.assertStore(storeId);
        return alertStoreRuleMapper.selectByStoreId(storeId).stream()
                .map(AlertStoreRuleDO::getRuleId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveSelectedStoreRuleIds(Long storeId, List<Long> ruleIds) {
        flyRoomAccessGuard.assertBindingAdministrator();
        flyRoomAccessGuard.assertStore(storeId);
        if (ruleIds == null) throw exception0(1_002_120_014, "规则列表不能为空，请传空数组表示全部取消");
        // Validate the entire requested set before changing any existing subscriptions.
        Set<Long> selected = new LinkedHashSet<>(ruleIds);
        if (selected.contains(null)) throw exception0(1_002_120_015, "勾选项不能包含空规则ID");
        Set<String> eventTypes = new LinkedHashSet<>();
        for (Long id : selected) {
            AlertRuleDO rule = requireGlobalRule(id);
            if (!eventTypes.add(rule.getEventType()))
                throw exception0(1_002_120_018, "同一家酒店不能勾选两条相同事件类型的全局规则");
            if (!AlertEventTypeEnum.isEnabled(rule.getEventType()))
                throw exception0(1_002_120_016, "此全局规则尚未实现检测逻辑，不能供酒店启用：{}", rule.getRuleName());
        }
        if (alertStoreRuleMapper.lockStore(storeId) == null) throw FlyRoomAccessGuard.forbidden();
        alertStoreRuleMapper.deleteAllByStoreId(storeId);
        for (Long id : selected) {
            AlertStoreRuleDO mapping = new AlertStoreRuleDO();
            mapping.setStoreId(storeId);
            mapping.setRuleId(id);
            mapping.setDeleted(false);
            alertStoreRuleMapper.insert(mapping);
        }
    }

    @Override
    public List<AlertRuleDO> getStoreEnabledRulesScoped(Long storeId) {
        flyRoomAccessGuard.assertStore(storeId);
        return getEnabledRules(storeId);
    }
}
