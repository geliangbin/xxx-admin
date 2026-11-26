package com.nexloko.lkl.module.hotel.service.room;

import static com.nexloko.lkl.module.hotel.enums.HotelExceptionErrorCodeConstants.*;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.nexloko.lkl.framework.common.exception.ServiceException;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.common.util.date.DateUtils;
import com.nexloko.lkl.framework.common.util.object.BeanUtils;
import com.nexloko.lkl.framework.mybatis.core.query.LambdaQueryWrapperX;
import com.nexloko.lkl.framework.security.core.LoginUser;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.operationlog.vo.OperationLogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotGatewayTopologyDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotDeviceStatusDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.selfiot.SelfIotCommandDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotGatewayTopologyMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotDeviceStatusMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.selfiot.SelfIotCommandMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.hotel.enums.OperationType;
import com.nexloko.lkl.module.hotel.enums.RoomDeviceBindRoleEnum;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService;
import com.nexloko.lkl.module.hotel.service.log.LockBroadcastReadService.Target;
import com.nexloko.lkl.module.hotel.service.operationlog.OperationLogService;
import com.nexloko.lkl.module.hotel.service.roomdevicebind.RoomDeviceBindService;
import com.nexloko.lkl.module.hotel.service.userstore.UserStoreService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/**
 * 房间 Service 实现类
 *
 * @author jack
 */
@Service
@Validated
@Slf4j
public class RoomServiceImpl extends ServiceImpl<RoomMapper, RoomDO> implements RoomService {

    private static final Integer ROOM_LIVE_STATUS_UNKNOWN = 0;
    private static final Integer ROOM_LIVE_STATUS_LIVING = 1;
    private static final Integer ROOM_LIVE_STATUS_EMPTY = 2;

    private static final String ROOM_CLEAN_STATE_CLEAN = "干净房";
    private static final String ROOM_CLEAN_STATE_DIRTY = "脏房";

    private static final Integer ROOM_STATUS_ENABLED = 1;

    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 换房候选房间过滤：公共区域关键词兜底。
     *
     * <p>优先使用 h_room.type = 1 判断公共区域；这些关键词用于兼容历史数据没有维护 type 的情况，
     * 与 PC 端 changeRoomForm.vue 的 PUBLIC_ROOM_KEYWORDS 保持一致。</p>
     */
    private static final List<String> CHANGE_ROOM_PUBLIC_ROOM_KEYWORDS = Arrays.asList(
            "公共", "公区", "公共区域", "公共房", "健身", "键身", "洗衣", "门禁", "电梯", "大厅", "前台", "走廊"
    );

    /** 换房候选房间过滤：历史中文空净房状态。 */
    private static final List<String> CHANGE_ROOM_CLEAN_STATES = Arrays.asList(
            "干净房", "净房", "空净房", "空干净房"
    );

    /** 换房候选房间过滤：历史中文空脏房状态。 */
    private static final List<String> CHANGE_ROOM_DIRTY_STATES = Arrays.asList(
            "脏房", "空脏房"
    );

    /** 换房候选房间过滤：维修、停用等异常房态不能作为换房目标。 */
    private static final List<String> CHANGE_ROOM_ABNORMAL_CLEAN_STATES = Arrays.asList(
            "维修", "维修房", "停用", "停用房"
    );

    /** 换房候选房间过滤：clean_state 中这些关键词表示占用/入住，必须排除。 */
    private static final List<String> CHANGE_ROOM_OCCUPIED_CLEAN_STATE_KEYWORDS = Arrays.asList(
            "入住中", "在住", "住客", "已入住", "占用"
    );


    @Resource
    private RoomMapper roomMapper;

    @Resource
    private StoreMapper storeMapper;

    @Resource
    private BuildMapper buildMapper;

    @Resource
    private FloorMapper floorMapper;

    @Resource
    private RoomTypeMapper roomTypeMapper;


    @Resource
    private LiveOrderMapper liveOrderMapper;

    @Resource
    private GuestsMapper guestsMapper;

    @Resource
    private OperationLogService operationLogService;


    @Resource
    private CardRecordMapper cardRecordMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private SelfIotGatewayTopologyMapper selfIotGatewayTopologyMapper;

    @Resource
    private SelfIotCommandMapper roomGatewayCommandMapper;

    @Resource
    private RoomDeviceBindService roomDeviceBindService;

    @Resource
    private UserStoreService userStoreService;

    @Resource
    private DeviceMapper deviceMapper;

    @Resource
    private LockBroadcastReadService lockBroadcastReadService;

    @Resource
    private SelfIotDeviceStatusMapper selfIotDeviceStatusMapper;

    // ==================== 新增 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRoom(RoomSaveReqVO createReqVO) {
        if (createReqVO == null) {
            throw exception(ROOM_CREATE_REQ_REQUIRED);
        }
        requireStorePermission(createReqVO.getStoreId());

        // 重点：从 VO 里面直接拿 storeId
        Long storeId = createReqVO.getStoreId();
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        log.info("[createRoom] 开始新增房间，请求参数：storeId={}, buildId={}, floorId={}, typeId={}, num={}, nickNum={}",
                storeId,
                createReqVO.getBuildId(),
                createReqVO.getFloorId(),
                createReqVO.getTypeId(),
                createReqVO.getNum(),
                createReqVO.getNickNum());

        // 禁止将包含空格/字母的房间号悄悄 trim 成合法号。
        if (StrUtil.isNotBlank(createReqVO.getNum()) && !RoomNumberRules.isDigitsOnly(createReqVO.getNum())) {
            throw exception(ROOM_NUM_DIGITS_ONLY);
        }

        // 1. 参数规整
        normalizeSaveReq(createReqVO);

        // 2. 防止 normalizeSaveReq 里面误处理 storeId，这里重新设置一次
        createReqVO.setStoreId(storeId);

        // 3. 校验新增房间参数
        validateSaveReq(createReqVO, null);

        // 4. 转换 DO
        RoomDO room = BeanUtils.toBean(createReqVO, RoomDO.class);

        // 5. 保险：入库前再次强制设置 storeId
        room.setStoreId(storeId);

        // 6. 新增
        roomMapper.insert(room);

        log.info("[createRoom] 新增房间成功，roomId={}, storeId={}, buildId={}, floorId={}, typeId={}, num={}, nickNum={}",
                room.getId(),
                room.getStoreId(),
                room.getBuildId(),
                room.getFloorId(),
                room.getTypeId(),
                room.getNum(),
                room.getNickNum());

        return room.getId();
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoomBatchAddRespVO batchAddRoom(RoomBatchSaveReqVO batchReqVO) {
        log.info("[batchAddRoom] 开始批量新增房间，请求参数：storeId={}, buildId={}, floorId={}, typeId={}, startNum={}, endNum={}, prefix={}, suffix={}, excludeNums={}",
                batchReqVO != null ? batchReqVO.getStoreId() : null,
                batchReqVO != null ? batchReqVO.getBuildId() : null,
                batchReqVO != null ? batchReqVO.getFloorId() : null,
                batchReqVO != null ? batchReqVO.getTypeId() : null,
                batchReqVO != null ? batchReqVO.getStartNum() : null,
                batchReqVO != null ? batchReqVO.getEndNum() : null,
                batchReqVO != null ? batchReqVO.getPrefix() : null,
                batchReqVO != null ? batchReqVO.getSuffix() : null,
                batchReqVO != null ? batchReqVO.getExcludeNums() : null);

        // 1. 请求体不能为空
        if (batchReqVO == null) {
            throw exception(ROOM_BATCH_CREATE_REQ_REQUIRED);
        }
        requireStorePermission(batchReqVO.getStoreId());

        // 2. 参数标准化
        normalizeBatchReq(batchReqVO);

        // 3. 基础参数校验
        validateBatchReq(batchReqVO);

        Long storeId = batchReqVO.getStoreId();
        Long buildId = batchReqVO.getBuildId();
        Long floorId = batchReqVO.getFloorId();
        Long typeId = batchReqVO.getTypeId();

        // 4. 校验楼栋必须属于当前门店
        BuildDO build = getRequiredBuild(buildId, storeId);

        // 5. 校验楼层必须属于当前门店 + 当前楼栋
        FloorDO floor = getRequiredFloor(floorId, storeId, buildId);

        // 6. 校验房型必须属于当前门店
        RoomTypeDO roomType = getRequiredRoomType(typeId, storeId);

        // 7. 生成完整房间序号范围
        List<Integer> allNums = buildAllRoomNums(batchReqVO);

        // 8. 规范化排除房号
        List<Integer> excludeNums = normalizeExcludeNums(batchReqVO.getExcludeNums(), allNums);
        Set<Integer> excludeNumSet = new HashSet<>(excludeNums);

        // 9. 构建排除房间明细
        List<RoomBatchAddItemRespVO> excludeItems = buildExcludeItems(
                batchReqVO,
                build,
                floor,
                excludeNums
        );

        // 10. 候选房号 = 全量范围 - 排除房号
        List<Integer> candidateNums = allNums.stream()
                .filter(num -> !excludeNumSet.contains(num))
                .collect(Collectors.toList());

        // 11. 如果全部被排除，直接返回，不抛异常
        if (CollUtil.isEmpty(candidateNums)) {
            RoomBatchAddRespVO respVO = buildRoomBatchAddRespVO(
                    batchReqVO,
                    build,
                    floor,
                    roomType,
                    allNums,
                    excludeNums,
                    excludeItems,
                    Collections.emptyList(),
                    Collections.emptyList()
            );

            log.info("[batchAddRoom] 当前房号范围全部被排除，storeId={}, buildId={}, floorId={}, excludeRoomNums={}",
                    storeId, buildId, floorId, respVO.getExcludeRoomNums());

            return respVO;
        }

        // 12. 构建候选房间 DO
        List<RoomDO> candidateRoomList = new ArrayList<>();
        // 房间号与房间别名共用同一业务标识命名空间；同一门店内必须唯一。
        Set<String> currentBatchIdentifierSet = new HashSet<>();

        LocalDateTime now = LocalDateTime.now();

        for (Integer index : candidateNums) {
            String roomNum = buildBatchRoomNum(batchReqVO.getPrefix(), index, batchReqVO.getSuffix());
            if (!RoomNumberRules.isDigitsOnly(roomNum) || roomNum.length() > 50) {
                throw exception(ROOM_BATCH_NUM_INVALID);
            }
            String nickNum = roomNum;

            validateTextRequired(roomNum, "房间号不能为空");
            validateTextLength(roomNum, 50, "房间号长度不能超过50个字符");

            validateTextRequired(nickNum, "房间别名不能为空");
            validateTextLength(nickNum, 50, "房间别名长度不能超过50个字符");

            // 当前批次内部也按“门店全局标识”去重。当前批量逻辑 nickNum=roomNum，
            // 因此同一房间自身的 num/nickNum 相同是允许的，但不同房间不能重复。
            String identifierKey = normalizeRoomIdentifierKey(roomNum);
            if (!currentBatchIdentifierSet.add(identifierKey)) {
                log.warn("[batchAddRoom] 当前批次房间标识重复，storeId={}, buildId={}, floorId={}, roomNum={}",
                        storeId, buildId, floorId, roomNum);
                throw exception(ROOM_BATCH_NUM_DUPLICATE, roomNum);
            }

            RoomDO room = new RoomDO();
            room.setStoreId(storeId);
            room.setBuildId(buildId);
            room.setFloorId(floorId);
            room.setTypeId(typeId);
            room.setNum(roomNum);
            room.setNickNum(nickNum);
            room.setStatus(StrUtil.blankToDefault(batchReqVO.getStatus(), "1"));
            room.setCleanState(StrUtil.blankToDefault(batchReqVO.getCleanState(), "干净房"));
            room.setType(batchReqVO.getType());
            room.setDeviceId("");
            room.setRemark(StrUtil.blankToDefault(batchReqVO.getRemark(), null));
            room.setCreateTime(now);
            room.setUpdateTime(now);
            room.setDeleted(false);

            candidateRoomList.add(room);
        }

        // 13. 候选房间号集合
        List<String> candidateRoomNums = candidateRoomList.stream()
                .map(RoomDO::getNum)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        Set<String> candidateRoomNumSet = new LinkedHashSet<>(candidateRoomNums);

        // 14. 一次性查询所有已存在房间：num 或 nickNum 命中都算重复
        List<RoomDO> existingDbRooms = roomMapper.selectExistingBatchRooms(
                storeId,
                candidateRoomNums
        );

        // 15. 构建已存在房间明细：这里会把所有重复房间完整展示出来
        List<RoomBatchAddItemRespVO> existingItems = buildExistingItemsFromDbRooms(
                storeId,
                existingDbRooms,
                candidateRoomNumSet
        );

        Set<String> existingRoomNumSet = existingItems.stream()
                .map(RoomBatchAddItemRespVO::getNum)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        // 16. 最终需要插入的房间 = 候选房间 - 已存在房间
        List<RoomDO> needInsertRooms = candidateRoomList.stream()
                .filter(room -> !existingRoomNumSet.contains(room.getNum()))
                .collect(Collectors.toList());

        // 17. 插入可新增房间
        List<RoomBatchAddItemRespVO> addedItems = new ArrayList<>();

        for (RoomDO room : needInsertRooms) {
            try {
                int insertCount = roomMapper.insert(room);

                if (insertCount <= 0) {
                    log.error("[batchAddRoom] 插入房间失败，insert 返回 0，storeId={}, buildId={}, floorId={}, num={}",
                            storeId, buildId, floorId, room.getNum());
                    throw exception(ROOM_BATCH_CREATE_FAILED);
                }

                addedItems.add(buildRoomItem(storeId, build, floor, room.getId(), room.getNum(), room.getNickNum()));
            } catch (DuplicateKeyException ex) {
                // 并发情况下，查询时不存在，插入时可能已经被别人插入。
                // 这里不要让整个批量失败，而是归入已存在房间。
                log.warn("[batchAddRoom] 插入房间时发现唯一键冲突，已归入已存在房间，storeId={}, buildId={}, floorId={}, num={}",
                        storeId, buildId, floorId, room.getNum(), ex);

                existingItems.add(buildRoomItem(storeId, build, floor, null, room.getNum(), room.getNickNum()));
            }
        }

        // 18. 去重，防止并发冲突重复加入
        existingItems = distinctRoomItems(existingItems);
        addedItems = distinctRoomItems(addedItems);
        excludeItems = distinctRoomItems(excludeItems);

        // 19. 构建响应结果
        RoomBatchAddRespVO respVO = buildRoomBatchAddRespVO(
                batchReqVO,
                build,
                floor,
                roomType,
                allNums,
                excludeNums,
                excludeItems,
                existingItems,
                addedItems
        );

        log.info("[batchAddRoom] 批量新增房间完成，storeId={}, buildId={}, floorId={}, typeId={}, total={}, excludeCount={}, existingCount={}, addCount={}, excludeRoomNums={}, existingRoomNums={}, addedRoomNums={}",
                storeId,
                buildId,
                floorId,
                typeId,
                respVO.getTotalRangeCount(),
                respVO.getExcludeCount(),
                respVO.getExistingCount(),
                respVO.getAddCount(),
                respVO.getExcludeRoomNums(),
                respVO.getExistingRoomNums(),
                respVO.getAddedRoomNums());

        return respVO;
    }

    /**
     * 构建完整房间序号范围。
     */
    private List<Integer> buildAllRoomNums(RoomBatchSaveReqVO reqVO) {
        Integer startNum = reqVO.getStartNum();
        Integer endNum = reqVO.getEndNum();

        if (startNum == null || endNum == null || endNum < startNum) {
            return Collections.emptyList();
        }

        List<Integer> result = new ArrayList<>();

        for (int i = startNum; i <= endNum; i++) {
            result.add(i);
        }

        return result;
    }

