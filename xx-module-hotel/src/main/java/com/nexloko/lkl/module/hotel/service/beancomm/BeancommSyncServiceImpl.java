package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.beancomm.vo.*;
import com.nexloko.lkl.module.hotel.dal.dataobject.build.BuildDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.floor.FloorDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mysql.build.BuildMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.floor.FloorMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.store.StoreMapper;
import com.nexloko.lkl.module.hotel.enums.DeviceTypeEnum;
import com.nexloko.lkl.module.hotel.enums.RoomDeviceBindRoleEnum;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommOpenResponse;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 翼数开放平台数据同步服务实现。
 *
 * 当前落地规则：
 * 1. 门店：我方 h_store 绑定翼数 hotel_id；
 * 2. 房间：翼数没有楼栋，只有楼层，所以自动匹配用 store + floor + roomNo；
 * 3. 多楼栋下如果出现同楼层同房号，自动同步会标记冲突，必须人工绑定；
 * 4. 设备：同步 room/info 返回的全部带有效 MAC 的翼数设备；无 MAC 的设备不展示、不入库；
 * 5. 设备绑定：完整保留翼数返回的设备类型、设备名称和原始 JSON；本地绑定角色只用于控制能力识别，plug_card 映射 POWER_SWITCH，gateway 映射 GATEWAY；同房同 MAC 更新，新 MAC 新增；
 * 6. 控制：房间详情只通过我方 storeId + roomId 查映射，再请求翼数开放平台。
 */
@Slf4j
@Service
@Validated
public class BeancommSyncServiceImpl implements BeancommSyncService {

    private static final String BEANCOMM_DEVICE_TYPE_GATEWAY = "gateway";
    /** 翼数插卡取电原始设备类型。设备类型和设备名称必须按翼数返回值保存，禁止改名为其它设备。 */
    private static final String BEANCOMM_DEVICE_TYPE_PLUG_CARD = "plug_card";

    private static final String BIND_ROLE_GATEWAY = RoomDeviceBindRoleEnum.GATEWAY.getRole();
    private static final String BIND_ROLE_POWER_SWITCH = RoomDeviceBindRoleEnum.POWER_SWITCH.getRole();

    private static final Integer DEVICE_TYPE_GATEWAY = RoomDeviceBindRoleEnum.GATEWAY.getDeviceType();
    private static final Integer DEVICE_TYPE_POWER_SWITCH = RoomDeviceBindRoleEnum.POWER_SWITCH.getDeviceType();

    @Resource
    private BeancommOpenClient beancommOpenClient;
    @Resource
    private StoreMapper storeMapper;
    @Resource
    private RoomMapper roomMapper;
    @Resource
    private BuildMapper buildMapper;
    @Resource
    private FloorMapper floorMapper;
    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;
    @Resource
    private DeviceMapper deviceMapper;

    @Override
    public List<BeancommHotelSimpleRespVO> listRemoteHotels() {
        BeancommOpenResponse<JsonNode> resp = beancommOpenClient.post("/hotel/list", Collections.emptyMap(), JsonNode.class);
        List<JsonNode> rows = extractArray(resp.getData());
        List<BeancommHotelSimpleRespVO> list = new ArrayList<>();
        for (JsonNode row : rows) {
            Long hotelId = longValue(row, "hotel_id", "hotelId", "id");
            String hotelName = textValue(row, "hotel_name", "hotelName", "name", "hotel");
            if (hotelId == null) {
                continue;
            }
            BeancommHotelSimpleRespVO vo = new BeancommHotelSimpleRespVO();
            vo.setHotelId(hotelId);
            vo.setHotelName(StrUtil.blankToDefault(hotelName, String.valueOf(hotelId)));
            vo.setRawJson(row.toString());
            list.add(vo);
        }
        return list;
    }

    @Override
    public BeancommStoreBindingRespVO getStoreBinding(Long storeId) {
        StoreDO store = checkStore(storeId);
        BeancommStoreBindingRespVO vo = new BeancommStoreBindingRespVO();
        vo.setStoreId(store.getId());
        vo.setStoreName(store.getName());
        vo.setBeancommHotelId(store.getBeancommHotelId());
        vo.setBeancommHotelName(store.getBeancommHotelName());
        vo.setBeancommSyncStatus(store.getBeancommSyncStatus());
        vo.setBeancommSyncMsg(store.getBeancommSyncMsg());
        vo.setBeancommSyncTime(store.getBeancommSyncTime());
        vo.setBound(store.getBeancommHotelId() != null);
        log.info("[BeancommSyncService][getStoreBinding][storeId={}, storeName={}, beancommHotelId={}, beancommHotelName={}]",
                store.getId(), store.getName(), store.getBeancommHotelId(), store.getBeancommHotelName());
        return vo;
    }

