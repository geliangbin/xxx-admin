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

@Service
@Validated
public class AlertReceiverServiceImpl implements AlertReceiverService {

    @Resource
    private AlertReceiverMapper alertReceiverMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createReceiver(AlertReceiverSaveReqVO reqVO) {
        AlertReceiverDO receiver = BeanUtils.toBean(reqVO, AlertReceiverDO.class);
        if (receiver.getEnableStatus() == null) receiver.setEnableStatus(1);
        alertReceiverMapper.insert(receiver);
        return receiver.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateReceiver(AlertReceiverSaveReqVO reqVO) {
        AlertReceiverDO receiver = BeanUtils.toBean(reqVO, AlertReceiverDO.class);
        if (receiver.getEnableStatus() == null) receiver.setEnableStatus(1);
        alertReceiverMapper.updateById(receiver);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteReceiver(Long id) {
        alertReceiverMapper.deleteById(id);
    }

    @Override
    public AlertReceiverDO getReceiver(Long id) {
        return alertReceiverMapper.selectById(id);
    }

    @Override
    public PageResult<AlertReceiverDO> getReceiverPage(AlertReceiverPageReqVO reqVO) {
        return alertReceiverMapper.selectPage(reqVO);
    }

    @Override
    public List<AlertReceiverDO> getEnabledReceivers(Long storeId) {
        return alertReceiverMapper.selectEnabledByStoreId(storeId);
    }
}
