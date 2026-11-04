package com.nexloko.lkl.module.hotel.service.alert;

import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertRuleMapper;
import com.nexloko.lkl.module.hotel.enums.alert.AlertEventTypeEnum;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;

@Service
@Validated
public class AlertRuleServiceImpl implements AlertRuleService {

    @Resource
    private AlertRuleMapper alertRuleMapper;

    @Resource
    private FlyRoomAccessGuard flyRoomAccessGuard;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(AlertRuleSaveReqVO reqVO) {
        AlertRuleDO rule = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        fillDefault(rule);
        validateCurrentStoreRule(rule.getStoreId(), "新增");

        // 同一个酒店、同一个事件类型只保留一条可编辑规则。
        // 从全局规则点击“修改”时，前端会复制成当前酒店规则；如果当前酒店已有同类规则，则更新已有规则，避免重复生效。
        AlertRuleDO exists = alertRuleMapper.selectByStoreIdAndEventType(rule.getStoreId(), rule.getEventType());
        if (exists != null) {
            rule.setId(exists.getId());
            alertRuleMapper.updateById(rule);
            return exists.getId();
        }

        alertRuleMapper.insert(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRule(AlertRuleSaveReqVO reqVO) {
        AlertRuleDO rule = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        fillDefault(rule);
        validateCurrentStoreRule(rule.getStoreId(), "修改");

        AlertRuleDO oldRule = alertRuleMapper.selectById(rule.getId());
        validateRuleWritable(oldRule, rule.getStoreId(), "修改");

        AlertRuleDO sameEventRule = alertRuleMapper.selectByStoreIdAndEventType(rule.getStoreId(), rule.getEventType());
        if (sameEventRule != null && !Objects.equals(sameEventRule.getId(), rule.getId())) {
            throw exception0(1_002_120_007, "当前酒店已存在相同事件类型的预警规则，不能重复配置");
        }
        alertRuleMapper.updateById(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long id, Long storeId) {
        AlertRuleDO oldRule = alertRuleMapper.selectById(id);
        validateRuleWritable(oldRule, storeId, "删除");
        alertRuleMapper.deleteById(id);
    }

    @Override
    public AlertRuleDO getRule(Long id) {
        AlertRuleDO rule = alertRuleMapper.selectById(id);
        if (rule != null) {
            if (rule.getStoreId() != null && rule.getStoreId() > 0) flyRoomAccessGuard.assertStore(rule.getStoreId());
            else if (flyRoomAccessGuard.scopedStoreIds(null).isEmpty()) throw FlyRoomAccessGuard.forbidden();
        }
        return rule;
    }

    @Override
    public PageResult<AlertRuleDO> getRulePage(AlertRulePageReqVO reqVO) {
        return alertRuleMapper.selectPageScoped(reqVO, flyRoomAccessGuard.scopedStoreIds(reqVO.getStoreId()));
    }

    @Override
    public List<AlertRuleDO> getEnabledRules(Long storeId) {
        return alertRuleMapper.selectEnabledByStoreId(storeId);
    }

    @Override
    public List<AlertRuleDO> getApplicableRules(Long storeId) {
        return alertRuleMapper.selectApplicableByStoreId(storeId);
    }

    private void fillDefault(AlertRuleDO rule) {
        if (rule == null) {
            throw exception0(1_002_120_002, "预警规则不能为空");
        }
        if (!AlertEventTypeEnum.isEnabled(rule.getEventType())) {
            throw exception0(1_002_120_001, "当前只允许配置  中明确要求的飞房/设备告警规则，事件类型 {} 不允许新增或启用", rule.getEventType());
        }

        if (StrUtil.isBlank(rule.getRuleName())) {
            rule.setRuleName(AlertEventTypeEnum.getName(rule.getEventType()));
        }
        if (rule.getEnableStatus() == null) rule.setEnableStatus(1);
        if (rule.getEventLevel() == null) rule.setEventLevel(2);
        if (rule.getTimeWindowMinutes() == null || rule.getTimeWindowMinutes() <= 0) rule.setTimeWindowMinutes(5);
        if (rule.getThresholdCount() == null || rule.getThresholdCount() <= 0) rule.setThresholdCount(1);
        if (rule.getSilenceMinutes() == null || rule.getSilenceMinutes() <= 0) rule.setSilenceMinutes(5);
        if (rule.getNotifyWechat() == null) rule.setNotifyWechat(1);
        if (rule.getNotifySms() == null) rule.setNotifySms(0);
    }

    /**
     * 预警规则页面现在只允许维护顶部当前选中的酒店规则。
     * store_id 为空 / 0 的系统全局规则继续展示和参与生效，但不能被页面直接改动或删除。
     */
    private void validateCurrentStoreRule(Long storeId, String actionName) {
        if (storeId != null && storeId > 0) flyRoomAccessGuard.assertStore(storeId);
        if (storeId == null || storeId <= 0) {
            throw exception0(1_002_120_003, "{}预警规则必须选择当前酒店，不能直接维护全局规则", actionName);
        }
    }

    private void validateRuleWritable(AlertRuleDO oldRule, Long requestStoreId, String actionName) {
        if (oldRule == null || Boolean.TRUE.equals(oldRule.getDeleted())) {
            throw exception0(1_002_120_004, "预警规则不存在或已删除");
        }
        if (oldRule.getStoreId() == null || oldRule.getStoreId() <= 0) {
            throw exception0(1_002_120_005, "系统全局预警规则不能{}；请在页面点击修改后保存为当前酒店规则", actionName);
        }
        validateCurrentStoreRule(requestStoreId, actionName);
        flyRoomAccessGuard.assertStore(oldRule.getStoreId());
        if (!Objects.equals(oldRule.getStoreId(), requestStoreId)) {
            throw exception0(1_002_120_006, "只能{}当前酒店自己的预警规则，不能跨酒店操作", actionName);
        }
    }
}
