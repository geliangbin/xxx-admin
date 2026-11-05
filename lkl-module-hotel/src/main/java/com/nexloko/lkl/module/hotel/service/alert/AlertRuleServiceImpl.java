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

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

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
            throw exception(FLY_RULE_GLOBAL_NOT_FOUND);
        }
        return rule;
    }

    private void prepareGlobalRule(AlertRuleDO rule) {
        if (rule == null || !AlertEventTypeEnum.exists(rule.getEventType())) {
            throw exception(FLY_RULE_EVENT_TYPE_INVALID);
        }
        // Only the seven deployed detectors can be turned on. Others may be prepared as disabled templates.
        if (Integer.valueOf(1).equals(rule.getEnableStatus())
                && !AlertEventTypeEnum.isEnabled(rule.getEventType())) {
            throw exception(FLY_RULE_EVENT_NOT_IMPLEMENTED);
        }
        if (StrUtil.isBlank(rule.getRuleName())) rule.setRuleName(AlertEventTypeEnum.getName(rule.getEventType()));
        if (rule.getEnableStatus() == null) rule.setEnableStatus(0);
        if (rule.getEventLevel() == null) rule.setEventLevel(2);
        if (rule.getTimeWindowMinutes() == null || rule.getTimeWindowMinutes() <= 0) rule.setTimeWindowMinutes(5);
        if (rule.getThresholdCount() == null || rule.getThresholdCount() <= 0) rule.setThresholdCount(1);
        if (rule.getSilenceMinutes() == null || rule.getSilenceMinutes() < 1 || rule.getSilenceMinutes() > 1440)
            throw exception(FLY_RULE_SILENCE_MINUTES_INVALID);
        if (rule.getNotifyWechat() == null) rule.setNotifyWechat(1);
        if (rule.getNotifySms() == null) rule.setNotifySms(0);
        // Use 0 as global sentinel for schemas that declare store_id NOT NULL.
        rule.setStoreId(0L);
    }

    private void validateUniqueEventType(String eventType, Long exceptId) {
        List<AlertRuleDO> matches = alertRuleMapper.selectGlobalByEventType(eventType);
        if (matches.stream().anyMatch(r -> !Objects.equals(r.getId(), exceptId))) {
            throw exception(FLY_RULE_EVENT_TYPE_DUPLICATE);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(AlertRuleSaveReqVO reqVO) {
        requireGlobalEditor();
        if (reqVO.getStoreId() != null && reqVO.getStoreId() > 0)
            throw exception(FLY_RULE_GLOBAL_ONLY);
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
            throw exception(FLY_RULE_GLOBAL_ONLY);
        AlertRuleDO patch = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        prepareGlobalRule(patch);
        if (!Objects.equals(old.getEventType(), patch.getEventType())) {
            // Event codes are identities used in stores and receiver subscriptions: never silently remap.
            throw exception(FLY_RULE_EVENT_TYPE_IMMUTABLE);
        }
        validateUniqueEventType(patch.getEventType(), old.getId());
        alertRuleMapper.updateById(patch);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateSilenceMinutes(Long id, Long storeId, Integer silenceMinutes) {
        requireGlobalEditor();
        if (silenceMinutes == null || silenceMinutes < 1 || silenceMinutes > 1440)
            throw exception(FLY_RULE_SILENCE_MINUTES_INVALID);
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
            throw exception(FLY_RULE_STATUS_INVALID);
        AlertRuleDO old = requireGlobalRule(id);
        if (enableStatus == 1 && !AlertEventTypeEnum.isEnabled(old.getEventType()))
            throw exception(FLY_RULE_EVENT_NOT_IMPLEMENTED);
        AlertRuleDO patch = new AlertRuleDO();
        patch.setId(old.getId());
        patch.setEnableStatus(enableStatus);
        alertRuleMapper.updateById(patch);
    }

    /** No global rule is deletable through the UI or direct HTTP calls. */
    @Override
    public void deleteRule(Long id, Long storeId) {
        throw exception(FLY_RULE_DELETE_FORBIDDEN);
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
        if (ruleIds == null) throw exception(FLY_RULE_IDS_REQUIRED);
        // Validate the entire requested set before changing any existing subscriptions.
        Set<Long> selected = new LinkedHashSet<>(ruleIds);
        if (selected.contains(null)) throw exception(FLY_RULE_ID_NULL);
        Set<String> eventTypes = new LinkedHashSet<>();
        for (Long id : selected) {
            AlertRuleDO rule = requireGlobalRule(id);
            if (!eventTypes.add(rule.getEventType()))
                throw exception(FLY_RULE_STORE_EVENT_DUPLICATE);
            if (!AlertEventTypeEnum.isEnabled(rule.getEventType()))
                throw exception(FLY_RULE_STORE_EVENT_NOT_IMPLEMENTED, rule.getRuleName());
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
