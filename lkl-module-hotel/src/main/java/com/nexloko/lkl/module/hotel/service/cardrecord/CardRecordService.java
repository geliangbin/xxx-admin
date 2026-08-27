package com.nexloko.lkl.module.hotel.service.cardrecord;

import java.time.LocalDateTime;
import java.util.*;
import javax.validation.*;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;

/**
 * 酒店制卡记录 Service 接口
 *
 * @author jack
 */
public interface CardRecordService {

    /**
     * 创建酒店制卡记录
     *
     * @param createReqVO 创建信息
     * @return 编号
     */
    Long createCardRecord(@Valid CardRecordSaveReqVO createReqVO);

    /**
     * 更新酒店制卡记录
     *
     * @param updateReqVO 更新信息
     */
    void updateCardRecord(@Valid CardRecordSaveReqVO updateReqVO);

    /**
     * 删除酒店制卡记录
     *
     * @param id 编号
     */
    void deleteCardRecord(Long id);

    /**
     * 删除酒店制卡记录
     *
     * @param id 编号
     */
    void deleteCardRecordNew(Long id);

    /**
    * 批量删除酒店制卡记录
    *
    * @param ids 编号
    */
    void deleteCardRecordListByIds(List<Long> ids);

    /**
     * 获得酒店制卡记录
     *
     * @param id 编号
     * @return 酒店制卡记录
     */
    CardRecordDO getCardRecord(Long id);

    /**
     * 获得酒店制卡记录分页
     *
     * @param pageReqVO 分页查询
     * @return 酒店制卡记录分页
     */
    PageResult<CardRecordDO> getCardRecordPage(CardRecordPageReqVO pageReqVO);


    /**
     * 获得卡信息记录
     *
     * @param mac
     * @return 酒店制卡记录
     */
    CardRecordDO getCardRecordByCardNumber(String storeId,String mac);

    /**
     * 刷新已经超过有效截止时间的生效中卡片。
     *
     * @param now 当前时间
     * @return 更新数量
     */
    int expireEffectiveCards(LocalDateTime now);
}
