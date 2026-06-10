package com.nexloko.lkl.module.hotel.service.beancomm;

import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommPlugCardControlReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.BeancommRemoteControlRespVO;

public interface BeancommOpenService {

    /**
     * 远程控制插卡取电：true=通电，false=断电。
     */
    BeancommRemoteControlRespVO controlPlugCard(BeancommPlugCardControlReqVO reqVO);

    /**
     * 查询当前房间插卡取电状态。
     */
    BeancommRemoteControlRespVO getPlugCardStatus(Long storeId, Long roomId, Long orderId, Integer positionNo);
}
