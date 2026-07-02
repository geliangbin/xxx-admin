package com.nexloko.lkl.module.hotel.service.app.card;


import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;

import java.util.List;
import java.util.Map;

/**
 * 卡片 Service 接口
 *
 */
public interface CardService {


    Map<String, Object> buildCard(RoomExtension extension);

    Boolean cardCallBack(CardRecordDO cardRecord);


}