    /**
     * 规范化排除房号。
     */
    private List<Integer> normalizeExcludeNums(List<Integer> excludeNums, List<Integer> allNums) {
        if (CollUtil.isEmpty(excludeNums) || CollUtil.isEmpty(allNums)) {
            return Collections.emptyList();
        }

        Set<Integer> rangeSet = new HashSet<>(allNums);

        return excludeNums.stream()
                .filter(Objects::nonNull)
                .filter(rangeSet::contains)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    /**
     * 批量房间专用房号生成方法。
     *
     * 注意：
     * 不要命名为 buildRoomNum，避免和你当前类底部已有 buildRoomNum 方法冲突。
     */
    private String buildBatchRoomNum(String prefix, Integer index, String suffix) {
        String realPrefix = StrUtil.blankToDefault(prefix, "");
        String realSuffix = StrUtil.blankToDefault(suffix, "");

        if (index == null) {
            return realPrefix + realSuffix;
        }

        return realPrefix + index + realSuffix;
    }

    /**
     * 构建排除房间明细。
     */
    private List<RoomBatchAddItemRespVO> buildExcludeItems(RoomBatchSaveReqVO reqVO,
                                                           BuildDO build,
                                                           FloorDO floor,
                                                           List<Integer> excludeNums) {
        if (CollUtil.isEmpty(excludeNums)) {
            return Collections.emptyList();
        }

        return excludeNums.stream()
                .filter(Objects::nonNull)
                .map(num -> {
                    String roomNum = buildBatchRoomNum(reqVO.getPrefix(), num, reqVO.getSuffix());
                    return buildRoomItem(
                            reqVO.getStoreId(),
                            build,
                            floor,
                            null,
                            roomNum,
                            roomNum
                    );
                })
                .collect(Collectors.toList());
    }

    /**
     * 从数据库已存在房间中构建全部重复房间明细。
     *
     * 规则：
     * 1. 如果候选房号命中 existing.num，展示候选房号
     * 2. 如果候选房号命中 existing.nickNum，也展示候选房号
     * 3. 每一个命中的候选房号都要展示出来
     */
    private List<RoomBatchAddItemRespVO> buildExistingItemsFromDbRooms(Long storeId,
                                                                       List<RoomDO> existingDbRooms,
                                                                       Set<String> candidateRoomNumSet) {
        if (CollUtil.isEmpty(existingDbRooms) || CollUtil.isEmpty(candidateRoomNumSet)) {
            return Collections.emptyList();
        }

        List<RoomBatchAddItemRespVO> result = new ArrayList<>();
        Map<Long, BuildDO> buildCache = new HashMap<>();
        Map<Long, FloorDO> floorCache = new HashMap<>();

        for (String candidateRoomNum : candidateRoomNumSet) {
            if (StrUtil.isBlank(candidateRoomNum)) {
                continue;
            }

            RoomDO matchedRoom = null;
            for (RoomDO existingRoom : existingDbRooms) {
                if (existingRoom == null) {
                    continue;
                }
                String candidateKey = normalizeRoomIdentifierKey(candidateRoomNum);
                if (candidateKey.equals(normalizeRoomIdentifierKey(existingRoom.getNum()))
                        || candidateKey.equals(normalizeRoomIdentifierKey(existingRoom.getNickNum()))) {
                    matchedRoom = existingRoom;
                    break;
                }
            }

            if (matchedRoom != null) {
                BuildDO actualBuild = matchedRoom.getBuildId() == null ? null
                        : buildCache.computeIfAbsent(matchedRoom.getBuildId(), buildMapper::selectById);
                FloorDO actualFloor = matchedRoom.getFloorId() == null ? null
                        : floorCache.computeIfAbsent(matchedRoom.getFloorId(), floorMapper::selectById);
                result.add(buildRoomItem(
                        storeId,
                        actualBuild,
                        actualFloor,
                        matchedRoom.getId(),
                        candidateRoomNum,
                        StrUtil.blankToDefault(matchedRoom.getNickNum(), candidateRoomNum)
                ));
            }
        }

        return distinctRoomItems(result);
    }

    /**
     * 构建房间明细。
     */
    private RoomBatchAddItemRespVO buildRoomItem(Long storeId,
                                                 BuildDO build,
                                                 FloorDO floor,
                                                 Long roomId,
                                                 String roomNum,
                                                 String nickNum) {
        RoomBatchAddItemRespVO item = new RoomBatchAddItemRespVO();
        item.setId(roomId);
        item.setStoreId(storeId);
        item.setBuildId(build != null ? build.getId() : null);
        item.setBuildName(build != null ? build.getName() : null);
        item.setFloorId(floor != null ? floor.getId() : null);
        item.setFloorName(floor != null ? floor.getName() : null);
        item.setNum(roomNum);
        item.setNickNum(StrUtil.blankToDefault(nickNum, roomNum));
        return item;
    }

    /**
     * 房间明细去重。
     */
    private List<RoomBatchAddItemRespVO> distinctRoomItems(List<RoomBatchAddItemRespVO> sourceList) {
        if (CollUtil.isEmpty(sourceList)) {
            return Collections.emptyList();
        }

        Map<String, RoomBatchAddItemRespVO> map = new LinkedHashMap<>();

        for (RoomBatchAddItemRespVO item : sourceList) {
            if (item == null) {
                continue;
            }

            String key = item.getStoreId()
                    + "_"
                    + item.getBuildId()
                    + "_"
                    + item.getFloorId()
                    + "_"
                    + item.getNum();

            map.putIfAbsent(key, item);
        }

        return new ArrayList<>(map.values());
    }

    /**
     * 构建批量添加房间响应结果。
     */
    private RoomBatchAddRespVO buildRoomBatchAddRespVO(RoomBatchSaveReqVO reqVO,
                                                       BuildDO build,
                                                       FloorDO floor,
                                                       RoomTypeDO roomType,
                                                       List<Integer> allNums,
                                                       List<Integer> excludeNums,
                                                       List<RoomBatchAddItemRespVO> excludeItems,
                                                       List<RoomBatchAddItemRespVO> existingItems,
                                                       List<RoomBatchAddItemRespVO> addedItems) {
        List<Integer> safeAllNums = CollUtil.isEmpty(allNums) ? Collections.emptyList() : allNums;
        List<Integer> safeExcludeNums = CollUtil.isEmpty(excludeNums) ? Collections.emptyList() : excludeNums;
        List<RoomBatchAddItemRespVO> safeExcludeItems = CollUtil.isEmpty(excludeItems) ? Collections.emptyList() : excludeItems;
        List<RoomBatchAddItemRespVO> safeExistingItems = CollUtil.isEmpty(existingItems) ? Collections.emptyList() : existingItems;
        List<RoomBatchAddItemRespVO> safeAddedItems = CollUtil.isEmpty(addedItems) ? Collections.emptyList() : addedItems;

        List<String> excludeRoomNums = safeExcludeItems.stream()
                .map(RoomBatchAddItemRespVO::getNum)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        List<String> existingRoomNums = safeExistingItems.stream()
                .map(RoomBatchAddItemRespVO::getNum)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        List<String> addedRoomNums = safeAddedItems.stream()
                .map(RoomBatchAddItemRespVO::getNum)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .collect(Collectors.toList());

        List<Long> addedRoomIds = safeAddedItems.stream()
                .map(RoomBatchAddItemRespVO::getId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());

        RoomBatchAddRespVO respVO = new RoomBatchAddRespVO();
        respVO.setStoreId(reqVO.getStoreId());
        respVO.setBuildId(reqVO.getBuildId());
        respVO.setBuildName(build != null ? build.getName() : null);
        respVO.setFloorId(reqVO.getFloorId());
        respVO.setFloorName(floor != null ? floor.getName() : null);
        respVO.setTypeId(reqVO.getTypeId());
        respVO.setRoomTypeName(roomType != null ? roomType.getName() : null);
        respVO.setStartNum(reqVO.getStartNum());
        respVO.setEndNum(reqVO.getEndNum());

        respVO.setTotalRangeCount(safeAllNums.size());
        respVO.setExcludeCount(safeExcludeItems.size());
        respVO.setExistingCount(safeExistingItems.size());
        respVO.setAddCount(safeAddedItems.size());

        respVO.setExcludeNums(safeExcludeNums);
        respVO.setExcludeRoomNums(excludeRoomNums);
        respVO.setExistingRoomNums(existingRoomNums);
        respVO.setAddedRoomNums(addedRoomNums);
        respVO.setAddedRoomIds(addedRoomIds);

        respVO.setExcludeRooms(safeExcludeItems);
        respVO.setExistingRooms(safeExistingItems);
        respVO.setAddedRooms(safeAddedItems);

        respVO.setMessage(buildBatchAddRoomMessage(addedRoomNums, excludeRoomNums, existingRoomNums));

        return respVO;
    }

    /**
     * 构建后端提示文案。
     */
    private String buildBatchAddRoomMessage(List<String> addedRoomNums,
                                            List<String> excludeRoomNums,
                                            List<String> existingRoomNums) {
        StringBuilder message = new StringBuilder();

        if (CollUtil.isNotEmpty(addedRoomNums)) {
            message.append("新增房间：")
                    .append(String.join("、", addedRoomNums))
                    .append("；");
        }

        if (CollUtil.isNotEmpty(excludeRoomNums)) {
            message.append("已排除房间：")
                    .append(String.join("、", excludeRoomNums))
                    .append("；");
        }

        if (CollUtil.isNotEmpty(existingRoomNums)) {
            message.append("已跳过已存在房间：")
                    .append(String.join("、", existingRoomNums))
                    .append("；");
        }

        if (message.length() == 0) {
            message.append("没有可添加的房间");
        }

        return message.toString();
    }


    /**
     * 校验楼栋必须存在，并且必须属于当前门店
     */
    private BuildDO getRequiredBuild(Long buildId, Long storeId) {
        log.info("[getRequiredBuild] 开始校验楼栋，buildId={}, storeId={}", buildId, storeId);

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (buildId == null) {
            throw exception(BUILD_ID_REQUIRED);
        }

        BuildDO build = buildMapper.selectOne(new LambdaQueryWrapperX<BuildDO>()
                .eq(BuildDO::getId, buildId)
                .eq(BuildDO::getStoreId, storeId)
                .eq(BuildDO::getDeleted, false)
                .last("LIMIT 1"));

        if (build == null) {
            log.warn("[getRequiredBuild] 校验失败，楼栋不存在或不属于当前门店，buildId={}, storeId={}",
                    buildId, storeId);
            throw exception(BUILD_NOT_EXISTS);
        }

        log.info("[getRequiredBuild] 楼栋校验通过，buildId={}, storeId={}, buildName={}",
                buildId, storeId, build.getName());

        return build;
    }

    // ==================== 修改 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateRoom(RoomSaveReqVO updateReqVO) {
        log.info("[updateRoom] 开始修改房间，roomId={}, storeId={}, buildId={}, floorId={}, typeId={}, num={}, nickNum={}, deviceId={}",
                updateReqVO != null ? updateReqVO.getId() : null,
                updateReqVO != null ? updateReqVO.getStoreId() : null,
                updateReqVO != null ? updateReqVO.getBuildId() : null,
                updateReqVO != null ? updateReqVO.getFloorId() : null,
                updateReqVO != null ? updateReqVO.getTypeId() : null,
                updateReqVO != null ? updateReqVO.getNum() : null,
                updateReqVO != null ? updateReqVO.getNickNum() : null,
                updateReqVO != null ? updateReqVO.getDeviceId() : null);

        // 1. 基础参数校验
        if (updateReqVO == null) {
            throw exception(ROOM_UPDATE_REQ_REQUIRED);
        }

        Long roomId = updateReqVO.getId();
        if (roomId == null) {
            throw exception(ROOM_ID_REQUIRED);
        }

        Long storeId = updateReqVO.getStoreId();
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        // 2. 必须使用 roomId + storeId 校验房间是否存在
        validateRoomExists(roomId, storeId);

        if (StrUtil.isNotBlank(updateReqVO.getNum()) && !RoomNumberRules.isDigitsOnly(updateReqVO.getNum())) {
            throw exception(ROOM_NUM_DIGITS_ONLY);
        }

        // 3. 参数标准化
        normalizeSaveReq(updateReqVO);

        // 4. 保存参数校验
        // 注意：validateSaveReq 里面也要用 storeId 校验 buildId、floorId、typeId 是否属于当前门店
        validateSaveReq(updateReqVO, roomId);

        // 5. 构建更新对象
        RoomDO updateObj = BeanUtils.toBean(updateReqVO, RoomDO.class);

        // 保险起见，强制设置 id 和 storeId
        updateObj.setId(roomId);
        updateObj.setStoreId(storeId);

        // 6. 核心：不能再使用 updateById，因为 updateById 只根据 id 更新
        // 必须使用 id + storeId 更新，避免跨门店误更新
        int rows = roomMapper.update(updateObj, new LambdaUpdateWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));

        if (rows <= 0) {
            log.warn("[updateRoom] 修改房间失败，未更新到数据，roomId={}, storeId={}", roomId, storeId);
            throw exception(ROOM_UPDATE_FAILED);
        }