    @Override
    public List<BeancommLocalRoomSimpleRespVO> listLocalRooms(Long storeId) {
        checkStore(storeId);
        List<RoomDO> rooms = selectLocalRooms(storeId);
        Map<Long, FloorInfo> floorMap = buildFloorInfoMap(storeId);
        Map<Long, BuildInfo> buildMap = buildBuildInfoMap(storeId);

        List<BeancommLocalRoomSimpleRespVO> result = new ArrayList<>();
        for (RoomDO room : rooms) {
            FloorInfo floorInfo = floorMap.get(room.getFloorId());
            BuildInfo buildInfo = buildMap.get(room.getBuildId());
            BeancommLocalRoomSimpleRespVO vo = new BeancommLocalRoomSimpleRespVO();
            vo.setId(room.getId());
            vo.setStoreId(room.getStoreId());
            vo.setBuildId(room.getBuildId());
            vo.setBuildName(buildInfo == null ? null : buildInfo.getDisplayName());
            vo.setFloorId(room.getFloorId());
            vo.setFloorNo(floorInfo == null ? null : floorInfo.getFloorNo());
            vo.setFloorName(floorInfo == null ? null : floorInfo.getDisplayName());
            vo.setName(room.getName());
            vo.setNum(room.getNum());
            vo.setNickNum(room.getNickNum());
            vo.setDisplayName(buildLocalRoomLabel(room, buildMap, floorMap));
            result.add(vo);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean bindHotel(BeancommHotelBindReqVO reqVO) {
        bindHotelInternal(reqVO);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BeancommRebindSyncResultVO rebindHotelAndSync(BeancommHotelBindReqVO reqVO) {
        HotelBindingChangeResult changeResult = bindHotelInternal(reqVO);

        BeancommRoomSyncReqVO syncReqVO = new BeancommRoomSyncReqVO();
        syncReqVO.setStoreId(reqVO.getStoreId());
        syncReqVO.setPreviewOnly(false);
        syncReqVO.setPage(1);
        syncReqVO.setLimit(100);

        BeancommRoomSyncResultVO roomResult = syncRooms(syncReqVO);
        BeancommDeviceSyncResultVO deviceResult = syncRoomDevices(syncReqVO);

        LocalDateTime completedAt = LocalDateTime.now();
        boolean hasPartialFailure = roomResult.getUnmatchedCount() > 0
                || roomResult.getConflictCount() > 0
                || deviceResult.getFailCount() > 0;
        updateStoreSyncStatus(reqVO.getStoreId(), hasPartialFailure ? 3 : 1,
                "翼数全量同步完成：房间成功" + roomResult.getMatchedCount()
                        + "，房间未匹配" + roomResult.getUnmatchedCount()
                        + "，房间冲突" + roomResult.getConflictCount()
                        + "，设备成功" + deviceResult.getSyncedCount()
                        + "，设备失败" + deviceResult.getFailCount()
                        + "，清理旧房间映射" + (changeResult.getClearedRoomCount() + roomResult.getClearedCount())
                        + "，清理旧设备绑定" + (changeResult.getClearedDeviceBindCount() + deviceResult.getClearedCount()));

        BeancommRebindSyncResultVO result = new BeancommRebindSyncResultVO();
        result.setStoreId(reqVO.getStoreId());
        result.setBeancommHotelId(changeResult.getHotelId());
        result.setBeancommHotelName(changeResult.getHotelName());
        result.setHotelChanged(changeResult.getHotelChanged());
        result.setClearedRoomCount(changeResult.getClearedRoomCount());
        result.setClearedDeviceBindCount(changeResult.getClearedDeviceBindCount());
        result.setRoomResult(roomResult);
        result.setDeviceResult(deviceResult);
        result.setSyncTime(completedAt);
        return result;
    }

    /**
     * 保存门店与翼数酒店的绑定关系。
     *
     * <p>当 hotel_id 发生变化时，原房间 UUID 和原翼数设备都属于旧酒店，不能继续保留为有效数据。
     * 因此会先清理当前门店旧的翼数映射，再由后续全量同步写入新酒店的最新数据。</p>
     */
    private HotelBindingChangeResult bindHotelInternal(BeancommHotelBindReqVO reqVO) {
        StoreDO store = checkStore(reqVO.getStoreId());
        BeancommHotelSimpleRespVO remoteHotel = findRemoteHotel(reqVO.getBeancommHotelId());
        String hotelName = firstNotBlank(remoteHotel.getHotelName(), reqVO.getBeancommHotelName(), String.valueOf(reqVO.getBeancommHotelId()));

        StoreDO occupiedStore = storeMapper.selectOne(new LambdaQueryWrapper<StoreDO>()
                .eq(StoreDO::getBeancommHotelId, reqVO.getBeancommHotelId())
                .eq(StoreDO::getDeleted, false)
                .ne(StoreDO::getId, store.getId())
                .last("LIMIT 1"));
        if (occupiedStore != null) {
            throw ServiceExceptionUtil.exception0(1_002_091_004,
                    "该翼数酒店已绑定到其它门店：" + occupiedStore.getName() + "（门店ID=" + occupiedStore.getId() + "）");
        }

        boolean hotelChanged = !Objects.equals(store.getBeancommHotelId(), reqVO.getBeancommHotelId());
        BeancommClearResult clearResult = new BeancommClearResult();
        if (hotelChanged && store.getBeancommHotelId() != null) {
            clearResult = clearStoreBeancommData(store.getId(),
                    "翼数酒店由 " + store.getBeancommHotelId() + " 修改为 " + reqVO.getBeancommHotelId());
        }

        log.info("[BeancommSyncService][bindHotel][storeId={}, storeName={}, oldHotelId={}, newHotelId={}, beancommHotelName={}, changed={}, clearedRooms={}, clearedDevices={}]",
                store.getId(), store.getName(), store.getBeancommHotelId(), reqVO.getBeancommHotelId(), hotelName,
                hotelChanged, clearResult.getRoomCount(), clearResult.getDeviceBindCount());

        int updateCount = storeMapper.update(null, new UpdateWrapper<StoreDO>()
                .set("beancomm_hotel_id", reqVO.getBeancommHotelId())
                .set("beancomm_hotel_name", hotelName)
                .set("beancomm_sync_status", 1)
                .set("beancomm_sync_msg", hotelChanged ? "翼数酒店绑定已更新，正在按最新数据同步" : "翼数酒店绑定未变化，正在重新同步最新数据")
                .set("beancomm_sync_time", LocalDateTime.now())
                .eq("id", store.getId()));
        if (updateCount <= 0) {
            throw ServiceExceptionUtil.exception0(1_002_091_005, "保存翼数酒店绑定失败");
        }

        HotelBindingChangeResult result = new HotelBindingChangeResult();
        result.setHotelId(reqVO.getBeancommHotelId());
        result.setHotelName(hotelName);
        result.setHotelChanged(hotelChanged);
        result.setClearedRoomCount(clearResult.getRoomCount());
        result.setClearedDeviceBindCount(clearResult.getDeviceBindCount());
        return result;
    }

    private BeancommHotelSimpleRespVO findRemoteHotel(Long hotelId) {
        for (BeancommHotelSimpleRespVO hotel : listRemoteHotels()) {
            if (Objects.equals(hotel.getHotelId(), hotelId)) {
                return hotel;
            }
        }
        throw ServiceExceptionUtil.exception0(1_002_091_006, "翼数酒店不存在或当前账号无权访问，hotelId=" + hotelId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BeancommRoomSyncResultVO syncRooms(BeancommRoomSyncReqVO reqVO) {
        StoreDO store = checkStoreWithHotel(reqVO.getStoreId());
        boolean previewOnly = Boolean.TRUE.equals(reqVO.getPreviewOnly());
        LocalDateTime syncTime = LocalDateTime.now();
        log.info("[BeancommSyncService][syncRooms][开始][storeId={}, storeName={}, beancommHotelId={}, previewOnly={}, page={}, limit={}]",
                store.getId(), store.getName(), store.getBeancommHotelId(), previewOnly, reqVO.getPage(), reqVO.getLimit());

        // 房间同步按全量镜像处理：本次翼数列表是当前有效快照，旧映射不允许继续残留为有效数据。
        List<JsonNode> remoteRooms = listRemoteRooms(store.getBeancommHotelId(), reqVO.getPage(), reqVO.getLimit());
        List<RoomDO> localRooms = selectLocalRooms(reqVO.getStoreId());
        Map<Long, FloorInfo> floorMap = buildFloorInfoMap(reqVO.getStoreId());
        Map<Long, BuildInfo> buildMap = buildBuildInfoMap(reqVO.getStoreId());

        Map<String, List<RoomDO>> existingUuidMap = buildExistingRoomUuidMap(localRooms);
        Map<String, List<RoomDO>> localFloorRoomMap = buildLocalFloorRoomMap(localRooms, floorMap);
        Map<String, List<RoomDO>> localRoomNoMap = buildLocalRoomNoMap(localRooms);

        BeancommRoomSyncResultVO result = new BeancommRoomSyncResultVO();
        result.setPreviewOnly(previewOnly);
        result.setStoreId(reqVO.getStoreId());
        result.setBeancommHotelId(store.getBeancommHotelId());
        result.setRemoteRoomCount(remoteRooms.size());
        result.setSyncTime(syncTime);

        Set<Long> matchedLocalRoomIds = new HashSet<>();
        for (JsonNode remoteRoom : remoteRooms) {
            RemoteRoomInfo remote = parseRemoteRoom(remoteRoom);
            BeancommRoomMatchItemRespVO item = new BeancommRoomMatchItemRespVO();
            item.setBeancommRoomUuid(remote.getRoomUuid());
            item.setBeancommFloorNo(remote.getFloorNo());
            item.setBeancommFloorName(remote.getFloorName());
            item.setBeancommRoomNo(remote.getRoomNo());
            item.setBeancommRoomName(remote.getRoomName());
            item.setRawJson(remoteRoom.toString());

            RoomMatchResult matchResult = matchLocalRoom(existingUuidMap, localFloorRoomMap, localRoomNoMap, remote);
            if ("MATCHED".equals(matchResult.getStatus())
                    && matchResult.getMatchedRoom() != null
                    && matchedLocalRoomIds.contains(matchResult.getMatchedRoom().getId())) {
                matchResult.setStatus("DUPLICATE");
                matchResult.setMessage("翼数返回了重复房间，多个远端房间不能同时绑定同一个耐客斯房间");
                matchResult.setMatchedRoom(null);
            }
            item.setMatchStatus(matchResult.getStatus());
            item.setMessage(matchResult.getMessage());

            if (!"MATCHED".equals(matchResult.getStatus())) {
                if ("DUPLICATE".equals(matchResult.getStatus()) || "FLOOR_ROOM_DUPLICATE".equals(matchResult.getStatus())) {
                    result.setConflictCount(result.getConflictCount() + 1);
                } else {
                    result.setUnmatchedCount(result.getUnmatchedCount() + 1);
                }
                result.getItems().add(item);
                continue;
            }

            RoomDO localRoom = matchResult.getMatchedRoom();
            FloorInfo localFloor = floorMap.get(localRoom.getFloorId());
            BuildInfo localBuild = buildMap.get(localRoom.getBuildId());
            item.setRoomId(localRoom.getId());
            item.setBuildId(localRoom.getBuildId());
            item.setLocalBuildName(localBuild == null ? null : localBuild.getDisplayName());
            item.setFloorId(localRoom.getFloorId());
            item.setLocalFloorNo(localFloor == null ? null : localFloor.getFloorNo());
            item.setLocalFloorName(localFloor == null ? null : localFloor.getDisplayName());
            item.setLocalRoomNo(firstNotBlank(localRoom.getNickNum(), localRoom.getNum(), localRoom.getName()));
            item.setBeancommSyncTime(previewOnly ? localRoom.getBeancommSyncTime() : syncTime);
            item.setMessage(previewOnly
                    ? "预览匹配成功，未落库；" + matchResult.getMessage()
                    : "已按翼数最新数据更新房间映射；" + matchResult.getMessage());

            result.setMatchedCount(result.getMatchedCount() + 1);
            matchedLocalRoomIds.add(localRoom.getId());
            result.getItems().add(item);

            if (!previewOnly) {
                roomMapper.update(null, new UpdateWrapper<RoomDO>()
                        .set("beancomm_room_uuid", remote.getRoomUuid())
                        .set("beancomm_room_no", remote.getRoomNo())
                        .set("beancomm_room_name", remote.getRoomName())
                        .set("beancomm_floor_no", remote.getFloorNo())
                        .set("beancomm_floor_name", firstNotBlank(remote.getFloorName(), remote.getFloorNo()))
                        .set("beancomm_match_status", 1)
                        .set("beancomm_match_msg", matchResult.getMessage())
                        .set("beancomm_sync_time", syncTime)
                        .eq("id", localRoom.getId())
                        .eq("store_id", reqVO.getStoreId()));
            }
        }

        int clearedCount = clearStaleLocalRoomMappings(reqVO.getStoreId(), localRooms, matchedLocalRoomIds, previewOnly, syncTime);
        result.setClearedCount(clearedCount);
        if (!previewOnly) {
            updateStoreSyncStatus(reqVO.getStoreId(), result.getConflictCount() > 0 || result.getUnmatchedCount() > 0 ? 3 : 1,
                    "房间全量同步完成：成功" + result.getMatchedCount()
                            + "，未匹配" + result.getUnmatchedCount()
                            + "，冲突" + result.getConflictCount()
                            + "，清理旧映射" + result.getClearedCount());
        }
        log.info("[BeancommSyncService][syncRooms][完成][storeId={}, previewOnly={}, remoteRoomCount={}, matched={}, unmatched={}, conflict={}, cleared={}]",
                reqVO.getStoreId(), previewOnly, result.getRemoteRoomCount(), result.getMatchedCount(),
                result.getUnmatchedCount(), result.getConflictCount(), result.getClearedCount());
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean bindRoom(BeancommRoomManualBindReqVO reqVO) {
        checkStoreWithHotel(reqVO.getStoreId());
        RoomDO room = roomMapper.selectByIdAndStoreIdCard(reqVO.getRoomId(), reqVO.getStoreId());
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_091_201, "房间不存在或不属于当前门店");
        }

        String newRoomUuid = normalizeRoomUuid(reqVO.getBeancommRoomUuid());
        if (StrUtil.isBlank(newRoomUuid)) {
            throw ServiceExceptionUtil.exception0(1_002_091_202, "翼数房间UUID不能为空");
        }
        LocalDateTime now = LocalDateTime.now();

        // 同一个翼数 UUID 在当前门店只能对应一个耐客斯房间。人工改绑时，先清理旧房间映射和旧设备，
        // 避免下次全量同步出现“一个远端房间绑定两个本地房间”的历史残留。
        List<RoomDO> occupiedRooms = new ArrayList<>();
        for (RoomDO candidate : selectLocalRooms(reqVO.getStoreId())) {
            if (!Objects.equals(candidate.getId(), room.getId())
                    && Objects.equals(normalizeRoomUuid(candidate.getBeancommRoomUuid()), newRoomUuid)) {
                occupiedRooms.add(candidate);
            }
        }
        for (RoomDO occupiedRoom : occupiedRooms) {
            deactivateBeancommDeviceBinds(reqVO.getStoreId(), occupiedRoom.getId(),
                    "翼数房间UUID已人工改绑到房间ID=" + room.getId());
            roomMapper.update(null, new UpdateWrapper<RoomDO>()
                    .set("beancomm_room_uuid", null)
                    .set("beancomm_room_no", null)
                    .set("beancomm_room_name", null)
                    .set("beancomm_floor_no", null)
                    .set("beancomm_floor_name", null)
                    .set("beancomm_match_status", 2)
                    .set("beancomm_match_msg", "原翼数房间已人工改绑到其它耐客斯房间")
                    .set("beancomm_sync_time", now)
                    .eq("id", occupiedRoom.getId())
                    .eq("store_id", reqVO.getStoreId()));
        }

        // 当前耐客斯房间原来绑定了另一个翼数 UUID 时，旧设备属于旧远端房间，必须先失效。
        String oldRoomUuid = normalizeRoomUuid(room.getBeancommRoomUuid());
        if (StrUtil.isNotBlank(oldRoomUuid) && !Objects.equals(oldRoomUuid, newRoomUuid)) {
            deactivateBeancommDeviceBinds(reqVO.getStoreId(), room.getId(),
                    "耐客斯房间已人工改绑新的翼数房间UUID");
        }

        log.info("[BeancommSyncService][bindRoom][storeId={}, roomId={}, buildId={}, floorId={}, oldRoomUuid={}, newRoomUuid={}, beancommFloor={}, beancommRoomNo={}, clearedOccupiedRooms={}]",
                reqVO.getStoreId(), reqVO.getRoomId(), room.getBuildId(), room.getFloorId(), oldRoomUuid,
                newRoomUuid, reqVO.getBeancommFloorNo(), reqVO.getBeancommRoomNo(), occupiedRooms.size());
        return roomMapper.update(null, new UpdateWrapper<RoomDO>()
                .set("beancomm_room_uuid", newRoomUuid)
                .set("beancomm_room_no", reqVO.getBeancommRoomNo())
                .set("beancomm_room_name", reqVO.getBeancommRoomName())
                .set("beancomm_floor_no", reqVO.getBeancommFloorNo())
                .set("beancomm_floor_name", firstNotBlank(reqVO.getBeancommFloorName(), reqVO.getBeancommFloorNo()))
                .set("beancomm_match_status", 1)
                .set("beancomm_match_msg", "人工绑定翼数房间，后续全量同步优先按UUID更新")
                .set("beancomm_sync_time", now)
                .eq("id", reqVO.getRoomId())
                .eq("store_id", reqVO.getStoreId())) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BeancommDeviceSyncResultVO syncPlugCardDevices(BeancommRoomSyncReqVO reqVO) {
        return syncRoomDevices(reqVO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public BeancommDeviceSyncResultVO syncRoomDevices(BeancommRoomSyncReqVO reqVO) {
        StoreDO store = checkStoreWithHotel(reqVO.getStoreId());
        boolean previewOnly = Boolean.TRUE.equals(reqVO.getPreviewOnly());
        LocalDateTime syncTime = LocalDateTime.now();
        log.info("[BeancommSyncService][syncRoomDevices][开始][storeId={}, storeName={}, beancommHotelId={}, previewOnly={}]",
                store.getId(), store.getName(), store.getBeancommHotelId(), previewOnly);

        List<RoomDO> rooms = roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, reqVO.getStoreId())
                .eq(RoomDO::getDeleted, false)
                .isNotNull(RoomDO::getBeancommRoomUuid)
                .ne(RoomDO::getBeancommRoomUuid, "")
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNum)
                .orderByAsc(RoomDO::getId));
        Map<Long, FloorInfo> floorMap = buildFloorInfoMap(reqVO.getStoreId());
        Map<Long, BuildInfo> buildMap = buildBuildInfoMap(reqVO.getStoreId());

        BeancommDeviceSyncResultVO result = new BeancommDeviceSyncResultVO();
        result.setPreviewOnly(previewOnly);
        result.setStoreId(reqVO.getStoreId());
        result.setBeancommHotelId(store.getBeancommHotelId());
        result.setRoomCount(rooms.size());
        result.setSyncTime(syncTime);

        // 先完整读取所有房间的最新设备快照，并统一清理旧设备。
        // 这样设备从 A 房移动到 B 房时，A 房旧绑定会先失效，B 房不会被误判为“已绑定其它房间”。
        List<RoomDeviceSyncContext> contexts = new ArrayList<>();
        for (RoomDO room : rooms) {
            JsonNode roomInfo = getRemoteRoomInfo(store.getBeancommHotelId(), room);
            List<JsonNode> remoteDevices = filterSupportedDevices(extractDeviceArray(roomInfo));
            Map<String, JsonNode> statusMap = loadRoomStatusMapQuietly(store.getBeancommHotelId(), room);
            List<RemoteDeviceInfo> remoteDeviceInfos = parseRemoteDeviceInfos(remoteDevices, statusMap);

            RoomDeviceSyncContext context = new RoomDeviceSyncContext();
            context.setRoom(room);
            context.setRemoteDeviceInfos(remoteDeviceInfos);

            int staleCount = cleanupStaleRoomDevices(reqVO.getStoreId(), room, remoteDeviceInfos, previewOnly);
            context.setStaleCount(staleCount);
            contexts.add(context);
            result.setClearedCount(result.getClearedCount() + staleCount);
            if (staleCount > 0) {
                log.info("[BeancommSyncService][syncRoomDevices][清理旧设备][storeId={}, roomId={}, staleCount={}, previewOnly={}]",
                        reqVO.getStoreId(), room.getId(), staleCount, previewOnly);
            }
        }

        for (RoomDeviceSyncContext context : contexts) {
            RoomDO room = context.getRoom();
            List<RemoteDeviceInfo> remoteDeviceInfos = context.getRemoteDeviceInfos();
            if (CollUtil.isEmpty(remoteDeviceInfos)) {
                BeancommDeviceSyncItemRespVO item = buildBaseDeviceItem(room, buildMap, floorMap, null);
                item.setSyncStatus("DEVICE_NOT_FOUND");
                item.setMessage(context.getStaleCount() > 0
                        ? (previewOnly
                            ? "预览：翼数房间下未返回带有效MAC的设备，执行后将清理该房间原有旧设备绑定"
                            : "翼数房间下未返回带有效MAC的设备，原有旧设备绑定已按最新快照清理")
                        : "翼数房间下未找到带有效MAC的可同步设备；无MAC设备已自动过滤");
                item.setBeancommSyncTime(syncTime);
                result.setFailCount(result.getFailCount() + 1);
                result.getItems().add(item);
                continue;
            }

            Map<String, Integer> roleCounter = new HashMap<>();
            for (RemoteDeviceInfo remoteDevice : remoteDeviceInfos) {
                BeancommDeviceSyncItemRespVO item = buildBaseDeviceItem(room, buildMap, floorMap, remoteDevice);
                String bindRole = remoteDevice.getBindRole();
                Integer deviceType = remoteDevice.getLocalDeviceType();
                Integer positionNo;

                item.setBindRole(bindRole);
                item.setBindRoleName(resolveSyncItemRoleName(remoteDevice, bindRole));

                if (StrUtil.isBlank(remoteDevice.getMac())) {
                    item.setSyncStatus("DEVICE_NOT_FOUND");
                    item.setMessage("找到了" + item.getBindRoleName() + "，但是翼数没有返回MAC，不能绑定控制");
                    item.setBeancommSyncTime(syncTime);
                    result.setFailCount(result.getFailCount() + 1);
                    result.getItems().add(item);
                    continue;
                }

                RoomDeviceBindDO existsOtherRoom = selectOtherRoomBindByMac(reqVO.getStoreId(), room.getId(), remoteDevice.getMac());
                if (existsOtherRoom != null) {
                    item.setSyncStatus("CONFLICT");
                    item.setMessage("该翼数设备MAC仍绑定在其它房间，不能自动覆盖，请人工确认：bindId=" + existsOtherRoom.getId());
                    item.setBeancommSyncTime(existsOtherRoom.getBeancommSyncTime());
                    result.setFailCount(result.getFailCount() + 1);
                    result.getItems().add(item);
                    continue;
                }

                RoomDeviceBindDO targetBind = selectSameRoomBindByMac(reqVO.getStoreId(), room.getId(), remoteDevice.getMac());
                if (targetBind != null) {
                    boolean roleChanged = !Objects.equals(StrUtil.trimToEmpty(targetBind.getBindRole()), StrUtil.trimToEmpty(bindRole));
                    if (roleChanged || targetBind.getPositionNo() == null) {
                        positionNo = nextAvailablePositionNo(reqVO.getStoreId(), room.getId(), bindRole, roleCounter);
                    } else {
                        positionNo = targetBind.getPositionNo();
                    }
                } else {
                    positionNo = nextAvailablePositionNo(reqVO.getStoreId(), room.getId(), bindRole, roleCounter);
                }
                item.setPositionNo(positionNo);

                boolean roleWillChange = targetBind != null
                        && !Objects.equals(StrUtil.trimToEmpty(targetBind.getBindRole()), StrUtil.trimToEmpty(bindRole));
                item.setSyncStatus(targetBind == null ? "CREATED" : "UPDATED");
                item.setMessage(previewOnly
                        ? (targetBind == null
                            ? "预览：最新快照中是新设备，将新增绑定"
                            : (roleWillChange ? "预览：将按最新翼数类型替换原绑定角色" : "预览：将使用最新状态更新原绑定"))
                        : (targetBind == null
                            ? "已按最新快照新增设备绑定"
                            : (roleWillChange ? "已按最新翼数类型替换原绑定角色" : "已按最新快照更新原设备绑定")));
                item.setBindId(targetBind == null ? null : targetBind.getId());
                item.setBeancommSyncTime(previewOnly && targetBind != null ? targetBind.getBeancommSyncTime() : syncTime);
                result.setSyncedCount(result.getSyncedCount() + 1);
                result.getItems().add(item);

                if (!previewOnly) {
                    RoomDeviceBindDO saved = upsertRoomDeviceBind(reqVO.getStoreId(), room, targetBind,
                            bindRole, positionNo, deviceType, remoteDevice);
                    item.setBindId(saved.getId());
                    item.setSyncStatus(targetBind == null ? "CREATED" : "UPDATED");
                    item.setBeancommSyncTime(syncTime);
                    log.info("[BeancommSyncService][syncRoomDevices][保存设备][storeId={}, roomId={}, bindId={}, role={}, positionNo={}, type={}, mac={}, action={}]",
                            reqVO.getStoreId(), room.getId(), saved.getId(), bindRole, positionNo,
                            remoteDevice.getType(), remoteDevice.getMac(), targetBind == null ? "CREATED" : "UPDATED");
                }
            }
        }

        if (!previewOnly) {
            updateStoreSyncStatus(reqVO.getStoreId(), result.getFailCount() > 0 ? 3 : 1,
                    "翼数设备全量同步完成：成功" + result.getSyncedCount()
                            + "，失败" + result.getFailCount()
                            + "，清理旧绑定" + result.getClearedCount());
        }
        log.info("[BeancommSyncService][syncRoomDevices][完成][storeId={}, previewOnly={}, roomCount={}, success={}, fail={}, cleared={}]",
                reqVO.getStoreId(), previewOnly, result.getRoomCount(), result.getSyncedCount(),
                result.getFailCount(), result.getClearedCount());
        return result;
    }

    @Override
    public List<BeancommRoomDeviceRespVO> listRoomDevices(Long storeId, Long roomId, Boolean refreshStatus) {
        StoreDO store = checkStoreWithHotel(storeId);
        RoomDO room = roomMapper.selectByIdAndStoreIdCard(roomId, storeId);
        if (room == null) {
            throw ServiceExceptionUtil.exception0(1_002_091_401, "房间不存在或不属于当前门店");
        }

        if (Boolean.TRUE.equals(refreshStatus)) {
            refreshRoomDeviceStatusQuietly(store, room);
        }

        Map<Long, BuildInfo> buildMap = buildBuildInfoMap(storeId);
        Map<Long, FloorInfo> floorMap = buildFloorInfoMap(storeId);
        BuildInfo buildInfo = buildMap.get(room.getBuildId());
        FloorInfo floorInfo = floorMap.get(room.getFloorId());

        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .isNotNull(RoomDeviceBindDO::getBeancommMac)
                .ne(RoomDeviceBindDO::getBeancommMac, "")
                .orderByAsc(RoomDeviceBindDO::getBindRole)
                .orderByAsc(RoomDeviceBindDO::getPositionNo));

        List<BeancommRoomDeviceRespVO> result = new ArrayList<>();
        for (RoomDeviceBindDO bind : binds) {
            BeancommRoomDeviceRespVO vo = new BeancommRoomDeviceRespVO();
            vo.setBindId(bind.getId());
            vo.setStoreId(bind.getStoreId());
            vo.setRoomId(bind.getRoomId());
            vo.setBuildId(room.getBuildId());
            vo.setLocalBuildName(buildInfo == null ? null : buildInfo.getDisplayName());
            vo.setFloorId(room.getFloorId());
            vo.setLocalFloorName(floorInfo == null ? null : floorInfo.getDisplayName());
            vo.setLocalRoomNo(firstNotBlank(room.getNickNum(), room.getNum(), room.getName()));
            vo.setBeancommBuildName("--");
            vo.setBeancommFloorNo(room.getBeancommFloorNo());
            vo.setBeancommRoomNo(room.getBeancommRoomNo());
            vo.setBindRole(bind.getBindRole());
            vo.setBindRoleName(resolveDeviceDisplayRoleName(bind));
            vo.setPositionNo(bind.getPositionNo());
            vo.setDeviceMac(bind.getDeviceMac());
            vo.setProductName(bind.getProductName());
            vo.setBeancommDeviceType(bind.getBeancommDeviceType());
            vo.setBeancommDeviceName(bind.getBeancommDeviceName());
            vo.setBeancommMac(bind.getBeancommMac());
            vo.setBeancommDlocId(bind.getBeancommDlocId());
            vo.setBeancommNaddr(bind.getBeancommNaddr());
            vo.setBeancommSwitchNum(bind.getBeancommSwitchNum());
            vo.setBeancommOnlineStatus(bind.getBeancommOnlineStatus());
            vo.setBeancommLastStatus(parseJsonMapQuietly(bind.getBeancommLastStatus()));
            vo.setBeancommRawJson(parseJsonMapQuietly(bind.getBeancommRawJson()));
            vo.setBeancommSyncStatus(bind.getBeancommSyncStatus());
            vo.setBeancommSyncMsg(bind.getBeancommSyncMsg());
            vo.setBeancommSyncTime(bind.getBeancommSyncTime());
            result.add(vo);
        }
        log.info("[BeancommSyncService][listRoomDevices][storeId={}, roomId={}, refreshStatus={}, count={}]", storeId, roomId, refreshStatus, result.size());
        return result;
    }

    private BeancommClearResult clearStoreBeancommData(Long storeId, String reason) {
        List<RoomDO> rooms = selectLocalRooms(storeId);
        int roomCount = 0;
        for (RoomDO room : rooms) {
            if (hasBeancommRoomMapping(room)) {
                roomCount++;
            }
        }

        int deviceBindCount = deactivateBeancommDeviceBinds(storeId, null, reason);
        LocalDateTime now = LocalDateTime.now();
        roomMapper.update(null, new UpdateWrapper<RoomDO>()
                .set("beancomm_room_uuid", null)
                .set("beancomm_room_no", null)
                .set("beancomm_room_name", null)
                .set("beancomm_floor_no", null)
                .set("beancomm_floor_name", null)
                .set("beancomm_match_status", 0)
                .set("beancomm_match_msg", reason + "，等待重新同步")
                .set("beancomm_sync_time", now)
                .eq("store_id", storeId)
                .eq("deleted", false));

        BeancommClearResult result = new BeancommClearResult();
        result.setRoomCount(roomCount);
        result.setDeviceBindCount(deviceBindCount);
        return result;
    }

    /**
     * 停用旧翼数设备绑定。只处理明确来自翼数同步的记录，不影响门锁、发卡器等其它本地设备绑定。
     */
    private int deactivateBeancommDeviceBinds(Long storeId, Long roomId, String reason) {
        LambdaQueryWrapper<RoomDeviceBindDO> query = new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(roomId != null, RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getBindSource, 2)
                        .or().eq(RoomDeviceBindDO::getBeancommSyncStatus, 1)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommMac)
                        .or().isNotNull(RoomDeviceBindDO::getBeancommDeviceType));
        List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectList(query);
        if (CollUtil.isEmpty(binds)) {
            return 0;
        }

        String operator = getOperatorName();
        LocalDateTime now = LocalDateTime.now();
        Set<Long> deviceIds = new HashSet<>();
        int count = 0;
        for (RoomDeviceBindDO bind : binds) {
            int updated = roomDeviceBindMapper.update(null, new UpdateWrapper<RoomDeviceBindDO>()
                    .set("deleted", true)
                    .set("beancomm_sync_status", 2)
                    .set("beancomm_sync_msg", reason)
                    .set("beancomm_online_status", "offline")
                    .set("updater", operator)
                    .set("update_time", now)
                    .eq("id", bind.getId())
                    .eq("deleted", false));
            if (updated > 0) {
                count++;
                if (bind.getDeviceId() != null) {
                    deviceIds.add(bind.getDeviceId());
                }
            }
        }

        // 只有设备已不存在其它有效房间绑定时，才把 h_device.bind_status 恢复为未绑定。
        for (Long deviceId : deviceIds) {
            if (roomDeviceBindMapper.selectActiveByDeviceId(deviceId) == null) {
                deviceMapper.updateBindStatus(deviceId, 0, operator);
            }
        }
        return count;
    }

    private boolean hasBeancommRoomMapping(RoomDO room) {
        return room != null && (StrUtil.isNotBlank(room.getBeancommRoomUuid())
                || StrUtil.isNotBlank(room.getBeancommRoomNo())
                || StrUtil.isNotBlank(room.getBeancommFloorNo())
                || Objects.equals(room.getBeancommMatchStatus(), 1));
    }

    private StoreDO checkStore(Long storeId) {
        if (storeId == null) {
            throw ServiceExceptionUtil.exception0(1_002_091_001, "门店ID不能为空");
        }
        StoreDO store = storeMapper.selectByIdAndDeletedFalse(storeId);
        if (store == null) {
            throw ServiceExceptionUtil.exception0(1_002_091_002, "门店不存在或已删除");
        }
        return store;
    }

    private StoreDO checkStoreWithHotel(Long storeId) {
        StoreDO store = checkStore(storeId);
        //先注释掉、不要让其出现错误
//        if (store.getBeancommHotelId() == null) {
//            throw ServiceExceptionUtil.exception0(1_002_091_003, "当前门店未绑定翼数酒店，请先绑定 beancomm_hotel_id");
//        }
        return store;
    }

    private List<RoomDO> selectLocalRooms(Long storeId) {
        return roomMapper.selectList(new LambdaQueryWrapper<RoomDO>()
                .eq(RoomDO::getStoreId, storeId)
                .eq(RoomDO::getDeleted, false)
                .orderByAsc(RoomDO::getBuildId)
                .orderByAsc(RoomDO::getFloorId)
                .orderByAsc(RoomDO::getNum)
                .orderByAsc(RoomDO::getId));
    }

    private List<JsonNode> listRemoteRooms(Long hotelId, Integer page, Integer limit) {
        int currentPage = page == null || page <= 0 ? 1 : page;
        int pageSize = limit == null || limit <= 0 ? 100 : Math.min(limit, 200);
        List<JsonNode> result = new ArrayList<>();
        Set<String> fingerprints = new HashSet<>();

        // 对方接口存在分页，不能只取第一页。持续翻页直到空页、重复页或达到安全上限。
        for (int loop = 0; loop < 100; loop++, currentPage++) {
            Map<String, Object> req = new LinkedHashMap<>();
            req.put("hotel_id", hotelId);
            req.put("page", currentPage);
            req.put("limit", pageSize);
            BeancommOpenResponse<JsonNode> resp = beancommOpenClient.post("/room/list", req, JsonNode.class);
            List<JsonNode> rows = extractArray(resp.getData());
            if (CollUtil.isEmpty(rows)) {
                break;
            }

            int added = 0;
            for (JsonNode row : rows) {
                String fingerprint = firstNotBlank(
                        normalizeRoomUuid(textValue(row, "room_uuid", "roomUuid", "uuid", "id")),
                        buildFloorRoomKey(
                                firstNotBlank(textValue(row, "floor", "floor_no", "floorNo"), textValue(row, "floor_name", "floorName")),
                                textValue(row, "room_no", "roomNo", "room_number", "roomNumber", "name", "room_name")),
                        row.toString());
                if (fingerprints.add(fingerprint)) {
                    result.add(row);
                    added++;
                }
            }
            if (added == 0) {
                log.warn("[BeancommSyncService][listRemoteRooms][检测到重复分页，停止继续请求][hotelId={}, page={}]", hotelId, currentPage);
                break;
            }
        }
        return result;
    }

    private JsonNode getRemoteRoomInfo(Long hotelId, RoomDO room) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("hotel_id", hotelId);
        req.put("room_uuid", room.getBeancommRoomUuid());
        req.put("room_no", firstNotBlank(room.getBeancommRoomNo(), room.getNickNum(), room.getNum(), room.getName()));
        BeancommOpenResponse<JsonNode> resp = beancommOpenClient.post("/room/info", req, JsonNode.class);
        return resp.getData();
    }

