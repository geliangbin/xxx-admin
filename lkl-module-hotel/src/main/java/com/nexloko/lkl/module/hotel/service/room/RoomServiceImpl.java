package com.nexloko.lkl.module.hotel.service.room;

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
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.guests.GuestsDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.liveorder.LiveOrderDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomtype.RoomTypeDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.cardrecord.CardRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.guests.GuestsMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.liveorder.LiveOrderMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomtype.RoomTypeMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants;
import com.nexloko.lkl.module.hotel.enums.OperationType;
import com.nexloko.lkl.module.hotel.service.operationlog.OperationLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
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

    // ==================== 新增 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createRoom(RoomSaveReqVO createReqVO) {
        if (createReqVO == null) {
            throw exception(ROOM_CREATE_REQ_REQUIRED);
        }

        // 重点：从 VO 里面直接拿 storeId
        Long storeId = createReqVO.getStoreId();
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        log.info("[createRoom] 开始新增房间，请求参数：storeId={}, buildId={}, floorId={}, typeId={}, num={}, nickNum={}, deviceId={}",
                storeId,
                createReqVO.getBuildId(),
                createReqVO.getFloorId(),
                createReqVO.getTypeId(),
                createReqVO.getNum(),
                createReqVO.getNickNum(),
                createReqVO.getDeviceId());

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

