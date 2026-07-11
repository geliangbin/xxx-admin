package com.nexloko.lkl.module.hotel.service.cardrecord;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_NOT_ALLOW_DELETE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_NOT_ALLOW_UPDATE;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.CARD_RECORD_NOT_EXISTS;

/**
 * 酒店制卡记录 Service 实现类
 *
 * <p>制卡记录属于业务流水：由制卡/清卡动作自动产生，不允许在列表页手工修改或删除。</p>
 *
 * @author jack
 */
@Service
@Validated
public class CardRecordServiceImpl implements CardRecordService {

    @Resource
    private CardRecordMapper cardRecordMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Override
    public Long createCardRecord(CardRecordSaveReqVO createReqVO) {
        CardRecordDO cardRecord = BeanUtils.toBean(createReqVO, CardRecordDO.class);
        cardRecordMapper.insert(cardRecord);
        return cardRecord.getId();
    }

    @Override
    public void updateCardRecord(CardRecordSaveReqVO updateReqVO) {
        // 发卡记录是审计流水，不允许通过管理后台手工修改。
        throw exception(CARD_RECORD_NOT_ALLOW_UPDATE);
    }

    @Override
    public void deleteCardRecord(Long id) {
        // 发卡记录是审计流水，不允许通过管理后台手工删除。
        throw exception(CARD_RECORD_NOT_ALLOW_DELETE);
    }

    @Override
    public void deleteCardRecordListByIds(List<Long> ids) {
        // 发卡记录是审计流水，不允许通过管理后台批量删除。
        throw exception(CARD_RECORD_NOT_ALLOW_DELETE);
    }

    private void validateCardRecordExists(Long id) {
        if (cardRecordMapper.selectById(id) == null) {
            throw exception(CARD_RECORD_NOT_EXISTS);
        }
    }

    @Override
    public CardRecordDO getCardRecord(Long id) {
        validateCardRecordExists(id);
        CardRecordDO cardRecord = cardRecordMapper.selectById(id);
        fillDisplayFields(Collections.singletonList(cardRecord));
        return cardRecord;
    }

    @Override
    public PageResult<CardRecordDO> getCardRecordPage(CardRecordPageReqVO pageReqVO) {
        // 查询条件由 Mapper 在同一条 SQL 中统一组合。
        // 不再先使用 like 查询订单/房间并转换成 ID 集合，避免模糊匹配扩大结果范围，
        // 也避免“预查询结果”和最终分页 SQL 的条件口径不一致。
        PageResult<CardRecordDO> pageResult = cardRecordMapper.selectPage(pageReqVO);
        fillDisplayFields(pageResult.getList());
        return pageResult;
    }

    /**
     * 补充列表展示字段：订单号、真实房间号、房间名称。
     */
    private void fillDisplayFields(List<CardRecordDO> list) {
        if (CollUtil.isEmpty(list)) {
            return;
        }

        Map<Long, RoomDO> roomMap = buildRoomMap(list);
        Map<Long, LiveOrderDO> orderMap = buildOrderMap(list);

        for (CardRecordDO record : list) {
            if (record == null) {
                continue;
            }

            record.setOperator(resolveOperator(record));

            RoomDO room = roomMap.get(record.getRoomId());
            if (room != null) {
                record.setRoomNickNum(room.getNickNum());
                record.setRoomNum(room.getNum());
                record.setRoomNo(resolveRoomNo(room));
                record.setRoomName(room.getName());
            }
            normalizeRoomDisplay(record);

            LiveOrderDO order = orderMap.get(record.getOrderId());
            if (order != null) {
                record.setOrderCode(StrUtil.blankToDefault(order.getCode(), String.valueOf(order.getId())));
            }
        }
    }

    private Map<Long, RoomDO> buildRoomMap(List<CardRecordDO> list) {
        List<Long> roomIds = list.stream()
                .map(CardRecordDO::getRoomId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(roomIds)) {
            return new HashMap<>();
        }

        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .in(RoomDO::getId, roomIds)
                .eq(RoomDO::getDeleted, false));

        if (CollUtil.isEmpty(rooms)) {
            return new HashMap<>();
        }

        return rooms.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(RoomDO::getId, Function.identity(), (oldValue, newValue) -> oldValue));
    }

    private Map<Long, LiveOrderDO> buildOrderMap(List<CardRecordDO> list) {
        List<Long> orderIds = list.stream()
                .map(CardRecordDO::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        if (CollUtil.isEmpty(orderIds)) {
            return new HashMap<>();
        }

        List<LiveOrderDO> orders = liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .in(LiveOrderDO::getId, orderIds)
                .eq(LiveOrderDO::getDeleted, false));

        if (CollUtil.isEmpty(orders)) {
            return new HashMap<>();
        }

        return orders.stream()
                .filter(item -> item.getId() != null)
                .collect(Collectors.toMap(LiveOrderDO::getId, Function.identity(), (oldValue, newValue) -> oldValue));
    }

    /**
     * 关联查询已经把 nickNum/num/name 带回来时，这里做一次兜底归一。
     * 这样即使 h_room.nickNum 为空，页面也不会退回展示 h_card_record.roomId。
     */
    private void normalizeRoomDisplay(CardRecordDO record) {
        if (record == null || StrUtil.isNotBlank(record.getRoomNo())) {
            return;
        }
        if (StrUtil.isNotBlank(record.getRoomNickNum())) {
            record.setRoomNo(record.getRoomNickNum());
            return;
        }
        if (StrUtil.isNotBlank(record.getRoomNum())) {
            record.setRoomNo(record.getRoomNum());
            return;
        }
        if (StrUtil.isNotBlank(record.getRoomName())) {
            record.setRoomNo(record.getRoomName());
        }
    }

    private String resolveOperator(CardRecordDO record) {
        if (record == null) {
            return null;
        }
        if (StrUtil.isNotBlank(record.getUpdater())) {
            return record.getUpdater();
        }
        return record.getCreator();
    }

    private String resolveRoomNo(RoomDO room) {
        if (room == null) {
            return null;
        }
        if (StrUtil.isNotBlank(room.getNickNum())) {
            return room.getNickNum();
        }
        if (StrUtil.isNotBlank(room.getNum())) {
            return room.getNum();
        }
        if (StrUtil.isNotBlank(room.getName())) {
            return room.getName();
        }
        return room.getId() == null ? null : String.valueOf(room.getId());
    }

}