    private List<JsonNode> getRemoteRoomStatus(Long hotelId, RoomDO room) {
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("hotel_id", hotelId);
        req.put("room_uuid", room.getBeancommRoomUuid());
        req.put("room_no", firstNotBlank(room.getBeancommRoomNo(), room.getNickNum(), room.getNum(), room.getName()));
        BeancommOpenResponse<JsonNode> resp = beancommOpenClient.post("/room/status", req, JsonNode.class);
        return extractArray(resp.getData());
    }

    private RemoteRoomInfo parseRemoteRoom(JsonNode remoteRoom) {
        RemoteRoomInfo remote = new RemoteRoomInfo();
        remote.setRoomUuid(textValue(remoteRoom, "room_uuid", "roomUuid", "uuid", "id"));
        remote.setRoomNo(textValue(remoteRoom, "room_no", "roomNo", "room_number", "roomNumber", "name", "room_name"));
        remote.setRoomName(textValue(remoteRoom, "room_name", "roomName", "name"));
        String floorNo = firstNotBlank(textValue(remoteRoom, "floor", "floor_no", "floorNo", "floor_number", "floorNumber"),
                textValue(remoteRoom, "floor_name", "floorName"));
        String floorName = firstNotBlank(textValue(remoteRoom, "floor_name", "floorName"), floorNo);
        remote.setFloorNo(floorNo);
        remote.setFloorName(floorName);
        return remote;
    }

