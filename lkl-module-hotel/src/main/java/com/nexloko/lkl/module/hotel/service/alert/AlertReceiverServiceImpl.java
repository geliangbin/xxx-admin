package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertReceiverMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.stream.Collectors;
import cn.hutool.core.util.StrUtil;
import com.nexloko.lkl.module.hotel.dal.mysql.alert.AlertRuleMapper;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertRuleDO;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.FLY_RECEIVER_RULE_NOT_ENABLED;

@Service
@Validated
public class AlertReceiverServiceImpl implements AlertReceiverService {

    @Resource
    private AlertReceiverMapper alertReceiverMapper;

    @Resource
    private FlyRoomAccessGuard flyRoomAccessGuard;

    @Resource
    private AlertRuleMapper alertRuleMapper;

    private void validateReceiverEvents(AlertReceiverDO receiver) {
        if (StrUtil.isBlank(receiver.getReceiveEventTypes())) {
            receiver.setReceiveEventTypes(null);
            return;
        }
        Set<String> available = alertRuleMapper.selectEnabledByStoreId(receiver.getStoreId()).stream()
                .map(AlertRuleDO::getEventType).collect(Collectors.toSet());
        Set<String> requested = Arrays.stream(receiver.getReceiveEventTypes().split(","))
                .map(StrUtil::trim).filter(StrUtil::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (requested.isEmpty()) {
            receiver.setReceiveEventTypes(null);
            return;
        }
        if (!available.containsAll(requested))
            throw exception(FLY_RECEIVER_RULE_NOT_ENABLED);
        receiver.setReceiveEventTypes(String.join(",", requested));
    }

    private void verifyTarget(AlertReceiverDO receiver) {
        flyRoomAccessGuard.assertStore(receiver.getStoreId());
        // A telephone number by itself is not an authenticated system identity.
        flyRoomAccessGuard.assertBindableUser(receiver.getUserId(), receiver.getStoreId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReceiver(AlertReceiverSaveReqVO reqVO) {
        AlertReceiverDO receiver = BeanUtils.toBean(reqVO, AlertReceiverDO.class);
        if (receiver.getEnableStatus() == null) receiver.setEnableStatus(1);
        verifyTarget(receiver);
        validateReceiverEvents(receiver);
        alertReceiverMapper.insert(receiver);
        return receiver.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateReceiver(AlertReceiverSaveReqVO reqVO) {
        AlertReceiverDO receiver = BeanUtils.toBean(reqVO, AlertReceiverDO.class);
        if (receiver.getEnableStatus() == null) receiver.setEnableStatus(1);
        AlertReceiverDO old = alertReceiverMapper.selectById(receiver.getId());
        if (old == null) throw FlyRoomAccessGuard.forbidden();
        flyRoomAccessGuard.assertStore(old.getStoreId());
        if (!old.getStoreId().equals(receiver.getStoreId())) throw FlyRoomAccessGuard.forbidden();
        verifyTarget(receiver);
        validateReceiverEvents(receiver);
        alertReceiverMapper.updateById(receiver);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteReceiver(Long id) {
        AlertReceiverDO old = alertReceiverMapper.selectById(id);
        if (old == null) throw FlyRoomAccessGuard.forbidden();
        flyRoomAccessGuard.assertStore(old.getStoreId());
        alertReceiverMapper.deleteById(id);
    }

    @Override
    public AlertReceiverDO getReceiver(Long id) {
        AlertReceiverDO receiver = alertReceiverMapper.selectById(id);
        if (receiver != null) flyRoomAccessGuard.assertStore(receiver.getStoreId());
        return receiver;
    }

    @Override
    public PageResult<AlertReceiverDO> getReceiverPage(AlertReceiverPageReqVO reqVO) {
        return alertReceiverMapper.selectPageScoped(reqVO, flyRoomAccessGuard.scopedStoreIds(reqVO.getStoreId()));
    }

    @Override
    public List<AlertReceiverDO> getEnabledReceivers(Long storeId) {
        return alertReceiverMapper.selectEnabledByStoreId(storeId);
    }
}
