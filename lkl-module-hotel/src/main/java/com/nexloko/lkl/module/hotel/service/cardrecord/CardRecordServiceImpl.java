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
        prepareQueryIds(pageReqVO);

        if (isKeywordQueryNoMatch(pageReqVO)) {
            return PageResult.empty();
        }

        PageResult<CardRecordDO> pageResult = cardRecordMapper.selectPage(pageReqVO);
        fillDisplayFields(pageResult.getList());
        return pageResult;
    }

    /**
     * 将前端传入的“订单号/订单ID”“房间号”转换成 h_card_record 可查询的 orderId / roomId 集合。
     */
    private void prepareQueryIds(CardRecordPageReqVO pageReqVO) {
        List<Long> roomIds = queryRoomIds(pageReqVO.getStoreId(), pageReqVO.getRoomNo());
        if (roomIds != null) {
            pageReqVO.setRoomIds(roomIds);
        }

        List<Long> orderIds = queryOrderIds(pageReqVO.getStoreId(), pageReqVO.getOrderKeyword());
        if (orderIds != null) {
            pageReqVO.setOrderIds(orderIds);
        }
    }

    /**
     * 有关键字查询，并且已经确认没有匹配 ID 时，直接返回空分页，避免查出全部数据。
     */
    private boolean isKeywordQueryNoMatch(CardRecordPageReqVO pageReqVO) {
        return (StrUtil.isNotBlank(pageReqVO.getRoomNo()) && CollUtil.isEmpty(pageReqVO.getRoomIds()))
                || (StrUtil.isNotBlank(pageReqVO.getOrderKeyword()) && CollUtil.isEmpty(pageReqVO.getOrderIds()));
    }

    private List<Long> queryRoomIds(Long storeId, String roomNo) {
        String keyword = StrUtil.trimToNull(roomNo);
        if (StrUtil.isBlank(keyword)) {
            return null;
        }

        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(storeId != null, RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .and(q -> q.like(RoomDO::getNickNum, keyword)
                        .or()
                        .like(RoomDO::getNum, keyword)
                        .or()
                        .like(RoomDO::getName, keyword)));

        if (CollUtil.isEmpty(rooms)) {
            return Collections.emptyList();
        }

        return rooms.stream()
                .map(RoomDO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    private List<Long> queryOrderIds(Long storeId, String orderKeyword) {
        String keyword = StrUtil.trimToNull(orderKeyword);
        if (StrUtil.isBlank(keyword)) {
            return null;
        }

        Long numericOrderId = parsePositiveLong(keyword);

        List<LiveOrderDO> orders = liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .eq(storeId != null, LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .and(q -> {
                    q.like(LiveOrderDO::getCode, keyword);
                    if (numericOrderId != null) {
                        q.or().eq(LiveOrderDO::getId, numericOrderId);
                    }
                }));

        if (CollUtil.isEmpty(orders)) {
            return Collections.emptyList();
        }

        return orders.stream()
                .map(LiveOrderDO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
    }

    private Long parsePositiveLong(String value) {
        if (StrUtil.isBlank(value) || !value.matches("\\d+")) {
            return null;
        }

        try {
            Long result = Long.valueOf(value);
            return result > 0 ? result : null;
        } catch (NumberFormatException ex) {
            return null;
        }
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
