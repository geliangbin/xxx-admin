package com.nexloko.lkl.module.hotel.service.app.card;


import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.DeleteProductionCardRespVO;
import com.nexloko.lkl.module.hotel.controller.app.card.vo.RoomExtension;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;

/**
 * 卡片 Service 接口
 *
 */
public interface CardService {


    DeleteProductionCardRespVO buildCard(RoomExtension extension);

    Boolean cardCallBack(CardRecordDO cardRecord);


    /**
     * 更新门店基准ID(挂失卡)
     * @param storeId 门店ID
     * @param cardType 通卡类型：floor-楼层卡, building-楼栋卡, all-全通卡
     * @return 更新后的基准ID
     */
    String updateBaseId(Long storeId, String cardType);


}