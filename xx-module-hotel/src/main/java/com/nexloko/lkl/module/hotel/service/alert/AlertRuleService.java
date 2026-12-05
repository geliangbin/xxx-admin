package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRulePageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertRuleSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;

import java.util.List;

public interface AlertRuleService {
    Long createRule(AlertRuleSaveReqVO reqVO);
    void updateRule(AlertRuleSaveReqVO reqVO);
    void updateSilenceMinutes(Long id, Long storeId, Integer silenceMinutes);
    void updateEnableStatus(Long id, Long storeId, Integer enableStatus);
    void deleteRule(Long id, Long storeId);
    AlertRuleDO getRule(Long id);
    PageResult<AlertRuleDO> getRulePage(AlertRulePageReqVO reqVO);
    List<AlertRuleDO> getGlobalRuleList();
    List<AlertRuleDO> getEnabledRules(Long storeId);
    List<AlertRuleDO> getApplicableRules(Long storeId);
    List<Long> getSelectedStoreRuleIds(Long storeId);
    void saveSelectedStoreRuleIds(Long storeId, List<Long> ruleIds);
    List<AlertRuleDO> getStoreEnabledRulesScoped(Long storeId);
}