//    @Override
//    @Transactional(rollbackFor = Exception.class)
//    public List<Long> batchAddRoom(RoomBatchSaveReqVO batchReqVO) {
//        log.info("[batchAddRoom] 开始批量新增房间，请求参数：storeId={}, buildId={}, floorId={}, typeId={}, startNum={}, endNum={}, prefix={}, suffix={}, excludeNums={}",
//                batchReqVO != null ? batchReqVO.getStoreId() : null,
//                batchReqVO != null ? batchReqVO.getBuildId() : null,
//                batchReqVO != null ? batchReqVO.getFloorId() : null,
//                batchReqVO != null ? batchReqVO.getTypeId() : null,
//                batchReqVO != null ? batchReqVO.getStartNum() : null,
//                batchReqVO != null ? batchReqVO.getEndNum() : null,
//                batchReqVO != null ? batchReqVO.getPrefix() : null,
//                batchReqVO != null ? batchReqVO.getSuffix() : null,
//                batchReqVO != null ? batchReqVO.getExcludeNums() : null);
//
//        // 1. 请求体不能为空
//        if (batchReqVO == null) {
//            throw exception(ROOM_BATCH_CREATE_REQ_REQUIRED);
//        }
//
//        // 2. 规范化参数，避免 prefix/suffix/status/cleanState 为 null
//        normalizeBatchReq(batchReqVO);
//
//        // 3. 基础参数校验
//        validateBatchReq(batchReqVO);
//
//        Long storeId = batchReqVO.getStoreId();
//        Long buildId = batchReqVO.getBuildId();
//        Long floorId = batchReqVO.getFloorId();
//        Long typeId = batchReqVO.getTypeId();
//
//        // 4. 校验楼栋必须存在，并且属于当前门店
//        BuildDO build = getRequiredBuild(buildId, storeId);
//
//        // 5. 校验楼层必须存在，并且属于当前门店 + 当前楼栋
//        // 重点：这里顺序必须是 floorId, storeId, buildId
//        // 之前写成 getRequiredFloor(floorId, buildId, storeId)，导致 storeId 和 buildId 反了
//        FloorDO floor = getRequiredFloor(floorId, storeId, buildId);
//
//        // 6. 校验房型必须存在，并且属于当前门店
//        RoomTypeDO roomType = getRequiredRoomType(typeId, storeId);
//
//        // 7. 排除的房号数字集合
//        Set<Integer> excludeNumSet = CollUtil.isEmpty(batchReqVO.getExcludeNums())
//                ? new HashSet<>()
//                : new HashSet<>(batchReqVO.getExcludeNums());
//
//        // 8. 内存中生成本次需要新增的房间
//        List<RoomDO> roomList = new ArrayList<>();
//        Set<String> currentBatchRoomNumSet = new HashSet<>();
//        Set<String> currentBatchNickNumSet = new HashSet<>();
//
//        LocalDateTime now = LocalDateTime.now();
//
//        for (int i = batchReqVO.getStartNum(); i <= batchReqVO.getEndNum(); i++) {
//            // 8.1 跳过排除房号
//            if (excludeNumSet.contains(i)) {
//                continue;
//            }
//
//            // 8.2 生成房间号
//            String roomNum = buildRoomNum(batchReqVO.getPrefix(), i, batchReqVO.getSuffix());
//            String nickNum = roomNum;
//
//            // 8.3 校验房间号
//            validateTextRequired(roomNum, "房间号不能为空");
//            validateTextLength(roomNum, 50, "房间号长度不能超过50个字符");
//
//            // 8.4 校验房间别名
//            validateTextRequired(nickNum, "房间别名不能为空");
//            validateTextLength(nickNum, 50, "房间别名长度不能超过50个字符");
//
//            // 8.5 当前批次内房间号不能重复
//            if (!currentBatchRoomNumSet.add(roomNum)) {
//                log.warn("[batchAddRoom] 当前批次房间号重复，storeId={}, buildId={}, floorId={}, roomNum={}",
//                        storeId, buildId, floorId, roomNum);
//                throw exception(ROOM_BATCH_NUM_DUPLICATE, roomNum);
//            }
//
//            // 8.6 当前批次内房间别名不能重复
//            if (!currentBatchNickNumSet.add(nickNum)) {
//                log.warn("[batchAddRoom] 当前批次房间别名重复，storeId={}, buildId={}, floorId={}, nickNum={}",
//                        storeId, buildId, floorId, nickNum);
//                throw exception(ROOM_BATCH_NICK_NUM_DUPLICATE, nickNum);
//            }
//
//            RoomDO room = new RoomDO();
//            room.setStoreId(storeId);
//            room.setBuildId(buildId);
//            room.setFloorId(floorId);
//            room.setTypeId(typeId);
//            room.setNum(roomNum);
//            room.setNickNum(nickNum);
//            room.setStatus(StrUtil.blankToDefault(batchReqVO.getStatus(), "1"));
//            room.setCleanState(StrUtil.blankToDefault(batchReqVO.getCleanState(), "干净房"));
//            room.setType(batchReqVO.getType());
//            room.setDeviceId("");
//            room.setRemark(StrUtil.blankToDefault(batchReqVO.getRemark(), null));
//            room.setCreateTime(now);
//            room.setUpdateTime(now);
//            room.setDeleted(false);
//
//            roomList.add(room);
//        }
//
//        // 9. 排除后没有任何房间可新增
//        if (CollUtil.isEmpty(roomList)) {
//            log.info("[batchAddRoom] 本次没有可新增的房间，可能全部被 excludeNums 排除了，storeId={}, buildId={}, floorId={}, startNum={}, endNum={}, excludeNums={}",
//                    storeId, buildId, floorId, batchReqVO.getStartNum(), batchReqVO.getEndNum(), batchReqVO.getExcludeNums());
//            throw exception(ROOM_BATCH_NOTHING_TO_ADD);
//        }
//
//        // 10. 一次性查询数据库中是否已有重复房间号
//        List<String> roomNums = roomList.stream()
//                .map(RoomDO::getNum)
//                .filter(StrUtil::isNotBlank)
//                .distinct()
//                .collect(Collectors.toList());
//
//        List<RoomDO> existsRoomNumList = roomMapper.selectList(
//                new LambdaQueryWrapperX<RoomDO>()
//                        .eq(RoomDO::getStoreId, storeId)
//                        .eq(RoomDO::getBuildId, buildId)
//                        .eq(RoomDO::getFloorId, floorId)
//                        .in(CollUtil.isNotEmpty(roomNums), RoomDO::getNum, roomNums)
//                        .eq(RoomDO::getDeleted, false)
//        );
//
//        if (CollUtil.isNotEmpty(existsRoomNumList)) {
//            RoomDO exists = existsRoomNumList.get(0);
//            String roomDisplayName = StrUtil.isNotBlank(exists.getNickNum()) ? exists.getNickNum() : exists.getNum();
//
//            log.warn("[batchAddRoom] 数据库中已存在相同房间号，storeId={}, buildId={}, floorId={}, existsRoomId={}, num={}, nickNum={}",
//                    storeId, buildId, floorId, exists.getId(), exists.getNum(), exists.getNickNum());
//
//            throw exception(ROOM_NUM_EXISTS,
//                    exists.getNum(),
//                    build.getName(),
//                    floor.getName(),
//                    roomDisplayName);
//        }
//
//        // 11. 一次性查询数据库中是否已有重复房间别名
//        List<String> nickNums = roomList.stream()
//                .map(RoomDO::getNickNum)
//                .filter(StrUtil::isNotBlank)
//                .distinct()
//                .collect(Collectors.toList());
//
//        List<RoomDO> existsNickNumList = roomMapper.selectList(
//                new LambdaQueryWrapperX<RoomDO>()
//                        .eq(RoomDO::getStoreId, storeId)
//                        .eq(RoomDO::getBuildId, buildId)
//                        .eq(RoomDO::getFloorId, floorId)
//                        .in(CollUtil.isNotEmpty(nickNums), RoomDO::getNickNum, nickNums)
//                        .eq(RoomDO::getDeleted, false)
//        );
//
//        if (CollUtil.isNotEmpty(existsNickNumList)) {
//            RoomDO exists = existsNickNumList.get(0);
//            String roomDisplayName = StrUtil.isNotBlank(exists.getNum()) ? exists.getNum() : exists.getNickNum();
//
//            log.warn("[batchAddRoom] 数据库中已存在相同房间别名，storeId={}, buildId={}, floorId={}, existsRoomId={}, num={}, nickNum={}",
//                    storeId, buildId, floorId, exists.getId(), exists.getNum(), exists.getNickNum());
//
//            throw exception(ROOM_NICK_NUM_EXISTS,
//                    exists.getNickNum(),
//                    build.getName(),
//                    floor.getName(),
//                    roomDisplayName);
//        }
//
//        // 12. 批量保存
//        boolean saveResult = this.saveBatch(roomList, 200);
//        if (!saveResult) {
//            log.error("[batchAddRoom] 批量新增房间失败，saveBatch 返回 false，storeId={}, buildId={}, floorId={}, typeId={}, count={}",
//                    storeId, buildId, floorId, typeId, roomList.size());
//            throw exception(ROOM_BATCH_CREATE_FAILED);
//        }
//
//        List<Long> roomIds = roomList.stream()
//                .map(RoomDO::getId)
//                .filter(Objects::nonNull)
//                .collect(Collectors.toList());
//
//        log.info("[batchAddRoom] 批量新增房间完成，storeId={}, buildId={}, floorId={}, typeId={}, roomTypeName={}, 成功数量={}, roomIds={}",
//                storeId,
//                buildId,
//                floorId,
//                typeId,
//                roomType != null ? roomType.getName() : null,
//                roomList.size(),
//                roomIds);
//
//        return roomIds;
//    }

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
        Set<String> currentBatchRoomNumSet = new HashSet<>();
        Set<String> currentBatchNickNumSet = new HashSet<>();

        LocalDateTime now = LocalDateTime.now();

        for (Integer index : candidateNums) {
            String roomNum = buildBatchRoomNum(batchReqVO.getPrefix(), index, batchReqVO.getSuffix());
            String nickNum = roomNum;

            validateTextRequired(roomNum, "房间号不能为空");
            validateTextLength(roomNum, 50, "房间号长度不能超过50个字符");

            validateTextRequired(nickNum, "房间别名不能为空");
            validateTextLength(nickNum, 50, "房间别名长度不能超过50个字符");

            // 当前批次内部重复，这属于参数生成规则问题，仍然应该抛异常
            if (!currentBatchRoomNumSet.add(roomNum)) {
                log.warn("[batchAddRoom] 当前批次房间号重复，storeId={}, buildId={}, floorId={}, roomNum={}",
                        storeId, buildId, floorId, roomNum);
                throw exception(ROOM_BATCH_NUM_DUPLICATE, roomNum);
            }

            if (!currentBatchNickNumSet.add(nickNum)) {
                log.warn("[batchAddRoom] 当前批次房间别名重复，storeId={}, buildId={}, floorId={}, nickNum={}",
                        storeId, buildId, floorId, nickNum);
                throw exception(ROOM_BATCH_NICK_NUM_DUPLICATE, nickNum);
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
                buildId,
                floorId,
                candidateRoomNums
        );

        // 15. 构建已存在房间明细：这里会把所有重复房间完整展示出来
        List<RoomBatchAddItemRespVO> existingItems = buildExistingItemsFromDbRooms(
                storeId,
                build,
                floor,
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
                                                                       BuildDO build,
                                                                       FloorDO floor,
                                                                       List<RoomDO> existingDbRooms,
                                                                       Set<String> candidateRoomNumSet) {
        if (CollUtil.isEmpty(existingDbRooms) || CollUtil.isEmpty(candidateRoomNumSet)) {
            return Collections.emptyList();
        }

        List<RoomBatchAddItemRespVO> result = new ArrayList<>();

        for (String candidateRoomNum : candidateRoomNumSet) {
            if (StrUtil.isBlank(candidateRoomNum)) {
                continue;
            }

            RoomDO matchedRoom = null;

            for (RoomDO existingRoom : existingDbRooms) {
                if (existingRoom == null) {
                    continue;
                }

                if (StrUtil.equals(candidateRoomNum, existingRoom.getNum())
                        || StrUtil.equals(candidateRoomNum, existingRoom.getNickNum())) {
                    matchedRoom = existingRoom;
                    break;
                }
            }

            if (matchedRoom != null) {
                result.add(buildRoomItem(
                        storeId,
                        build,
                        floor,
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
                .eq(RoomDO::getDeleted,false));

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

        // 1. 校验房间 ID
        if (id == null) {
            log.warn("[deleteRoom] 删除失败，房间 ID 为空，storeId={}", storeId);
            throw exception(ROOM_ID_REQUIRED);
        }

        // 2. 校验门店 ID
        if (storeId == null) {
            log.warn("[deleteRoom] 删除失败，storeId 为空，roomId={}", id);
            throw exception(STORE_ID_REQUIRED);
        }

        // 3. 只查一次：必须用 id + storeId + deleted=false
        RoomDO room = roomMapper.selectByIdAndStoreId(id, storeId);
        if (room == null) {
            log.warn("[deleteRoom] 删除失败，房间不存在或不属于当前门店，roomId={}, storeId={}", id, storeId);
            throw exception(ROOM_NOT_EXISTS);
        }

        // 4. 入住中不允许删除
        if (Objects.equals(room.getLiveStatus(), 1)) {
            log.warn("[deleteRoom] 删除失败，房间正在入住中，roomId={}, storeId={}, liveStatus={}",
                    id, storeId, room.getLiveStatus());
            throw exception(ROOM_IS_LIVING);
        }

        // 5. 获取操作人
        Long loginUserId = SecurityFrameworkUtils.getLoginUserId();
        String updater = loginUserId == null ? null : String.valueOf(loginUserId);

        // 6. 逻辑删除
        int rows = roomMapper.logicDeleteByIdAndStoreId(id, storeId, updater);
        if (rows <= 0) {
            log.warn("[deleteRoom] 删除失败，影响行数为 0，roomId={}, storeId={}", id, storeId);
            throw exception(ROOM_DELETE_FAILED);
        }

        log.info("[deleteRoom] 删除房间成功，roomId={}, storeId={}, rows={}", id, storeId, rows);
    }

    // ==================== 查询 ====================
    @Override
    public RoomDO getRoom(Long id, Long storeId) {
        log.info("[getRoom] 查询房间详情开始，roomId={}, storeId={}", id, storeId);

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

        // 3. 查询分页
        PageResult<RoomDO> pageResult = roomMapper.selectPage(pageReqVO);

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
        log.info("[getRoomByDeviceId] 查询结束，deviceId={}, exists={}", deviceId, room != null);
        return room;
    }

    // ==================== 导入 ====================

    /**
     * 导入规则说明：
     * 1. Excel 中：门店名称 / 所属楼栋 / 所属楼层 / 房间类型 必须与系统现有数据一致
     * 2. 房间号：同楼层下唯一
     * 3. 房间别名：同楼层下唯一
     * 4. 绑定设备ID：全局唯一（若不为空）
     * 5. 如果 updateSupport = true，则房间号已存在时更新，否则报错
     * 6. 如果传入 storeId，则 Excel 中的门店名称必须和当前 storeId 对应门店一致
     */
    @Override
    public String importRoomList(List<RoomImportExcelVO> list, Long storeId, Boolean updateSupport) {
        log.info("[importRoomList] 开始导入房间，storeId={}, updateSupport={}, dataSize={}",
                storeId, updateSupport, CollUtil.isEmpty(list) ? 0 : list.size());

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

        // 用于校验 Excel 文件内部重复
        Set<String> excelRoomUniqueSet = new HashSet<>();
        Set<String> excelNickUniqueSet = new HashSet<>();
        Set<String> excelDeviceUniqueSet = new HashSet<>();

        for (int i = 0; i < list.size(); i++) {
            RoomImportExcelVO item = list.get(i);
            int rowNum = i + 2; // Excel 第2行开始是数据

            try {
                if (isImportRowEmpty(item)) {
                    log.info("[importRoomList] 跳过空行，rowNum={}", rowNum);
                    continue;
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

                // 5. 当前 Excel 内部重复校验
                String roomUniqueKey = store.getId() + "_" + floor.getId() + "_" + item.getNum();
                if (!excelRoomUniqueSet.add(roomUniqueKey)) {
                    log.warn("[importRoomList] Excel内房间号重复，rowNum={}, roomNum={}", rowNum, item.getNum());
                    throw new IllegalArgumentException("第" + rowNum + "行导入失败：Excel 中房间号重复【" + item.getNum() + "】");
                }

                String nickUniqueKey = store.getId() + "_" + floor.getId() + "_" + item.getNickNum();
                if (!excelNickUniqueSet.add(nickUniqueKey)) {
                    log.warn("[importRoomList] Excel内房间别名重复，rowNum={}, nickNum={}", rowNum, item.getNickNum());
                    throw new IllegalArgumentException("第" + rowNum + "行导入失败：Excel 中房间别名重复【" + item.getNickNum() + "】");
                }

                if (StrUtil.isNotBlank(item.getDeviceId())) {
                    if (!excelDeviceUniqueSet.add(item.getDeviceId())) {
                        log.warn("[importRoomList] Excel内设备ID重复，rowNum={}, deviceId={}", rowNum, item.getDeviceId());
                        throw new IllegalArgumentException("第" + rowNum + "行导入失败：Excel 中绑定设备ID重复【" + item.getDeviceId() + "】");
                    }
                }

                // 6. 按“楼层 + 房间号”查是否已存在
                RoomDO existsRoom = findRoomByStoreIdAndFloorIdAndNum(store.getId(), floor.getId(), item.getNum(), null);

                if (existsRoom == null) {
                    // 新增
                    validateRoomNickNumDuplicate(store.getId(), floor.getId(), item.getNickNum(), null);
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
                        throw new IllegalArgumentException("第" + rowNum + "行导入失败：房间号已存在【" + item.getNum() + "】");
                    }

                    validateRoomNickNumDuplicate(store.getId(), floor.getId(), item.getNickNum(), existsRoom.getId());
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

    private RoomDO findRoomByStoreIdAndFloorIdAndNum(Long storeId, Long floorId, String num, Long excludeId) {
        LambdaQueryWrapperX<RoomDO> queryWrapper = new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNum, num)
                .eq(RoomDO::getDeleted, false);

        if (excludeId != null) {
            queryWrapper.ne(RoomDO::getId, excludeId);
        }

        return roomMapper.selectOne(queryWrapper);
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
     * 6. 房间号、别名在同一门店 + 同一楼层下唯一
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
        validateTextRequired(reqVO.getNickNum(), "房间别名不能为空");

        // 6. 房间号、别名长度校验
        validateTextLength(reqVO.getNum(), 50, "房间号长度不能超过 50");
        validateTextLength(reqVO.getNickNum(), 50, "房间别名长度不能超过 50");

        // 7. 同一门店 + 同一楼层下，房间号不能重复
        validateRoomNumDuplicate(storeId, floorId, reqVO.getNum(), roomId);

        // 8. 同一门店 + 同一楼层下，房间别名不能重复
        validateRoomNickNumDuplicate(storeId, floorId, reqVO.getNickNum(), roomId);

        // 9. 设备 ID 不为空时，当前门店下不能重复
        validateRoomDeviceIdDuplicate(storeId, reqVO.getDeviceId(), roomId);

        log.info("[validateSaveReq] 房间保存参数校验通过，storeId={}, buildId={}, floorId={}, typeId={}, roomId={}",
                storeId, buildId, floorId, typeId, roomId);
    }


    /**
     * 校验同一门店 + 同一楼层下房间号不能重复
     *
     * @param storeId 门店 ID
     * @param floorId 楼层 ID
     * @param num 房间号
     * @param roomId 当前房间 ID，新增传 null，修改传当前 id
     */
    private void validateRoomNumDuplicate(Long storeId, Long floorId, String num, Long roomId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (floorId == null) {
            throw exception(ROOM_FLOOR_ID_REQUIRED);
        }

        if (StrUtil.isBlank(num)) {
            return;
        }

        Long count = roomMapper.selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNum, num)
                .eq(RoomDO::getDeleted, false)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.warn("[validateRoomNumDuplicate] 房间号重复，storeId={}, floorId={}, roomId={}, num={}",
                    storeId, floorId, roomId, num);
            throw exception(ROOM_NUM_DUPLICATE);
        }
    }



    /**
     * 校验同一门店 + 同一楼层下房间别名不能重复
     *
     * @param storeId 门店 ID
     * @param floorId 楼层 ID
     * @param nickNum 房间别名
     * @param roomId 当前房间 ID，新增传 null，修改传当前 id
     */
    private void validateRoomNickNumDuplicate(Long storeId, Long floorId, String nickNum, Long roomId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (floorId == null) {
            throw exception(ROOM_FLOOR_ID_REQUIRED);
        }

        if (StrUtil.isBlank(nickNum)) {
            return;
        }

        Long count = roomMapper.selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNickNum, nickNum)
                .eq(RoomDO::getDeleted, false)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.warn("[validateRoomNickNumDuplicate] 房间别名重复，storeId={}, floorId={}, roomId={}, nickNum={}",
                    storeId, floorId, roomId, nickNum);
            throw exception(ROOM_NICK_NUM_DUPLICATE);
        }
    }

    /**
     * 校验当前门店下设备 ID 不能重复
     *
     * 注意：
     * 1. deviceId 允许为空
     * 2. 修改时排除当前房间
     * 3. 如果设备确实全平台唯一，可以去掉 storeId 条件，改成全局唯一
     */
    private void validateRoomDeviceIdDuplicate(Long storeId, String deviceId, Long roomId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (StrUtil.isBlank(deviceId)) {
            return;
        }

        Long count = roomMapper.selectCount(new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeviceId, deviceId)
                .eq(RoomDO::getDeleted, false)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.warn("[validateRoomDeviceIdDuplicate] 设备 ID 重复，storeId={}, roomId={}, deviceId={}",
                    storeId, roomId, deviceId);
            throw exception(ROOM_DEVICE_ID_DUPLICATE);
        }
    }
    /**
     * 校验房间号是否重复
     *
     * 规则：
     * 1. 同一个门店下
     * 2. 同一个楼层下
     * 3. 房间号不能重复
     * 4. 修改时排除当前房间 ID
     */
    private void validateRoomNumUnique(Long roomId, Long storeId, Long floorId, String num) {
        if (StrUtil.isBlank(num)) {
            return;
        }

        Long count = roomMapper.selectCount(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNum, num)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.info("[validateRoomNumUnique] 房间号重复，roomId={}, storeId={}, floorId={}, num={}",
                    roomId, storeId, floorId, num);
            throw exception(ROOM_NUM_DUPLICATE);
        }
    }

    /**
     * 校验房间别名是否重复
     *
     * 规则：
     * 1. 同一个门店下
     * 2. 同一个楼层下
     * 3. 房间别名不能重复
     * 4. 修改时排除当前房间 ID
     */
    private void validateRoomNickNumUnique(Long roomId, Long storeId, Long floorId, String nickNum) {
        if (StrUtil.isBlank(nickNum)) {
            return;
        }

        Long count = roomMapper.selectCount(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNickNum, nickNum)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.warn("[validateRoomNickNumUnique] 房间别名重复，roomId={}, storeId={}, floorId={}, nickNum={}",
                    roomId, storeId, floorId, nickNum);
            throw exception(ROOM_NICK_NUM_DUPLICATE);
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

        Long count = roomMapper.selectCount(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeviceId, deviceId)
                .ne(roomId != null, RoomDO::getId, roomId));

        if (count != null && count > 0) {
            log.warn("[validateDeviceIdUnique] 门锁ID重复，roomId={}, storeId={}, deviceId={}",
                    roomId, storeId, deviceId);
            throw exception(ROOM_DEVICE_ID_DUPLICATE);
        }
    }




    // ==================== 导入校验 ====================

    private void validateImportItem(RoomImportExcelVO item, int rowNum) {
        validateTextRequired(item.getStoreName(), "第" + rowNum + "行导入失败：门店名称不能为空");
        validateTextRequired(item.getBuildName(), "第" + rowNum + "行导入失败：所属楼栋不能为空");
        validateTextRequired(item.getFloorName(), "第" + rowNum + "行导入失败：所属楼层不能为空");
        validateTextRequired(item.getTypeName(), "第" + rowNum + "行导入失败：房间类型不能为空");
        validateTextRequired(item.getNum(), "第" + rowNum + "行导入失败：房间号不能为空");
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
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：门店不存在【" + storeName + "】");
        }
        if (stores.size() > 1) {
            log.warn("[getStoreByImport] 导入解析失败，存在多个同名门店，rowNum={}, storeName={}", rowNum, storeName);
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：系统存在多个同名门店【" + storeName + "】");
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
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：所属楼栋不存在【" + buildName + "】");
        }
        if (builds.size() > 1) {
            log.warn("[getBuildByStoreAndName] 导入解析失败，存在多个同名楼栋，rowNum={}, storeId={}, buildName={}",
                    rowNum, storeId, buildName);
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：系统存在多个同名楼栋【" + buildName + "】");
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
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：所属楼层不存在【" + floorName + "】");
        }
        if (floors.size() > 1) {
            log.warn("[getFloorByBuildAndName] 导入解析失败，存在多个同名楼层，rowNum={}, buildId={}, floorName={}",
                    rowNum, buildId, floorName);
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：系统存在多个同名楼层【" + floorName + "】");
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
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：房间类型不存在【" + typeName + "】");
        }
        if (roomTypes.size() > 1) {
            log.warn("[getRoomTypeByStoreAndName] 导入解析失败，存在多个同名房型，rowNum={}, storeId={}, typeName={}",
                    rowNum, storeId, typeName);
            throw new IllegalArgumentException("第" + rowNum + "行导入失败：系统存在多个同名房型【" + typeName + "】");
        }

        return roomTypes.get(0);
    }

    // ==================== 唯一性校验 ====================

    /**
     * 房间号：同楼层下唯一
     */
    private void validateRoomNumUnique(Long roomId, Long floorId, String num) {
        if (floorId == null || StrUtil.isBlank(num)) {
            return;
        }

        RoomDO exists = findRoomByFloorIdAndNum(floorId, num, roomId);
        if (exists == null) {
            return;
        }

        // 查楼层
        FloorDO floor = floorMapper.selectById(exists.getFloorId());
        String floorName = floor != null ? floor.getName() : "未知楼层";

        // 查楼栋
        String buildName = "未知楼栋";
        if (floor != null && floor.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(floor.getBuildId());
            if (build != null && StrUtil.isNotBlank(build.getName())) {
                buildName = build.getName();
            }
        } else if (exists.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(exists.getBuildId());
            if (build != null && StrUtil.isNotBlank(build.getName())) {
                buildName = build.getName();
            }
        }

        // 房间展示名称：优先房间号，其次别名
        String roomDisplayName = StrUtil.isNotBlank(exists.getNickNum()) ? exists.getNickNum() : exists.getNum();

        log.warn("[validateRoomNumUnique] 房间号重复，roomId={}, floorId={}, num={}, existsRoomId={}, buildName={}, floorName={}, roomDisplayName={}",
                roomId, floorId, num, exists.getId(), buildName, floorName, roomDisplayName);

        throw exception(ROOM_NUM_EXISTS, num, buildName, floorName, roomDisplayName);
    }

    /**
     * 房间别名：同楼层下唯一
     */
    private void validateRoomNickNumUnique(Long roomId, Long floorId, String nickNum) {
        if (floorId == null || StrUtil.isBlank(nickNum)) {
            return;
        }

        LambdaQueryWrapperX<RoomDO> queryWrapper = new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNickNum, nickNum);

        if (roomId != null) {
            queryWrapper.ne(RoomDO::getId, roomId);
        }

        RoomDO exists = roomMapper.selectOne(queryWrapper);
        if (exists == null) {
            return;
        }

        // 查楼层
        FloorDO floor = floorMapper.selectById(exists.getFloorId());
        String floorName = floor != null ? floor.getName() : "未知楼层";

        // 查楼栋
        String buildName = "未知楼栋";
        if (floor != null && floor.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(floor.getBuildId());
            if (build != null && StrUtil.isNotBlank(build.getName())) {
                buildName = build.getName();
            }
        } else if (exists.getBuildId() != null) {
            BuildDO build = buildMapper.selectById(exists.getBuildId());
            if (build != null && StrUtil.isNotBlank(build.getName())) {
                buildName = build.getName();
            }
        }

        String roomDisplayName = StrUtil.isNotBlank(exists.getNum()) ? exists.getNum() : exists.getNickNum();

        log.warn("[validateRoomNickNumUnique] 房间别名重复，roomId={}, floorId={}, nickNum={}, existsRoomId={}, buildName={}, floorName={}, roomDisplayName={}",
                roomId, floorId, nickNum, exists.getId(), buildName, floorName, roomDisplayName);

        throw exception(ROOM_NICK_NUM_EXISTS, nickNum, buildName, floorName, roomDisplayName);
    }

    /**
     * 门锁ID：全局唯一（为空则不校验）
     */
    private void validateDeviceIdUnique(Long roomId, String deviceId) {
        if (StrUtil.isBlank(deviceId)) {
            return;
        }

        LambdaQueryWrapperX<RoomDO> queryWrapper = new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getDeviceId, deviceId);

        if (roomId != null) {
            queryWrapper.ne(RoomDO::getId, roomId);
        }

        RoomDO exists = roomMapper.selectOne(queryWrapper);
        if (exists != null) {
            log.warn("[validateDeviceIdUnique] 门锁ID重复，roomId={}, deviceId={}, existsRoomId={}",
                    roomId, deviceId, exists.getId());
            throw exception(ROOM_DEVICE_ID_EXISTS);
        }
    }

    private RoomDO findRoomByFloorIdAndNum(Long floorId, String num, Long excludeId) {
        LambdaQueryWrapperX<RoomDO> queryWrapper = new LambdaQueryWrapperX<RoomDO>()
                .eq(RoomDO::getFloorId, floorId)
                .eq(RoomDO::getNum, num);

        if (excludeId != null) {
            queryWrapper.ne(RoomDO::getId, excludeId);
        }

        return roomMapper.selectOne(queryWrapper);
    }

    // ==================== 通用字符串工具 ====================

    private void validateTextRequired(String value, String message) {
        if (StrUtil.isBlank(value)) {
            log.warn("[validateTextRequired] 校验失败，message={}", message);
            throw new IllegalArgumentException(message);
        }
    }

    private void validateTextLength(String value, int maxLength, String message) {
        if (StrUtil.isNotBlank(value) && value.trim().length() > maxLength) {
            log.warn("[validateTextLength] 校验失败，value={}, maxLength={}, message={}", value, maxLength, message);
            throw new IllegalArgumentException(message);
        }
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
            logReqVO.setOperationType(OperationType.CREATE.name());
            logReqVO.setOperationDesc("创建入住单成功，新增入住人：" + StrUtil.trim(reqVO.getName()));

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
    public List<RoomStatusRespVO> getRoomStatusListByStoreId(Long storeId) {
        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        List<RoomStatusJoinRespVO> joinList = roomMapper.selectRoomStatusListByStoreId(storeId);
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
        //
        // 重点：
        // 这里必须传 storeId，不能只传 orderIds。
        // mapper 内部会通过 h_live_order.store_id 兜底限制当前门店。
        // ---------------------------
        Map<Long, Integer> cardCountMap = CollUtil.isEmpty(orderIds)
                ? Collections.emptyMap()
                : cardRecordMapper.selectCountMapByOrderIds(storeId, orderIds);

        // ---------------------------
        // 3. 批量查询入住人数
        //
        // 重点：
        // 这里也必须传 storeId，不能只传 orderIds。
        // mapper 内部会通过 h_live_order.store_id 兜底限制当前门店。
        // ---------------------------
        Map<Long, Integer> guestsCountMap = CollUtil.isEmpty(orderIds)
                ? Collections.emptyMap()
                : guestsMapper.selectCountMapByOrderIds(storeId, orderIds);

        // ---------------------------
        // 4. 组装返回结果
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
            respVO.setDeviceId(item.getDeviceId());
            respVO.setCleanState(item.getCleanState());

            // power 为 null 或空字符串时返回 "0"
            respVO.setPower(StrUtil.blankToDefault(item.getPower(), "0"));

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
            // 入住状态
            //
            // 规则：
            // 1. 如果有关联的入住中订单，说明当前房间正在入住，返回 1
            // 2. 如果没有入住中订单，但房间自身 liveStatus 有值，则使用房间自身状态
            // 3. 如果都没有，则默认返回 2
            // ---------------------------
            if (item.getLiveOrderId() != null) {
                respVO.setLiveStatus(1);
            } else if (item.getLiveStatus() != null) {
                respVO.setLiveStatus(item.getLiveStatus());
            } else {
                respVO.setLiveStatus(2);
            }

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
                respVO.setBuildVO(buildVO);
            }

            // ---------------------------
            // floorVO
            // ---------------------------
            if (item.getFloorId() != null || StrUtil.isNotBlank(item.getFloorName())) {
                RoomStatusRespVO.FloorSimpleVO floorVO = new RoomStatusRespVO.FloorSimpleVO();
                floorVO.setId(item.getFloorId());
                floorVO.setName(item.getFloorName());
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
            //
            // 因为 Mapper 查询时已经强制：
            // live_order.store_id = room.store_id = 当前 storeId
            // 所以这里使用 item.getStoreId() 是安全的。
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

//    /**
//     * 校验入住请求
//     */
//    /**
//     * 校验办理入住请求
//     *
//     * 核心规则：
//     * 1. reqVO 不能为空
//     * 2. storeId 不能为空
//     * 3. roomId 不能为空
//     * 4. 门店必须存在
//     * 5. 房间必须存在，并且必须属于当前门店
//     * 6. 房间必须启用
//     * 7. 入住时间、退房时间不能为空
//     * 8. 退房时间必须大于入住时间
//     * 9. 入住人姓名、手机号、身份证号不能为空
//     * 10. 房间不能已经处于入住状态
//     */
//    private RoomDO validateCheckInReqVO(RoomCheckInReqVO reqVO) {
//        // 1. 请求对象不能为空
//        if (reqVO == null) {
//            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_REQ_REQUIRED);
//        }
//
//        // 2. storeId 必须不能为空
//        Long storeId = reqVO.getStoreId();
//        if (storeId == null) {
//            throw exception(ErrorCodeConstants.STORE_ID_REQUIRED);
//        }
//
//        // 3. roomId 必须不能为空
//        Long roomId = reqVO.getRoomId();
//        if (roomId == null) {
//            throw exception(ErrorCodeConstants.ROOM_ID_REQUIRED);
//        }
//
//        // 4. 校验门店是否存在
//        StoreDO store = storeMapper.selectById(storeId);
//        if (store == null) {
//            throw exception(ErrorCodeConstants.STORE_NOT_EXISTS);
//        }
//
//        // 5. 入住时间不能为空
//        if (reqVO.getLiveInAt() == null) {
//            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_TIME_REQUIRED);
//        }
//
//        // 6. 退房时间不能为空
//        if (reqVO.getLiveOutAt() == null) {
//            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_REQUIRED);
//        }
//
//        // 7. 退房时间必须大于入住时间
//        if (!reqVO.getLiveOutAt().isAfter(reqVO.getLiveInAt())) {
//            // 如果你项目里已经有 ROOM_CHECK_OUT_TIME_INVALID，就用这个
//            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_INVALID);
//
//            // 如果你想用更明确的错误码，也可以换成这个：
//            // throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_MUST_AFTER_CHECK_IN_TIME);
//        }
//
//        // 8. 入住人姓名不能为空
//        if (StrUtil.isBlank(reqVO.getName())) {
//            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_NAME_REQUIRED);
//        }
//
//        // 9. 入住人手机号不能为空
//        if (StrUtil.isBlank(reqVO.getPhone())) {
//            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_PHONE_REQUIRED);
//        }
//
////        // 10. 入住人身份证号不能为空
////        if (StrUtil.isBlank(reqVO.getIdNumber())) {
////            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_ID_NUMBER_REQUIRED);
////        }
//
//        // 11. 查询房间
//        // 重点：必须通过 roomId + storeId 查询，不能只 selectById(roomId)
//        RoomDO room = roomMapper.selectByIdAndStoreId(roomId, storeId);
//        if (room == null) {
//            // 这里可以理解为：
//            // 1. 房间不存在
//            // 2. 房间存在但不属于当前门店
//            throw exception(ErrorCodeConstants.ROOM_NOT_EXISTS);
//
//            // 如果你想区分“不属于当前门店”，就需要先 selectById(roomId)，再判断 storeId。
//            // 但从数据隔离角度，直接返回 ROOM_NOT_EXISTS 更安全。
//        }
//
//        // 12. 校验房间是否启用
//        // 你的旧代码逻辑是：status == 1 才表示启用
//        if (room.getStatus() == null || !"1".equals(String.valueOf(room.getStatus()).trim())) {
//            throw exception(ErrorCodeConstants.ROOM_DISABLED);
//        }
//
//        // 13. 辅助校验房间入住状态
//        // 注意：这个只能作为快速判断，最终准确判断还要靠 h_live_order 的有效入住单
//        if (room.getLiveStatus() != null && Objects.equals(room.getLiveStatus(), 1)) {
//            throw exception(ErrorCodeConstants.ROOM_ALREADY_OCCUPIED);
//        }
//
//        return room;
//    }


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

        Long roomId = reqVO.getRoomId();
        if (roomId == null) {
            throw exception(ErrorCodeConstants.ROOM_ID_REQUIRED);
        }

        StoreDO store = storeMapper.selectValidStoreById(storeId);
        if (store == null) {
            throw exception(ErrorCodeConstants.STORE_NOT_EXISTS);
        }

        // 重点：后端也必须校验当前用户是否有当前门店权限
        // validateCurrentUserCanAccessStore(storeId);

        if (reqVO.getLiveInAt() == null) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_TIME_REQUIRED);
        }

        if (reqVO.getLiveOutAt() == null) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_REQUIRED);
        }

        if (!reqVO.getLiveOutAt().isAfter(reqVO.getLiveInAt())) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_OUT_TIME_INVALID);
        }

        if (StrUtil.isBlank(reqVO.getName())) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_NAME_REQUIRED);
        }

        if (StrUtil.isBlank(reqVO.getPhone())) {
            throw exception(ErrorCodeConstants.ROOM_CHECK_IN_PHONE_REQUIRED);
        }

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
        // 1. 校验门店是否存在
        StoreDO store = storeMapper.selectById(storeId);
        if (store == null) {
            throw ServiceExceptionUtil.exception(ErrorCodeConstants.STORE_NOT_EXISTS);
        }

        // 2. 查询该门店下的房间列表
        return roomMapper.selectListByStoreId(storeId);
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
     * 根据设备ID全局查询绑定房间信息
     *
     * 注意：
     * 1. 这里不能带 storeId
     * 2. 查询范围是当前租户下全局门店
     * 3. 先查 RoomDO，再组装门店 / 楼栋 / 楼层 / 房间信息
     */
    @Override
    public RoomDeviceBindInfoRespVO getDeviceBindInfoByDeviceId(String deviceId) {
        String trimDeviceId = StrUtil.trim(deviceId);

        if (StrUtil.isBlank(trimDeviceId)) {
            throw exception(ROOM_DEVICE_ID_REQUIRED);
        }

        // 重点：全局按 device_id 查，不加 storeId
        RoomDO room = roomMapper.selectDeviceBindInfoByDeviceId(trimDeviceId);

        if (room == null) {
            return null;
        }

        return buildDeviceBindInfoRespVO(room);
    }




    /**
     * 房间绑定设备
     *
     * 核心规则：
     * 1. 房间必须存在
     * 2. 房间必须属于当前 storeId
     * 3. 设备判断必须全局判断，不能只判断当前门店
     * 4. 如果设备已绑定其它房间，提示：哪个门店 / 楼栋 / 楼层 / 房间
     * 5. 绑定时更新 h_room.device_id
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void bindDevice(RoomBindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        Long roomId = reqVO.getId();
        Long storeId = reqVO.getStoreId();
        String deviceId = StrUtil.trim(reqVO.getDeviceId());

        if (roomId == null) {
            throw exception(ROOM_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        if (StrUtil.isBlank(deviceId)) {
            throw exception(ROOM_DEVICE_ID_REQUIRED);
        }

        log.info("[bindDevice] 开始绑定设备，roomId={}, storeId={}, deviceId={}",
                roomId, storeId, deviceId);

        // 1. 校验当前房间存在，并且必须属于当前门店
        RoomDO room = roomMapper.selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));

        if (room == null) {
            throw exception(ROOM_NOT_EXISTS);
        }

        // 2. 全局查询设备是否已经被绑定
        // 注意：这里不能带 storeId，不能只查当前门店
        RoomDO bindRoom = roomMapper.selectDeviceBindInfoByDeviceId(deviceId);

        // 3. 如果设备已经绑定其它房间，禁止绑定
        if (bindRoom != null && bindRoom.getId() != null && !Objects.equals(bindRoom.getId(), roomId)) {
            RoomDeviceBindInfoRespVO bindInfo = buildDeviceBindInfoRespVO(bindRoom);
            String location = buildDeviceBindLocation(bindInfo);

            log.warn("[bindDevice] 绑定失败，设备已被其它房间绑定，deviceId={}, location={}",
                    deviceId, location);

            throw exception(ROOM_DEVICE_ID_ALREADY_BIND, location);
        }

        // 4. 如果当前房间已经绑定同一个设备，直接返回
        if (StrUtil.equals(deviceId, StrUtil.trim(room.getDeviceId()))) {
            log.info("[bindDevice] 当前房间已经绑定该设备，无需重复更新，roomId={}, storeId={}, deviceId={}",
                    roomId, storeId, deviceId);
            return;
        }

        // 5. 强制更新 device_id
        int rows = roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getDeviceId, deviceId)
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));

        if (rows <= 0) {
            throw exception(ROOM_UPDATE_FAILED);
        }

        log.info("[bindDevice] 绑定设备成功，roomId={}, storeId={}, deviceId={}",
                roomId, storeId, deviceId);
    }


    /**
     * 组装设备绑定房间信息
     *
     * 用于前端提示：
     * 该设备已绑定在哪个门店 / 哪个楼栋 / 哪个楼层 / 哪个房间
     */
    private RoomDeviceBindInfoRespVO buildDeviceBindInfoRespVO(RoomDO room) {
        if (room == null) {
            return null;
        }

        RoomDeviceBindInfoRespVO respVO = new RoomDeviceBindInfoRespVO();

        respVO.setId(room.getId());
        respVO.setStoreId(room.getStoreId());
        respVO.setBuildId(room.getBuildId());
        respVO.setFloorId(room.getFloorId());
        respVO.setNum(room.getNum());
        respVO.setNickNum(room.getNickNum());
        respVO.setDeviceId(room.getDeviceId());

        // 1. 查询门店名称
        if (room.getStoreId() != null) {
            StoreDO store = storeMapper.selectById(room.getStoreId());
            if (store != null) {
                respVO.setStoreName(store.getName());
            }
        }

        // 2. 查询楼栋名称
        if (room.getBuildId() != null && room.getStoreId() != null) {
            BuildDO build = buildMapper.selectOne(new LambdaQueryWrapper<BuildDO>()
                    .eq(BuildDO::getId, room.getBuildId())
                    .eq(BuildDO::getStoreId, room.getStoreId())
                    .eq(BuildDO::getDeleted, false)
                    .last("LIMIT 1"));

            if (build != null) {
                respVO.setBuildName(build.getName());
            }
        }

        // 3. 查询楼层名称
        if (room.getFloorId() != null && room.getStoreId() != null) {
            FloorDO floor = floorMapper.selectOne(new LambdaQueryWrapper<FloorDO>()
                    .eq(FloorDO::getId, room.getFloorId())
                    .eq(FloorDO::getStoreId, room.getStoreId())
                    .eq(FloorDO::getDeleted, false)
                    .last("LIMIT 1"));

            if (floor != null) {
                respVO.setFloorName(
                        StrUtil.isNotBlank(floor.getName())
                                ? floor.getName()
                                : floor.getFloorNumber() + "层"
                );
                respVO.setFloorNumber(floor.getFloorNumber());
            }
        }

        return respVO;
    }



    /**
     * 房间解绑设备
     *
     * 核心规则：
     * 1. 房间必须存在
     * 2. 房间必须属于当前 storeId
     * 3. 解绑时 device_id 置空
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unbindDevice(RoomUnbindDeviceReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ROOM_PARAM_REQUIRED);
        }

        Long roomId = reqVO.getId();
        Long storeId = reqVO.getStoreId();

        if (roomId == null) {
            throw exception(ROOM_ID_REQUIRED);
        }

        if (storeId == null) {
            throw exception(STORE_ID_REQUIRED);
        }

        log.info("[unbindDevice] 开始解绑设备，roomId={}, storeId={}", roomId, storeId);

        // 1. 校验房间存在，并且必须属于当前门店
        RoomDO room = roomMapper.selectOne(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .last("LIMIT 1"));

        if (room == null) {
            throw exception(ROOM_NOT_EXISTS);
        }

        // 2. 如果本来就没有绑定设备，直接返回
        if (StrUtil.isBlank(room.getDeviceId())) {
            log.info("[unbindDevice] 当前房间未绑定设备，无需解绑，roomId={}, storeId={}", roomId, storeId);
            return;
        }

        // 3. 解绑：强制把 device_id 置空
        int rows = roomMapper.update(null, new LambdaUpdateWrapper<RoomDO>()
                .set(RoomDO::getDeviceId, "")
                .eq(RoomDO::getId, roomId)
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false));

        if (rows <= 0) {
            throw exception(ROOM_UPDATE_FAILED);
        }

        log.info("[unbindDevice] 解绑设备成功，roomId={}, storeId={}", roomId, storeId);
    }




    /**
     * 构建设备已绑定位置
     *
     * 格式：
     * 门店 / 楼栋 / 楼层 / 房间
     */
    private String buildDeviceBindLocation(RoomDeviceBindInfoRespVO bindInfo) {
        if (bindInfo == null) {
            return "未知位置";
        }

        String storeText = StrUtil.blankToDefault(bindInfo.getStoreName(),
                bindInfo.getStoreId() == null ? "未知门店" : "门店ID：" + bindInfo.getStoreId());

        String buildText = StrUtil.blankToDefault(bindInfo.getBuildName(),
                bindInfo.getBuildId() == null ? "未知楼栋" : "楼栋ID：" + bindInfo.getBuildId());

        String floorText = StrUtil.blankToDefault(bindInfo.getFloorName(),
                bindInfo.getFloorId() == null ? "未知楼层" : "楼层ID：" + bindInfo.getFloorId());

        String roomText = StrUtil.blankToDefault(bindInfo.getNickNum(),
                StrUtil.blankToDefault(bindInfo.getNum(),
                        bindInfo.getId() == null ? "未知房间" : "房间ID：" + bindInfo.getId()));

        return storeText + " / " + buildText + " / " + floorText + " / " + roomText;
    }


    @Override
    public List<RoomDeviceBindInfoRespVO> getGlobalBoundDeviceList() {
        List<RoomDO> roomList = roomMapper.selectGlobalBoundDeviceRoomList();

        if (CollUtil.isEmpty(roomList)) {
            return Collections.emptyList();
        }

        return roomList.stream()
                .map(this::buildDeviceBindInfoRespVO)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }



    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cleaned(RoomCleanedReqVO reqVO) {
        if (reqVO == null) {
            throw exception(ErrorCodeConstants.ROOM_REQ_REQUIRED);
        }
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

}
