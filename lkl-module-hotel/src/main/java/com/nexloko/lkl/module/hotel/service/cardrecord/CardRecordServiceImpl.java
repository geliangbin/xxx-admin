package com.nexloko.lkl.module.hotel.service.cardrecord;

import cn.hutool.core.collection.CollUtil;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import org.springframework.validation.annotation.Validated;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;

import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.convertList;
import static com.nexloko.lkl.framework.common.util.collection.CollectionUtils.diffList;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 酒店制卡记录 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
public class CardRecordServiceImpl implements CardRecordService {

    @Resource
    private CardRecordMapper cardRecordMapper;

    @Override
    public Long createCardRecord(CardRecordSaveReqVO createReqVO) {
        // 插入
        CardRecordDO cardRecord = BeanUtils.toBean(createReqVO, CardRecordDO.class);
        cardRecordMapper.insert(cardRecord);

        // 返回
        return cardRecord.getId();
    }

    @Override
    public void updateCardRecord(CardRecordSaveReqVO updateReqVO) {
        // 校验存在
        validateCardRecordExists(updateReqVO.getId());
        // 更新
        CardRecordDO updateObj = BeanUtils.toBean(updateReqVO, CardRecordDO.class);
        cardRecordMapper.updateById(updateObj);
    }

    @Override
    public void deleteCardRecord(Long id) {
        // 校验存在
        validateCardRecordExists(id);
        // 删除
        cardRecordMapper.deleteById(id);
    }

    @Override
        public void deleteCardRecordListByIds(List<Long> ids) {
        // 删除
        cardRecordMapper.deleteByIds(ids);
        }


    private void validateCardRecordExists(Long id) {
        if (cardRecordMapper.selectById(id) == null) {
            throw exception(CARD_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public CardRecordDO getCardRecord(Long id) {
        return cardRecordMapper.selectById(id);
    }

    @Override
    public PageResult<CardRecordDO> getCardRecordPage(CardRecordPageReqVO pageReqVO) {
        return cardRecordMapper.selectPage(pageReqVO);
    }

}