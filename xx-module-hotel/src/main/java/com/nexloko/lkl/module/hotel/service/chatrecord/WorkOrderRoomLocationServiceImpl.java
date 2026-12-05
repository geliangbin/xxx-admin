package com.nexloko.lkl.module.hotel.service.chatrecord;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto.WorkOrderRoomLocationRespDTO;
import com.nexloko.lkl.module.hotel.controller.admin.chatrecord.dto.WorkOrderSessionRespDTO;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 工单房间位置 Service 实现。
 *
 * 重点：
 * 1. 不使用 XML；
 * 2. 不使用 @Select；
 * 3. 全部使用 MyBatis-Plus BaseMapper + LambdaQueryWrapper；
 * 4. 多表关系在 Java 代码中组装；
 * 5. 支持根据手机号、聊天记录、工单会话查询楼栋、楼层、房间信息。
 */
@Service
public class WorkOrderRoomLocationServiceImpl implements WorkOrderRoomLocationService {

    @Resource
    private RoomExtensionMapper roomExtensionMapper;

    @Resource
    private ChatRecordMapper chatRecordMapper;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private BuildMapper buildMapper;

    /**
     * 添加客需工单。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addRoomExtension(RoomExtensionDO roomExtension) {
        checkAddRoomExtensionParam(roomExtension);

        Long storeId = roomExtension.getStoreId();
        Long orderId = roomExtension.getOrderId();
        Long roomId = roomExtension.getRoomId();
        Integer type = roomExtension.getType();

        RoomDO room = roomMapper.selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));

        if (room == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_200);
        }

        Long count = roomExtensionMapper.selectCount(new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getOrderId, orderId)
                .eq(RoomExtensionDO::getRoomId, roomId)
                .eq(RoomExtensionDO::getType, type)
                .eq(RoomExtensionDO::getStatus, 0)
                .eq(RoomExtensionDO::getDeleted, false));

        if (count != null && count > 0) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_201);
        }

        LocalDateTime now = LocalDateTime.now();

        roomExtension.setStatus(0);
        roomExtension.setCreateTime(now);

        int insertExtensionCount = roomExtensionMapper.insert(roomExtension);
        if (insertExtensionCount <= 0 || roomExtension.getId() == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_202);
        }

        ChatRecordDO chatRecord = new ChatRecordDO();

        chatRecord.setRequestId(roomExtension.getId());
        chatRecord.setStoreId(storeId);
        chatRecord.setOrderId(orderId);
        chatRecord.setPhone(roomExtension.getSubmitPhone());

        // 0 = 前台发送，1 = 客户发送
        chatRecord.setType(1);

        // 0 = 文本聊天，1 = 工单，2 = 文件，3 = 图片
        chatRecord.setMessageType(1);

        // 0 = 未读 / 待处理
        chatRecord.setStatus(0);

        chatRecord.setText(getRoomExtensionTypeName(type));
        chatRecord.setCreateTime(now);

        int insertChatCount = chatRecordMapper.insert(chatRecord);
        if (insertChatCount <= 0) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_203);
        }
    }

    /**
     * 根据手机号查询工单房间位置。
     */
    @Override
    public List<WorkOrderRoomLocationRespDTO> getRoomLocationByPhone(Long storeId, String phone) {
        if (storeId == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_204);
        }
        if (!StringUtils.hasText(phone)) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_205);
        }

        String queryPhone = phone.trim();

        List<RoomExtensionDO> extensionList = roomExtensionMapper.selectList(new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getSubmitPhone, queryPhone)
                .eq(RoomExtensionDO::getDeleted, false)
                .orderByDesc(RoomExtensionDO::getCreateTime));

        if (CollectionUtils.isEmpty(extensionList)) {
            return Collections.emptyList();
        }

        List<Long> extensionIdList = new ArrayList<>();
        for (RoomExtensionDO extension : extensionList) {
            if (extension != null && extension.getId() != null) {
                extensionIdList.add(extension.getId());
            }
        }

        if (CollectionUtils.isEmpty(extensionIdList)) {
            return Collections.emptyList();
        }

        List<ChatRecordDO> chatRecordList = selectChatRecordsByRequestIds(extensionIdList);

        if (CollectionUtils.isEmpty(chatRecordList)) {
            return Collections.emptyList();
        }

        List<ChatRecordDO> filteredChatList = new ArrayList<>();
        for (ChatRecordDO chatRecord : chatRecordList) {
            if (chatRecord == null) {
                continue;
            }
            if (!queryPhone.equals(chatRecord.getPhone())) {
                continue;
            }
            filteredChatList.add(chatRecord);
        }

        if (CollectionUtils.isEmpty(filteredChatList)) {
            return Collections.emptyList();
        }

        sortChatRecordDesc(filteredChatList);

        WorkOrderJoinData joinData = buildJoinData(extensionList);

        List<WorkOrderRoomLocationRespDTO> resultList = new ArrayList<>();
        for (ChatRecordDO chatRecord : filteredChatList) {
            WorkOrderRoomLocationRespDTO dto = buildRoomLocationDTO(chatRecord, joinData);
            if (dto != null) {
                resultList.add(dto);
            }
        }

        return resultList;
    }

    /**
     * 根据聊天记录ID查询工单房间位置。
     */
    @Override
    public WorkOrderRoomLocationRespDTO getRoomLocationByChatId(Long chatId) {
        if (chatId == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_206);
        }

        ChatRecordDO chatRecord = chatRecordMapper.selectById(chatId);
        if (chatRecord == null) {
            return null;
        }

        if (chatRecord.getRequestId() == null) {
            return null;
        }

        RoomExtensionDO extension = roomExtensionMapper.selectOne(new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getId, chatRecord.getRequestId())
                .eq(RoomExtensionDO::getDeleted, false)
                .last("LIMIT 1"));

        if (extension == null) {
            return null;
        }

        List<RoomExtensionDO> extensionList = new ArrayList<>();
        extensionList.add(extension);

        WorkOrderJoinData joinData = buildJoinData(extensionList);

        return buildRoomLocationDTO(chatRecord, joinData);
    }

    /**
     * 查询工单会话列表。
     *
     * 说明：
     * 1. 这里按照工单维度查询；
     * 2. 一个手机号只保留最新一条会话；
     * 3. 返回楼栋、楼层、房间；
     * 4. keyword 支持搜索手机号、房间号、楼栋、楼层。
     */
    @Override
    public List<WorkOrderSessionRespDTO> getWorkOrderSessionList(Long storeId, String keyword) {
        if (storeId == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_204);
        }

        List<RoomExtensionDO> extensionList = roomExtensionMapper.selectList(new LambdaQueryWrapper<RoomExtensionDO>()
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getDeleted, false)
                .orderByDesc(RoomExtensionDO::getCreateTime));

        if (CollectionUtils.isEmpty(extensionList)) {
            return Collections.emptyList();
        }

        List<Long> extensionIdList = new ArrayList<>();
        for (RoomExtensionDO extension : extensionList) {
            if (extension != null && extension.getId() != null) {
                extensionIdList.add(extension.getId());
            }
        }

        if (CollectionUtils.isEmpty(extensionIdList)) {
            return Collections.emptyList();
        }

        List<ChatRecordDO> chatRecordList = selectChatRecordsByRequestIds(extensionIdList);

        if (CollectionUtils.isEmpty(chatRecordList)) {
            return Collections.emptyList();
        }

        sortChatRecordDesc(chatRecordList);

        WorkOrderJoinData joinData = buildJoinData(extensionList);

        Map<String, WorkOrderSessionRespDTO> latestSessionMap = new LinkedHashMap<>();
        Map<String, Integer> unreadCountMap = new HashMap<>();

        for (ChatRecordDO chatRecord : chatRecordList) {
            if (chatRecord == null) {
                continue;
            }

            String phone = chatRecord.getPhone();
            if (!StringUtils.hasText(phone)) {
                continue;
            }

            WorkOrderRoomLocationRespDTO locationDTO = buildRoomLocationDTO(chatRecord, joinData);
            if (locationDTO == null) {
                continue;
            }

            if (isUnreadCustomerMessage(chatRecord)) {
                Integer oldCount = unreadCountMap.get(phone);
                unreadCountMap.put(phone, oldCount == null ? 1 : oldCount + 1);
            }

            if (!latestSessionMap.containsKey(phone)) {
                WorkOrderSessionRespDTO sessionDTO = buildSessionDTO(locationDTO);
                latestSessionMap.put(phone, sessionDTO);
            }
        }

        if (latestSessionMap.isEmpty()) {
            return Collections.emptyList();
        }

        List<WorkOrderSessionRespDTO> sessionList = new ArrayList<>(latestSessionMap.values());

        for (WorkOrderSessionRespDTO session : sessionList) {
            Integer unreadCount = unreadCountMap.get(session.getPhone());
            session.setUnreadCount(unreadCount == null ? 0 : unreadCount);
        }

        if (StringUtils.hasText(keyword)) {
            sessionList = filterSessionListByKeyword(sessionList, keyword.trim());
        }

        return sessionList;
    }

    /**
     * 参数校验。
     */
    private void checkAddRoomExtensionParam(RoomExtensionDO roomExtension) {
        if (roomExtension == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_207);
        }

        if (roomExtension.getStoreId() == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_204);
        }

        if (roomExtension.getOrderId() == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_208);
        }

        if (roomExtension.getRoomId() == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_209);
        }

        if (roomExtension.getType() == null) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_210);
        }

        if (!StringUtils.hasText(roomExtension.getSubmitPhone())) {
            throw exception(HOTEL_WORK_ORDER_ROOM_LOCATION_211);
        }
    }

    /**
     * 批量查询聊天记录。
     *
     * 注意：
     * 1. MySQL IN 参数过多可能会有问题，所以这里做分批；
     * 2. 每批 500 条，避免 SQL 过长；
     * 3. 这里不使用 XML，全部通过 MyBatis-Plus 查询。
     */
    private List<ChatRecordDO> selectChatRecordsByRequestIds(List<Long> requestIdList) {
        if (CollectionUtils.isEmpty(requestIdList)) {
            return Collections.emptyList();
        }

        List<ChatRecordDO> resultList = new ArrayList<>();

        int batchSize = 500;
        int total = requestIdList.size();

        for (int fromIndex = 0; fromIndex < total; fromIndex += batchSize) {
            int toIndex = Math.min(fromIndex + batchSize, total);
            List<Long> subList = requestIdList.subList(fromIndex, toIndex);

            if (CollectionUtils.isEmpty(subList)) {
                continue;
            }

            List<ChatRecordDO> batchList = chatRecordMapper.selectList(new LambdaQueryWrapper<ChatRecordDO>()
                    .in(ChatRecordDO::getRequestId, subList)
                    .isNotNull(ChatRecordDO::getRequestId)
                    .eq(ChatRecordDO::getDeleted, false));

            if (!CollectionUtils.isEmpty(batchList)) {
                resultList.addAll(batchList);
            }
        }

        return resultList;
    }

    /**
     * 构建关联数据。
     *
     * 这里把工单、房间、楼栋、楼层数据统一查出来后，在 Java 内存中组装。
     */
    private WorkOrderJoinData buildJoinData(List<RoomExtensionDO> extensionList) {
        WorkOrderJoinData joinData = new WorkOrderJoinData();

        if (CollectionUtils.isEmpty(extensionList)) {
            return joinData;
        }

        for (RoomExtensionDO extension : extensionList) {
            if (extension == null || extension.getId() == null) {
                continue;
            }

            joinData.extensionMap.put(extension.getId(), extension);

            if (extension.getRoomId() != null) {
                joinData.roomIdSet.add(extension.getRoomId());
            }
        }

        if (!CollectionUtils.isEmpty(joinData.roomIdSet)) {
            List<RoomDO> roomList = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                    .in(RoomDO::getId, joinData.roomIdSet)
                    .eq(RoomDO::getDeleted, false));

            if (!CollectionUtils.isEmpty(roomList)) {
                for (RoomDO room : roomList) {
                    if (room == null || room.getId() == null) {
                        continue;
                    }

                    joinData.roomMap.put(room.getId(), room);

                    if (room.getBuildId() != null) {
                        joinData.buildIdSet.add(room.getBuildId());
                    }

                    if (room.getFloorId() != null) {
                        joinData.floorIdSet.add(room.getFloorId());
                    }
                }
            }
        }

        if (!CollectionUtils.isEmpty(joinData.buildIdSet)) {
            List<BuildDO> buildList = buildMapper.selectList(new LambdaQueryWrapper<BuildDO>()
                    .in(BuildDO::getId, joinData.buildIdSet)
                    .eq(BuildDO::getDeleted, false));

            if (!CollectionUtils.isEmpty(buildList)) {
                for (BuildDO build : buildList) {
                    if (build != null && build.getId() != null) {
                        joinData.buildMap.put(build.getId(), build);
                    }
                }
            }
        }

        if (!CollectionUtils.isEmpty(joinData.floorIdSet)) {
            List<FloorDO> floorList = floorMapper.selectList(new LambdaQueryWrapper<FloorDO>()
                    .in(FloorDO::getId, joinData.floorIdSet)
                    .eq(FloorDO::getDeleted, false));

            if (!CollectionUtils.isEmpty(floorList)) {
                for (FloorDO floor : floorList) {
                    if (floor != null && floor.getId() != null) {
                        joinData.floorMap.put(floor.getId(), floor);
                    }
                }
            }
        }

        return joinData;
    }

    /**
     * 组装房间位置 DTO。
     */
    private WorkOrderRoomLocationRespDTO buildRoomLocationDTO(ChatRecordDO chatRecord, WorkOrderJoinData joinData) {
        if (chatRecord == null || chatRecord.getRequestId() == null) {
            return null;
        }

        if (joinData == null) {
            return null;
        }

        RoomExtensionDO extension = joinData.extensionMap.get(chatRecord.getRequestId());
        if (extension == null) {
            return null;
        }

        RoomDO room = null;
        if (extension.getRoomId() != null) {
            room = joinData.roomMap.get(extension.getRoomId());
        }

        BuildDO build = null;
        FloorDO floor = null;

        if (room != null) {
            if (room.getBuildId() != null) {
                build = joinData.buildMap.get(room.getBuildId());
            }

            if (room.getFloorId() != null) {
                floor = joinData.floorMap.get(room.getFloorId());
            }
        }

        WorkOrderRoomLocationRespDTO dto = new WorkOrderRoomLocationRespDTO();

        dto.setChatId(chatRecord.getId());
        dto.setRequestId(chatRecord.getRequestId());

        dto.setStoreId(firstNotNull(chatRecord.getStoreId(), extension.getStoreId()));
        dto.setOrderId(firstNotNull(chatRecord.getOrderId(), extension.getOrderId()));

        dto.setPhone(chatRecord.getPhone());
        dto.setText(chatRecord.getText());
        dto.setChatType(chatRecord.getType());
        dto.setChatStatus(chatRecord.getStatus());
        dto.setMessageType(chatRecord.getMessageType());
        dto.setChatCreateTime(getChatTime(chatRecord));

        dto.setExtensionId(extension.getId());
        dto.setExtensionType(extension.getType());
        dto.setExtensionTypeName(getRoomExtensionTypeName(extension.getType()));
        dto.setExtensionStatus(extension.getStatus());
        dto.setExtensionStatusName(getRoomExtensionStatusName(extension.getStatus()));

        if (room != null) {
            dto.setRoomId(room.getId());
            dto.setRoomNo(room.getNickNum());
            dto.setRoomName(room.getName());
            dto.setRoomNum(room.getNum());
        }

        if (build != null) {
            dto.setBuildId(build.getId());
            dto.setBuildName(build.getName());
            dto.setBuildCode(build.getCode());
        }

        if (floor != null) {
            dto.setFloorId(floor.getId());
            dto.setFloorName(floor.getName());
            dto.setFloorNumber(floor.getFloorNumber());
        }

        dto.setRoomLocationText(buildRoomLocationText(build, floor, room));

        return dto;
    }

    /**
     * 构建会话 DTO。
     */
    private WorkOrderSessionRespDTO buildSessionDTO(WorkOrderRoomLocationRespDTO locationDTO) {
        WorkOrderSessionRespDTO dto = new WorkOrderSessionRespDTO();

        dto.setPhone(locationDTO.getPhone());
        dto.setSubtitle(StringUtils.hasText(locationDTO.getText())
                ? locationDTO.getText()
                : locationDTO.getExtensionTypeName());

        dto.setLastTime(locationDTO.getChatCreateTime());
        dto.setUnreadCount(0);

        dto.setChatId(locationDTO.getChatId());
        dto.setRequestId(locationDTO.getRequestId());
        dto.setStoreId(locationDTO.getStoreId());
        dto.setOrderId(locationDTO.getOrderId());

        dto.setExtensionType(locationDTO.getExtensionType());
        dto.setExtensionTypeName(locationDTO.getExtensionTypeName());
        dto.setExtensionStatus(locationDTO.getExtensionStatus());
        dto.setExtensionStatusName(locationDTO.getExtensionStatusName());

        dto.setRoomId(locationDTO.getRoomId());
        dto.setRoomNo(locationDTO.getRoomNo());
        dto.setRoomName(locationDTO.getRoomName());

        dto.setBuildId(locationDTO.getBuildId());
        dto.setBuildName(locationDTO.getBuildName());

        dto.setFloorId(locationDTO.getFloorId());
        dto.setFloorName(locationDTO.getFloorName());
        dto.setFloorNumber(locationDTO.getFloorNumber());

        dto.setRoomLocationText(locationDTO.getRoomLocationText());

        return dto;
    }

    /**
     * keyword 过滤。
     */
    private List<WorkOrderSessionRespDTO> filterSessionListByKeyword(List<WorkOrderSessionRespDTO> list, String keyword) {
        if (CollectionUtils.isEmpty(list)) {
            return Collections.emptyList();
        }

        if (!StringUtils.hasText(keyword)) {
            return list;
        }

        List<WorkOrderSessionRespDTO> resultList = new ArrayList<>();

        for (WorkOrderSessionRespDTO item : list) {
            if (item == null) {
                continue;
            }

            if (contains(item.getPhone(), keyword)
                    || contains(item.getRoomNo(), keyword)
                    || contains(item.getRoomName(), keyword)
                    || contains(item.getBuildName(), keyword)
                    || contains(item.getFloorName(), keyword)
                    || contains(item.getRoomLocationText(), keyword)) {
                resultList.add(item);
            }
        }

        return resultList;
    }

    /**
     * 字符串包含判断。
     */
    private boolean contains(String source, String keyword) {
        return StringUtils.hasText(source)
                && StringUtils.hasText(keyword)
                && source.contains(keyword);
    }

    /**
     * 是否是客户未读消息。
     *
     * 规则：
     * 1. type = 1 表示客户发送；
     * 2. status = 0 表示未读 / 待处理。
     */
    private boolean isUnreadCustomerMessage(ChatRecordDO chatRecord) {
        if (chatRecord == null) {
            return false;
        }

        return Integer.valueOf(1).equals(chatRecord.getType())
                && Integer.valueOf(0).equals(chatRecord.getStatus());
    }

    /**
     * 获取聊天时间。
     *
     * 注意：
     * ChatRecordDO#getCreateTime 返回的是 LocalDateTime，
     * 不能调用 Date 的 getTime() 方法。
     */
    private LocalDateTime getChatTime(ChatRecordDO chatRecord) {
        if (chatRecord == null) {
            return null;
        }

        return chatRecord.getCreateTime();
    }

    /**
     * 聊天记录倒序。
     *
     * 排序规则：
     * 1. createTime 越新的排越前面；
     * 2. createTime 为空的排在后面；
     * 3. createTime 相同时，id 越大的排越前面；
     * 4. 不再使用 getTime()，因为 LocalDateTime 没有 getTime() 方法。
     */
    private void sortChatRecordDesc(List<ChatRecordDO> chatRecordList) {
        if (CollectionUtils.isEmpty(chatRecordList)) {
            return;
        }

        Collections.sort(chatRecordList, new Comparator<ChatRecordDO>() {
            @Override
            public int compare(ChatRecordDO o1, ChatRecordDO o2) {
                LocalDateTime t1 = getChatTime(o1);
                LocalDateTime t2 = getChatTime(o2);

                if (t1 == null && t2 == null) {
                    return compareIdDesc(o1, o2);
                }

                if (t1 == null) {
                    return 1;
                }

                if (t2 == null) {
                    return -1;
                }

                int timeCompare = t2.compareTo(t1);
                if (timeCompare != 0) {
                    return timeCompare;
                }

                return compareIdDesc(o1, o2);
            }
        });
    }

    /**
     * ID 倒序比较。
     *
     * id 越大，越靠前。
     */
    private int compareIdDesc(ChatRecordDO o1, ChatRecordDO o2) {
        Long id1 = o1 == null || o1.getId() == null ? 0L : o1.getId();
        Long id2 = o2 == null || o2.getId() == null ? 0L : o2.getId();

        return id2.compareTo(id1);
    }

    /**
     * 取第一个非空 Long。
     */
    private Long firstNotNull(Long first, Long second) {
        return first != null ? first : second;
    }

    /**
     * 工单类型名称。
     */
    private String getRoomExtensionTypeName(Integer type) {
        if (type == null) {
            return "客需服务";
        }

        switch (type) {
            case 1:
                return "续住";
            case 2:
                return "清洁";
            case 3:
                return "换房";
            case 4:
                return "送物";
            case 5:
                return "开发票";
            case 6:
                return "退房";
            default:
                return "客需服务";
        }
    }

    /**
     * 工单状态名称。
     */
    private String getRoomExtensionStatusName(Integer status) {
        if (status == null) {
            return "未知";
        }

        switch (status) {
            case 0:
                return "待处理";
            case 1:
                return "已通过";
            case 2:
                return "已拒绝";
            case 3:
                return "已取消";
            default:
                return "未知";
        }
    }

    /**
     * 组合楼栋、楼层、房间。
     */
    private String buildRoomLocationText(BuildDO build, FloorDO floor, RoomDO room) {
        List<String> parts = new ArrayList<>();

        if (build != null && StringUtils.hasText(build.getName())) {
            parts.add(build.getName());
        }

        if (floor != null && StringUtils.hasText(floor.getName())) {
            parts.add(floor.getName());
        }

        if (room != null) {
            String roomNo = null;

            if (StringUtils.hasText(room.getNickNum())) {
                roomNo = room.getNickNum();
            } else if (StringUtils.hasText(room.getName())) {
                roomNo = room.getName();
            } else if (StringUtils.hasText(room.getNum())) {
                roomNo = room.getNum();
            }

            if (StringUtils.hasText(roomNo)) {
                parts.add(roomNo + "房");
            }
        }

        if (parts.isEmpty()) {
            return "房间信息未知";
        }

        return String.join(" / ", parts);
    }

    /**
     * 内部关联数据容器。
     */
    private static class WorkOrderJoinData {

        /**
         * key：room_extension.id
         * value：工单信息
         */
        private final Map<Long, RoomExtensionDO> extensionMap = new HashMap<>();

        /**
         * key：room.id
         * value：房间信息
         */
        private final Map<Long, RoomDO> roomMap = new HashMap<>();

        /**
         * key：build.id
         * value：楼栋信息
         */
        private final Map<Long, BuildDO> buildMap = new HashMap<>();

        /**
         * key：floor.id
         * value：楼层信息
         */
        private final Map<Long, FloorDO> floorMap = new HashMap<>();

        /**
         * 待查询的房间ID集合。
         */
        private final Set<Long> roomIdSet = new HashSet<>();

        /**
         * 待查询的楼栋ID集合。
         */
        private final Set<Long> buildIdSet = new HashSet<>();

        /**
         * 待查询的楼层ID集合。
         */
        private final Set<Long> floorIdSet = new HashSet<>();
    }
}