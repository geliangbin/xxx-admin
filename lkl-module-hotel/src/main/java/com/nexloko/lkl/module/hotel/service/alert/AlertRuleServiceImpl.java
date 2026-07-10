package com.nexloko.lkl.module.hotel.service.alert;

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

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception0;

@Service
@Validated
public class AlertRuleServiceImpl implements AlertRuleService {

    @Resource
    private AlertRuleMapper alertRuleMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(AlertRuleSaveReqVO reqVO) {
        AlertRuleDO rule = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        fillDefault(rule);
        alertRuleMapper.insert(rule);
        return rule.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRule(AlertRuleSaveReqVO reqVO) {
        AlertRuleDO rule = BeanUtils.toBean(reqVO, AlertRuleDO.class);
        fillDefault(rule);
        alertRuleMapper.updateById(rule);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRule(Long id) {
        alertRuleMapper.deleteById(id);
    }

    @Override
    public AlertRuleDO getRule(Long id) {
        return alertRuleMapper.selectById(id);
    }

    @Override
    public PageResult<AlertRuleDO> getRulePage(AlertRulePageReqVO reqVO) {
        return alertRuleMapper.selectPage(reqVO);
    }

    @Override
    public List<AlertRuleDO> getEnabledRules(Long storeId) {
        return alertRuleMapper.selectEnabledByStoreId(storeId);
    }

    private void fillDefault(AlertRuleDO rule) {
        if (!AlertEventTypeEnum.isPdfEnabled(rule.getEventType())) {
            throw exception0(1_002_120_001, "当前只允许配置 PDF 中明确要求的飞房/设备告警规则，事件类型 {} 不允许新增或启用", rule.getEventType());
        }

        /*
         * store_id 为空表示全局规则：所有酒店都能看到并生效。
         * 前端清空下拉框时可能传 0 或负数，这里统一归一化为空，避免出现“看起来是全局、实际不生效”的脏数据。
         */
        if (rule.getStoreId() != null && rule.getStoreId() <= 0) {
            rule.setStoreId(null);
        }

        if (rule.getEnableStatus() == null) rule.setEnableStatus(1);
        if (rule.getEventLevel() == null) rule.setEventLevel(2);
        if (rule.getTimeWindowMinutes() == null || rule.getTimeWindowMinutes() <= 0) rule.setTimeWindowMinutes(5);
        if (rule.getThresholdCount() == null || rule.getThresholdCount() <= 0) rule.setThresholdCount(1);
        if (rule.getSilenceMinutes() == null || rule.getSilenceMinutes() <= 0) rule.setSilenceMinutes(5);
        if (rule.getNotifyWechat() == null) rule.setNotifyWechat(1);
        if (rule.getNotifySms() == null) rule.setNotifySms(0);
    }
}