    private RemoteDeviceInfo parseRemoteDevice(JsonNode deviceNode) {
        RemoteDeviceInfo remote = new RemoteDeviceInfo();
        remote.setName(firstNotBlank(textValue(deviceNode, "device_name", "deviceName"),
                textValue(deviceNode, "nick_name", "nickName", "name")));
        remote.setNickName(textValue(deviceNode, "nick_name", "nickName"));
        remote.setType(textValue(deviceNode, "type", "device_type", "deviceType"));
        // 注意：翼数接口控制时可能按 MAC 字符串精确匹配，必须保存翼数原始格式（统一小写）。
        // 我方 h_device / h_room_device_bind.device_mac 仍使用大写本地格式。
        remote.setMac(normalizeBeancommMac(textValue(deviceNode, "mac", "device_mac", "deviceMac", "addr")));
        remote.setDlocId(intValue(deviceNode, "dloc_id", "dlocId", "location_id", "locationId"));
        remote.setNaddr(intValue(deviceNode, "naddr", "nAddr", "short_addr", "shortAddr"));
        remote.setSwitchNum(intValue(deviceNode, "switch_num", "switchNum", "subtype"));
        remote.setOnline(textValue(deviceNode, "online", "online_status", "onlineStatus", "status"));
        remote.setRawJson(deviceNode.toString());
        return remote;
    }

    private Map<Long, FloorInfo> buildFloorInfoMap(Long storeId) {
        List<FloorDO> floors = floorMapper.selectList(new LambdaQueryWrapper<FloorDO>()
                .eq(FloorDO::getStoreId, storeId)
                .orderByAsc(FloorDO::getBuildId)
                .orderByAsc(FloorDO::getFloorNumber)
                .orderByAsc(FloorDO::getId));
        Map<Long, FloorInfo> map = new HashMap<>();
        for (FloorDO floor : floors) {
            FloorInfo info = new FloorInfo();
            info.setId(floor.getId());
            info.setBuildId(floor.getBuildId());
            info.setFloorNumber(floor.getFloorNumber());
            info.setName(floor.getName());
            info.setFloorNo(floor.getFloorNumber() == null ? normalizeFloorNo(floor.getName()) : String.valueOf(floor.getFloorNumber()));
            info.setDisplayName(firstNotBlank(floor.getName(), info.getFloorNo()));
            map.put(floor.getId(), info);
        }
        return map;
    }

    private Map<Long, BuildInfo> buildBuildInfoMap(Long storeId) {
        List<BuildDO> builds = buildMapper.selectList(new LambdaQueryWrapper<BuildDO>()
                .eq(BuildDO::getStoreId, storeId)
                .orderByAsc(BuildDO::getCode)
                .orderByAsc(BuildDO::getId));
        Map<Long, BuildInfo> map = new HashMap<>();
        for (BuildDO build : builds) {
            BuildInfo info = new BuildInfo();
            info.setId(build.getId());
            info.setName(build.getName());
            info.setCode(build.getCode());
            info.setDisplayName(firstNotBlank(build.getName(), build.getCode(), String.valueOf(build.getId())));
            map.put(build.getId(), info);
        }
        return map;
    }

    private Map<String, List<RoomDO>> buildLocalFloorRoomMap(List<RoomDO> localRooms, Map<Long, FloorInfo> floorMap) {
        Map<String, List<RoomDO>> map = new HashMap<>();
        for (RoomDO room : localRooms) {
            FloorInfo floor = floorMap.get(room.getFloorId());
            if (floor == null) {
                continue;
            }
            addLocalFloorRoomKey(map, room, floor.getFloorNo(), room.getNickNum());
            addLocalFloorRoomKey(map, room, floor.getFloorNo(), room.getNum());
            addLocalFloorRoomKey(map, room, floor.getFloorNo(), room.getName());
            addLocalFloorRoomKey(map, room, floor.getName(), room.getNickNum());
            addLocalFloorRoomKey(map, room, floor.getName(), room.getNum());
            addLocalFloorRoomKey(map, room, floor.getName(), room.getName());
        }
        return map;
    }

