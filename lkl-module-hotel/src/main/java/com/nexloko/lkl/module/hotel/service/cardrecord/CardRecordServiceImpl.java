package com.nexloko.lkl.module.hotel.service.cardrecord;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.module.hotel.constant.CardRecordStatusConstants;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.cardrecord.vo.CardRecordSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.cardrecord.CardRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import com.nexloko.lkl.module.hotel.util.CardExpiryTime;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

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
    private UserStoreService userStoreService;

    @Resource
    private CardRecordMapper cardRecordMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Override
    public int expireEffectiveCards(LocalDateTime now) {
        LocalDateTime executeTime = now == null ? CardExpiryTime.now() : now;
        return cardRecordMapper.expireEffectiveCards(executeTime, "system");
    }

    @Override
    public Long createCardRecord(CardRecordSaveReqVO createReqVO) {
        requireStorePermission(createReqVO.getStoreId());
        if (createReqVO.getRoomId() != null) {
            RoomDO room = roomMapper.selectById(createReqVO.getRoomId());
            if (room == null || Boolean.TRUE.equals(room.getDeleted())
                    || !Objects.equals(room.getStoreId(), createReqVO.getStoreId())) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
        if (createReqVO.getOrderId() != null) {
            LiveOrderDO order = liveOrderMapper.selectById(createReqVO.getOrderId());
            if (order == null || Boolean.TRUE.equals(order.getDeleted())
                    || !Objects.equals(order.getStoreId(), createReqVO.getStoreId())
                    || (createReqVO.getRoomId() != null
                    && !Objects.equals(order.getRoomId(), createReqVO.getRoomId()))) {
                throw exception(SELF_IOT_STORE_FORBIDDEN);
            }
        }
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

    /**
     * b端小程序运行删除
     * @param id
     */
    @Override
    public void deleteCardRecordNew(Long id) {
        CardRecordDO record = getAuthorizedRecord(id);
        cardRecordMapper.update(null, new LambdaUpdateWrapper<CardRecordDO>()
                .eq(CardRecordDO::getId, id)
                .eq(CardRecordDO::getStoreId, record.getStoreId())
                .set(CardRecordDO::getDeleted, true));
    }

    @Override
    public void deleteCardRecordListByIds(List<Long> ids) {
        // 发卡记录是审计流水，不允许通过管理后台批量删除。
        throw exception(CARD_RECORD_NOT_ALLOW_DELETE);
    }

    private void requireStorePermission(Long storeId) {
        if (storeId == null || !userStoreService.hasStorePermission(storeId)) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private CardRecordDO getAuthorizedRecord(Long id) {
        CardRecordDO record = cardRecordMapper.selectById(id);
        if (record == null) {
            throw exception(CARD_RECORD_NOT_EXISTS);
        }
        requireStorePermission(record.getStoreId());
        return record;
    }

    @Override
    public CardRecordDO getCardRecord(Long id) {
        CardRecordDO cardRecord = getAuthorizedRecord(id);
        fillDisplayFields(Collections.singletonList(cardRecord), CardExpiryTime.now());
        return cardRecord;
    }

    @Override
    public CardRecordDO getCardRecordByCardNumber(String storeId,String cardNumber) {
        Long targetStoreId;
        try {
            targetStoreId = Long.valueOf(storeId);
        } catch (RuntimeException e) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        requireStorePermission(targetStoreId);
        CardRecordDO cardRecord = cardRecordMapper.selectLatestByCardNumber(storeId,cardNumber);
        if (cardRecord == null) {
            return new CardRecordDO();
        }
        if (!Objects.equals(targetStoreId, cardRecord.getStoreId())) {
            throw exception(SELF_IOT_STORE_FORBIDDEN);
        }
        List<CardRecordDO> list = new ArrayList<>();
        list.add(cardRecord);
        fillDisplayFields(list, CardExpiryTime.now());
        return CollUtil.isEmpty(list) ? new CardRecordDO() : list.get(0);
    }

    @Override
    public PageResult<CardRecordDO> getCardRecordPage(CardRecordPageReqVO pageReqVO) {
        // 查询条件由 Mapper 在同一条 SQL 中统一组合。
        // 不再先使用 like 查询订单/房间并转换成 ID 集合，避免模糊匹配扩大结果范围，
        // 也避免“预查询结果”和最终分页 SQL 的条件口径不一致。
        List<Long> storeIds = null;
        if (pageReqVO.getStoreId() != null) {
            requireStorePermission(pageReqVO.getStoreId());
        } else if (!userStoreService.hasGlobalStoreAccess()) {
            storeIds = userStoreService.getLoginAuthorizedStoreIds();
            if (CollUtil.isEmpty(storeIds)) {
                return PageResult.empty();
            }
        }
        LocalDateTime now = CardExpiryTime.now();
        PageResult<CardRecordDO> pageResult = cardRecordMapper.selectPageInStores(pageReqVO, storeIds, now);
        fillDisplayFields(pageResult.getList(), now);
        return pageResult;
    }

    /**
     * 补充列表展示字段：订单号、真实房间号、房间名称。
     */
    private void fillDisplayFields(List<CardRecordDO> list, LocalDateTime now) {
        if (CollUtil.isEmpty(list)) {
            return;
        }

        Map<Long, RoomDO> roomMap = buildRoomMap(list);
        Map<Long, LiveOrderDO> orderMap = buildOrderMap(list);


        Map<Long, BuildDO> buildMap = build_buildFloorNameMap(list, roomMap);
        Map<Long, FloorDO> floorMap = buildFloorMap(list, roomMap);

        for (CardRecordDO record : list) {
            if (record == null) {
                continue;
            }

            if (CardRecordStatusConstants.EFFECTIVE.equals(record.getStatus())
                    && record.getValidTime() != null && !record.getValidTime().isAfter(now)) {
                record.setStatus(CardRecordStatusConstants.EXPIRED);
            }

            String floorArr = record.getFloorArr();
            if (StrUtil.isNotBlank(floorArr)) {
                String floorArrName = convertFloorArrToNames(floorArr, record.getStoreId(), buildMap, floorMap);
                record.setFloorArrName(floorArrName);
            }

            String buildArr = record.getBuildArr();
            if (StrUtil.isNotBlank(buildArr)) {
                String buildArrName = convertBuildArrToNames(buildArr, record.getStoreId(), buildMap);
                record.setBuildArrName(buildArrName);
            }

            record.setOperator(resolveOperator(record));
            RoomDO room = roomMap.get(record.getRoomId());
            if (record.getStoreId() != null && room != null
                    && Objects.equals(room.getStoreId(), record.getStoreId())) {
                record.setRoomNickNum(room.getNickNum());
                record.setRoomNum(room.getNum());
                record.setRoomNo(resolveRoomNo(room));
                record.setRoomName(room.getName());
                // 普通房卡通过所属楼栋/楼层取名称，不能用楼栋或楼层 ID 查询房间 Map。
                if (StrUtil.isBlank(buildArr)) {
                    BuildDO build = buildMap.get(room.getBuildId());
                    record.setBuildArrName(build != null && Objects.equals(build.getStoreId(), record.getStoreId())
                            ? build.getName() : null);
                }
                if (StrUtil.isBlank(floorArr)) {
                    FloorDO floor = floorMap.get(room.getFloorId());
                    record.setFloorArrName(floor != null && Objects.equals(floor.getStoreId(), record.getStoreId())
                            && room.getBuildId() != null && Objects.equals(floor.getBuildId(), room.getBuildId())
                            ? floor.getName() : null);
                }
            }


            normalizeRoomDisplay(record);

            LiveOrderDO order = orderMap.get(record.getOrderId());
            if (order != null && Objects.equals(order.getStoreId(), record.getStoreId())) {
                record.setOrderCode(StrUtil.blankToDefault(order.getCode(), String.valueOf(order.getId())));
            }
        }
    }


    private Map<Long, BuildDO> build_buildFloorNameMap(List<CardRecordDO> list, Map<Long, RoomDO> roomMap) {
        Set<Long> buildIds = new HashSet<>();
        for (CardRecordDO record : list) {
            if (record == null) {
                continue;
            }
            RoomDO room = roomMap.get(record.getRoomId());
            if (record.getStoreId() != null && room != null
                    && Objects.equals(room.getStoreId(), record.getStoreId()) && room.getBuildId() != null) {
                buildIds.add(room.getBuildId());
            }
            String floorArr = record.getFloorArr();
            String buildArr = record.getBuildArr();

            if (StrUtil.isNotBlank(floorArr)) {
                for (String item : floorArr.split(",")) {
                    if (item.contains("-")) {
                        try {
                            buildIds.add(Long.parseLong(item.split("-")[0]));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }

            if (StrUtil.isNotBlank(buildArr)) {
                for (String item : buildArr.split(",")) {
                    try {
                        buildIds.add(Long.parseLong(item));
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        Set<Long> storeIds = recordStoreIds(list);
        if (buildIds.isEmpty() || storeIds.isEmpty()) {
            return new HashMap<>();
        }

        List<BuildDO> builds = buildMapper.selectList(
                new LambdaQueryWrapper<BuildDO>().in(BuildDO::getId, buildIds)
                        .in(BuildDO::getStoreId, storeIds));
        return builds.stream().collect(Collectors.toMap(BuildDO::getId, Function.identity()));
    }

    private Map<Long, FloorDO> buildFloorMap(List<CardRecordDO> list, Map<Long, RoomDO> roomMap) {
        Set<Long> floorIds = new HashSet<>();
        for (CardRecordDO record : list) {
            if (record == null) {
                continue;
            }
            RoomDO room = roomMap.get(record.getRoomId());
            if (record.getStoreId() != null && room != null
                    && Objects.equals(room.getStoreId(), record.getStoreId()) && room.getFloorId() != null) {
                floorIds.add(room.getFloorId());
            }
            String floorArr = record.getFloorArr();
            if (StrUtil.isNotBlank(floorArr)) {
                for (String item : floorArr.split(",")) {
                    if (item.contains("-")) {
                        try {
                            floorIds.add(Long.parseLong(item.split("-")[1]));
                        } catch (Exception ignored) {
                        }
                    }
                }
            }
        }

        Set<Long> storeIds = recordStoreIds(list);
        if (floorIds.isEmpty() || storeIds.isEmpty()) {
            return new HashMap<>();
        }

        List<FloorDO> floors = floorMapper.selectList(
                new LambdaQueryWrapper<FloorDO>().in(FloorDO::getId, floorIds)
                        .in(FloorDO::getStoreId, storeIds));
        return floors.stream().collect(Collectors.toMap(FloorDO::getId, Function.identity()));
    }

    private String convertFloorArrToNames(String floorArr, Long storeId,
                                          Map<Long, BuildDO> buildMap, Map<Long, FloorDO> floorMap) {
        if (StrUtil.isBlank(floorArr)) {
            return "";
        }

        List<String> names = new ArrayList<>();
        for (String item : floorArr.split(",")) {
            if (StrUtil.isBlank(item) || !item.contains("-")) {
                continue;
            }
            String[] arr = item.split("-");
            if (arr.length < 2) {
                continue;
            }

            try {
                Long buildId = Long.parseLong(arr[0]);
                Long floorId = Long.parseLong(arr[1]);

                BuildDO build = buildMap.get(buildId);
                FloorDO floor = floorMap.get(floorId);

                // 多门店导出共用映射时，每条记录仍只能解析本店且楼层归属匹配的名称。
                String buildName = storeId != null && build != null && Objects.equals(build.getStoreId(), storeId)
                        ? build.getName() : "楼栋 ID " + arr[0];
                String floorName = storeId != null && floor != null && Objects.equals(floor.getStoreId(), storeId)
                        && Objects.equals(floor.getBuildId(), buildId) ? floor.getName() : "楼层 ID " + arr[1];

                names.add(buildName + "-" + floorName);
            } catch (Exception ignored) {
            }
        }

        return String.join(",", names);
    }

    private String convertBuildArrToNames(String buildArr, Long storeId, Map<Long, BuildDO> buildMap) {
        if (StrUtil.isBlank(buildArr)) {
            return "";
        }

        List<String> names = new ArrayList<>();
        for (String item : buildArr.split(",")) {
            if (StrUtil.isBlank(item)) {
                continue;
            }
            try {
                Long buildId = Long.parseLong(item);
                BuildDO build = buildMap.get(buildId);
                names.add(storeId != null && build != null && Objects.equals(build.getStoreId(), storeId)
                        ? build.getName() : "楼栋 ID " + item);
            } catch (Exception ignored) {
                names.add("原始值：" + item);
            }
        }

        return String.join(",", names);
    }

    private Set<Long> recordStoreIds(List<CardRecordDO> list) {
        return list.stream().filter(Objects::nonNull).map(CardRecordDO::getStoreId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private Map<Long, RoomDO> buildRoomMap(List<CardRecordDO> list) {
        List<Long> roomIds = list.stream()
                .filter(Objects::nonNull)
                .map(CardRecordDO::getRoomId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Set<Long> storeIds = recordStoreIds(list);
        if (CollUtil.isEmpty(roomIds) || storeIds.isEmpty()) {
            return new HashMap<>();
        }

        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .in(RoomDO::getId, roomIds)
                .in(RoomDO::getStoreId, storeIds)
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
                .filter(Objects::nonNull)
                .map(CardRecordDO::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        Set<Long> storeIds = recordStoreIds(list);
        if (CollUtil.isEmpty(orderIds) || storeIds.isEmpty()) {
            return new HashMap<>();
        }

        List<LiveOrderDO> orders = liveOrderMapper.selectList(new LambdaQueryWrapper<LiveOrderDO>()
                .in(LiveOrderDO::getId, orderIds)
                .in(LiveOrderDO::getStoreId, storeIds)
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