        log.info("[updateRoom] 修改房间成功，roomId={}, storeId={}, floorId={}, num={}, nickNum={}",
                roomId, storeId, updateReqVO.getFloorId(), updateReqVO.getNum(), updateReqVO.getNickNum());
    }


    // ==================== 删除 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoom(Long id, Long storeId) {
        log.info("[deleteRoom] 开始删除房间，roomId={}, storeId={}", id, storeId);
        requireStorePermission(storeId);

        if (id == null) {
            log.warn("[deleteRoom] 删除失败，房间 ID 为空，storeId={}", storeId);
            throw exception(ROOM_ID_REQUIRED);
        }
        if (storeId == null) {
            log.warn("[deleteRoom] 删除失败，storeId 为空，roomId={}", id);
            throw exception(STORE_ID_REQUIRED);
        }

        // 与 bindDevice 使用同一把房间行锁，串行化“绑定设备”和“删除房间”。
        // 否则可能出现：删除校验刚通过，另一个事务立即完成设备绑定，随后房间又被删除。
        RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(id, storeId);
        if (room == null) {
            log.warn("[deleteRoom] 删除失败，房间不存在、已删除或不属于当前门店，roomId={}, storeId={}", id, storeId);
            throw exception(ROOM_NOT_EXISTS);
        }

        validateRoomCanDelete(room, storeId, false);

        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        String updater = loginUserId == null ? null : String.valueOf(loginUserId);
        int rows = roomMapper.logicDeleteByIdAndStoreId(id, storeId, updater);
        if (rows <= 0) {
            log.warn("[deleteRoom] 删除失败，影响行数为 0，roomId={}, storeId={}", id, storeId);
            throw exception(ROOM_DELETE_FAILED);
        }

        log.info("[deleteRoom] 删除房间成功，roomId={}, storeId={}, rows={}", id, storeId, rows);
    }

    /**
     * 批量删除房间。
     *
     * <p>采用“先全部锁定并校验，再一次性删除”的方式：
     * 1. 避免前几个房间先打印删除成功、后面的房间校验失败导致事务回滚，日志产生误导；
     * 2. 所有房间按 ID 排序后加行锁，降低并发绑定/批量删除时的死锁概率；
     * 3. 任意房间存在入住单、设备绑定或 IoT 拓扑时，整批不删除。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRoomListByIds(List<Long> ids, Long storeId) {
        log.info("[deleteRoomListByIds] 开始批量删除房间，ids={}, storeId={}", ids, storeId);
        requireStorePermission(storeId);

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (CollUtil.isEmpty(ids)) {
            throw exception(ROOM_ID_REQUIRED);
        }

        if (ids.stream().anyMatch(Objects::isNull)) {
            log.warn("[deleteRoomListByIds] 批量删除失败，ids 中包含 null，ids={}, storeId={}", ids, storeId);
            throw exception(ROOM_BATCH_DELETE_INVALID_IDS);
        }

        List<Long> roomIds = ids.stream()
                .distinct()
                .sorted()
                .collect(Collectors.toList());
        if (CollUtil.isEmpty(roomIds)) {
            throw exception(ROOM_ID_REQUIRED);
        }

        // 先锁定并校验全部房间，任何一个失败都不会执行删除。
        List<RoomDO> rooms = new ArrayList<>(roomIds.size());
        for (Long roomId : roomIds) {
            RoomDO room = roomMapper.selectByIdAndStoreIdForUpdate(roomId, storeId);
            if (room == null) {
                log.warn("[deleteRoomListByIds] 批量删除失败，存在无效房间，roomId={}, storeId={}", roomId, storeId);
                throw exception(ROOM_BATCH_DELETE_INVALID_IDS);
            }
            rooms.add(room);
        }

        for (RoomDO room : rooms) {
            validateRoomCanDelete(room, storeId, true);
        }

        int rows = roomMapper.deleteByIdsAndStoreId(roomIds, storeId);
        if (rows <= 0) {
            log.warn("[deleteRoomListByIds] 批量删除失败，没有房间被删除，ids={}, storeId={}", roomIds, storeId);
            throw exception(ROOM_BATCH_DELETE_EMPTY_RESULT);
        }
        if (rows != roomIds.size()) {
            log.warn("[deleteRoomListByIds] 批量删除失败，影响行数不一致，expected={}, actual={}, ids={}, storeId={}",
                    roomIds.size(), rows, roomIds, storeId);
            throw exception(ROOM_BATCH_DELETE_FAILED);
        }

        log.info("[deleteRoomListByIds] 批量删除房间成功，ids={}, storeId={}, rows={}", roomIds, storeId, rows);
    }

    /**
     * 房间删除前的统一完整性校验。
     */
    private void validateRoomCanDelete(RoomDO room, Long storeId, boolean batchDelete) {
        Long roomId = room.getId();
        LocalDateTime now = LocalDateTime.now();

        // live_status 是房态快照；有效入住单才是业务事实。两者任一显示“在住”都禁止删除。
        boolean livingByRoomStatus = Objects.equals(room.getLiveStatus(), ROOM_LIVE_STATUS_LIVING);
        boolean hasActiveOrder = liveOrderMapper.existsActiveOrderInRoom(storeId, roomId, now);
        if (livingByRoomStatus) {
            log.warn("[validateRoomCanDelete] 房间房态仍为入住中，禁止删除，roomId={}, storeId={}, liveStatus={}, hasActiveOrder={}, batch={}",
                    roomId, storeId, room.getLiveStatus(), hasActiveOrder, batchDelete);
            if (batchDelete) {
                throw exception(ROOM_BATCH_HAS_ACTIVE_ORDER);
            }
            throw exception(ROOM_IS_LIVING);
        }
        if (hasActiveOrder) {
            log.warn("[validateRoomCanDelete] 房间存在有效入住单，禁止删除，roomId={}, storeId={}, liveStatus={}, batch={}",
                    roomId, storeId, room.getLiveStatus(), batchDelete);
            if (batchDelete) {
                throw exception(ROOM_BATCH_HAS_ACTIVE_ORDER);
            }
            throw exception(ROOM_HAS_ACTIVE_ORDER);
        }

        // h_room_device_bind 是当前设备绑定的权威关系。只要有一条 deleted=false，就必须先解绑。
        Long activeBindCount = roomDeviceBindMapper.countActiveByRoomId(storeId, roomId);

        // 自有 IoT 拓扑做防御性兜底：历史异常/非标准解绑可能留下有效拓扑，不能带着拓扑删房间。
        Long activeTopologyCount = selfIotGatewayTopologyMapper.countActiveByRoomId(storeId, roomId);
        boolean hasDeviceRelation = (activeBindCount != null && activeBindCount > 0)
                || (activeTopologyCount != null && activeTopologyCount > 0);
        if (hasDeviceRelation) {
            String roomDisplayName = StrUtil.isNotBlank(room.getNickNum()) ? room.getNickNum() : room.getNum();
            if (StrUtil.isBlank(roomDisplayName)) {
                roomDisplayName = String.valueOf(roomId);
            }
            log.warn("[validateRoomCanDelete] 房间仍存在设备关系，禁止删除，roomId={}, roomName={}, storeId={}, activeBindCount={}, activeTopologyCount={}, batch={}",
                    roomId, roomDisplayName, storeId, activeBindCount, activeTopologyCount, batchDelete);
            if (batchDelete) {
                throw exception(ROOM_BATCH_HAS_BOUND_DEVICE, roomDisplayName);
            }
            throw exception(ROOM_HAS_BOUND_DEVICE);
        }
    }

    // ==================== 查询 ====================
    @Override
    public RoomDO getRoom(Long id, Long storeId) {
        log.info("[getRoom] 查询房间详情开始，roomId={}, storeId={}", id, storeId);
        requireStorePermission(storeId);

        // 1. 校验房间 ID
        if (id == null) {
            log.warn("[getRoom] 查询房间详情失败，roomId 为空，storeId={}", storeId);
            throw exception(ROOM_ID_REQUIRED);
        }

        // 2. 校验门店 ID
        if (storeId == null) {
            log.warn("[getRoom] 查询房间详情失败，storeId 为空，roomId={}", id);
            throw exception(STORE_ID_REQUIRED);
        }

        // 3. 必须根据 id + storeId 查询，不能只根据 id 查询
        RoomDO room = roomMapper.selectByIdAndStoreId(id, storeId);

        // 4. 房间不存在，或者房间不属于当前门店，都当作不存在
        if (room == null) {
            log.warn("[getRoom] 查询房间详情失败，房间不存在或不属于当前门店，roomId={}, storeId={}", id, storeId);
            throw exception(ROOM_NOT_EXISTS);
        }

        fillMasterLockInfo(room);
        log.info("[getRoom] 查询房间详情结束，roomId={}, storeId={}, exists=true", id, storeId);
        return room;
    }


    @Override
    public PageResult<RoomDO> getRoomPage(RoomPageReqVO pageReqVO) {
        // 1. 请求对象不能为空
        if (pageReqVO == null) {
            log.warn("[getRoomPage] 查询房间分页失败，请求参数为空");
            throw exception(ROOM_PAGE_REQ_REQUIRED);
        }

        // 2. storeId 必须不能为空
        Long storeId = pageReqVO.getStoreId();
        if (storeId == null) {
            log.warn("[getRoomPage] 查询房间分页失败，storeId 为空，pageReqVO={}", pageReqVO);
            throw exception(STORE_ID_REQUIRED);
        }
        requireStorePermission(storeId);

        log.info("[getRoomPage] 分页查询房间，查询条件：storeId={}, buildId={}, floorId={}, typeId={}, num={}, nickNum={}, deviceId={}, liveStatus={}, cleanState={}",
                pageReqVO.getStoreId(),
                pageReqVO.getBuildId(),
                pageReqVO.getFloorId(),
                pageReqVO.getTypeId(),
                pageReqVO.getNum(),
                pageReqVO.getNickNum(),
                pageReqVO.getDeviceId(),
                pageReqVO.getLiveStatus(),
                pageReqVO.getCleanState());

        // 3. 查询分页。deviceId 条件在 RoomMapper 里从 h_room_device_bind 子查询过滤。
        PageResult<RoomDO> pageResult = roomMapper.selectPage(pageReqVO);
        fillMasterLockInfo(pageResult == null ? null : pageResult.getList());

        log.info("[getRoomPage] 分页查询房间完成，storeId={}, 总数={}, 当前页数量={}",
                storeId,
                pageResult != null ? pageResult.getTotal() : 0,
                pageResult != null && pageResult.getList() != null ? pageResult.getList().size() : 0);

        return pageResult;
    }

    /**
     * 根据门锁ID查询房间
     *
     * @param deviceId 门锁ID
     * @return 房间信息
     */
    @Override
    public RoomDO getRoomByDeviceId(String deviceId) {
        log.info("[getRoomByDeviceId] 根据门锁ID查询房间，deviceId={}", deviceId);

        if (!StringUtils.hasText(deviceId)) {
            log.info("[getRoomByDeviceId] 查询结束，deviceId为空，直接返回null");
            return null;
        }

        RoomDO room = roomMapper.selectByDeviceId(deviceId.trim());
        if (room != null) {
            requireStorePermission(room.getStoreId());
        }
        log.info("[getRoomByDeviceId] 查询结束，deviceId={}, exists={}", deviceId, room != null);
        return room;
    }

    // ==================== 导入 ====================

    /**
     * 导入规则说明：
     * 1. Excel 中：门店名称 / 所属楼栋 / 所属楼层 / 房间类型 必须与系统现有数据一致
     * 2. 房间号：同一门店内全局唯一，不区分楼栋/楼层
     * 3. 房间别名：同一门店内全局唯一，且不能与其它房间的房间号冲突
     * 4. 绑定设备ID：全局唯一（若不为空）
     * 5. 如果 updateSupport = true，则房间号已存在时更新，否则报错
     * 6. 如果传入 storeId，则 Excel 中的门店名称必须和当前 storeId 对应门店一致
     */
    @Override
    public String importRoomList(List<RoomImportExcelVO> list, Long storeId, Boolean updateSupport) {
        log.info("[importRoomList] 开始导入房间，storeId={}, updateSupport={}, dataSize={}",
                storeId, updateSupport, CollUtil.isEmpty(list) ? 0 : list.size());
        requireStorePermission(storeId);

        if (CollUtil.isEmpty(list)) {
            log.warn("[importRoomList] 导入失败，导入数据为空");
            throw exception(ROOM_IMPORT_DATA_EMPTY);
        }

        StoreDO fixedStore = null;
        if (storeId != null) {
            fixedStore = getRequiredStore(storeId);
            log.info("[importRoomList] 本次导入限定门店，storeId={}, storeName={}",
                    fixedStore.getId(), fixedStore.getName());
        }

        int successCount = 0;
        int failureCount = 0;
        StringBuilder failureMsg = new StringBuilder();

        // 用于校验 Excel 文件内部重复。num/nickNum 共用一个标识集合，作用域为门店。
        Set<String> excelIdentifierUniqueSet = new HashSet<>();
        Set<String> excelDeviceUniqueSet = new HashSet<>();

        for (int i = 0; i < list.size(); i++) {
            RoomImportExcelVO item = list.get(i);
            int rowNum = i + 2; // Excel 第2行开始是数据

            try {
                if (isImportRowEmpty(item)) {
                    log.info("[importRoomList] 跳过空行，rowNum={}", rowNum);
                    continue;
                }

                // Excel 导入也拒绝含空格的房间号，避免规整后改变原始输入。
                if (item.getNum() != null && !item.getNum().isEmpty()
                        && !RoomNumberRules.isDigitsOnly(item.getNum())) {
                    throw exception(ROOM_IMPORT_NUM_DIGITS_ONLY, rowNum);
                }
                normalizeImportItem(item);
                validateImportItem(item, rowNum);

                // 1. 根据 Excel 门店名称查门店
                StoreDO store = getStoreByImport(item.getStoreName(), fixedStore, rowNum);

                // 2. 根据门店 + 楼栋名称 查楼栋
                BuildDO build = getBuildByStoreAndName(Long.valueOf(store.getId()), item.getBuildName(), rowNum);

                // 3. 根据楼栋 + 楼层名称 查楼层
                FloorDO floor = getFloorByBuildAndName(build.getId(), item.getFloorName(), rowNum);

                // 4. 根据门店 + 房型名称 查房型
                RoomTypeDO roomType = getRoomTypeByStoreAndName(Long.valueOf(store.getId()), item.getTypeName(), rowNum);

                // 5. 当前 Excel 内部按门店全局唯一校验；房间号与别名共用标识命名空间。
                String roomUniqueKey = store.getId() + "_" + normalizeRoomIdentifierKey(item.getNum());
                if (!excelIdentifierUniqueSet.add(roomUniqueKey)) {
                    log.warn("[importRoomList] Excel内房间号/别名冲突，rowNum={}, roomNum={}", rowNum, item.getNum());
                    throw exception(HOTEL_ROOM_127, rowNum, item.getNum());
                }

                String nickUniqueKey = store.getId() + "_" + normalizeRoomIdentifierKey(item.getNickNum());
                if (!roomUniqueKey.equals(nickUniqueKey) && !excelIdentifierUniqueSet.add(nickUniqueKey)) {
                    log.warn("[importRoomList] Excel内房间别名/房间号冲突，rowNum={}, nickNum={}", rowNum, item.getNickNum());
                    throw exception(HOTEL_ROOM_128, rowNum, item.getNickNum());
                }

                if (StrUtil.isNotBlank(item.getDeviceId())) {
                    if (!excelDeviceUniqueSet.add(item.getDeviceId())) {
                        log.warn("[importRoomList] Excel内设备ID重复，rowNum={}, deviceId={}", rowNum, item.getDeviceId());
                        throw exception(HOTEL_ROOM_129, rowNum, item.getDeviceId());
                    }
                }

                // 6. 按“门店 + 房间号”查是否已存在；不再按楼层缩小范围。
                RoomDO existsRoom = findRoomByStoreIdAndNum(store.getId(), item.getNum(), null);

                if (existsRoom == null) {
                    // 新增：num/nickNum 都必须在整个门店的标识命名空间中可用。
                    validateRoomIdentifierUnique(null, store.getId(), item.getNum(), true);
                    validateRoomIdentifierUnique(null, store.getId(), item.getNickNum(), false);
                    validateRoomDeviceIdDuplicate(store.getId(), item.getDeviceId(), null);

                    RoomDO room = new RoomDO();
                    room.setStoreId(Long.valueOf(store.getId()));
                    room.setBuildId(build.getId());
                    room.setFloorId(floor.getId());
                    room.setTypeId(roomType.getId());
                    room.setNum(item.getNum());
                    room.setNickNum(item.getNickNum());
                    room.setDeviceId(StrUtil.blankToDefault(item.getDeviceId(), null));
                    room.setStatus("1");
                    room.setCleanState("干净房");
                    room.setRemark(null);
                    room.setUpdateTime(LocalDateTime.now());
                    room.setCreateTime(LocalDateTime.now());
                    roomMapper.insert(room);

                    log.info("[importRoomList] 导入新增房间成功，rowNum={}, roomId={}, floorId={}, num={}, nickNum={}",
                            rowNum, room.getId(), room.getFloorId(), room.getNum(), room.getNickNum());
                } else {
                    // 已存在
                    if (!Boolean.TRUE.equals(updateSupport)) {
                        log.warn("[importRoomList] 导入失败，房间号已存在且不支持更新，rowNum={}, roomNum={}", rowNum, item.getNum());
                        throw exception(HOTEL_ROOM_130, rowNum, item.getNum());
                    }

                    validateRoomIdentifierUnique(existsRoom.getId(), store.getId(), item.getNum(), true);
                    validateRoomIdentifierUnique(existsRoom.getId(), store.getId(), item.getNickNum(), false);
                    validateRoomDeviceIdDuplicate(store.getId(), item.getDeviceId(), existsRoom.getId());

                    RoomDO updateObj = new RoomDO();
                    updateObj.setId(existsRoom.getId());
                    updateObj.setStoreId(Long.valueOf(store.getId()));
                    updateObj.setBuildId(build.getId());
                    updateObj.setFloorId(floor.getId());
                    updateObj.setTypeId(roomType.getId());
                    updateObj.setNum(item.getNum());
                    updateObj.setNickNum(item.getNickNum());
                    updateObj.setDeviceId(StrUtil.blankToDefault(item.getDeviceId(), null));
                    updateObj.setCreateTime(LocalDateTime.now());
                    updateObj.setUpdateTime(LocalDateTime.now());
                    roomMapper.updateById(updateObj);

                    log.info("[importRoomList] 导入更新房间成功，rowNum={}, roomId={}, floorId={}, num={}, nickNum={}",
                            rowNum, existsRoom.getId(), floor.getId(), item.getNum(), item.getNickNum());
                }

                successCount++;
            } catch (Exception e) {
                failureCount++;
                log.error("[importRoomList] 导入处理失败，rowNum={}, item={}, error={}", rowNum, item, e.getMessage(), e);
                failureMsg.append("<br/>").append(e.getMessage());
            }
        }

        String resultMsg = "导入完成，成功 " + successCount + " 条，失败 " + failureCount + " 条" + failureMsg;
        log.info("[importRoomList] 导入结束，successCount={}, failureCount={}", successCount, failureCount);
        return resultMsg;
    }

    private RoomDO findRoomByStoreIdAndNum(Long storeId, String num, Long excludeId) {
        if (storeId == null || StrUtil.isBlank(num)) {
            return null;
        }
        LambdaQueryWrapperX<RoomDO> queryWrapper = new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getNum, num.trim())
                .eq(RoomDO::getDeleted, false);

        if (excludeId != null) {
            queryWrapper.ne(RoomDO::getId, excludeId);
        }

        return roomMapper.selectOne(queryWrapper.last("LIMIT 1"));
    }


    // ==================== 新增/修改公共校验 ====================

    /**
     * 新增/修改房间统一校验
     *
     * 规则：
     * 1. storeId / buildId / floorId / typeId 必须存在
     * 2. 楼栋必须属于当前门店
     * 3. 楼层必须属于当前门店 + 当前楼栋
     * 4. 房型必须属于当前门店
     * 5. 房间号、别名不能为空
     * 6. 房间号、别名在同一门店范围内全局唯一，不再按楼栋/楼层区分；num/nickNum 共用标识命名空间
     * 7. 设备 ID 不为空时，在当前门店下唯一
     */
    private void validateSaveReq(RoomSaveReqVO reqVO, Long roomId) {
        if (reqVO == null) {
            log.warn("[validateSaveReq] 校验失败，请求参数为空");
            throw exception(ROOM_PARAM_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        Long buildId = reqVO.getBuildId();
        Long floorId = reqVO.getFloorId();
        Long typeId = reqVO.getTypeId();

        if (storeId == null) {
            log.warn("[validateSaveReq] 校验失败，storeId 为空");
            throw exception(STORE_ID_REQUIRED);
        }

        if (buildId == null) {
            log.warn("[validateSaveReq] 校验失败，buildId 为空，storeId={}", storeId);
            throw exception(ROOM_BUILD_ID_REQUIRED);
        }

        if (floorId == null) {
            log.warn("[validateSaveReq] 校验失败，floorId 为空，storeId={}, buildId={}", storeId, buildId);
            throw exception(ROOM_FLOOR_ID_REQUIRED);
        }

        if (typeId == null) {
            log.warn("[validateSaveReq] 校验失败，typeId 为空，storeId={}, buildId={}, floorId={}",
                    storeId, buildId, floorId);
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }

        // 1. 校验门店存在
        StoreDO store = getRequiredStore(storeId);

        // 2. 校验楼栋存在，并且属于当前门店
        BuildDO build = getRequiredBuild(buildId, storeId);

        // 3. 校验楼层存在，并且属于当前门店 + 当前楼栋
        FloorDO floor = getRequiredFloor(floorId, storeId, buildId);

        // 4. 校验房型存在，并且属于当前门店
        RoomTypeDO roomType = getRequiredRoomType(typeId, storeId);

        // 5. 房间号、别名必填
        validateTextRequired(reqVO.getNum(), "房间号不能为空");
        if (!RoomNumberRules.isDigitsOnly(reqVO.getNum())) {
            throw exception(ROOM_NUM_DIGITS_ONLY);
        }
        validateTextRequired(reqVO.getNickNum(), "房间别名不能为空");

        // 6. 房间号、别名长度校验
        validateTextLength(reqVO.getNum(), 50, "房间号长度不能超过 50");
        validateTextLength(reqVO.getNickNum(), 50, "房间别名长度不能超过 50");

        // 7. 同一门店内，房间号必须全局唯一；同时不能与其它房间的别名冲突。
        validateRoomIdentifierUnique(roomId, storeId, reqVO.getNum(), true);

        // 8. 同一门店内，房间别名必须全局唯一；同时不能与其它房间的房间号冲突。
        validateRoomIdentifierUnique(roomId, storeId, reqVO.getNickNum(), false);

        // 9. h_room.device_id 已删除；房间保存不再校验/写入设备字段。
        //    设备绑定请单独调用 /hotel/room/bind-device，由 h_room_device_bind 维护。

        log.info("[validateSaveReq] 房间保存参数校验通过，storeId={}, buildId={}, floorId={}, typeId={}, roomId={}",
                storeId, buildId, floorId, typeId, roomId);
    }


    /**
     * 校验房间业务标识在同一门店内全局唯一。
     *
     * <p>num 与 nickNum 共用一个命名空间：例如已有房间 num=500，
     * 其它房间既不能再使用 num=500，也不能使用 nickNum=500。
     * 修改时排除当前房间自身，因此同一房间 num 与 nickNum 相同仍然允许。</p>
     */
    private void validateRoomIdentifierUnique(Long roomId, Long storeId, String identifier, boolean roomNumField) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (StrUtil.isBlank(identifier)) {
            return;
        }

        String normalized = identifier.trim();
        RoomDO exists = roomMapper.selectIdentifierConflictInStore(storeId, normalized, roomId);
        if (exists == null) {
            return;
        }

        FloorDO existsFloor = exists.getFloorId() == null ? null : floorMapper.selectById(exists.getFloorId());
        BuildDO existsBuild = exists.getBuildId() == null ? null : buildMapper.selectById(exists.getBuildId());
        String buildName = existsBuild == null || StrUtil.isBlank(existsBuild.getName()) ? "未知楼栋" : existsBuild.getName();
        String floorName = existsFloor == null || StrUtil.isBlank(existsFloor.getName()) ? "未知楼层" : existsFloor.getName();
        String roomDisplayName = StrUtil.isNotBlank(exists.getNickNum()) ? exists.getNickNum() : exists.getNum();

        log.warn("[validateRoomIdentifierUnique] 门店内房间标识重复，roomId={}, storeId={}, field={}, identifier={}, "
                        + "existsRoomId={}, existsNum={}, existsNickNum={}, buildName={}, floorName={}",
                roomId, storeId, roomNumField ? "num" : "nickNum", normalized, exists.getId(),
                exists.getNum(), exists.getNickNum(), buildName, floorName);

        if (roomNumField) {
            throw exception(ROOM_NUM_EXISTS, normalized, buildName, floorName, roomDisplayName);
        }
        throw exception(ROOM_NICK_NUM_EXISTS, normalized, buildName, floorName, roomDisplayName);
    }


    /**
     * h_room.device_id 已删除。
     *
     * 设备重复校验统一走 h_room_device_bind，房间新增/修改不再处理设备字段。
     */
    private void validateRoomDeviceIdDuplicate(Long storeId, String deviceId, Long roomId) {
        if (StrUtil.isBlank(deviceId)) {
            return;
        }
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(normalizeDeviceMac(deviceId));
        if (bind != null && (roomId == null || !Objects.equals(bind.getRoomId(), roomId))) {
            throw exception(ROOM_DEVICE_ID_DUPLICATE);
        }
    }

    /**
     * 校验门锁ID是否重复
     *
     * 规则：
     * 1. 同一个门店下
     * 2. 门锁ID不能重复
     * 3. 修改时排除当前房间 ID
     */
    private void validateDeviceIdUnique(Long roomId, Long storeId, String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return;
        }

        String deviceMac = normalizeDeviceMac(deviceId);
        RoomDeviceBindDO exists = roomDeviceBindMapper.selectActiveByDeviceMac(deviceMac);
        if (exists == null) {
            return;
        }

        if (roomId != null && Objects.equals(exists.getRoomId(), roomId)) {
            return;
        }

        log.warn("[validateDeviceIdUnique] 门锁MAC已绑定其它房间，roomId={}, storeId={}, deviceMac={}, existsRoomId={}",
                roomId, storeId, deviceMac, exists.getRoomId());
        throw exception(ROOM_DEVICE_ID_DUPLICATE);
    }


    // ==================== 导入校验 ====================

    private void validateImportItem(RoomImportExcelVO item, int rowNum) {
        validateTextRequired(item.getStoreName(), "第" + rowNum + "行导入失败：门店名称不能为空");
        validateTextRequired(item.getBuildName(), "第" + rowNum + "行导入失败：所属楼栋不能为空");
        validateTextRequired(item.getFloorName(), "第" + rowNum + "行导入失败：所属楼层不能为空");
        validateTextRequired(item.getTypeName(), "第" + rowNum + "行导入失败：房间类型不能为空");
        validateTextRequired(item.getNum(), "第" + rowNum + "行导入失败：房间号不能为空");
        if (!RoomNumberRules.isDigitsOnly(item.getNum())) {
            throw exception(ROOM_IMPORT_NUM_DIGITS_ONLY, rowNum);
        }
        validateTextRequired(item.getNickNum(), "第" + rowNum + "行导入失败：房间别名不能为空");

        validateTextLength(item.getStoreName(), 100, "第" + rowNum + "行导入失败：门店名称长度不能超过100个字符");
        validateTextLength(item.getBuildName(), 50, "第" + rowNum + "行导入失败：所属楼栋长度不能超过50个字符");
        validateTextLength(item.getFloorName(), 50, "第" + rowNum + "行导入失败：所属楼层长度不能超过50个字符");
        validateTextLength(item.getTypeName(), 50, "第" + rowNum + "行导入失败：房间类型长度不能超过50个字符");
        validateTextLength(item.getNum(), 50, "第" + rowNum + "行导入失败：房间号长度不能超过50个字符");
        validateTextLength(item.getNickNum(), 50, "第" + rowNum + "行导入失败：房间别名长度不能超过50个字符");
        validateTextLength(item.getDeviceId(), 50, "第" + rowNum + "行导入失败：绑定设备ID长度不能超过50个字符");
    }

    private boolean isImportRowEmpty(RoomImportExcelVO item) {
        return item == null
                || (StrUtil.isBlank(item.getStoreName())
                && StrUtil.isBlank(item.getBuildName())
                && StrUtil.isBlank(item.getFloorName())
                && StrUtil.isBlank(item.getTypeName())
                && StrUtil.isBlank(item.getNum())
                && StrUtil.isBlank(item.getNickNum())
                && StrUtil.isBlank(item.getDeviceId()));
    }

    private void normalizeImportItem(RoomImportExcelVO item) {
        if (item == null) {
            return;
        }
        item.setStoreName(trim(item.getStoreName()));
        item.setBuildName(trim(item.getBuildName()));
        item.setFloorName(trim(item.getFloorName()));
        item.setTypeName(trim(item.getTypeName()));
        item.setNum(trim(item.getNum()));
        item.setNickNum(trim(item.getNickNum()));
        item.setDeviceId(trim(item.getDeviceId()));
    }

    // ==================== 规范化 ====================

    private void normalizeSaveReq(RoomSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setNum(trim(reqVO.getNum()));
        reqVO.setNickNum(trim(reqVO.getNickNum()));
        reqVO.setDeviceId(trim(reqVO.getDeviceId()));
        reqVO.setRemark(trim(reqVO.getRemark()));
        reqVO.setStatus(StrUtil.isBlank(reqVO.getStatus()) ? "1" : reqVO.getStatus().trim());
        reqVO.setCreateTime(LocalDateTime.now());
        reqVO.setUpdateTime(LocalDateTime.now());
    }

    private void normalizeBatchReq(RoomBatchSaveReqVO reqVO) {
        if (reqVO == null) {
            return;
        }
        reqVO.setPrefix(trim(reqVO.getPrefix()));
        reqVO.setSuffix(trim(reqVO.getSuffix()));
        reqVO.setCleanState(trim(reqVO.getCleanState()));
        reqVO.setRemark(trim(reqVO.getRemark()));
        if (StrUtil.isNotBlank(reqVO.getStatus())) {
            reqVO.setStatus(reqVO.getStatus().trim());
        }
    }

    // ==================== 单表存在性校验 ====================

    /**
     * 校验房间是否存在，并且是否属于当前门店
     *
     * 核心规则：
     * 1. roomId 不能为空
     * 2. storeId 不能为空
     * 3. 必须根据 roomId + storeId 查询
     * 4. 不能只根据 roomId 查询，避免跨门店操作
     */
    private RoomDO validateRoomExists(Long roomId, Long storeId) {
        requireStorePermission(storeId);
        if (roomId == null) {
            throw exception(ROOM_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        RoomDO room = roomMapper.selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId));

        if (room == null) {
            log.info("[validateRoomExists] 房间不存在或不属于当前门店，roomId={}, storeId={}", roomId, storeId);
            throw exception(ROOM_NOT_EXISTS);
        }

        return room;
    }


    private StoreDO getRequiredStore(Long storeId) {
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) {
            log.warn("[getRequiredStore] 门店不存在，storeId={}", storeId);
            throw exception(ROOM_STORE_NOT_EXISTS);
        }
        return store;
    }

    private BuildDO getRequiredBuild(Long buildId) {
        BuildDO build = buildMapper.selectById(buildId);
        if (build == null) {
            log.warn("[getRequiredBuild] 楼栋不存在，buildId={}", buildId);
            throw exception(ROOM_BUILD_NOT_EXISTS);
        }
        return build;
    }


    private RoomTypeDO getRequiredRoomType(Long typeId) {
        RoomTypeDO roomType = roomTypeMapper.selectById(typeId);
        if (roomType == null) {
            log.warn("[getRequiredRoomType] 房型不存在，typeId={}", typeId);
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }
        return roomType;
    }

    // ==================== 导入名称解析 ====================

    /**
     * 导入时根据门店名称查门店，并校验是否与当前页面传入的 storeId 一致
     */
    private StoreDO getStoreByImport(String storeName, StoreDO fixedStore, int rowNum) {
        List<StoreDO> stores = storeMapper.selectList(new LambdaQueryWrapperX<StoreDO>()
                .eq(StoreDO::getName, storeName));

        if (CollUtil.isEmpty(stores)) {
            log.warn("[getStoreByImport] 导入解析失败，门店不存在，rowNum={}, storeName={}", rowNum, storeName);
            throw exception(HOTEL_ROOM_131, rowNum, storeName);
        }
        if (stores.size() > 1) {
            log.warn("[getStoreByImport] 导入解析失败，存在多个同名门店，rowNum={}, storeName={}", rowNum, storeName);
            throw exception(HOTEL_ROOM_132, rowNum, storeName);
        }

        StoreDO store = stores.get(0);

        if (fixedStore != null && !Objects.equals(fixedStore.getId(), store.getId())) {
            log.warn("[getStoreByImport] 导入解析失败，Excel门店与当前页面门店不一致，rowNum={}, excelStoreId={}, fixedStoreId={}",
                    rowNum, store.getId(), fixedStore.getId());
            throw exception(ROOM_IMPORT_STORE_NOT_MATCH);
        }

        return store;
    }

    private BuildDO getBuildByStoreAndName(Long storeId, String buildName, int rowNum) {
        List<BuildDO> builds = buildMapper.selectList(new LambdaQueryWrapperX<BuildDO>()
                .eq(BuildDO::getStoreId, storeId)
                .eq(BuildDO::getName, buildName));

        if (CollUtil.isEmpty(builds)) {
            log.warn("[getBuildByStoreAndName] 导入解析失败，楼栋不存在，rowNum={}, storeId={}, buildName={}",
                    rowNum, storeId, buildName);
            throw exception(HOTEL_ROOM_133, rowNum, buildName);
        }
        if (builds.size() > 1) {
            log.warn("[getBuildByStoreAndName] 导入解析失败，存在多个同名楼栋，rowNum={}, storeId={}, buildName={}",
                    rowNum, storeId, buildName);
            throw exception(HOTEL_ROOM_134, rowNum, buildName);
        }

        return builds.get(0);
    }

    private FloorDO getFloorByBuildAndName(Long buildId, String floorName, int rowNum) {
        List<FloorDO> floors = floorMapper.selectList(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getBuildId, buildId)
                .eq(FloorDO::getName, floorName));

        if (CollUtil.isEmpty(floors)) {
            log.warn("[getFloorByBuildAndName] 导入解析失败，楼层不存在，rowNum={}, buildId={}, floorName={}",
                    rowNum, buildId, floorName);
            throw exception(HOTEL_ROOM_135, rowNum, floorName);
        }
        if (floors.size() > 1) {
            log.warn("[getFloorByBuildAndName] 导入解析失败，存在多个同名楼层，rowNum={}, buildId={}, floorName={}",
                    rowNum, buildId, floorName);
            throw exception(HOTEL_ROOM_136, rowNum, floorName);
        }

        return floors.get(0);
    }

    private RoomTypeDO getRoomTypeByStoreAndName(Long storeId, String typeName, int rowNum) {
        List<RoomTypeDO> roomTypes = roomTypeMapper.selectList(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getName, typeName));

        if (CollUtil.isEmpty(roomTypes)) {
            log.warn("[getRoomTypeByStoreAndName] 导入解析失败，房型不存在，rowNum={}, storeId={}, typeName={}",
                    rowNum, storeId, typeName);
            throw exception(HOTEL_ROOM_137, rowNum, typeName);
        }
        if (roomTypes.size() > 1) {
            log.warn("[getRoomTypeByStoreAndName] 导入解析失败，存在多个同名房型，rowNum={}, storeId={}, typeName={}",
                    rowNum, storeId, typeName);
            throw exception(HOTEL_ROOM_138, rowNum, typeName);
        }

        return roomTypes.get(0);
    }

    // ==================== 唯一性校验 ====================

    // ==================== 通用字符串工具 ====================

    private void validateTextRequired(String value, String message) {
        if (StrUtil.isBlank(value)) {
            log.warn("[validateTextRequired] 校验失败，message={}", message);
            throw exception(HOTEL_ROOM_139, message);
        }
    }

    private void validateTextLength(String value, int maxLength, String message) {
        if (StrUtil.isNotBlank(value) && value.trim().length() > maxLength) {
            log.warn("[validateTextLength] 校验失败，value={}, maxLength={}, message={}", value, maxLength, message);
            throw exception(HOTEL_ROOM_139, message);
        }
    }

    private String normalizeRoomIdentifierKey(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String trim(String value) {
        return value == null ? null : value.trim();
    }

    private Long toLong(Number value) {
        return value == null ? null : value.longValue();
    }

    private boolean numberEquals(Number a, Number b) {
        return a != null && b != null && a.longValue() == b.longValue();
    }


    /**
     * 办理入住请求
     * @param reqVO 入住请求
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long checkInRoom(RoomCheckInReqVO reqVO) {
        validateCheckInReqVO(reqVO);

        Long storeId = reqVO.getStoreId();
        Long roomId = reqVO.getRoomId();

        String username = SecurityFrameworkUtils.getLoginUserDisplayName();
        if (StrUtil.isBlank(username)) {
            username = SecurityFrameworkUtils.getLoginUserNickname();
        }
        if (StrUtil.isBlank(username)) {
            username = "system";
        }

        LocalDateTime now = LocalDateTime.now();

        try {
            RoomDO room = roomMapper.selectEnabledByIdAndStoreIdForUpdate(roomId, storeId);
            if (room == null) {
                log.info("[checkInRoom][房间不存在或不属于当前门店，storeId={}, roomId={}]", storeId, roomId);
                throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
            }

            if (!isRoomEnabled(room.getStatus())) {
                log.info("[checkInRoom][房间未启用，storeId={}, roomId={}, status={}]",
                        storeId, roomId, room.getStatus());
                throw exception(ErrorCodeConstants.ROOM_DISABLED);
            }

            // h_room.device_id 已删除，办理入住必须从当前绑定表校验主门锁。
            RoomDeviceBindDO masterLock = roomDeviceBindMapper.selectMasterLockByRoomId(storeId, roomId);
            if (masterLock == null) {
                log.info("[checkInRoom][房间未绑定主门锁，禁止入住，storeId={}, roomId={}]", storeId, roomId);
                throw exception(ErrorCodeConstants.ROOM_MASTER_LOCK_NOT_BOUND);
            }

            if (!isRoomCanCheckIn(room.getLiveStatus())) {
                log.info("[checkInRoom][房间当前不可入住，storeId={}, roomId={}, liveStatus={}]",
                        storeId, roomId, room.getLiveStatus());
                throw exception(ErrorCodeConstants.ROOM_ALREADY_OCCUPIED);
            }

//            if (!Objects.equals(room.getCleanState(), "干净房")) {
//                log.info("[checkInRoom][房间不是干净房，无法办理入住，storeId={}, roomId={}, cleanState={}]",
//                        storeId, roomId, room.getCleanState());
//                throw exception(ErrorCodeConstants.ROOM_NOT_CLEAN);
//            }
            if (!Objects.equals(room.getCleanState(), "干净房")) {
                log.warn("[checkInRoom][房间不是干净房，但根据业务要求允许办理入住，storeId={}, roomId={}, cleanState={}]",
                        storeId, roomId, room.getCleanState());
            }

            boolean conflict = liveOrderMapper.existsConflictLiveOrder(
                    storeId,
                    roomId,
                    reqVO.getLiveInAt(),
                    reqVO.getLiveOutAt()
            );

            if (conflict) {
                log.info("[checkInRoom][存在冲突入住单，storeId={}, roomId={}, liveInAt={}, liveOutAt={}]",
                        storeId, roomId, reqVO.getLiveInAt(), reqVO.getLiveOutAt());
                throw exception(ErrorCodeConstants.ROOM_ALREADY_OCCUPIED);
            }

            int roomUpdated = roomMapper.updateLiveStatusToOccupied(
                    roomId,
                    storeId,
                    username,
                    now
            );

            if (roomUpdated <= 0) {
                log.warn("[checkInRoom][更新房间入住状态失败，可能已被占用，storeId={}, roomId={}]", storeId, roomId);
                throw exception(ErrorCodeConstants.ROOM_ALREADY_OCCUPIED);
            }

            LiveOrderDO order = new LiveOrderDO();
            order.setStoreId(storeId);
            order.setRoomId(roomId);
            order.setStatus(1);
            order.setLiveInAt(reqVO.getLiveInAt());
            order.setLiveOutAt(reqVO.getLiveOutAt());
            order.setOriginalOrderId(null);
            order.setIsReplaced(0);
            order.setCreator(username);
            order.setUpdater(username);
            order.setCreateTime(now);
            order.setUpdateTime(now);
            order.setDeleted(false);

            liveOrderMapper.insert(order);

            Long liveOrderId = order.getId();
            if (liveOrderId == null) {
                log.error("[checkInRoom][创建入住单失败，入住单ID为空，storeId={}, roomId={}]", storeId, roomId);
                throw exception(ErrorCodeConstants.ROOM_CHECK_IN_FAILED);
            }

            String code = buildCheckInCode(liveOrderId, new Date());

            int codeUpdated = liveOrderMapper.updateCodeByIdAndStoreId(liveOrderId, storeId, code);
            if (codeUpdated <= 0) {
                log.error("[checkInRoom][更新入住单号失败，storeId={}, roomId={}, liveOrderId={}, code={}]",
                        storeId, roomId, liveOrderId, code);
                throw exception(ErrorCodeConstants.ROOM_CHECK_IN_FAILED);
            }

            GuestsDO guest = new GuestsDO();
            guest.setStoreId(storeId);
            guest.setOrderId(liveOrderId);
            guest.setName(StrUtil.trim(reqVO.getName()));
            guest.setPhone(StrUtil.trim(reqVO.getPhone()));
            guest.setIdNumber(StrUtil.blankToDefault(StrUtil.trim(reqVO.getIdNumber()), null));
            guest.setLiveInAt(reqVO.getLiveInAt());
            guest.setLiveOutAt(reqVO.getLiveOutAt());
            guest.setIsMain(1);
            guest.setStatus(1);
            guest.setCreator(username);
            guest.setUpdater(username);
            guest.setCreateTime(now);
            guest.setUpdateTime(now);
            guest.setDeleted(false);

            guestsMapper.insert(guest);

            if (guest.getId() == null) {
                log.error("[checkInRoom][创建入住人失败，住客ID为空，storeId={}, roomId={}, liveOrderId={}]",
                        storeId, roomId, liveOrderId);
                throw exception(ErrorCodeConstants.ROOM_CHECK_IN_FAILED);
            }

            OperationLogSaveReqVO logReqVO = new OperationLogSaveReqVO();
            logReqVO.setStoreId(storeId);
            logReqVO.setOrderId(liveOrderId);
            logReqVO.setOperationType(OperationType.CHECK_IN.getCode());
            logReqVO.setOperationDesc("办理入住成功，办理时间：" + formatDateTime(now)
                    + "，入住时间：" + formatDateTime(reqVO.getLiveInAt())
                    + "，预计离店时间：" + formatDateTime(reqVO.getLiveOutAt())
                    + "，主入住人：" + StrUtil.trim(reqVO.getName()));

            operationLogService.createOperationLog(logReqVO);

            log.info("[checkInRoom][办理入住成功，storeId={}, roomId={}, liveOrderId={}, code={}, name={}]",
                    storeId,
                    roomId,
                    liveOrderId,
                    code,
                    reqVO.getName());

            return liveOrderId;
        } catch (ServiceException e) {
            throw e;
        } catch (Exception e) {
            log.error("[checkInRoom][办理入住失败，storeId={}, roomId={}, name={}, liveInAt={}, liveOutAt={}]",
                    storeId,
                    roomId,
                    reqVO.getName(),
                    reqVO.getLiveInAt(),
                    reqVO.getLiveOutAt(),
                    e);
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_FAILED);
        }
    }


    /**
     * 判断房间是否启用。
     *
     * 兼容：
     * 1. Integer 类型：1
     * 2. String 类型："1"
     * 3. Character 类型：'1'
     */
    private boolean isRoomEnabled(Object status) {
        if (status == null) {
            return false;
        }
        return "1".equals(String.valueOf(status).trim());
    }

    /**
     * 判断房间是否可以办理入住
     *
     * 规则说明：
     * 1. liveStatus = null：历史数据或新增房间未初始化，按空房处理；
     * 2. liveStatus = ""：空字符串，按空房处理；
     * 3. liveStatus = 0：空房，可以入住；
     * 4. liveStatus = 1：在住，不可入住；
     * 5. liveStatus = 其它值：默认不可入住，避免状态异常导致重复入住。
     *
     * @param liveStatus 房间入住状态
     * @return true = 可以入住；false = 不可入住
     */
    private boolean isRoomCanCheckIn(Object liveStatus) {
        // 兼容历史数据：live_status 为空时，按空房处理
        if (liveStatus == null) {
            return true;
        }

        String statusStr = String.valueOf(liveStatus).trim();

        // 兼容空字符串
        if (statusStr.isEmpty()) {
            return true;
        }

        Integer value;
        try {
            value = Integer.valueOf(statusStr);
        } catch (NumberFormatException e) {
            log.warn("[isRoomCanCheckIn][liveStatus 非数字，liveStatus={}]", liveStatus);
            return false;
        }

        return Objects.equals(value, ROOM_LIVE_STATUS_EMPTY);
    }


    @Override
    public List<RoomStatusRespVO> getChangeRoomTargetList(Long storeId, Long oldRoomId, Long oldOrderId) {
        requireStorePermission(storeId);
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        Long excludeRoomId = resolveChangeRoomExcludeRoomId(storeId, oldRoomId, oldOrderId);

        /*
         * Mapper 先排除：非本门店、删除、停用、公共区域强标记、已有入住中订单、当前原房间；
         * Service 再按 PC 端 changeRoomForm.vue 的 isChangeRoomCandidate 规则做一次最终兜底。
         */
        List<RoomStatusJoinRespVO> joinList = roomMapper.selectChangeRoomTargetStatusList(storeId, excludeRoomId);
        List<RoomStatusRespVO> roomStatusList = buildRoomStatusRespList(storeId, joinList);

        if (CollUtil.isEmpty(roomStatusList)) {
            return Collections.emptyList();
        }

        return roomStatusList.stream()
                .filter(room -> isChangeRoomTargetRoom(room, excludeRoomId))
                .collect(Collectors.toList());
    }

    /**
     * 解析换房时需要排除的原房间 ID。
     *
     * <p>B 端可以直接传 oldRoomId；如果页面只有 oldOrderId，则后端根据原入住单解析 roomId。</p>
     */
    private Long resolveChangeRoomExcludeRoomId(Long storeId, Long oldRoomId, Long oldOrderId) {
        if (oldRoomId != null) {
            return oldRoomId;
        }
        if (oldOrderId == null) {
            return null;
        }

        LiveOrderDO oldOrder = liveOrderMapper.selectOne(new LambdaQueryWrapper<LiveOrderDO>()
                .select(LiveOrderDO::getId, LiveOrderDO::getRoomId)
                .eq(LiveOrderDO::getId, oldOrderId)
                .eq(LiveOrderDO::getStoreId, storeId)
                .eq(LiveOrderDO::getDeleted, false)
                .last("LIMIT 1"));

        if (oldOrder == null) {
            throw exception(LIVE_ORDER_NOT_EXISTS);
        }
        return oldOrder.getRoomId();
    }

    @Override
    public List<RoomStatusRespVO> getRoomStatusListByStoreId(Long storeId) {
        requireStorePermission(storeId);
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        List<RoomStatusJoinRespVO> joinList = roomMapper.selectRoomStatusListByStoreId(storeId);
        return buildRoomStatusRespList(storeId, joinList);
    }

    /** 选择最近状态记录，避免历史重复记录覆盖新电量。 */
    private static SelfIotDeviceStatusDO newerDeviceStatus(SelfIotDeviceStatusDO a, SelfIotDeviceStatusDO b) {
        LocalDateTime aTime = a.getLastReportTime() == null ? a.getUpdateTime() : a.getLastReportTime();
        LocalDateTime bTime = b.getLastReportTime() == null ? b.getUpdateTime() : b.getLastReportTime();
        if (aTime == null) return b;
        if (bTime == null) return a;
        return bTime.isAfter(aTime) ? b : a;
    }

    /** 只接受 BLE 协议允许的 0-100 百分比；255、负数和大于100均视为未知。 */
    private Integer resolveRoomPower(SelfIotDeviceStatusDO status, DeviceDO device, String roomPower) {
        Integer value = normalizeRoomPower(status == null ? null : status.getPower());
        if (value != null) return value;
        value = normalizeRoomPower(device == null ? null : device.getPower());
        if (value != null) return value;
        try {
            return normalizeRoomPower(roomPower == null || roomPower.trim().isEmpty()
                    ? null : Integer.valueOf(roomPower.trim()));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer normalizeRoomPower(Integer power) {
        return power == null || power < 0 || power > 100 ? null : power;
    }

    @Override
    public PageResult<RoomStatusRespVO> getRoomStatusPage(RoomStatusPageReqVO pageReqVO) {
        if (pageReqVO == null || pageReqVO.getStoreId() == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        requireStorePermission(pageReqVO.getStoreId());

        long sqlStartedAt = System.nanoTime();
        PageResult<RoomStatusJoinRespVO> joinPage = roomMapper.selectRoomStatusPage(pageReqVO);
        long sqlElapsedMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - sqlStartedAt);
        long enrichmentStartedAt = System.nanoTime();
        List<RoomStatusRespVO> list = buildRoomStatusRespList(pageReqVO.getStoreId(), joinPage.getList(), true);
        long enrichElapsedMs = java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - enrichmentStartedAt);
        if (sqlElapsedMs + enrichElapsedMs >= 800L) {
            log.warn("[RoomStatusPage][slow] storeId={}, pageNo={}, pageSize={}, sqlMs={}, enrichMs={}, total={}, rows={}",
                    pageReqVO.getStoreId(), pageReqVO.getPageNo(), pageReqVO.getPageSize(),
                    sqlElapsedMs, enrichElapsedMs, joinPage.getTotal(), list.size());
        }
        return new PageResult<>(list, joinPage.getTotal());
    }

    /**
     * 统一组装房态返回对象。
     *
     * 说明：列表接口和分页接口都走这里，避免两个接口返回字段不一致。
     */
    private List<RoomStatusRespVO> buildRoomStatusRespList(Long storeId, List<RoomStatusJoinRespVO> joinList) {
        return buildRoomStatusRespList(storeId, joinList, false);
    }

    /**
     * 分页接口需从当前页主门锁批量补全设备版本；全量/换房接口仍采用原 JOIN 字段。
     * 不能对每间房逐条查询 h_device，以免产生 N+1 查询。
     */
    private List<RoomStatusRespVO> buildRoomStatusRespList(Long storeId,
                                                            List<RoomStatusJoinRespVO> joinList,
                                                            boolean hydratePageDeviceVersions) {
        if (CollUtil.isEmpty(joinList)) {
            return Collections.emptyList();
        }

        // ---------------------------
        // 1. 批量收集当前门店下的有效入住单ID
        // ---------------------------
        Set<Long> orderIds = joinList.stream()
                .map(RoomStatusJoinRespVO::getLiveOrderId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());

        // ---------------------------
        // 2. 批量查询发卡数量
        // ---------------------------
        Map<Long, Integer> cardCountMap = CollUtil.isEmpty(orderIds)
                ? Collections.emptyMap()
                : cardRecordMapper.selectCountMapByOrderIds(storeId, orderIds);

        // ---------------------------
        // 3. 批量查询入住人数
        // ---------------------------
        Map<Long, Integer> guestsCountMap = CollUtil.isEmpty(orderIds)
                ? Collections.emptyMap()
                : guestsMapper.selectCountMapByOrderIds(storeId, orderIds);

        // ---------------------------
        // 4. 当前门店下主门锁绑定关系，用于返回 deviceId / hasMasterLock。
        // ---------------------------
        Set<Long> roomIds = joinList.stream()
                .map(RoomStatusJoinRespVO::getRoomId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, RoomDeviceBindDO> masterLockMap = roomDeviceBindMapper
                .selectActiveMasterLocksByRoomIds(storeId, roomIds).stream()
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, item -> item, (a, b) -> a));

        // 当前页主门锁设备ID：一次性批量查询设备表和最近状态表，避免逐房间 N+1 查询。
        Set<Long> masterDeviceIds = masterLockMap.values().stream()
                .map(RoomDeviceBindDO::getDeviceId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, DeviceDO> masterDeviceMap = Collections.emptyMap();
        Map<Long, SelfIotDeviceStatusDO> masterStatusMap = Collections.emptyMap();
        if (!masterDeviceIds.isEmpty()) {
            masterDeviceMap = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                            .in(DeviceDO::getId, masterDeviceIds)
                            .eq(DeviceDO::getDeleted, false))
                    .stream().collect(Collectors.toMap(DeviceDO::getId, device -> device, (a, b) -> a));
            List<SelfIotDeviceStatusDO> statuses = selfIotDeviceStatusMapper.selectList(
                    new LambdaQueryWrapper<SelfIotDeviceStatusDO>()
                            .in(SelfIotDeviceStatusDO::getDeviceId, masterDeviceIds)
                            .eq(SelfIotDeviceStatusDO::getDeleted, false));
            masterStatusMap = statuses.stream()
                    .filter(status -> status.getDeviceId() != null)
                    .collect(Collectors.toMap(SelfIotDeviceStatusDO::getDeviceId, status -> status,
                            RoomServiceImpl::newerDeviceStatus));
        }

        // 仅分页需要这一步：按当前页的门锁 MAC 一次性获取硬件/固件版本。
        Map<String, DeviceDO> pageDeviceVersions = Collections.emptyMap();
        if (hydratePageDeviceVersions && !masterLockMap.isEmpty()) {
            Set<String> deviceMacs = masterLockMap.values().stream()
                    .map(RoomDeviceBindDO::getDeviceMac)
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toSet());
            if (!deviceMacs.isEmpty()) {
                pageDeviceVersions = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                                .select(DeviceDO::getDeviceMac,
                                        DeviceDO::getHardwareVersion,
                                        DeviceDO::getFirmwareVersion,
                                        DeviceDO::getLastBroadcastTime)
                                .in(DeviceDO::getDeviceMac, deviceMacs)
                                .eq(DeviceDO::getDeleted, false))
                        .stream()
                        .collect(Collectors.toMap(DeviceDO::getDeviceMac, device -> device, (a, b) -> a));
            }
        }

        // ---------------------------
        // 5. 组装返回结果
        // ---------------------------
        List<RoomStatusRespVO> result = new ArrayList<>(joinList.size());
        for (RoomStatusJoinRespVO item : joinList) {
            RoomStatusRespVO respVO = new RoomStatusRespVO();

            // ---------------------------
            // 房间主信息
            // ---------------------------
            respVO.setId(item.getRoomId());
            respVO.setStoreId(item.getStoreId());
            respVO.setBuildId(item.getBuildId());
            respVO.setFloorId(item.getFloorId());
            respVO.setTypeId(item.getTypeId());

            respVO.setNum(item.getNum());
            respVO.setNickNum(item.getNickNum());
            respVO.setStatus(item.getStatus());
            respVO.setType(item.getType());
            RoomDeviceBindDO masterLock = masterLockMap.get(item.getRoomId());
            if (masterLock != null) {
                respVO.setDeviceId(masterLock.getDeviceMac());
                respVO.setHasMasterLock(true);
            } else {
                respVO.setHasMasterLock(false);
            }
            respVO.setCleanState(item.getCleanState());

            // 电量优先级：最近一次设备状态上报 > 设备表 > 房间冗余字段。
            // BLE 协议 0xFF/255 为未知电量；无有效数据时返回 null，不能伪装成 0%。
            DeviceDO masterDevice = masterLock == null ? null : masterDeviceMap.get(masterLock.getDeviceId());
            SelfIotDeviceStatusDO masterStatus = masterLock == null ? null : masterStatusMap.get(masterLock.getDeviceId());
            Integer effectivePower = resolveRoomPower(masterStatus, masterDevice, item.getPower());
            respVO.setPower(effectivePower == null ? null : String.valueOf(effectivePower));

            // ---------------------------
            // 设备版本信息
            // ---------------------------
            DeviceDO pageDevice = masterLock == null ? null : pageDeviceVersions.get(masterLock.getDeviceMac());
            respVO.setHardwareVersion(pageDevice != null ? pageDevice.getHardwareVersion() : item.getHardwareVersion());
            respVO.setFirmwareVersion(pageDevice != null ? pageDevice.getFirmwareVersion() : item.getFirmwareVersion());
            respVO.setLastBroadcastTime(pageDevice == null ? null : pageDevice.getLastBroadcastTime());

            // ---------------------------
            // 入住人数
            // ---------------------------
            if (item.getLiveOrderId() != null) {
                respVO.setGuestsCount(guestsCountMap.getOrDefault(item.getLiveOrderId(), 0));
            } else {
                respVO.setGuestsCount(0);
            }

            // ---------------------------
            // 发卡数量
            // ---------------------------
            if (item.getLiveOrderId() != null) {
                respVO.setCardCount(cardCountMap.getOrDefault(item.getLiveOrderId(), 0));
            } else {
                respVO.setCardCount(0);
            }

            // ---------------------------
            // 入住状态（以当前有效入住单为唯一权威来源）
            //
            // 不能在没有 status=1 的有效入住单时回退使用 h_room.live_status：
            // live_status 是冗余缓存字段，历史退房、人工修数或旧版本业务可能使其残留为 1，
            // 一旦回退该字段，就会把“无有效订单”的空房再次显示成在住。
            // 当前 SQL 已按 store_id、room_id、status=1、deleted=false 关联有效订单。
            // 因此：有有效订单=1；没有有效订单=2。
            // ---------------------------
            respVO.setLiveStatus(item.getLiveOrderId() != null ? 1 : 2);

            // ---------------------------
            // storeVO
            // ---------------------------
            if (item.getStoreId() != null || StrUtil.isNotBlank(item.getStoreName())) {
                RoomStatusRespVO.StoreSimpleVO storeVO = new RoomStatusRespVO.StoreSimpleVO();
                storeVO.setId(item.getStoreId());
                storeVO.setName(item.getStoreName());
                respVO.setStoreVO(storeVO);
            }

            // ---------------------------
            // buildVO
            // ---------------------------
            if (item.getBuildId() != null || StrUtil.isNotBlank(item.getBuildName())) {
                RoomStatusRespVO.BuildSimpleVO buildVO = new RoomStatusRespVO.BuildSimpleVO();
                buildVO.setId(item.getBuildId());
                buildVO.setName(item.getBuildName());
                buildVO.setCode(item.getBuildCode());
                respVO.setBuildVO(buildVO);
            }

            // ---------------------------
            // floorVO
            // ---------------------------
            if (item.getFloorId() != null || StrUtil.isNotBlank(item.getFloorName())) {
                RoomStatusRespVO.FloorSimpleVO floorVO = new RoomStatusRespVO.FloorSimpleVO();
                floorVO.setId(item.getFloorId());
                floorVO.setName(item.getFloorName());
                floorVO.setCode(item.getFloorCode());
                respVO.setFloorVO(floorVO);
            }

            // ---------------------------
            // roomTypeVO
            // ---------------------------
            if (item.getTypeId() != null || StrUtil.isNotBlank(item.getTypeName())) {
                RoomStatusRespVO.RoomTypeSimpleVO roomTypeVO = new RoomStatusRespVO.RoomTypeSimpleVO();
                roomTypeVO.setId(item.getTypeId());
                roomTypeVO.setName(item.getTypeName());
                roomTypeVO.setCode(item.getTypeCode());
                respVO.setRoomTypeVO(roomTypeVO);
            }

            // ---------------------------
            // liveOrderVO
            // ---------------------------
            if (item.getLiveOrderId() != null) {
                RoomStatusRespVO.LiveOrderSimpleVO liveOrderVO = new RoomStatusRespVO.LiveOrderSimpleVO();
                liveOrderVO.setId(item.getLiveOrderId());
                liveOrderVO.setCode(item.getLiveOrderCode());
                liveOrderVO.setStoreId(item.getStoreId());
                liveOrderVO.setRoomId(item.getRoomId());
                liveOrderVO.setStatus(item.getLiveOrderStatus());
                liveOrderVO.setLiveInAt(item.getLiveInAt());
                liveOrderVO.setLiveOutAt(item.getLiveOutAt());
                liveOrderVO.setOriginalOrderId(item.getOriginalOrderId());
                liveOrderVO.setIsReplaced(item.getIsReplaced());
                respVO.setLiveOrderVO(liveOrderVO);
            }

            result.add(respVO);
        }

        return result;
    }

    /**
     * 判断房间是否可以作为换房目标。
     *
     * <p>该判断与 PC 端 changeRoomForm.vue 的 isChangeRoomCandidate 保持一致：</p>
     * <ol>
     *     <li>不能是当前原房间；</li>
     *     <li>必须启用；</li>
     *     <li>不能是公共区域/公共房；</li>
     *     <li>不能存在当前入住单，liveStatus=1 或 clean_state 显示入住也要排除；</li>
     *     <li>必须是空房：liveStatus=2，或历史 liveStatus=0/null 且 clean_state 表示空净/空脏；</li>
     *     <li>维修、停用等异常 clean_state 不能换入。</li>
     * </ol>
     */
    private boolean isChangeRoomTargetRoom(RoomStatusRespVO room, Long excludeRoomId) {
        if (room == null || room.getId() == null) {
            return false;
        }
        if (excludeRoomId != null && Objects.equals(room.getId(), excludeRoomId)) {
            return false;
        }
        if (!isEnabledRoomForChange(room)) {
            return false;
        }
        if (isPublicAreaRoomForChange(room)) {
            return false;
        }
        if (isOccupiedRoomForChange(room)) {
            return false;
        }
        if (!isEmptyRoomForChange(room)) {
            return false;
        }
        return !isAbnormalCleanStateForChange(room.getCleanState());
    }

    private boolean isEnabledRoomForChange(RoomStatusRespVO room) {
        if (room == null) {
            return false;
        }
        String status = StrUtil.trimToEmpty(room.getStatus());
        return StrUtil.isBlank(status) || "1".equals(status);
    }

    private boolean isPublicAreaRoomForChange(RoomStatusRespVO room) {
        if (room == null) {
            return false;
        }

        // 强规则：h_room.type = 1 表示公共区域/公用房间。
        if (Objects.equals(room.getType(), 1)) {
            return true;
        }

        String roomTypeName = room.getRoomTypeVO() == null ? "" : StrUtil.nullToEmpty(room.getRoomTypeVO().getName());
        String roomTypeCode = room.getRoomTypeVO() == null ? "" : StrUtil.nullToEmpty(room.getRoomTypeVO().getCode());

        String text = StrUtil.nullToEmpty(room.getNickNum())
                + " " + StrUtil.nullToEmpty(room.getNum())
                + " " + roomTypeName
                + " " + roomTypeCode;

        for (String keyword : CHANGE_ROOM_PUBLIC_ROOM_KEYWORDS) {
            if (StrUtil.isNotBlank(keyword) && text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOccupiedRoomForChange(RoomStatusRespVO room) {
        if (room == null) {
            return true;
        }
        return room.getLiveOrderVO() != null
                || Objects.equals(room.getLiveStatus(), ROOM_LIVE_STATUS_LIVING)
                || isOccupiedByCleanStateForChange(room.getCleanState());
    }

    private boolean isEmptyRoomForChange(RoomStatusRespVO room) {
        if (room == null || room.getLiveOrderVO() != null || isOccupiedByCleanStateForChange(room.getCleanState())) {
            return false;
        }

        Integer liveStatus = room.getLiveStatus();

        // 已入住是强规则，不能换入。
        if (Objects.equals(liveStatus, ROOM_LIVE_STATUS_LIVING)) {
            return false;
        }

        // 正常新规则：2 = 空房。
        if (Objects.equals(liveStatus, ROOM_LIVE_STATUS_EMPTY)) {
            return true;
        }

        // 历史兼容：0/null 没维护时，再看中文 clean_state。
        if (Objects.equals(liveStatus, ROOM_LIVE_STATUS_UNKNOWN) || liveStatus == null) {
            return isEmptyByCleanStateForChange(room.getCleanState());
        }

        // 其它异常数字状态，为安全起见不允许换。
        return false;
    }

    private String normalizeCleanStateForChange(String cleanState) {
        String state = StrUtil.trimToEmpty(cleanState).replaceAll("\\s+", "");
        if (StrUtil.isBlank(state)) {
            return "";
        }
        if (CHANGE_ROOM_CLEAN_STATES.contains(state)) {
            return ROOM_CLEAN_STATE_CLEAN;
        }
        if (CHANGE_ROOM_DIRTY_STATES.contains(state)) {
            return ROOM_CLEAN_STATE_DIRTY;
        }
        return state;
    }

    private boolean isEmptyByCleanStateForChange(String cleanState) {
        String state = normalizeCleanStateForChange(cleanState);
        if (StrUtil.isBlank(state)) {
            return false;
        }
        return ROOM_CLEAN_STATE_CLEAN.equals(state)
                || ROOM_CLEAN_STATE_DIRTY.equals(state)
                || state.contains("空");
    }

    private boolean isAbnormalCleanStateForChange(String cleanState) {
        String state = normalizeCleanStateForChange(cleanState);
        if (StrUtil.isBlank(state)) {
            return false;
        }
        for (String keyword : CHANGE_ROOM_ABNORMAL_CLEAN_STATES) {
            if (StrUtil.isNotBlank(keyword) && state.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean isOccupiedByCleanStateForChange(String cleanState) {
        String state = normalizeCleanStateForChange(cleanState);
        if (StrUtil.isBlank(state)) {
            return false;
        }
        for (String keyword : CHANGE_ROOM_OCCUPIED_CLEAN_STATE_KEYWORDS) {
            if (StrUtil.isNotBlank(keyword) && state.contains(keyword)) {
                return true;
            }
        }
        return false;
    }


    /**
     * 校验办理入住请求
     *
     * 核心规则：
     * 1. reqVO 不能为空
     * 2. storeId 不能为空
     * 3. roomId 不能为空
     * 4. 门店必须存在
     * 5. 当前登录用户必须有该门店权限
     * 6. 入住时间不能为空
     * 7. 退房时间不能为空
     * 8. 退房时间必须大于入住时间
     * 9. 入住人姓名不能为空
     * 10. 入住人手机号不能为空
     */
    private void validateCheckInReqVO(RoomCheckInReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_REQ_REQUIRED);
        }

        Long storeId = reqVO.getStoreId();
        if (storeId == null) {
            throw exception(ErrorCodeConstants.STORE_ID_REQUIRED);
        }
        requireStorePermission(storeId);

        Long roomId = reqVO.getRoomId();
        if (roomId == null) {
            throw exception(ErrorCodeConstants.ROOM_ID_REQUIRED);
        }

        StoreDO store = storeMapper.selectValidStoreById(storeId);
        if (store == null) {
            throw exception(ErrorCodeConstants.STORE_NOT_EXISTS);
        }

        if (reqVO.getLiveInAt() == null) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_TIME_REQUIRED);
        }

        if (reqVO.getLiveOutAt() == null) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_REQUIRED);
        }

        if (!reqVO.getLiveOutAt().isAfter(reqVO.getLiveInAt())) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_INVALID);
        }

        // 【允许空手机号/空姓名】姓名、手机号均为非必填，此处不再拦截。
        // 空值可正常入库：h_guests.name/phone 均为 NULL DEFAULT NULL；
        // 判重与离店恢复遇空手机号自动跳过；脱敏、统计、离店关单均基于 guestId+status，不依赖手机号。

        // 身份证号如果业务不是强制，可以继续不校验
        // if (StrUtil.isBlank(reqVO.getIdNumber())) {
        //     throw exception(ErrorCodeConstants.ROOM_CHECK_IN_ID_NUMBER_REQUIRED);
        // }
    }

    /**
     * 生成入住单号
     * 例：RZ2026041500000001
     */
    private String buildCheckInCode(Long liveOrderId, Date currentDate) {
        return "RZ"
                + DateUtils.parseDateToStr("yyyyMMdd", currentDate)
                + String.format("%08d", liveOrderId);
    }


    /**
     * 获取当前操作人
     */
    private LoginUser getOperator() {
        return SecurityFrameworkUtils.getLoginUser();
    }


    @Override
    public List<RoomDO> getRoomListByStoreId(Long storeId) {
        requireStorePermission(storeId);
        // 1. 校验门店是否存在
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.STORE_NOT_EXISTS);
        }

        // 2. 查询该门店下的房间列表
        List<RoomDO> list = roomMapper.selectListByStoreId(storeId);
        fillMasterLockInfo(list);
        return list;
    }


    //新增相关校验方法

    /**
     * 校验楼层必须存在，并且必须属于当前门店 + 当前楼栋
     *
     * 参数顺序固定：
     * 1. floorId
     * 2. storeId
     * 3. buildId
     */
    private FloorDO getRequiredFloor(Long floorId, Long storeId, Long buildId) {
        log.info("[getRequiredFloor] 开始校验楼层，floorId={}, storeId={}, buildId={}",
                floorId, storeId, buildId);

        if (floorId == null) {
            throw exception(FLOOR_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (buildId == null) {
            throw exception(BUILD_ID_REQUIRED);
        }

        FloorDO floor = floorMapper.selectOne(new LambdaQueryWrapperX<FloorDO>()
                .eq(FloorDO::getId, floorId)
                .eq(FloorDO::getStoreId, storeId)
                .eq(FloorDO::getBuildId, buildId)
                .eq(FloorDO::getDeleted, false)
                .last("LIMIT 1"));

        if (floor == null) {
            log.warn("[getRequiredFloor] 校验失败，楼层不存在或不属于当前门店/楼栋，floorId={}, storeId={}, buildId={}",
                    floorId, storeId, buildId);
            throw exception(FLOOR_NOT_EXISTS);
        }

        log.info("[getRequiredFloor] 楼层校验通过，floorId={}, storeId={}, buildId={}, floorName={}",
                floorId, storeId, buildId, floor.getName());

        return floor;
    }

    /**
     * 校验房型必须存在，并且必须属于当前门店
     */
    private RoomTypeDO getRequiredRoomType(Long typeId, Long storeId) {
        log.info("[getRequiredRoomType] 开始校验房型，typeId={}, storeId={}", typeId, storeId);

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (typeId == null) {
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }

        RoomTypeDO roomType = roomTypeMapper.selectOne(new LambdaQueryWrapperX<RoomTypeDO>()
                .eq(RoomTypeDO::getId, typeId)
                .eq(RoomTypeDO::getStoreId, storeId)
                .eq(RoomTypeDO::getDeleted, false)
                .last("LIMIT 1"));

        if (roomType == null) {
            log.warn("[getRequiredRoomType] 校验失败，房型不存在或不属于当前门店，typeId={}, storeId={}",
                    typeId, storeId);
            throw exception(ROOM_TYPE_NOT_EXISTS);
        }

        log.info("[getRequiredRoomType] 房型校验通过，typeId={}, storeId={}, roomTypeName={}",
                typeId, storeId, roomType.getName());

        return roomType;
    }

    /**
     * 根据前缀、数字、后缀生成房间号
     *
     * 示例：
     * prefix = A
     * num = 101
     * suffix = B
     * 结果：A101B
     */
    private String buildRoomNum(String prefix, Integer num, String suffix) {
        String realPrefix = StrUtil.blankToDefault(prefix, "");
        String realSuffix = StrUtil.blankToDefault(suffix, "");

        if (num == null) {
            return realPrefix + realSuffix;
        }

        return realPrefix + num + realSuffix;
    }


    /**
     * 校验批量创建房间请求参数
     *
     * 核心规则：
     * 1. storeId 不能为空
     * 2. buildId 不能为空
     * 3. floorId 不能为空
     * 4. typeId 不能为空
     * 5. startNum / endNum 不能为空
     * 6. startNum 必须小于等于 endNum
     * 7. 一次批量创建数量不能过大
     */
    private void validateBatchReq(RoomBatchSaveReqVO batchReqVO) {
        if (batchReqVO == null) {
            throw exception(ROOM_BATCH_CREATE_REQ_REQUIRED);
        }

        Long storeId = batchReqVO.getStoreId();
        Long buildId = batchReqVO.getBuildId();
        Long floorId = batchReqVO.getFloorId();
        Long typeId = batchReqVO.getTypeId();

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (buildId == null) {
            throw exception(BUILD_ID_REQUIRED);
        }

        if (floorId == null) {
            throw exception(FLOOR_ID_REQUIRED);
        }

        if (typeId == null) {
            throw exception(ROOM_TYPE_ID_REQUIRED);
        }
        // 前后缀最终也是房间号的一部分，不能包含“房”、字母或符号。
        if (!RoomNumberRules.isOptionalDigitsOnly(batchReqVO.getPrefix())
                || !RoomNumberRules.isOptionalDigitsOnly(batchReqVO.getSuffix())) {
            throw exception(ROOM_BATCH_PREFIX_SUFFIX_DIGITS_ONLY);
        }

        Integer startNum = batchReqVO.getStartNum();
        Integer endNum = batchReqVO.getEndNum();

        if (startNum == null || endNum == null) {
            throw exception(ROOM_BATCH_NUM_INVALID);
        }

        if (startNum <= 0 || endNum <= 0) {
            throw exception(ROOM_BATCH_NUM_INVALID);
        }

        if (startNum > endNum) {
            throw exception(ROOM_BATCH_NUM_INVALID);
        }

        int totalCount = endNum - startNum + 1;

        if (totalCount <= 0) {
            throw exception(ROOM_BATCH_NUM_INVALID);
        }

        // 建议限制单次最多 500 个，避免一次请求插入太多
        if (totalCount > 500) {
            throw exception(ROOM_BATCH_NUM_TOO_MANY);
        }

        // 校验排除房号必须在 startNum ~ endNum 范围内
        if (CollUtil.isNotEmpty(batchReqVO.getExcludeNums())) {
            for (Integer excludeNum : batchReqVO.getExcludeNums()) {
                if (excludeNum == null) {
                    throw exception(ROOM_BATCH_EXCLUDE_NUM_INVALID);
                }
                if (excludeNum < startNum || excludeNum > endNum) {
                    throw exception(ROOM_BATCH_EXCLUDE_NUM_INVALID);
                }
            }
        }

        log.info("[validateBatchReq] 批量创建房间基础参数校验通过，storeId={}, buildId={}, floorId={}, typeId={}, startNum={}, endNum={}, totalCount={}",
                storeId, buildId, floorId, typeId, startNum, endNum, totalCount);
    }


    /**
     * 根据设备 MAC 全局查询绑定房间信息。
     *
     * 权限规则：
     * 1. 门锁未绑定：返回 null；
     * 2. 门锁已绑定，且当前账号拥有原绑定门店权限：返回完整位置，并允许前端确认换绑；
     * 3. 门锁已绑定，但当前账号没有原绑定门店权限：只返回“已绑定”状态，不返回门店 / 楼栋 / 楼层 / 房间信息，也不允许换绑。
     */
    @Override
    public RoomDeviceBindInfoRespVO getDeviceBindInfoByDeviceId(String deviceId) {
        String deviceMac = normalizeDeviceMac(deviceId);
        if (StrUtil.isBlank(deviceMac)) {
            throw exception(ROOM_DEVICE_ID_REQUIRED);
        }

        RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(deviceMac);
        if (bind == null) {
            return null;
        }

        if (!hasStorePermission(bind.getStoreId())) {
            return buildHiddenBoundRespVO(deviceMac);
        }

        return buildRoomDeviceBindInfoRespVO(bind);
    }

    /**
     * 房间绑定设备。
     *
     * 兼容旧接口：前端仍可传 id + deviceId，内部转换为新接口：roomId + deviceMac + MASTER_LOCK。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindDevice(RoomBindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO newReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO();
        newReqVO.setRoomId(reqVO.getRoomId() == null ? reqVO.getId() : reqVO.getRoomId());
        newReqVO.setStoreId(reqVO.getStoreId());
        newReqVO.setDeviceMac(normalizeDeviceMac(StrUtil.blankToDefault(reqVO.getDeviceMac(), reqVO.getDeviceId())));
        newReqVO.setBindRole("MASTER_LOCK");
        newReqVO.setPositionNo(1);
        newReqVO.setPrimaryFlag(1);
        newReqVO.setForceRebind(Boolean.TRUE.equals(reqVO.getForceRebind()));
        newReqVO.setRemark(StrUtil.blankToDefault(
                reqVO.getRemark(),
                Boolean.TRUE.equals(reqVO.getForceRebind()) ? "后台房间管理换绑主门锁" : "后台房间管理绑定主门锁"
        ));
        roomDeviceBindService.bindDevice(newReqVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindDeviceNew(RoomBindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }
        String mac = normalizeDeviceMac(StrUtil.blankToDefault(reqVO.getDeviceMac(), reqVO.getDeviceId()));
        DeviceDO deviceDO = deviceMapper.selectByDeviceMac(mac);

        log.info("[bindDeviceNew] mac={}, deviceDO={}, deviceType={}", mac, deviceDO, deviceDO != null ? deviceDO.getDeviceType() : null);

        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO newReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO();
        newReqVO.setRoomId(reqVO.getRoomId() == null ? reqVO.getId() : reqVO.getRoomId());
        newReqVO.setStoreId(reqVO.getStoreId());
        newReqVO.setDeviceMac(mac);
        //deviceType为空默认门锁
        newReqVO.setBindRole("MASTER_LOCK");
        if (deviceDO != null && deviceDO.getDeviceType() != null) {
            int deviceType = deviceDO.getDeviceType();
            log.info("[bindDeviceNew] 开始匹配 deviceType={}", deviceType);
            for (RoomDeviceBindRoleEnum bindRoleEnum : RoomDeviceBindRoleEnum.values()) {
                log.info("[bindDeviceNew] 枚举项: role={}, deviceType={}, 匹配={}", bindRoleEnum.getRole(), bindRoleEnum.getDeviceType(), bindRoleEnum.getDeviceType().equals(deviceType));
                if (bindRoleEnum.getDeviceType().equals(deviceType)) {
                    newReqVO.setBindRole(bindRoleEnum.getRole());
                    log.info("[bindDeviceNew] 匹配成功, bindRole={}", bindRoleEnum.getRole());
                    break;
                }
            }
        } else {
            log.info("[bindDeviceNew] deviceDO 或 deviceType 为空, 使用默认 MASTER_LOCK");
        }
        log.info("[bindDeviceNew] 最终 bindRole={}", newReqVO.getBindRole());
        newReqVO.setPositionNo(1);
        newReqVO.setPrimaryFlag(1);
        newReqVO.setForceRebind(Boolean.TRUE.equals(reqVO.getForceRebind()));
        newReqVO.setRemark(StrUtil.blankToDefault(
                reqVO.getRemark(),
                Boolean.TRUE.equals(reqVO.getForceRebind()) ? "B端小程序换绑" : "B端小程序管理绑定"
        ));
        roomDeviceBindService.bindDevice(newReqVO);
    }

    /**
     * 房间解绑主门锁。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindDevice(RoomUnbindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO newReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO();
        newReqVO.setStoreId(reqVO.getStoreId());
        newReqVO.setRoomId(reqVO.getId());
        newReqVO.setBindRole("MASTER_LOCK");
        newReqVO.setPositionNo(1);
        newReqVO.setRemark("后台房间管理解绑主门锁");
        roomDeviceBindService.unbindDevice(newReqVO);
    }

    /**
     * 房间解绑设备。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindDeviceNew(RoomUnbindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO newReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO();
        newReqVO.setStoreId(reqVO.getStoreId());
        Long roomId = reqVO.getId();
        newReqVO.setRoomId(roomId);

        // 优先使用 bindId 精确解绑；否则按 bindRole + roomId 定位到具体设备类型的绑定，
        // 避免房间内绑定多种设备时误删其它类型（如房间同时绑了门锁与干接点，解绑干接点不应误删门锁）。
        if (reqVO.getBindId() != null) {
            newReqVO.setBindId(reqVO.getBindId());
        } else {
            newReqVO.setBindRole(StrUtil.trimToNull(reqVO.getBindRole()));
            newReqVO.setPositionNo(reqVO.getPositionNo() != null ? reqVO.getPositionNo() : 1);
        }

        newReqVO.setRemark("房间管理解绑设备");

        roomDeviceBindService.unbindDevice(newReqVO);
    }

    /**
     * 房间换绑设备：先解绑当前房间该角色位置的现有设备，再绑定目标设备。
     * 等价于 unbind + bind 合二为一，避免房间槽位已被占用时 bind 直接报错
     * （ROOM_ROLE_POSITION_ALREADY_BIND：当前房间该设备角色位置已绑定其它设备）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rebindDeviceNew(RoomBindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }
        String mac = normalizeDeviceMac(StrUtil.blankToDefault(reqVO.getDeviceMac(), reqVO.getDeviceId()));
        DeviceDO deviceDO = deviceMapper.selectByDeviceMac(mac);

        // 与目标设备类型一致的角色（同 bindDeviceNew 推导逻辑）
        String bindRole = "MASTER_LOCK";
        if (deviceDO != null && deviceDO.getDeviceType() != null) {
            for (RoomDeviceBindRoleEnum bindRoleEnum : RoomDeviceBindRoleEnum.values()) {
                if (bindRoleEnum.getDeviceType().equals(deviceDO.getDeviceType())) {
                    bindRole = bindRoleEnum.getRole();
                    break;
                }
            }
        }

        Long roomId = reqVO.getRoomId() == null ? reqVO.getId() : reqVO.getRoomId();

        // 1) 先解绑当前房间该角色位置的现有设备（无绑定则为 no-op）
        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO unbindReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomUnbindDeviceReqVO();
        unbindReqVO.setStoreId(reqVO.getStoreId());
        unbindReqVO.setRoomId(roomId);
        unbindReqVO.setBindRole(bindRole);
        unbindReqVO.setPositionNo(1);
        unbindReqVO.setRemark("B端小程序换绑-先解绑原设备");
        roomDeviceBindService.unbindDevice(unbindReqVO);

        // 2) 再绑定目标设备（forceRebind=true 处理目标设备绑在其它房间的情况）
        com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO bindReqVO =
                new com.nexloko.lkl.module.hotel.controller.admin.roomdevicebind.vo.RoomBindDeviceReqVO();
        bindReqVO.setRoomId(roomId);
        bindReqVO.setStoreId(reqVO.getStoreId());
        bindReqVO.setDeviceMac(mac);
        bindReqVO.setBindRole(bindRole);
        bindReqVO.setPositionNo(1);
        bindReqVO.setPrimaryFlag(1);
        bindReqVO.setForceRebind(true);
        bindReqVO.setRemark("B端小程序换绑");
        roomDeviceBindService.bindDevice(bindReqVO);
    }

    private RoomDeviceBindInfoRespVO buildRoomDeviceBindInfoRespVO(RoomDeviceBindDO bind) {
        if (bind == null) {
            return null;
        }

        RoomDeviceBindInfoRespVO respVO = new RoomDeviceBindInfoRespVO();
        respVO.setId(bind.getRoomId());
        respVO.setStoreId(bind.getStoreId());
        respVO.setBuildId(bind.getBuildId());
        respVO.setFloorId(bind.getFloorId());
        respVO.setDeviceId(bind.getDeviceMac());
        respVO.setDeviceMac(bind.getDeviceMac());
        respVO.setBound(true);
        respVO.setCanRebind(true);
        respVO.setPermissionDenied(false);

        RoomDO room = roomMapper.selectByIdAndStoreId(bind.getRoomId(), bind.getStoreId());
        if (room != null) {
            respVO.setNum(room.getNum());
            respVO.setNickNum(room.getNickNum());
            respVO.setBuildId(room.getBuildId());
            respVO.setFloorId(room.getFloorId());
        }

        StoreDO store = bind.getStoreId() == null ? null : storeMapper.selectById(bind.getStoreId());
        if (store != null) {
            respVO.setStoreName(store.getName());
        }

        BuildDO build = respVO.getBuildId() == null ? null : buildMapper.selectById(respVO.getBuildId());
        if (build != null) {
            respVO.setBuildName(build.getName());
        }

        FloorDO floor = respVO.getFloorId() == null ? null : floorMapper.selectById(respVO.getFloorId());
        if (floor != null) {
            respVO.setFloorName(StrUtil.blankToDefault(floor.getName(), floor.getFloorNumber() == null ? null : floor.getFloorNumber() + "层"));
            respVO.setFloorNumber(floor.getFloorNumber());
        }
        return respVO;
    }

    @Override
    public List<RoomRespVO> getBoundLockTargets(Long storeId, Collection<Long> roomIds) {
        requireStorePermission(storeId);
        return roomMapper.selectBoundLockTargets(storeId, roomIds);
    }

    @Override
    public List<DeviceBindStatRespVO> getDeviceBindStat(Long storeId) {
        requireStorePermission(storeId);
        // 1. 校验门店
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) {
            throw exception(STORE_NOT_EXISTS);
        }

        // 2. 当前门店全部房间
        List<RoomDO> allRooms = roomMapper.selectListByStoreId(storeId);

        // 3. 楼栋 / 楼层 名称映射
        Map<Long, String> buildNameMap = buildMapper.selectList(
                        new LambdaQueryWrapperX<BuildDO>().eq(BuildDO::getStoreId, storeId).eq(BuildDO::getDeleted, false))
                .stream().collect(Collectors.toMap(BuildDO::getId, BuildDO::getName, (a, b) -> a));
        Map<Long, String> floorNameMap = floorMapper.selectList(
                        new LambdaQueryWrapperX<FloorDO>().eq(FloorDO::getStoreId, storeId).eq(FloorDO::getDeleted, false))
                .stream().collect(Collectors.toMap(FloorDO::getId, FloorDO::getName, (a, b) -> a));

        // 4. 当前门店全部生效绑定：先取门店房间ID集合，再据房间归属查询绑定
        //    （不依赖绑定表自身的 store_id，兼容历史绑定数据该字段为空的情况）
        Set<Long> storeRoomIds = allRooms.stream().map(RoomDO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        List<RoomDeviceBindDO> binds;
        if (CollUtil.isNotEmpty(storeRoomIds)) {
            binds = roomDeviceBindMapper.selectList(new LambdaQueryWrapperX<RoomDeviceBindDO>()
                    .in(RoomDeviceBindDO::getRoomId, storeRoomIds)
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .orderByAsc(RoomDeviceBindDO::getRoomId));
        } else {
            binds = Collections.emptyList();
        }
        Map<Integer, Map<Long, List<String>>> bindMap = new HashMap<>();
        for (RoomDeviceBindDO b : binds) {
            if (b.getDeviceType() == null || b.getRoomId() == null) {
                continue;
            }
            Map<Long, List<String>> roomMap = bindMap.computeIfAbsent(b.getDeviceType(), k -> new HashMap<>());
            List<String> macList = roomMap.computeIfAbsent(b.getRoomId(), k -> new ArrayList<>());
            if (b.getDeviceMac() != null) {
                macList.add(b.getDeviceMac());
            }
        }

        // 网关统计必须以“当前有效 GATEWAY 房间绑定”为锚点，禁止拼接历史多个 MAC。
        // 只做一次批量拓扑查询，避免对每个房间执行一次数据库查询。
        Map<Long, RoomDeviceBindDO> currentGatewayByRoom = new HashMap<>();
        for (RoomDeviceBindDO bind : binds) {
            if (!Integer.valueOf(7).equals(bind.getDeviceType())
                    || !"GATEWAY".equals(bind.getBindRole())
                    || bind.getRoomId() == null || bind.getDeviceId() == null) {
                continue;
            }
            RoomDeviceBindDO previous = currentGatewayByRoom.get(bind.getRoomId());
            if (previous == null || (Integer.valueOf(1).equals(bind.getPrimaryFlag())
                    && !Integer.valueOf(1).equals(previous.getPrimaryFlag()))
                    || (Objects.equals(bind.getPrimaryFlag(), previous.getPrimaryFlag())
                    && bind.getId() != null && (previous.getId() == null || bind.getId() > previous.getId()))) {
                currentGatewayByRoom.put(bind.getRoomId(), bind);
            }
        }
        Set<Long> gatewayDeviceIds = currentGatewayByRoom.values().stream()
                .map(RoomDeviceBindDO::getDeviceId).collect(Collectors.toSet());
        Map<Long, List<SelfIotGatewayTopologyDO>> topologyByGateway = new HashMap<>();
        Set<Long> topologyChildIds = new HashSet<>();
        if (!gatewayDeviceIds.isEmpty()) {
            List<SelfIotGatewayTopologyDO> topologies = selfIotGatewayTopologyMapper.selectList(
                    new LambdaQueryWrapperX<SelfIotGatewayTopologyDO>()
                            .in(SelfIotGatewayTopologyDO::getGatewayDeviceId, gatewayDeviceIds)
                            .eq(SelfIotGatewayTopologyDO::getDeleted, false));
            for (SelfIotGatewayTopologyDO topology : topologies) {
                topologyByGateway.computeIfAbsent(topology.getGatewayDeviceId(), k -> new ArrayList<>()).add(topology);
                if (topology.getChildDeviceId() != null) topologyChildIds.add(topology.getChildDeviceId());
            }
        }
        // 部分历史拓扑未写 child_device_type，用 h_device 的类型兜底；不把库存设备错算成门锁。
        Map<Long, Integer> childDeviceTypes = topologyChildIds.isEmpty() ? Collections.emptyMap()
                : deviceMapper.selectBatchIds(topologyChildIds).stream()
                .filter(Objects::nonNull).filter(d -> d.getId() != null && d.getDeviceType() != null)
                .collect(Collectors.toMap(DeviceDO::getId, DeviceDO::getDeviceType, (a, b) -> a));
        Map<Long, Long> roomBoundChildrenByGatewayBindId = new HashMap<>();
        Map<Long, Long> roomBoundChildrenByGatewayDeviceId = new HashMap<>();
        Set<Long> gatewayBindIds = currentGatewayByRoom.values().stream()
                .map(RoomDeviceBindDO::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (!gatewayDeviceIds.isEmpty() && !gatewayBindIds.isEmpty()) {
            // 子设备允许位于其它房间或库存；解除网关房间归属不能仅查当前房间记录。
            List<RoomDeviceBindDO> linkedChildren = roomDeviceBindMapper.selectList(
                    new LambdaQueryWrapperX<RoomDeviceBindDO>()
                            .eq(RoomDeviceBindDO::getDeleted, false)
                            .and(w -> w.in(RoomDeviceBindDO::getGatewayBindId, gatewayBindIds)
                                    .or().in(RoomDeviceBindDO::getGatewayDeviceId, gatewayDeviceIds)));
            for (RoomDeviceBindDO child : linkedChildren) {
                if (child.getGatewayBindId() != null) {
                    roomBoundChildrenByGatewayBindId.merge(child.getGatewayBindId(), 1L, Long::sum);
                }
                if (child.getGatewayDeviceId() != null) {
                    roomBoundChildrenByGatewayDeviceId.merge(child.getGatewayDeviceId(), 1L, Long::sum);
                }
            }
        }

        // 与服务端解绑判定一致：对在途 F0/04 BUSINESS 指令只查一次，避免 N+1。
        Map<Long, Long> pendingChildCommands = new HashMap<>();
        if (!gatewayDeviceIds.isEmpty()) {
            List<SelfIotCommandDO> pending = roomGatewayCommandMapper.selectList(
                    new LambdaQueryWrapperX<SelfIotCommandDO>()
                            .in(SelfIotCommandDO::getGatewayDeviceId, gatewayDeviceIds)
                            .eq(SelfIotCommandDO::getSourceType, "BUSINESS")
                            .in(SelfIotCommandDO::getAction, "bind_child", "unbind_child")
                            .in(SelfIotCommandDO::getStatus, 0, 1)
                            .and(w -> w.isNull(SelfIotCommandDO::getExpireTime)
                                    .or().ge(SelfIotCommandDO::getExpireTime, LocalDateTime.now()))
                            .eq(SelfIotCommandDO::getDeleted, false));
            for (SelfIotCommandDO command : pending) {
                pendingChildCommands.merge(command.getGatewayDeviceId(), 1L, Long::sum);
            }
        }

        // 一次读取设备快照，供门锁信息、硬件版本和 BLE/WIFI 子类型使用。
        Set<Long> needDeviceIds = new HashSet<>();
        Set<String> needDeviceMacs = new HashSet<>();
        Map<Long, RoomDeviceBindDO> mainLockByRoom = new HashMap<>();
        Comparator<RoomDeviceBindDO> primaryLockOrder = Comparator
                .comparing((RoomDeviceBindDO b) -> !"MASTER_LOCK".equals(b.getBindRole()))
                .thenComparing(b -> !Integer.valueOf(1).equals(b.getPrimaryFlag()))
                .thenComparing(RoomDeviceBindDO::getPositionNo, Comparator.nullsLast(Comparator.naturalOrder()));
        for (RoomDeviceBindDO b : binds) {
            if (b.getDeviceType() == null || b.getRoomId() == null) {
                continue;
            }
            if (b.getDeviceId() != null) {
                needDeviceIds.add(b.getDeviceId());
            }
            if (b.getDeviceMac() != null) {
                needDeviceMacs.add(normalizeDeviceMac(b.getDeviceMac()));
            }
            if (DeviceTypeEnum.isDoorLock(b.getDeviceType())) {
                mainLockByRoom.merge(b.getRoomId(), b, (a, next) -> primaryLockOrder.compare(a, next) <= 0 ? a : next);
            }
        }
        Map<Long, DeviceDO> deviceById = new HashMap<>();
        Map<String, DeviceDO> deviceByMac = new HashMap<>();
        for (DeviceDO device : deviceMapper.selectActiveByIdsOrMacs(needDeviceIds, needDeviceMacs)) {
            if (device.getId() != null) {
                deviceById.put(device.getId(), device);
            }
            if (device.getDeviceMac() != null) {
                deviceByMac.put(normalizeDeviceMac(device.getDeviceMac()), device);
            }
        }
        // 按 设备类型 -> 子类型(BLE/WIFI) -> 已绑定房间ID集合 聚合
        Map<Integer, Map<String, Set<Long>>> subTypeRoomMap = new HashMap<>();
        for (RoomDeviceBindDO b : binds) {
            if (b.getDeviceType() == null || b.getRoomId() == null) {
                continue;
            }
            if (b.getDeviceType() != 4 && b.getDeviceType() != 7) {
                continue;
            }
            DeviceDO configured = deviceById.get(b.getDeviceId());
            DeviceDO byMac = deviceByMac.get(normalizeDeviceMac(b.getDeviceMac()));
            String hw = configured == null ? null : configured.getHardwareVersion();
            if (hw == null && byMac != null) {
                hw = byMac.getHardwareVersion();
            }
            // hardware_version 为空（设备未填版本 / 未注册 / 已软删）：不归入任何子类型，仅计入总已绑定数
            if (hw == null) {
                continue;
            }
            String subType = resolveSubType(b.getDeviceType(), hw);
            // hardware_version 为空或与枚举不匹配：不展示子类型，仅计入总已绑定数
            if (subType == null) {
                continue;
            }
            Map<String, Set<Long>> subMap = subTypeRoomMap.computeIfAbsent(b.getDeviceType(), k -> new HashMap<>());
            Set<Long> roomSet = subMap.computeIfAbsent(subType, k -> new HashSet<>());
            roomSet.add(b.getRoomId());
        }

        Map<Long, Target> lockTargets = new HashMap<>();
        for (RoomDO room : allRooms) {
            RoomDeviceBindDO bind = mainLockByRoom.get(room.getId());
            if (bind == null || (bind.getStoreId() != null && !Objects.equals(storeId, bind.getStoreId()))) {
                continue;
            }
            String mac = normalizeDeviceMac(bind.getDeviceMac());
            DeviceDO device = deviceById.get(bind.getDeviceId());
            if (device == null || (mac != null && !mac.equals(normalizeDeviceMac(device.getDeviceMac())))) {
                device = deviceByMac.get(mac);
            }
            lockTargets.put(room.getId(), new Target(storeId, room.getId(), room.getNum(), room.getNickNum(), bind, device));
        }
        var latestBroadcasts = lockBroadcastReadService.latest(lockTargets.values());

        // 5. 组装 5 个设备类型统计：门锁 / 取电开关 / 网关 / 蓝牙485模块 / 干接点模块
        Integer[] types = {1, 4, 7, 5, 2};
        List<DeviceBindStatRespVO> result = new ArrayList<>();
        for (Integer dt : types) {
            DeviceTypeEnum typeEnum = DeviceTypeEnum.ofType(dt);
            Map<Long, List<String>> roomMacMap = bindMap.getOrDefault(dt, Collections.emptyMap());
            Set<Long> boundRoomIds = dt == 7 ? currentGatewayByRoom.keySet() : roomMacMap.keySet();

            List<DeviceBindRoomRespVO> boundRooms = new ArrayList<>();
            List<DeviceBindRoomRespVO> unboundRooms = new ArrayList<>();
            for (RoomDO room : allRooms) {
                Long roomId = room.getId();
                DeviceBindRoomRespVO roomVO = new DeviceBindRoomRespVO();
                roomVO.setRoomId(roomId);
                roomVO.setBuildName(buildNameMap.getOrDefault(room.getBuildId(), ""));
                roomVO.setFloorName(floorNameMap.getOrDefault(room.getFloorId(), ""));
                roomVO.setRoomNickNum(room.getNickNum());
                roomVO.setRoomNum(room.getNum());
                roomVO.setRoomStatus(room.getStatus());
                if (boundRoomIds.contains(roomId)) {
                    List<String> macList = roomMacMap.get(roomId);
                    if (dt == 7) {
                        RoomDeviceBindDO gatewayBind = currentGatewayByRoom.get(roomId);
                        if (gatewayBind != null) {
                            String currentMac = normalizeDeviceMac(gatewayBind.getDeviceMac());
                            roomVO.setDeviceMac(currentMac);
                            roomVO.setGatewayDeviceId(gatewayBind.getDeviceId());
                            roomVO.setGatewayBindId(gatewayBind.getId());
                            roomVO.setGatewayBindTime(gatewayBind.getBindTime());
                            List<SelfIotGatewayTopologyDO> children = topologyByGateway.getOrDefault(
                                    gatewayBind.getDeviceId(), Collections.emptyList());
                            long confirmedLockCount = children.stream()
                                    .filter(t -> Integer.valueOf(1).equals(t.getConfiguredFlag()))
                                    .filter(t -> Integer.valueOf(1).equals(t.getChildDeviceType())
                                            || (t.getChildDeviceType() == null && t.getChildDeviceId() != null
                                            && Integer.valueOf(1).equals(childDeviceTypes.get(t.getChildDeviceId()))))
                                    .map(t -> t.getChildDeviceId() != null ? "ID:" + t.getChildDeviceId()
                                            : "MAC:" + normalizeDeviceMac(t.getChildMac()))
                                    .filter(key -> !"MAC:".equals(key))
                                    .distinct().count();
                            roomVO.setGatewayLockCount((int) confirmedLockCount);
                            roomVO.setGatewayActiveChildCount(children.size());
                            long pendingCount = pendingChildCommands.getOrDefault(gatewayBind.getDeviceId(), 0L);
                            roomVO.setGatewayPendingCommandCount((int) pendingCount);
                            roomVO.setGatewayRoomUnbindAllowed(children.isEmpty()
                                    && roomBoundChildrenByGatewayBindId.getOrDefault(gatewayBind.getId(), 0L) == 0L
                                    && roomBoundChildrenByGatewayDeviceId.getOrDefault(gatewayBind.getDeviceId(), 0L) == 0L
                                    && pendingCount == 0L);
                        } else {
                            // 同房间存在异常非 GATEWAY 角色的网关绑定；不臆选其它 MAC。
                            roomVO.setDeviceMac("");
                            roomVO.setGatewayLockCount(0);
                            roomVO.setGatewayActiveChildCount(0);
                            roomVO.setGatewayRoomUnbindAllowed(false);
                        }
                    } else {
                        roomVO.setDeviceMac(CollUtil.join(macList, "、"));
                    }
                    // 硬件版本：按各绑定设备 MAC 反查 h_device.hardware_version，多个用、分隔；未知则空串（前端展示 -）
                    List<String> hwList = new ArrayList<>();
                    List<String> displayMacs = dt == 7
                            ? (StrUtil.isBlank(roomVO.getDeviceMac()) ? Collections.emptyList()
                            : Collections.singletonList(roomVO.getDeviceMac())) : macList;
                    if (displayMacs != null) {
                        for (String mac : displayMacs) {
                            DeviceDO device = deviceByMac.get(normalizeDeviceMac(mac));
                            String hw = device == null ? null : device.getHardwareVersion();
                            if (hw != null) {
                                hwList.add(hw);
                            }
                        }
                    }
                    roomVO.setHardwareVersion(CollUtil.join(hwList, "、"));
                    RoomDeviceBindDO mainLock = DeviceTypeEnum.isDoorLock(dt) ? mainLockByRoom.get(roomId) : null;
                    if (mainLock != null) {
                        String mac = normalizeDeviceMac(mainLock.getDeviceMac());
                        roomVO.setMasterLockDeviceMac(mac);
                        Target target = lockTargets.get(roomId);
                        if (target != null) {
                            roomVO.setLockBroadcast(LockBroadcastRespVO.fromLatest(target.device(), latestBroadcasts.get(target)));
                        }
                    }
                    boundRooms.add(roomVO);
                } else {
                    unboundRooms.add(roomVO);
                }
            }

            DeviceBindStatRespVO stat = new DeviceBindStatRespVO();
            stat.setDeviceType(dt);
            stat.setDeviceTypeName(typeEnum.getName());
            stat.setBoundCount(boundRooms.size());
            stat.setUnboundCount(unboundRooms.size());
            stat.setBoundRooms(boundRooms);
            stat.setUnboundRooms(unboundRooms);
            // 取电开关(4)/网关(7) 补充子类型(BLE/WIFI)已绑定房间数
            if (dt == 4 || dt == 7) {
                Map<String, Set<Long>> subMap = subTypeRoomMap.get(dt);
                log.info("[设备统计] 门店={} 设备类型={} 子类型聚合 subMap={}", storeId, dt, subMap);
                List<DeviceBindSubTypeStatRespVO> subTypeStats = new ArrayList<>();
                if (subMap != null) {
                    // 仅展示已识别子类型 BLE / WIFI；hardware_version 为空或与枚举不匹配的绑定不展示子类型
                    String[] subTypes = {"BLE", "WIFI"};
                    for (String st : subTypes) {
                        Set<Long> roomSet = subMap.get(st);
                        if (roomSet != null && !roomSet.isEmpty()) {
                            DeviceBindSubTypeStatRespVO subVO = new DeviceBindSubTypeStatRespVO();
                            subVO.setSubType(st);
                            subVO.setSubTypeName(subTypeNameOf(dt, st));
                            subVO.setBoundCount(roomSet.size());
                            subTypeStats.add(subVO);
                        }
                    }
                }
                stat.setSubTypeStats(subTypeStats);
            }
            result.add(stat);
        }
        return result;
    }

    /**
     * 根据设备类型与硬件版本推导子类型：BLE 蓝牙 / WIFI 联网；仅取电开关、网关有子类型。
     */
    private String resolveSubType(Integer deviceType, String hardwareVersion) {
        if (hardwareVersion == null) {
            return null;
        }
        DeviceTypeEnum typeEnum = DeviceTypeEnum.ofType(deviceType);
        if (DeviceTypeEnum.POWER_SWITCH.equals(typeEnum) || DeviceTypeEnum.GATEWAY.equals(typeEnum)) {
            List<String> ble = typeEnum.getHardwareVersions("BLE");
            List<String> wifi = typeEnum.getHardwareVersions("WIFI");
            if (ble != null && ble.contains(hardwareVersion)) {
                return "BLE";
            }
            if (wifi != null && wifi.contains(hardwareVersion)) {
                return "WIFI";
            }
        }
        return null;
    }

    /**
     * 子类型中文名：取电开关 BLE->蓝牙取电开关 / WIFI->联网取电开关；网关 BLE->蓝牙网关 / WIFI->WiFi网关。
     */
    private String subTypeNameOf(Integer deviceType, String subType) {
        if (deviceType == 4) {
            return "BLE".equals(subType) ? "蓝牙取电开关" : "联网取电开关";
        }
        if (deviceType == 7) {
            return "BLE".equals(subType) ? "蓝牙网关" : "WiFi网关";
        }
        return subType;
    }

    @Override
    public List<RoomDeviceBindInfoRespVO> getGlobalBoundDeviceList() {
        List<RoomDeviceBindDO> bindList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getDeleted, false)
                .orderByDesc(RoomDeviceBindDO::getId));
        if (CollUtil.isEmpty(bindList)) {
            return Collections.emptyList();
        }
        return bindList.stream()
                .map(bind -> hasStorePermission(bind.getStoreId())
                        ? buildRoomDeviceBindInfoRespVO(bind)
                        : buildHiddenBoundRespVO(bind.getDeviceMac()))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }


    private boolean hasStorePermission(Long storeId) {
        return storeId != null && userStoreService != null && userStoreService.hasStorePermission(storeId);
    }

    /** A storeId supplied by the client is a filter, never an authorization grant. */
    private void requireStorePermission(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }
        if (!hasStorePermission(storeId)) {
            throw exception(ErrorCodeConstants.SELF_IOT_STORE_FORBIDDEN);
        }
    }

    private RoomDeviceBindInfoRespVO buildHiddenBoundRespVO(String deviceMac) {
        RoomDeviceBindInfoRespVO respVO = new RoomDeviceBindInfoRespVO();
        respVO.setDeviceId(normalizeDeviceMac(deviceMac));
        respVO.setDeviceMac(normalizeDeviceMac(deviceMac));
        respVO.setBound(true);
        respVO.setCanRebind(false);
        respVO.setPermissionDenied(true);
        respVO.setBindMessage("该门锁已经绑定");
        return respVO;
    }

    private void fillMasterLockInfo(List<RoomDO> rooms) {
        if (CollUtil.isEmpty(rooms)) {
            return;
        }
        Map<Long, List<RoomDO>> roomsByStore = rooms.stream()
                .filter(room -> room != null && room.getStoreId() != null && room.getId() != null)
                .collect(Collectors.groupingBy(RoomDO::getStoreId));
        for (Map.Entry<Long, List<RoomDO>> entry : roomsByStore.entrySet()) {
            List<Long> roomIds = entry.getValue().stream().map(RoomDO::getId).collect(Collectors.toList());
            Map<Long, RoomDeviceBindDO> bindByRoom = roomDeviceBindMapper
                    .selectActiveMasterLocksByRoomIds(entry.getKey(), roomIds).stream()
                    .filter(bind -> Integer.valueOf(1).equals(bind.getPositionNo()))
                    .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, bind -> bind, (a, b) -> a));
            entry.getValue().forEach(room -> applyMasterLockInfo(room, bindByRoom.get(room.getId())));
        }
    }

    private void fillMasterLockInfo(RoomDO room) {
        if (room == null || room.getStoreId() == null || room.getId() == null) {
            return;
        }
        RoomDeviceBindDO bind = roomDeviceBindMapper.selectMasterLockByRoomId(room.getStoreId(), room.getId());
        applyMasterLockInfo(room, bind);
    }

    private void applyMasterLockInfo(RoomDO room, RoomDeviceBindDO bind) {
        if (bind == null) {
            room.setHasMasterLock(false);
            room.setDeviceId(null);
            room.setMasterLockDeviceMac(null);
            room.setMasterLockDeviceId(null);
            room.setMasterLockBindId(null);
            return;
        }
        room.setHasMasterLock(true);
        room.setDeviceId(bind.getDeviceMac());
        room.setMasterLockDeviceMac(bind.getDeviceMac());
        room.setMasterLockDeviceId(bind.getDeviceId());
        room.setMasterLockBindId(bind.getId());
    }

    private String normalizeDeviceMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cleaned(RoomCleanedReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.ROOM_REQ_REQUIRED);
        }
        requireStorePermission(reqVO.getStoreId());
        if (reqVO.getRoomId() == null) {
            throw exception(ErrorCodeConstants.ROOM_ID_REQUIRED);
        }
        if (reqVO.getStoreId() == null) {
            throw exception(ErrorCodeConstants.ROOM_STORE_ID_REQUIRED);
        }
        if (StrUtil.isBlank(reqVO.getCleanState())) {
            throw exception(ErrorCodeConstants.ROOM_CLEAN_STATE_REQUIRED);
        }

        String cleanState = StrUtil.trim(reqVO.getCleanState());

        if (!"干净房".equals(cleanState) && !"脏房".equals(cleanState)) {
            throw exception(ErrorCodeConstants.ROOM_CLEAN_STATE_INVALID);
        }

        RoomDO room = roomMapper.selectByIdAndStoreId(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
        }

        boolean success = roomMapper.updateCleanState(
                reqVO.getRoomId(),
                reqVO.getStoreId(),
                cleanState
        );

        if (!success) {
            throw exception(ErrorCodeConstants.ROOM_CLEAN_STATE_UPDATE_FAILED);
        }
    }


    private String formatDateTime(LocalDateTime time) {
        return time == null ? "--" : time.format(DATE_TIME_FORMATTER);
    }


    //设备自增id
    @Override
    public String messageCode(Long id) {

        String number = "";

        //先查询
        RoomDO room = getOne(new LambdaQueryWrapper<RoomDO>().eq(RoomDO::getId, id));
        if (room != null) {
            requireStorePermission(room.getStoreId());

            if (room.getDeviceNumber() == null) {
                number = "000001";
            } else {

                Integer num = Integer.valueOf(room.getDeviceNumber());

                if (num == 999999) {
                    number = "01";

                    num = Integer.valueOf(number);
                }

                num++;

                number = String.valueOf(num);
                while (number.length() < 6) {
                    number = "0" + number;
                }

            }

            roomMapper.updateRoomDeviceNumber(number, id);
        }

        return number;
    }

    @Override
    public RoomStatusStatsRespVO getRoomStatusStats(Long storeId, String period) {
        RoomStatusStatsRespVO result = new RoomStatusStatsRespVO();

        if (storeId == null) {
            return result;
        }
        requireStorePermission(storeId);

        List<RoomStatusJoinRespVO> roomList = roomMapper.selectRoomStatusListByStoreId(storeId);

        if (roomList == null || roomList.isEmpty()) {
            return result;
        }

        boolean isHistoricalPeriod = isHistoricalPeriod(period);

        if (isHistoricalPeriod) {
            return calculateHistoricalStats(storeId, roomList, period);
        } else {
            return calculateRealtimeStats(roomList);
        }
    }

    private RoomStatusStatsRespVO calculateRealtimeStats(List<RoomStatusJoinRespVO> roomList) {
        RoomStatusStatsRespVO result = new RoomStatusStatsRespVO();

        long totalRooms = roomList.size();
        long occupiedRooms = 0;
        long vacantRooms = 0;
        long dirtyRooms = 0;
        long disabledRooms = 0;

        Map<Long, RoomStatusStatsRespVO.BuildingStatsVO> buildingMap = new LinkedHashMap<>();

        for (RoomStatusJoinRespVO room : roomList) {
            boolean isOccupied = isRoomOccupiedJoin(room);
            boolean isDisabled = isRoomDisabledJoin(room);
            boolean isDirty = isRoomDirtyJoin(room);
            boolean isVacant = isRoomVacantJoin(room);

            if (isOccupied) occupiedRooms++;
            if (isVacant) vacantRooms++;
            if (isDirty) dirtyRooms++;
            if (isDisabled) disabledRooms++;

            Long buildId = room.getBuildId();
            String buildName = StrUtil.isNotBlank(room.getBuildName()) ? room.getBuildName() : "未分组";

            RoomStatusStatsRespVO.BuildingStatsVO building = buildingMap.computeIfAbsent(
                    buildId != null ? buildId : 0L,
                    k -> {
                        RoomStatusStatsRespVO.BuildingStatsVO vo = new RoomStatusStatsRespVO.BuildingStatsVO();
                        vo.setId(k);
                        vo.setName(buildName);
                        return vo;
                    }
            );

            building.setTotal(building.getTotal() + 1);
            if (isOccupied) building.setOccupied(building.getOccupied() + 1);
            if (isVacant) building.setVacant(building.getVacant() + 1);
            if (isDirty) building.setDirty(building.getDirty() + 1);
            if (isDisabled) building.setDisabled(building.getDisabled() + 1);

            Long floorId = room.getFloorId();
            String floorName = StrUtil.isNotBlank(room.getFloorName()) ? room.getFloorName() : "未分组";

            RoomStatusStatsRespVO.FloorStatsVO floor = building.getFloorList().stream()
                    .filter(f -> f.getId().equals(floorId != null ? floorId : 0L))
                    .findFirst()
                    .orElseGet(() -> {
                        RoomStatusStatsRespVO.FloorStatsVO vo = new RoomStatusStatsRespVO.FloorStatsVO();
                        vo.setId(floorId != null ? floorId : 0L);
                        vo.setName(floorName);
                        building.getFloorList().add(vo);
                        return vo;
                    });

            floor.setTotal(floor.getTotal() + 1);
            if (isOccupied) floor.setOccupied(floor.getOccupied() + 1);
            if (isVacant) floor.setVacant(floor.getVacant() + 1);
            if (isDirty) floor.setDirty(floor.getDirty() + 1);
            if (isDisabled) floor.setDisabled(floor.getDisabled() + 1);
        }

        result.setTotalRooms(totalRooms);
        result.setOccupiedRooms(occupiedRooms);
        result.setVacantRooms(vacantRooms);
        result.setDirtyRooms(dirtyRooms);
        result.setDisabledRooms(disabledRooms);
        result.setOccupancyRate(calculatePercentage(occupiedRooms, totalRooms));
        result.setVacantRate(calculatePercentage(vacantRooms, totalRooms));
        result.setDirtyRate(calculatePercentage(dirtyRooms, totalRooms));
        result.setDisabledRate(calculatePercentage(disabledRooms, totalRooms));

        List<RoomStatusStatsRespVO.BuildingStatsVO> buildingStats = new ArrayList<>(buildingMap.values());
        for (RoomStatusStatsRespVO.BuildingStatsVO building : buildingStats) {
            building.setOccupiedPercentage(calculatePercentage(building.getOccupied(), building.getTotal()));
            building.setVacantPercentage(calculatePercentage(building.getVacant(), building.getTotal()));
            building.setDirtyPercentage(calculatePercentage(building.getDirty(), building.getTotal()));
            building.setDisabledPercentage(calculatePercentage(building.getDisabled(), building.getTotal()));

            for (RoomStatusStatsRespVO.FloorStatsVO floor : building.getFloorList()) {
                floor.setOccupiedPercentage(calculatePercentage(floor.getOccupied(), floor.getTotal()));
                floor.setVacantPercentage(calculatePercentage(floor.getVacant(), floor.getTotal()));
                floor.setDirtyPercentage(calculatePercentage(floor.getDirty(), floor.getTotal()));
                floor.setDisabledPercentage(calculatePercentage(floor.getDisabled(), floor.getTotal()));
            }
        }

        result.setBuildingStats(buildingStats);
        return result;
    }

    private RoomStatusStatsRespVO calculateHistoricalStats(Long storeId, List<RoomStatusJoinRespVO> roomList, String period) {
        RoomStatusStatsRespVO result = new RoomStatusStatsRespVO();

        long totalRooms = roomList.size();

        LocalDateTime startDate = getStartDateByPeriod(period);
        LocalDateTime endDate = getEndDateByPeriod(period);

        if (startDate == null || endDate == null) {
            result.setTotalRooms(totalRooms);
            return result;
        }

        List<LiveOrderDO> orders = liveOrderMapper.selectList(
                new LambdaQueryWrapper<LiveOrderDO>()
                        .eq(LiveOrderDO::getStoreId, storeId)
                        .ge(LiveOrderDO::getLiveInAt, startDate)
                        .le(LiveOrderDO::getLiveInAt, endDate)
                        .eq(LiveOrderDO::getDeleted, false)
        );

        Set<Long> occupiedRoomIds = new HashSet<>();
        Map<Long, Long> roomOccupiedDays = new HashMap<>();

        for (LiveOrderDO order : orders) {
            if (order.getRoomId() != null) {
                occupiedRoomIds.add(order.getRoomId());

                long days = calculateDaysBetween(order.getLiveInAt(), order.getLiveOutAt());
                roomOccupiedDays.merge(order.getRoomId(), days, Long::sum);
            }
        }

        long occupiedRooms = occupiedRoomIds.size();
        long vacantRooms = totalRooms - occupiedRooms;

        long totalRoomDays = totalRooms * calculateDaysBetween(startDate, endDate);
        long totalOccupiedDays = roomOccupiedDays.values().stream().mapToLong(Long::longValue).sum();

        String avgOccupancyRate = totalRoomDays > 0 ? calculatePercentage(totalOccupiedDays, totalRoomDays) : "0.0";

        List<RoomStatusStatsRespVO.DailyStatsVO> dailyStats = calculateDailyStats(
                storeId, totalRooms, startDate, endDate, orders);

        result.setTotalRooms(totalRooms);
        result.setOccupiedRooms(occupiedRooms);
        result.setVacantRooms(vacantRooms);
        result.setDirtyRooms(0L);
        result.setDisabledRooms(0L);
        result.setOccupancyRate(avgOccupancyRate);
        result.setVacantRate("0.0");
        result.setDirtyRate("0.0");
        result.setDisabledRate("0.0");
        result.setDailyStats(dailyStats);

        Map<Long, RoomStatusStatsRespVO.BuildingStatsVO> buildingMap = new LinkedHashMap<>();
        for (RoomStatusJoinRespVO room : roomList) {
            Long buildId = room.getBuildId();
            String buildName = StrUtil.isNotBlank(room.getBuildName()) ? room.getBuildName() : "未分组";

            RoomStatusStatsRespVO.BuildingStatsVO building = buildingMap.computeIfAbsent(
                    buildId != null ? buildId : 0L,
                    k -> {
                        RoomStatusStatsRespVO.BuildingStatsVO vo = new RoomStatusStatsRespVO.BuildingStatsVO();
                        vo.setId(k);
                        vo.setName(buildName);
                        return vo;
                    }
            );

            building.setTotal(building.getTotal() + 1);

            boolean wasOccupied = occupiedRoomIds.contains(room.getRoomId());
            if (wasOccupied) {
                building.setOccupied(building.getOccupied() + 1);
            } else {
                building.setVacant(building.getVacant() + 1);
            }

            Long floorId = room.getFloorId();
            String floorName = StrUtil.isNotBlank(room.getFloorName()) ? room.getFloorName() : "未分组";

            RoomStatusStatsRespVO.FloorStatsVO floor = building.getFloorList().stream()
                    .filter(f -> f.getId().equals(floorId != null ? floorId : 0L))
                    .findFirst()
                    .orElseGet(() -> {
                        RoomStatusStatsRespVO.FloorStatsVO vo = new RoomStatusStatsRespVO.FloorStatsVO();
                        vo.setId(floorId != null ? floorId : 0L);
                        vo.setName(floorName);
                        building.getFloorList().add(vo);
                        return vo;
                    });

            floor.setTotal(floor.getTotal() + 1);
            if (wasOccupied) {
                floor.setOccupied(floor.getOccupied() + 1);
            } else {
                floor.setVacant(floor.getVacant() + 1);
            }
        }

        List<RoomStatusStatsRespVO.BuildingStatsVO> buildingStats = new ArrayList<>(buildingMap.values());
        for (RoomStatusStatsRespVO.BuildingStatsVO building : buildingStats) {
            building.setOccupiedPercentage(calculatePercentage(building.getOccupied(), building.getTotal()));
            building.setVacantPercentage(calculatePercentage(building.getVacant(), building.getTotal()));
            building.setDirtyPercentage("0.0");
            building.setDisabledPercentage("0.0");

            for (RoomStatusStatsRespVO.FloorStatsVO floor : building.getFloorList()) {
                floor.setOccupiedPercentage(calculatePercentage(floor.getOccupied(), floor.getTotal()));
                floor.setVacantPercentage(calculatePercentage(floor.getVacant(), floor.getTotal()));
                floor.setDirtyPercentage("0.0");
                floor.setDisabledPercentage("0.0");
            }
        }

        result.setBuildingStats(buildingStats);
        return result;
    }

    private boolean isHistoricalPeriod(String period) {
        return "last7days".equals(period) || "last30days".equals(period)
                || "thisMonth".equals(period) || "lastMonth".equals(period);
    }

    private LocalDateTime getStartDateByPeriod(String period) {
        java.time.LocalDate now = java.time.LocalDate.now();

        switch (period) {
            case "today":
                return now.atStartOfDay();
            case "yesterday":
                return now.minusDays(1).atStartOfDay();
            case "last7days":
                return now.minusDays(7).atStartOfDay();
            case "last30days":
                return now.minusDays(30).atStartOfDay();
            case "thisMonth":
                return now.withDayOfMonth(1).atStartOfDay();
            case "lastMonth":
                return now.minusMonths(1).withDayOfMonth(1).atStartOfDay();
            default:
                return now.atStartOfDay();
        }
    }

    private LocalDateTime getEndDateByPeriod(String period) {
        java.time.LocalDate now = java.time.LocalDate.now();

        switch (period) {
            case "today":
                return now.atTime(23, 59, 59);
            case "yesterday":
                return now.minusDays(1).atTime(23, 59, 59);
            case "last7days":
                return now.minusDays(1).atTime(23, 59, 59);
            case "last30days":
                return now.minusDays(1).atTime(23, 59, 59);
            case "thisMonth":
                return now.atTime(23, 59, 59);
            case "lastMonth":
                return now.minusMonths(1).withDayOfMonth(
                        now.minusMonths(1).lengthOfMonth()
                ).atTime(23, 59, 59);
            default:
                return now.atTime(23, 59, 59);
        }
    }

    private long calculateDaysBetween(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            return 1;
        }
        long days = java.time.temporal.ChronoUnit.DAYS.between(start, end);
        return days > 0 ? days : 1;
    }

    private boolean isRoomOccupiedJoin(RoomStatusJoinRespVO room) {
        return room.getLiveStatus() != null && room.getLiveStatus() == 1;
    }

    private boolean isRoomDisabledJoin(RoomStatusJoinRespVO room) {
        if (room.getStatus() == null) {
            return false;
        }
        return "0".equals(room.getStatus()) || "2".equals(room.getStatus());
    }

    private boolean isRoomDirtyJoin(RoomStatusJoinRespVO room) {
        return "脏房".equals(room.getCleanState());
    }

    private boolean isRoomVacantJoin(RoomStatusJoinRespVO room) {
        if (isRoomOccupiedJoin(room)) {
            return false;
        }
        if (isRoomDisabledJoin(room)) {
            return false;
        }
        return "干净房".equals(room.getCleanState());
    }

    private String calculatePercentage(long part, long total) {
        if (total == 0) {
            return "0.0";
        }
        double percentage = (double) part / total * 100;
        return String.format("%.1f", percentage);
    }

    private List<RoomStatusStatsRespVO.DailyStatsVO> calculateDailyStats(
            Long storeId, long totalRooms,
            LocalDateTime startDate, LocalDateTime endDate,
            List<LiveOrderDO> orders) {

        List<RoomStatusStatsRespVO.DailyStatsVO> dailyStats = new ArrayList<>();

        java.time.LocalDate currentDate = startDate.toLocalDate();
        java.time.LocalDate endLocalDate = endDate.toLocalDate();

        while (!currentDate.isAfter(endLocalDate)) {
            LocalDateTime dayStart = currentDate.atStartOfDay();
            LocalDateTime dayEnd = currentDate.atTime(23, 59, 59);

            long occupiedRooms = 0;
            for (LiveOrderDO order : orders) {
                if (order.getLiveInAt() != null && order.getLiveOutAt() != null) {
                    if (!order.getLiveInAt().isAfter(dayEnd) && !order.getLiveOutAt().isBefore(dayStart)) {
                        occupiedRooms++;
                    }
                }
            }

            RoomStatusStatsRespVO.DailyStatsVO dayStat = new RoomStatusStatsRespVO.DailyStatsVO();
            dayStat.setDate(currentDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
            dayStat.setOccupiedRooms(occupiedRooms);
            dayStat.setTotalRooms(totalRooms);
            dayStat.setOccupancyRate(calculatePercentage(occupiedRooms, totalRooms));

            dailyStats.add(dayStat);
            currentDate = currentDate.plusDays(1);
        }

        return dailyStats;
    }

}