    private Map<String, List<RoomDO>> buildLocalRoomNoMap(List<RoomDO> localRooms) {
        Map<String, List<RoomDO>> map = new HashMap<>();
        for (RoomDO room : localRooms) {
            addLocalRoomKey(map, room, room.getNickNum());
            addLocalRoomKey(map, room, room.getNum());
            addLocalRoomKey(map, room, room.getName());
        }
        return map;
    }

    private void addLocalFloorRoomKey(Map<String, List<RoomDO>> map, RoomDO room, String floorNo, String roomNo) {
        String key = buildFloorRoomKey(floorNo, roomNo);
        if (StrUtil.isBlank(key)) {
            return;
        }
        addToIndex(map, key, room);
    }

    private void addLocalRoomKey(Map<String, List<RoomDO>> map, RoomDO room, String roomNo) {
        String key = normalizeRoomNo(roomNo);
        if (StrUtil.isBlank(key)) {
            return;
        }
        addToIndex(map, key, room);
    }

    private void addToIndex(Map<String, List<RoomDO>> map, String key, RoomDO room) {
        List<RoomDO> list = map.get(key);
        if (list == null) {
            list = new ArrayList<>();
            map.put(key, list);
        }
        for (RoomDO item : list) {
            if (Objects.equals(item.getId(), room.getId())) {
                return;
            }
        }
        list.add(room);
    }

    private Map<String, List<RoomDO>> buildExistingRoomUuidMap(List<RoomDO> localRooms) {
        Map<String, List<RoomDO>> map = new HashMap<>();
        for (RoomDO room : localRooms) {
            String key = normalizeRoomUuid(room.getBeancommRoomUuid());
            if (StrUtil.isNotBlank(key)) {
                addToIndex(map, key, room);
            }
        }
        return map;
    }

    private RoomMatchResult matchLocalRoom(Map<String, List<RoomDO>> existingUuidMap,
                                           Map<String, List<RoomDO>> floorRoomMap,
                                           Map<String, List<RoomDO>> roomNoMap,
                                           RemoteRoomInfo remote) {
        RoomMatchResult result = new RoomMatchResult();

        // 人工绑定或上一次同步形成的 UUID 是最可靠的关系。翼数修改楼层/房号后，仍可沿用 UUID 找到原房间并更新最新信息。
        String roomUuidKey = normalizeRoomUuid(remote.getRoomUuid());
        if (StrUtil.isNotBlank(roomUuidKey)) {
            List<RoomDO> uuidMatched = existingUuidMap.get(roomUuidKey);
            if (CollUtil.isNotEmpty(uuidMatched) && uuidMatched.size() == 1) {
                result.setStatus("MATCHED");
                result.setMessage("按已绑定的翼数房间UUID匹配成功");
                result.setMatchedRoom(uuidMatched.get(0));
                return result;
            }
            if (CollUtil.isNotEmpty(uuidMatched) && uuidMatched.size() > 1) {
                result.setStatus("DUPLICATE");
                result.setMessage("多个耐客斯房间保存了相同的翼数房间UUID，请先修复重复绑定");
                result.setMatchedRooms(uuidMatched);
                return result;
            }
        }

        String floorRoomKey = buildFloorRoomKey(remote.getFloorNo(), remote.getRoomNo());
        if (StrUtil.isNotBlank(floorRoomKey)) {
            List<RoomDO> floorRoomMatched = floorRoomMap.get(floorRoomKey);
            if (CollUtil.isNotEmpty(floorRoomMatched) && floorRoomMatched.size() == 1) {
                result.setStatus("MATCHED");
                result.setMessage("按楼层 + 房号自动匹配成功");
                result.setMatchedRoom(floorRoomMatched.get(0));
                return result;
            }
            if (CollUtil.isNotEmpty(floorRoomMatched) && floorRoomMatched.size() > 1) {
                result.setStatus("FLOOR_ROOM_DUPLICATE");
                result.setMessage("我方存在多个相同楼层 + 房号。由于翼数没有楼栋，不能自动判断，请人工绑定");
                result.setMatchedRooms(floorRoomMatched);
                return result;
            }
        }

        String roomKey = normalizeRoomNo(remote.getRoomNo());
        if (StrUtil.isNotBlank(roomKey)) {
            List<RoomDO> roomMatched = roomNoMap.get(roomKey);
            if (CollUtil.isNotEmpty(roomMatched) && roomMatched.size() == 1) {
                result.setStatus("MATCHED");
                result.setMessage("翼数楼层未匹配成功，已按唯一房号兜底匹配成功");
                result.setMatchedRoom(roomMatched.get(0));
                return result;
            }
            if (CollUtil.isNotEmpty(roomMatched) && roomMatched.size() > 1) {
                result.setStatus("DUPLICATE");
                result.setMessage("我方存在多个相同房号。翼数没有楼栋，不能自动判断，请人工绑定");
                result.setMatchedRooms(roomMatched);
                return result;
            }
        }

        result.setStatus("LOCAL_NOT_FOUND");
        result.setMessage("我方门店下未找到相同楼层 + 房号，请人工绑定；翼数楼层="
                + StrUtil.blankToDefault(remote.getFloorNo(), "空") + "，翼数房号=" + StrUtil.blankToDefault(remote.getRoomNo(), "空"));
        return result;
    }

    /**
     * 将本次全量快照中已经不存在的旧房间映射清空，并同步移除该房间旧的翼数设备绑定。
     */
    private int clearStaleLocalRoomMappings(Long storeId,
                                            List<RoomDO> localRooms,
                                            Set<Long> matchedLocalRoomIds,
                                            boolean previewOnly,
                                            LocalDateTime syncTime) {
        int clearedCount = 0;
        for (RoomDO localRoom : localRooms) {
            if (matchedLocalRoomIds.contains(localRoom.getId())) {
                continue;
            }
            boolean hadMapping = hasBeancommRoomMapping(localRoom);
            if (hadMapping) {
                clearedCount++;
            }
            if (previewOnly) {
                continue;
            }
            if (hadMapping) {
                deactivateBeancommDeviceBinds(storeId, localRoom.getId(), "本次翼数房间全量同步未返回原房间，旧设备绑定已移除");
            }
            roomMapper.update(null, new UpdateWrapper<RoomDO>()
                    .set("beancomm_room_uuid", null)
                    .set("beancomm_room_no", null)
                    .set("beancomm_room_name", null)
                    .set("beancomm_floor_no", null)
                    .set("beancomm_floor_name", null)
                    .set("beancomm_match_status", 2)
                    .set("beancomm_match_msg", hadMapping
                            ? "本次翼数房间列表未返回原映射，旧映射已清理"
                            : "本次翼数房间列表未匹配到该耐客斯房间")
                    .set("beancomm_sync_time", syncTime)
                    .eq("id", localRoom.getId())
                    .eq("store_id", storeId));
        }
        return clearedCount;
    }

    private List<RemoteDeviceInfo> parseRemoteDeviceInfos(List<JsonNode> remoteDevices,
                                                            Map<String, JsonNode> statusMap) {
        List<RemoteDeviceInfo> result = new ArrayList<>();
        if (CollUtil.isEmpty(remoteDevices)) {
            return result;
        }
        for (JsonNode deviceNode : remoteDevices) {
            RemoteDeviceInfo remoteDevice = parseRemoteDevice(deviceNode);
            mergeStatus(remoteDevice, statusMap);
            String bindRole = resolveBindRole(remoteDevice.getType(), remoteDevice.getName());
            remoteDevice.setBindRole(bindRole);
            remoteDevice.setLocalDeviceType(resolveLocalDeviceType(bindRole));
            result.add(remoteDevice);
        }
        return result;
    }

