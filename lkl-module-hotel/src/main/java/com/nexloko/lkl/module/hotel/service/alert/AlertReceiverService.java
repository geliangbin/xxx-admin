package com.nexloko.lkl.module.hotel.service.alert;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.alert.vo.AlertReceiverSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.alert.AlertReceiverDO;

import java.util.List;

public interface AlertReceiverService {
    Long createReceiver(AlertReceiverSaveReqVO reqVO);
    void updateReceiver(AlertReceiverSaveReqVO reqVO);
    void deleteReceiver(Long id);
    AlertReceiverDO getReceiver(Long id);
    PageResult<AlertReceiverDO> getReceiverPage(AlertReceiverPageReqVO reqVO);
    List<AlertReceiverDO> getEnabledReceivers(Long storeId);
}
