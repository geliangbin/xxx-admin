package com.nexloko.lkl.module.hotel.service.app.card;


import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.DeleteProductionCardRespVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;

import java.util.List;

/**
 * 卡片 Service 接口
 *
 */
public interface CardService {


    DeleteProductionCardRespVO buildCard(RoomExtension extension);

    Boolean cardCallBack(CardRecordDO cardRecord);


}