    /**
     * 清理 RCU 房间同步后已经不存在的旧设备。
     *
     * <p>典型场景：原来 805 房同步过网关 A，后来 RCU 平台更换为网关 B。
     * 旧逻辑会把 B 新增为第二个网关，A 继续显示且可能仍保留旧在线状态，点击控制时就会返回“找不到设备”。
     * 现在以 /room/info 返回的最新 MAC 集合作为准，不在最新集合里的 RCU 同步绑定直接软删除，
     * 后续新设备会占用原来的角色序号。</p>
     */
    private int cleanupStaleRoomDevices(Long storeId,
                                        RoomDO room,
                                        List<RemoteDeviceInfo> remoteDeviceInfos,
                                        boolean previewOnly) {
        if (storeId == null || room == null) {
            return 0;
        }
        Set<String> remoteMacSet = new HashSet<>();
        for (RemoteDeviceInfo remoteDevice : remoteDeviceInfos == null ? Collections.<RemoteDeviceInfo>emptyList() : remoteDeviceInfos) {
            String mac = normalizeBeancommMac(remoteDevice.getMac());
            if (StrUtil.isNotBlank(mac)) {
                remoteMacSet.add(mac);
            }
        }
        List<RoomDeviceBindDO> existingList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, room.getId())
                .eq(RoomDeviceBindDO::getDeleted, false)
                .isNotNull(RoomDeviceBindDO::getBeancommMac)
                .ne(RoomDeviceBindDO::getBeancommMac, ""));
        if (CollUtil.isEmpty(existingList)) {
            return 0;
        }

        String operator = getOperatorName();
        LocalDateTime now = LocalDateTime.now();
        int staleCount = 0;
        for (RoomDeviceBindDO bind : existingList) {
            String currentBeancommMac = normalizeBeancommMac(firstNotBlank(bind.getBeancommMac(), bind.getDeviceMac(), bind.getActiveDeviceMac()));
            if (StrUtil.isBlank(currentBeancommMac) || remoteMacSet.contains(currentBeancommMac)) {
                continue;
            }
            staleCount++;
            log.warn("[BeancommSyncService][cleanupStaleRoomDevices][发现旧RCU设备][storeId={}, roomId={}, bindId={}, role={}, positionNo={}, oldMac={}, remoteMacSet={}, previewOnly={}]",
                    storeId, room.getId(), bind.getId(), bind.getBindRole(), bind.getPositionNo(), currentBeancommMac, remoteMacSet, previewOnly);
            if (previewOnly) {
                continue;
            }
            roomDeviceBindMapper.update(null, new UpdateWrapper<RoomDeviceBindDO>()
                    .set("deleted", true)
                    .set("beancomm_sync_status", 2)
                    .set("beancomm_sync_msg", "本次RCU同步未返回该设备，已自动替换/移除旧绑定")
                    .set("beancomm_online_status", "offline")
                    .set("updater", operator)
                    .set("update_time", now)
                    .eq("id", bind.getId())
                    .eq("deleted", false));
            if (bind.getDeviceId() != null && roomDeviceBindMapper.selectActiveByDeviceId(bind.getDeviceId()) == null) {
                deviceMapper.updateBindStatus(bind.getDeviceId(), 0, operator);
            }
        }
        return staleCount;
    }

    private List<JsonNode> filterSupportedDevices(List<JsonNode> devices) {
        List<JsonNode> result = new ArrayList<>();
        for (JsonNode device : devices) {
            String type = textValue(device, "type", "device_type", "deviceType");
            String name = firstNotBlank(textValue(device, "device_name", "deviceName"),
                    textValue(device, "nick_name", "nickName", "name"));
            String mac = normalizeBeancommMac(textValue(device, "mac", "device_mac", "deviceMac", "addr"));

            // 按用户要求：没有有效 MAC 的设备不能控制，也不要展示/同步。
            if (StrUtil.isBlank(mac)) {
                log.warn("[BeancommSyncService][filterSupportedDevices][跳过无MAC设备][type={}, name={}, rawJson={}]", type, name, device);
                continue;
            }
            if (StrUtil.isBlank(type)) {
                log.warn("[BeancommSyncService][filterSupportedDevices][跳过无类型设备][mac={}, name={}, rawJson={}]", mac, name, device);
                continue;
            }
            result.add(device);
        }
        return result;
    }

    private Map<String, JsonNode> loadRoomStatusMapQuietly(Long hotelId, RoomDO room) {
        try {
            List<JsonNode> statuses = getRemoteRoomStatus(hotelId, room);
            Map<String, JsonNode> map = new HashMap<>();
            for (JsonNode status : statuses) {
                String mac = normalizeBeancommMac(textValue(status, "mac", "device_mac", "deviceMac"));
                String type = textValue(status, "type", "device_type", "deviceType");
                Integer dlocId = intValue(status, "dloc_id", "dlocId");
                if (StrUtil.isNotBlank(mac)) {
                    map.put("MAC#" + mac, status);
                }
                if (StrUtil.isNotBlank(type) && dlocId != null) {
                    map.put("TYPE_DLOC#" + type.toLowerCase() + "#" + dlocId, status);
                }
            }
            return map;
        } catch (Exception e) {
            log.warn("[loadRoomStatusMapQuietly][查询翼数房间设备状态失败 roomId={}]", room.getId(), e);
            return Collections.emptyMap();
        }
    }

    private void mergeStatus(RemoteDeviceInfo remoteDevice, Map<String, JsonNode> statusMap) {
        if (remoteDevice == null || statusMap == null || statusMap.isEmpty()) {
            return;
        }
        JsonNode status = null;
        // 同一物理 MAC 可能对应多个逻辑设备，先按 type + dloc_id 精确匹配，再按 MAC 兜底。
        if (remoteDevice.getDlocId() != null && StrUtil.isNotBlank(remoteDevice.getType())) {
            status = statusMap.get("TYPE_DLOC#" + remoteDevice.getType().toLowerCase() + "#" + remoteDevice.getDlocId());
        }
        if (status == null && StrUtil.isNotBlank(remoteDevice.getMac())) {
            status = statusMap.get("MAC#" + remoteDevice.getMac());
        }
        if (status == null) {
            return;
        }
        remoteDevice.setOnline(resolveRemoteOnlineText(status));
        remoteDevice.setStatusJson(status.toString());
    }

    private void refreshRoomDeviceStatusQuietly(StoreDO store, RoomDO room) {
        try {
            Map<String, JsonNode> statusMap = loadRoomStatusMapQuietly(store.getBeancommHotelId(), room);
            if (statusMap.isEmpty()) {
                return;
            }
            List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getStoreId, store.getId())
                    .eq(RoomDeviceBindDO::getRoomId, room.getId())
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .isNotNull(RoomDeviceBindDO::getBeancommMac)
                    .ne(RoomDeviceBindDO::getBeancommMac, ""));
            for (RoomDeviceBindDO bind : binds) {
                String mac = normalizeBeancommMac(StrUtil.blankToDefault(bind.getBeancommMac(), bind.getDeviceMac()));
                JsonNode status = null;
                // 同一物理 MAC 可能对应多个逻辑设备，先按 type + dloc_id 精确匹配，再按 MAC 兜底。
                if (bind.getBeancommDlocId() != null && StrUtil.isNotBlank(bind.getBeancommDeviceType())) {
                    status = statusMap.get("TYPE_DLOC#" + bind.getBeancommDeviceType().toLowerCase() + "#" + bind.getBeancommDlocId());
                }
                if (status == null && StrUtil.isNotBlank(mac)) {
                    status = statusMap.get("MAC#" + mac);
                }
                if (status == null) {
                    continue;
                }
                LocalDateTime now = LocalDateTime.now();
                String onlineText = resolveRemoteOnlineText(status);
                roomDeviceBindMapper.update(null, new UpdateWrapper<RoomDeviceBindDO>()
                        .set(StrUtil.isNotBlank(onlineText), "beancomm_online_status", onlineText)
                        .set("beancomm_last_status", status.toString())
                        .set("beancomm_sync_time", now)
                        .set("update_time", now)
                        .eq("id", bind.getId()));

                // 房间详情主动刷新时，不只更新 h_room_device_bind，还必须同步 h_device.online_status。
                // 否则设备管理列表、自有 IoT 房间设备页、首页统计仍会读到旧状态。
                Integer localOnlineStatus = parseOnlineStatus(onlineText);
                DeviceDO device = null;
                if (bind.getDeviceId() != null) {
                    device = deviceMapper.selectById(bind.getDeviceId());
                }
                if (device == null && StrUtil.isNotBlank(bind.getDeviceMac())) {
                    device = deviceMapper.selectByDeviceMac(bind.getDeviceMac());
                }
                if (device == null && StrUtil.isNotBlank(bind.getBeancommMac())) {
                    device = deviceMapper.selectByDeviceMac(bind.getBeancommMac());
                }
                if (device != null) {
                    boolean isDoorLock = DeviceTypeEnum.isDoorLock(device.getDeviceType())
                            || RoomDeviceBindRoleEnum.isMasterLock(bind.getBindRole());
                    deviceMapper.update(null, new UpdateWrapper<DeviceDO>()
                            .set(localOnlineStatus != null, "online_status", localOnlineStatus)
                            .set(!isDoorLock, "last_broadcast", status.toString())
                            .set(!isDoorLock, "last_broadcast_time", now)
                            .set("update_time", now)
                            .eq("id", device.getId())
                            .eq("deleted", false));
                }
            }
        } catch (Exception e) {
            log.warn("[refreshRoomDeviceStatusQuietly][刷新翼数设备状态失败 storeId={} roomId={}]", store.getId(), room.getId(), e);
        }
    }

    private BeancommDeviceSyncItemRespVO buildBaseDeviceItem(RoomDO room, Map<Long, BuildInfo> buildMap, Map<Long, FloorInfo> floorMap, RemoteDeviceInfo remoteDevice) {
        BeancommDeviceSyncItemRespVO item = new BeancommDeviceSyncItemRespVO();
        item.setRoomId(room.getId());
        item.setLocalRoomNo(firstNotBlank(room.getNickNum(), room.getNum(), room.getName()));
        BuildInfo buildInfo = buildMap.get(room.getBuildId());
        FloorInfo floorInfo = floorMap.get(room.getFloorId());
        item.setBuildId(room.getBuildId());
        item.setLocalBuildName(buildInfo == null ? null : buildInfo.getDisplayName());
        item.setFloorId(room.getFloorId());
        item.setLocalFloorName(floorInfo == null ? null : floorInfo.getDisplayName());
        item.setBeancommBuildName("--");
        item.setBeancommFloorNo(room.getBeancommFloorNo());
        item.setBeancommFloorName(room.getBeancommFloorName());
        item.setBeancommRoomNo(room.getBeancommRoomNo());
        item.setBeancommRoomName(room.getBeancommRoomName());
        item.setBeancommRoomUuid(room.getBeancommRoomUuid());
        if (remoteDevice != null) {
            item.setBeancommDeviceType(remoteDevice.getType());
            item.setBeancommDeviceName(remoteDevice.getName());
            item.setBeancommMac(remoteDevice.getMac());
            item.setBeancommDlocId(remoteDevice.getDlocId());
            item.setBeancommNaddr(remoteDevice.getNaddr());
            item.setBeancommSwitchNum(remoteDevice.getSwitchNum());
            item.setBeancommOnlineStatus(remoteDevice.getOnline());
            item.setRawJson(remoteDevice.getRawJson());
        }
        return item;
    }

    private RoomDeviceBindDO upsertRoomDeviceBind(Long storeId,
                                                  RoomDO room,
                                                  RoomDeviceBindDO exists,
                                                  String bindRole,
                                                  Integer positionNo,
                                                  Integer deviceType,
                                                  RemoteDeviceInfo remoteDevice) {
        String operator = getOperatorName();
        LocalDateTime now = LocalDateTime.now();

        // localMac：我方本地设备管理表/绑定表用，大写，方便和现有门锁 MAC 规则保持一致。
        // beancommMac：翼数开放平台用，小写，控制接口必须优先使用它，避免对方按大小写精确匹配导致 34001 未找到设备。
        String localMac = normalizeLocalMac(remoteDevice.getMac());
        String beancommMac = normalizeBeancommMac(remoteDevice.getMac());
        String productName = resolveLocalProductName(remoteDevice, bindRole);
        String statusJson = firstNotBlank(remoteDevice.getStatusJson(), remoteDevice.getRawJson());

        if (StrUtil.isBlank(beancommMac)) {
            log.warn("[BeancommSyncService][upsertRoomDeviceBind][跳过无MAC设备][storeId={}, roomId={}, bindRole={}, deviceType={}, deviceName={}]",
                    storeId, room == null ? null : room.getId(), bindRole, remoteDevice.getType(), remoteDevice.getName());
            return null;
        }

        // h_room_device_bind.device_id 是 NOT NULL，翼数同步前必须先保证 h_device 有一条设备管理记录。
        Long deviceId = getOrCreateBeancommLocalDevice(localMac, deviceType, productName, bindRole, remoteDevice, operator, now);

        if (exists == null) {
            RoomDeviceBindDO bind = new RoomDeviceBindDO();
            bind.setStoreId(storeId);
            bind.setRoomId(room.getId());
            bind.setBuildId(room.getBuildId());
            bind.setFloorId(room.getFloorId());
            bind.setDeviceId(deviceId);
            bind.setDeviceMac(localMac);
            bind.setDeviceSn(localMac);
            bind.setDeviceType(deviceType);
            bind.setProductName(productName);
            bind.setBindRole(bindRole);
            bind.setBindSource(2);
            bind.setPositionNo(positionNo);
            bind.setPrimaryFlag(BIND_ROLE_GATEWAY.equals(bindRole) ? 1 : 0);
            bind.setBindTime(now);
            bind.setOperatorId(SecurityFrameworkUtils.getLoginUserId());
            bind.setOperatorName(operator);
            bind.setOperatorPhone(null);
            bind.setRemark("翼数同步自动绑定" + productName);
            // active_xxx 是数据库生成列，禁止 Java 手动赋值。
            fillBeancommDeviceFields(bind, remoteDevice, statusJson);
            bind.setCreator(operator);
            bind.setUpdater(operator);
            bind.setCreateTime(now);
            bind.setUpdateTime(now);
            bind.setDeleted(false);
            roomDeviceBindMapper.insert(bind);
            log.info("[BeancommSyncService][upsertRoomDeviceBind][新增绑定成功][storeId={}, roomId={}, bindId={}, deviceId={}, localMac={}, beancommMac={}, bindRole={}, positionNo={}]",
                    storeId, room.getId(), bind.getId(), deviceId, localMac, beancommMac, bindRole, positionNo);
            return bind;
        }

        roomDeviceBindMapper.update(null, new UpdateWrapper<RoomDeviceBindDO>()
                .set("build_id", room.getBuildId())
                .set("floor_id", room.getFloorId())
                .set("device_id", deviceId)
                .set("device_mac", localMac)
                .set("device_sn", localMac)
                .set("device_type", deviceType)
                .set("product_name", productName)
                .set("bind_role", bindRole)
                .set("bind_source", 2)
                .set("position_no", positionNo)
                .set("primary_flag", BIND_ROLE_GATEWAY.equals(bindRole) ? 1 : 0)
                .set("beancomm_mac", beancommMac)
                .set("beancomm_dloc_id", remoteDevice.getDlocId())
                .set("beancomm_device_type", remoteDevice.getType())
                .set("beancomm_device_name", remoteDevice.getName())
                .set("beancomm_naddr", remoteDevice.getNaddr())
                .set("beancomm_switch_num", remoteDevice.getSwitchNum())
                .set("beancomm_online_status", remoteDevice.getOnline())
                .set("beancomm_last_status", statusJson)
                .set("beancomm_raw_json", remoteDevice.getRawJson())
                .set("beancomm_sync_status", 1)
                .set("beancomm_sync_msg", "同步" + productName + "成功")
                .set("beancomm_sync_time", now)
                .set("updater", operator)
                .set("update_time", now)
                .eq("id", exists.getId()));

        exists.setDeviceId(deviceId);
        exists.setDeviceMac(localMac);
        exists.setDeviceSn(localMac);
        exists.setDeviceType(deviceType);
        exists.setProductName(productName);
        exists.setBindRole(bindRole);
        exists.setBindSource(2);
        exists.setPositionNo(positionNo);
        exists.setPrimaryFlag(BIND_ROLE_GATEWAY.equals(bindRole) ? 1 : 0);
        exists.setBeancommMac(beancommMac);
        exists.setBeancommDlocId(remoteDevice.getDlocId());
        exists.setBeancommDeviceType(remoteDevice.getType());
        exists.setBeancommDeviceName(remoteDevice.getName());
        exists.setBeancommOnlineStatus(remoteDevice.getOnline());
        log.info("[BeancommSyncService][upsertRoomDeviceBind][更新绑定成功][storeId={}, roomId={}, bindId={}, deviceId={}, localMac={}, beancommMac={}, bindRole={}, positionNo={}]",
                storeId, room.getId(), exists.getId(), deviceId, localMac, beancommMac, bindRole, positionNo);
        return exists;
    }

    /**
     * 查找或创建翼数设备对应的我方 h_device 记录。
     *
     * 背景：h_room_device_bind.device_id 是 NOT NULL，不能只写 device_mac。
     * 处理：同 MAC 已存在则复用；不存在则自动创建 h_device，再把 device_id 写入绑定表。
     */
    private Long getOrCreateBeancommLocalDevice(String mac,
                                                Integer deviceType,
                                                String productName,
                                                String bindRole,
                                                RemoteDeviceInfo remoteDevice,
                                                String operator,
                                                LocalDateTime now) {
        String normalizedMac = normalizeMac(mac);
        if (StrUtil.isBlank(normalizedMac)) {
            throw ServiceExceptionUtil.exception0(1_002_091_501, "翼数设备 MAC 为空，不能创建我方设备管理数据");
        }

        DeviceDO exists = deviceMapper.selectByDeviceMac(normalizedMac);
        boolean isDoorLock = DeviceTypeEnum.isDoorLock(deviceType) || RoomDeviceBindRoleEnum.isMasterLock(bindRole);
        if (exists != null) {
            boolean updateThirdPartySnapshot = !isDoorLock && !DeviceTypeEnum.isDoorLock(exists.getDeviceType());
            Integer onlineStatus = parseOnlineStatus(remoteDevice == null ? null : remoteDevice.getOnline());
            // 被同步绑定成功后，把设备管理表标记为已绑定，并按翼数最新原始类型、原始名称修正本地数据。
            // 再次执行设备全量同步时，会自动修复历史将 plug_card 错误映射为网关角色的数据。
            deviceMapper.update(null, new UpdateWrapper<DeviceDO>()
                    .set("device_type", deviceType == null ? 99 : deviceType)
                    .set("device_name", productName)
                    .set("product_name", productName)
                    .set("hardware_config", remoteDevice == null ? null : remoteDevice.getRawJson())
                    .set("function_desc", "翼数同步自动更新，绑定角色：" + resolveBindRoleName(bindRole))
                    .set(updateThirdPartySnapshot, "last_broadcast", remoteDevice == null ? null : remoteDevice.getRawJson())
                    .set(updateThirdPartySnapshot, "last_broadcast_time", now)
                    .set("bind_status", 1)
                    .set(onlineStatus != null, "online_status", onlineStatus)
                    .set("updater", operator)
                    .set("update_time", now)
                    .eq("id", exists.getId()));
            log.info("[BeancommSyncService][getOrCreateBeancommLocalDevice][复用并修正设备][deviceId={}, mac={}, oldDeviceType={}, newDeviceType={}, bindRole={}, productName={}]",
                    exists.getId(), normalizedMac, exists.getDeviceType(), deviceType, bindRole, productName);
            return exists.getId();
        }

        DeviceDO device = new DeviceDO();
        device.setDeviceMac(normalizedMac);
        device.setDeviceSn(normalizedMac);
        device.setDeviceName(productName);
        device.setProductName(productName);
        device.setDeviceType(deviceType == null ? 99 : deviceType);
        // 4 在你们现有注释里是“历史迁移”，这里临时用作第三方翼数同步来源，避免新增字典导致编译/运行不兼容。
        device.setDeviceSource(4);
        device.setProtocolVersion(null);
        device.setHardwareVersion(null);
        device.setFirmwareVersion(null);
        device.setHardwareConfig(remoteDevice == null ? null : remoteDevice.getRawJson());
        device.setFunctionDesc("翼数同步自动创建，绑定角色：" + resolveBindRoleName(bindRole));
        device.setActivationStatus(2);
        device.setLockStatus(null);
        device.setPower(null);
        device.setReadCardRegion(null);
        if (!isDoorLock) {
            device.setLastBroadcast(remoteDevice == null ? null : remoteDevice.getRawJson());
            device.setLastBroadcastTime(now);
        }
        device.setLatestLockTestRecordId(null);
        device.setLatestFactoryTestRecordId(null);
        device.setTestStatus(1);
        device.setBindStatus(1);
        Integer onlineStatus = parseOnlineStatus(remoteDevice == null ? null : remoteDevice.getOnline());
        device.setOnlineStatus(onlineStatus == null ? 0 : onlineStatus);
        device.setStatus(1);
        device.setTesterPhone(null);
        device.setInstallerPhone(null);
        device.setRemark("翼数同步自动创建设备管理数据");
        device.setCreator(operator);
        device.setUpdater(operator);
        device.setCreateTime(now);
        device.setUpdateTime(now);
        device.setDeleted(false);
        deviceMapper.insert(device);

        log.info("[BeancommSyncService][getOrCreateBeancommLocalDevice][创建设备][deviceId={}, mac={}, deviceType={}, bindRole={}, productName={}]",
                device.getId(), normalizedMac, device.getDeviceType(), bindRole, productName);
        return device.getId();
    }

    private Integer parseOnlineStatus(String online) {
        if (StrUtil.isBlank(online)) {
            return null;
        }
        String text = online.trim();
        if ("1".equals(text) || "true".equalsIgnoreCase(text) || "online".equalsIgnoreCase(text)
                || "on".equalsIgnoreCase(text) || "connected".equalsIgnoreCase(text)
                || "在线".equals(text) || "上线".equals(text)) {
            return 1;
        }
        if ("0".equals(text) || "false".equalsIgnoreCase(text) || "offline".equalsIgnoreCase(text)
                || "off".equalsIgnoreCase(text) || "disconnected".equalsIgnoreCase(text)
                || "离线".equals(text) || "下线".equals(text)) {
            return 0;
        }
        return null;
    }

    private String resolveRemoteOnlineText(JsonNode status) {
        String online = textValue(status, "online", "online_status", "onlineStatus", "connected");
        if (StrUtil.isNotBlank(online)) {
            return online;
        }
        // 部分翼数状态快照只有 status 对象，没有 online 字段；设备能返回实时状态，按在线兜底。
        JsonNode statusBody = status == null ? null : status.get("status");
        return statusBody != null && !statusBody.isNull() ? "online" : null;
    }

    private void fillBeancommDeviceFields(RoomDeviceBindDO bind, RemoteDeviceInfo remoteDevice, String statusJson) {
        bind.setBeancommMac(normalizeBeancommMac(remoteDevice.getMac()));
        bind.setBeancommDlocId(remoteDevice.getDlocId());
        bind.setBeancommDeviceType(remoteDevice.getType());
        bind.setBeancommDeviceName(remoteDevice.getName());
        bind.setBeancommNaddr(remoteDevice.getNaddr());
        bind.setBeancommSwitchNum(remoteDevice.getSwitchNum());
        bind.setBeancommOnlineStatus(remoteDevice.getOnline());
        bind.setBeancommLastStatus(statusJson);
        bind.setBeancommRawJson(remoteDevice.getRawJson());
        bind.setBeancommSyncStatus(1);
        bind.setBeancommSyncMsg("同步" + resolveLocalProductName(remoteDevice, bind.getBindRole()) + "成功");
        bind.setBeancommSyncTime(LocalDateTime.now());
    }

    private RoomDeviceBindDO selectSameRoomBindByMac(Long storeId, Long roomId, String mac) {
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        String localMac = normalizeLocalMac(mac);
        String beancommMac = normalizeBeancommMac(mac);
        return roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getRoomId, roomId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .and(w -> w.eq(RoomDeviceBindDO::getDeviceMac, localMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, beancommMac)
                        .or().eq(RoomDeviceBindDO::getDeviceMac, beancommMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, localMac))
                .last("LIMIT 1"));
    }

    private Integer nextAvailablePositionNo(Long storeId, Long roomId, String bindRole, Map<String, Integer> roleCounter) {
        Integer start = roleCounter.get(bindRole);
        if (start == null || start <= 0) {
            List<RoomDeviceBindDO> existingList = roomDeviceBindMapper.selectList(new LambdaQueryWrapper<RoomDeviceBindDO>()
                    .eq(RoomDeviceBindDO::getStoreId, storeId)
                    .eq(RoomDeviceBindDO::getRoomId, roomId)
                    .eq(RoomDeviceBindDO::getBindRole, bindRole)
                    .eq(RoomDeviceBindDO::getDeleted, false)
                    .orderByDesc(RoomDeviceBindDO::getPositionNo));
            int max = 0;
            for (RoomDeviceBindDO bind : existingList) {
                if (bind.getPositionNo() != null && bind.getPositionNo() > max) {
                    max = bind.getPositionNo();
                }
            }
            start = max;
        }
        Integer next = start + 1;
        roleCounter.put(bindRole, next);
        return next;
    }

    private RoomDeviceBindDO selectOtherRoomBindByMac(Long storeId, Long currentRoomId, String mac) {
        if (StrUtil.isBlank(mac)) {
            return null;
        }
        String localMac = normalizeLocalMac(mac);
        String beancommMac = normalizeBeancommMac(mac);
        return roomDeviceBindMapper.selectOne(new LambdaQueryWrapper<RoomDeviceBindDO>()
                .eq(RoomDeviceBindDO::getStoreId, storeId)
                .eq(RoomDeviceBindDO::getDeleted, false)
                .ne(RoomDeviceBindDO::getRoomId, currentRoomId)
                .and(w -> w.eq(RoomDeviceBindDO::getDeviceMac, localMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, beancommMac)
                        .or().eq(RoomDeviceBindDO::getDeviceMac, beancommMac)
                        .or().eq(RoomDeviceBindDO::getBeancommMac, localMac))
                .last("LIMIT 1"));
    }

    private String resolveBindRole(String type, String name) {
        if (isGatewayDevice(type, name)) {
            return BIND_ROLE_GATEWAY;
        }
        if (isPlugCardDevice(type, name)) {
            return BIND_ROLE_POWER_SWITCH;
        }
        // 其它翼数设备：零火/单火开关、智能灯、窗帘、温控器、门磁等统一作为 OTHER 绑定。
        // 具体控制能力通过 beancomm_device_type + 通用 control action 判断。
        return RoomDeviceBindRoleEnum.OTHER.getRole();
    }

    private Integer resolveLocalDeviceType(String bindRole) {
        if (BIND_ROLE_GATEWAY.equals(bindRole)) {
            return DEVICE_TYPE_GATEWAY;
        }
        if (BIND_ROLE_POWER_SWITCH.equals(bindRole)) {
            return DEVICE_TYPE_POWER_SWITCH;
        }
        return RoomDeviceBindRoleEnum.OTHER.getDeviceType();
    }

    /**
     * 房间详情远程设备展示名称。
     *
     * 翼数同步时，窗帘、温控器、零火开关、智能灯等都统一落为 OTHER。
     * 页面如果直接展示枚举名就会全部显示“其他”，业务上不直观。
     * 这里对 OTHER 做展示增强：优先使用翼数返回的设备名称，其次使用我方产品名，最后按翼数设备类型兜底。
     */
    private String resolveDeviceDisplayRoleName(RoomDeviceBindDO bind) {
        if (bind == null) {
            return null;
        }

        // 兼容历史错误数据：旧版本把 plug_card 的 bind_role 写成了 GATEWAY。
        // 展示时先尊重翼数原始 type，待下次设备全量同步后数据库也会自动改回 POWER_SWITCH。
        if (BEANCOMM_DEVICE_TYPE_PLUG_CARD.equalsIgnoreCase(StrUtil.trimToEmpty(bind.getBeancommDeviceType()))) {
            return resolveBindRoleName(BIND_ROLE_POWER_SWITCH);
        }

        String roleName = resolveBindRoleName(bind.getBindRole());
        boolean otherRole = RoomDeviceBindRoleEnum.OTHER.getRole().equalsIgnoreCase(StrUtil.trimToEmpty(bind.getBindRole()))
                || "其他".equals(roleName);

        if (!otherRole && StrUtil.isNotBlank(roleName)) {
            return roleName;
        }

        return firstNotBlank(
                bind.getBeancommDeviceName(),
                bind.getProductName(),
                resolveBeancommDeviceTypeName(bind.getBeancommDeviceType()),
                roleName,
                "其他"
        );
    }

    private String resolveBeancommDeviceTypeName(String type) {
        String value = StrUtil.trimToEmpty(type).toLowerCase(Locale.ROOT);
        switch (value) {
            case "gateway":
                return "网关";
            case "plug_card":
                return "插卡取电";
            case "curtain":
                return "窗帘";
            case "temp_controller":
                return "温控器";
            case "infrared_ac":
                return "空调";
            case "zero_fire_switch":
                return "零火开关";
            case "single_fire_switch":
                return "单火开关";
            case "smart_light":
                return "智能灯";
            case "smart_light_c":
                return "智能灯分路";
            case "door_sensor":
                return "门磁";
            case "human_body":
                return "人体感应";
            case "temp_humidity":
                return "温湿度传感器";
            default:
                return StrUtil.isBlank(type) ? null : type;
        }
    }

    private String resolveBindRoleName(String bindRole) {
        RoomDeviceBindRoleEnum roleEnum = RoomDeviceBindRoleEnum.ofRole(bindRole);
        return roleEnum == null ? bindRole : roleEnum.getName();
    }

    private String resolveSyncItemRoleName(RemoteDeviceInfo remoteDevice, String bindRole) {
        return resolveBindRoleName(bindRole);
    }

    private Integer nextPositionNo(Map<String, Integer> counter, String bindRole) {
        Integer current = counter.get(bindRole);
        if (current == null) {
            current = 0;
        }
        current = current + 1;
        counter.put(bindRole, current);
        return current;
    }

    private boolean isGatewayDevice(String type, String name) {
        // 翼数已返回明确 type 时，以 type 为唯一设备身份依据，禁止根据名称把其它类型二次改成网关。
        if (StrUtil.isNotBlank(type)) {
            return BEANCOMM_DEVICE_TYPE_GATEWAY.equalsIgnoreCase(type.trim());
        }
        return StrUtil.containsAnyIgnoreCase(name, "网关", "gateway");
    }

    private boolean isPlugCardDevice(String type, String name) {
        // 翼数已返回明确 type 时，以 plug_card 原始类型识别插卡取电，禁止手工改名或改成网关。
        if (StrUtil.isNotBlank(type)) {
            return BEANCOMM_DEVICE_TYPE_PLUG_CARD.equalsIgnoreCase(type.trim());
        }
        return StrUtil.containsAnyIgnoreCase(name, "插卡", "取电", "取电开关", "plug");
    }

    private String resolveLocalProductName(RemoteDeviceInfo remoteDevice, String bindRole) {
        // 本地 product_name/device_name 优先保存翼数原始设备名称；仅在翼数确实未返回名称时才按原始 type 兜底。
        return firstNotBlank(
                remoteDevice == null ? null : remoteDevice.getName(),
                remoteDevice == null ? null : remoteDevice.getNickName(),
                remoteDevice == null ? null : resolveBeancommDeviceTypeName(remoteDevice.getType()),
                resolveBindRoleName(bindRole)
        );
    }

    private void updateStoreSyncStatus(Long storeId, Integer status, String message) {
        storeMapper.update(null, new UpdateWrapper<StoreDO>()
                .set("beancomm_sync_status", status)
                .set("beancomm_sync_msg", message)
                .set("beancomm_sync_time", LocalDateTime.now())
                .eq("id", storeId));
    }

    private List<JsonNode> extractArray(JsonNode data) {
        List<JsonNode> list = new ArrayList<>();
        if (data == null || data.isNull()) {
            return list;
        }
        if (data.isArray()) {
            data.forEach(list::add);
            return list;
        }
        String[] arrayFields = {"list", "records", "rows", "items", "data"};
        for (String field : arrayFields) {
            JsonNode node = data.get(field);
            if (node != null && node.isArray()) {
                node.forEach(list::add);
                return list;
            }
        }
        return list;
    }

    private List<JsonNode> extractDeviceArray(JsonNode data) {
        List<JsonNode> list = new ArrayList<>();
        if (data == null || data.isNull()) {
            return list;
        }
        String[] arrayFields = {"device_list", "deviceList", "devices", "list", "items"};
        for (String field : arrayFields) {
            JsonNode node = data.get(field);
            if (node != null && node.isArray()) {
                node.forEach(list::add);
                return list;
            }
        }
        if (data.isArray()) {
            data.forEach(list::add);
        }
        return list;
    }

    private String textValue(JsonNode node, String... names) {
        if (node == null || node.isNull()) {
            return null;
        }
        for (String name : names) {
            JsonNode value = node.get(name);
            if (value != null && !value.isNull()) {
                String text = value.asText();
                if (StrUtil.isNotBlank(text) && !"null".equalsIgnoreCase(text)) {
                    return text.trim();
                }
            }
        }
        return null;
    }

    private Long longValue(JsonNode node, String... names) {
        String text = textValue(node, names);
        if (StrUtil.isBlank(text)) {
            return null;
        }
        try {
            return Long.valueOf(text);
        } catch (Exception e) {
            return null;
        }
    }

    private Integer intValue(JsonNode node, String... names) {
        String text = textValue(node, names);
        if (StrUtil.isBlank(text)) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (Exception e) {
            return null;
        }
    }

    private String buildFloorRoomKey(String floorNo, String roomNo) {
        String floorKey = normalizeFloorNo(floorNo);
        String roomKey = normalizeRoomNo(roomNo);
        if (StrUtil.isBlank(floorKey) || StrUtil.isBlank(roomKey)) {
            return null;
        }
        return floorKey + "#" + roomKey;
    }

    private String normalizeRoomUuid(String roomUuid) {
        return StrUtil.isBlank(roomUuid) ? null : roomUuid.trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeRoomNo(String roomNo) {
        if (roomNo == null) {
            return null;
        }
        String text = roomNo.trim();
        text = text.replace("房间", "");
        text = text.replace("房号", "");
        text = text.replace("房", "");
        text = text.replace("号", "");
        text = text.replace("-", "");
        text = text.replace("_", "");
        text = text.replace(" ", "");
        text = text.replace("　", "");
        return text.toUpperCase();
    }

    private String normalizeFloorNo(String floorNo) {
        if (floorNo == null) {
            return null;
        }
        String text = floorNo.trim();
        text = text.replace("楼层", "");
        text = text.replace("楼", "");
        text = text.replace("层", "");
        text = text.replace("第", "");
        text = text.replace("F", "");
        text = text.replace("f", "");
        text = text.replace(" ", "");
        text = text.replace("　", "");
        return text.toUpperCase();
    }

    /**
     * 本地 MAC 标准化：用于 h_device.device_mac / h_room_device_bind.device_mac，本地统一大写。
     */
    private String normalizeLocalMac(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.length() == 0) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }

    /**
     * 翼数 MAC 标准化：用于 beancomm_mac 和请求翼数接口，统一小写。
     *
     * 说明：日志里 room/info 返回 mac=f421...，但控制时传 F421... 会返回 34001 未找到此设备，
     * 所以对外调用必须优先使用小写 beancomm_mac。
     */
    private String normalizeBeancommMac(String mac) {
        if (mac == null) {
            return null;
        }
        String text = mac.trim();
        if (text.length() == 0) {
            return null;
        }
        return text.replace(":", "").replace("-", "").replace(" ", "").toLowerCase();
    }

    /**
     * 兼容旧代码：默认返回本地大写 MAC。
     */
    private String normalizeMac(String mac) {
        return normalizeLocalMac(mac);
    }

    private String firstNotBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private String getOperatorName() {
        return StrUtil.blankToDefault(SecurityFrameworkUtils.getLoginUsername(), "system");
    }

    private String buildLocalRoomLabel(RoomDO room, Map<Long, BuildInfo> buildMap, Map<Long, FloorInfo> floorMap) {
        BuildInfo buildInfo = buildMap.get(room.getBuildId());
        FloorInfo floorInfo = floorMap.get(room.getFloorId());
        String buildText = buildInfo == null ? "未配置楼栋" : buildInfo.getDisplayName();
        String floorText = floorInfo == null ? "未配置楼层" : floorInfo.getDisplayName();
        String roomText = firstNotBlank(room.getNickNum(), room.getNum(), room.getName(), String.valueOf(room.getId()));
        return buildText + " / " + floorText + " / " + roomText;
    }

    private Map<String, Object> parseJsonMapQuietly(String text) {
        if (StrUtil.isBlank(text)) {
            return null;
        }
        try {
            return JsonUtils.parseObject(text, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return null;
        }
    }

    @Data
    private static class HotelBindingChangeResult {
        private Long hotelId;
        private String hotelName;
        private Boolean hotelChanged;
        private Integer clearedRoomCount = 0;
        private Integer clearedDeviceBindCount = 0;
    }

    @Data
    private static class BeancommClearResult {
        private Integer roomCount = 0;
        private Integer deviceBindCount = 0;
    }

    @Data
    private static class RemoteRoomInfo {
        private String roomUuid;
        private String roomNo;
        private String roomName;
        private String floorNo;
        private String floorName;
    }

    @Data
    private static class RoomDeviceSyncContext {
        private RoomDO room;
        private List<RemoteDeviceInfo> remoteDeviceInfos = new ArrayList<>();
        private Integer staleCount = 0;
    }

    @Data
    private static class RemoteDeviceInfo {
        private String name;
        private String nickName;
        private String type;
        private String mac;
        private Integer dlocId;
        private Integer naddr;
        private Integer switchNum;
        private String online;
        private String statusJson;
        private String rawJson;
        private String bindRole;
        private Integer localDeviceType;
    }

    @Data
    private static class FloorInfo {
        private Long id;
        private Long buildId;
        private Integer floorNumber;
        private String floorNo;
        private String name;
        private String displayName;
    }

    @Data
    private static class BuildInfo {
        private Long id;
        private String code;
        private String name;
        private String displayName;
    }

    @Data
    private static class RoomMatchResult {
        private String status;
        private String message;
        private RoomDO matchedRoom;
        private List<RoomDO> matchedRooms;
    }
}
