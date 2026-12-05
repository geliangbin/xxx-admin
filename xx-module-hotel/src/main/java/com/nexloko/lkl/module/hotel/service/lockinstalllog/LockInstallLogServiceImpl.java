package com.nexloko.lkl.module.hotel.service.lockinstalllog;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusJoinRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.room.vo.RoomStatusPageReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLatestRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallLogReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockInstallSummaryRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.device.DeviceDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog.LockInstallLogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.store.StoreDO;
import com.nexloko.lkl.module.hotel.dal.mongo.lockinstalllog.LockInstallLogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.device.DeviceMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.service.store.StoreService;
import com.nexloko.lkl.module.system.api.user.AdminUserApi;
import com.nexloko.lkl.module.system.api.user.dto.AdminUserRespDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Slf4j
public class LockInstallLogServiceImpl implements LockInstallLogService {

    @Resource
    private LockInstallLogMongoRepository lockInstallLogMongoRepository;

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Resource
    private AdminUserApi adminUserApi;

    @Resource
    private StoreService storeService;

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private DeviceMapper deviceMapper;

    /**
     * 各调试页签预期测试项条数，需与小程序端 lockInstallDebugConfig.js 的 TABS 保持一致。
     */
    private static final Map<String, Integer> EXPECTED_TAB_COUNTS;

    static {
        EXPECTED_TAB_COUNTS = new LinkedHashMap<>();
        EXPECTED_TAB_COUNTS.put("physical", 7);
        EXPECTED_TAB_COUNTS.put("connect", 7);
        EXPECTED_TAB_COUNTS.put("verify", 3);
    }

    private static final List<String[]> STAGE_META = Arrays.asList(
            new String[]{"bind", "安装绑定"},
            new String[]{"physical", "物理安装检验"},
            new String[]{"connect", "门锁蓝牙测试"},
            new String[]{"verify", "综合信息验证"}
    );

    @Override
    public void reportLockInstallLog(LockInstallLogReqVO reqVO) {
        String operatorNickname = null;
        String operatorPhone = null;
        Long userId = SecurityFrameworkUtils.getLoginUserId();

        if (userId != null) {
            AdminUserRespDTO user = adminUserApi.getUser(userId);
            if (user != null) {
                operatorNickname = user.getUsername();
                operatorPhone = user.getMobile();
            }
        }

        log.info("【上报门锁安装日志】操作人: {} ({})", operatorNickname, operatorPhone);

        String storeName = null;
        if (reqVO.getStoreId() != null) {
            StoreDO store = storeService.getStore(reqVO.getStoreId());
            if (store != null) {
                storeName = store.getName();
            }
        }
                LocalDateTime batchCreateTime = LocalDateTime.now();

        // 将所有测试项转为 JSON 字符串
        String testItemsJson = cn.hutool.json.JSONUtil.toJsonStr(reqVO.getTestItems());

        LockInstallLogDO logDO = LockInstallLogDO.builder()
                .storeId(reqVO.getStoreId())
                .storeCode(reqVO.getStoreCode())
                .storeName(storeName)
                .deviceMac(reqVO.getDeviceMac())
                .roomNickNum(reqVO.getRoomNickNum())
                .testItemsJson(testItemsJson)
                .operatorNickname(operatorNickname)
                .operatorPhone(operatorPhone)
                .createTime(batchCreateTime)
                .build();

        lockInstallLogMongoRepository.insert(logDO);
        log.info("【上报门锁安装日志】写入成功: roomNickNum={}, testItemsCount={}, operator={}",
                reqVO.getRoomNickNum(), reqVO.getTestItems().size(), operatorNickname);

    }

    @Override
    public LockInstallLatestRespVO getLatestInstallLog(Long storeId, String roomNickNum, String deviceMac) {
        LockInstallLatestRespVO resp = new LockInstallLatestRespVO();
        resp.setHasRecord(false);
        LockInstallLogDO logDO = lockInstallLogMongoRepository.selectLatestByStoreRoomMac(storeId, roomNickNum, deviceMac);
        if (logDO == null) {
            return resp;
        }
        resp.setHasRecord(true);
        resp.setCreateTime(logDO.getCreateTime() == null ? null : logDO.getCreateTime().format(DATE_TIME_FORMATTER));
        resp.setOperatorNickname(logDO.getOperatorNickname());
        List<LockInstallLatestRespVO.TestItem> items = new ArrayList<>();
        if (StrUtil.isNotBlank(logDO.getTestItemsJson())) {
            try {
                JSONArray arr = JSONUtil.parseArray(logDO.getTestItemsJson());
                for (Object o : arr) {
                    JSONObject obj = (JSONObject) o;
                    items.add(new LockInstallLatestRespVO.TestItem(
                            obj.getStr("tabType"),
                            obj.getStr("testItem"),
                            obj.getStr("testResult"),
                            obj.getStr("testTime")));
                }
            } catch (Exception e) {
                log.warn("【安装调试回显】解析 testItemsJson 失败: json={}", logDO.getTestItemsJson(), e);
            }
        }
        resp.setTestItems(items);
        return resp;
    }

    @Override
    public LockInstallSummaryRespVO getInstallSummary(Long storeId, String keyword, Integer pageNo, Integer pageSize) {
        LockInstallSummaryRespVO resp = new LockInstallSummaryRespVO();
        if (storeId == null) {
            resp.setStats(buildEmptyStats());
            resp.setList(Collections.emptyList());
            resp.setTotal(0L);
            return resp;
        }
        if (pageNo == null || pageNo < 1) {
            pageNo = 1;
        }
        if (pageSize == null || pageSize < 1) {
            pageSize = 5;
        }
        String trimmedKeyword = StrUtil.isBlank(keyword) ? null : keyword.trim();

        // 1. 门店下全部有效房间（用于全量统计）
        List<RoomDO> allRooms = roomMapper.selectListByStoreId(storeId);

        // 2. 门店下主门锁绑定关系：roomId -> 绑定记录
        Map<Long, RoomDeviceBindDO> masterLockMap = roomDeviceBindMapper.selectActiveListByStoreId(storeId).stream()
                .filter(item -> "MASTER_LOCK".equals(item.getBindRole()))
                .collect(Collectors.toMap(RoomDeviceBindDO::getRoomId, item -> item, (a, b) -> a));

        // 3. 每个 MAC 最新一条安装日志：mac -> 日志
        Map<String, LockInstallLogDO> latestLogMap = lockInstallLogMongoRepository.selectLatestByStoreIdGroupByMac(storeId);

        // 4. 全量统计四个维度
        int bindDone = 0;
        int physicalDone = 0;
        int connectDone = 0;
        int verifyDone = 0;
        for (RoomDO room : allRooms) {
            RoomDeviceBindDO bind = masterLockMap.get(room.getId());
            boolean bd = bind != null;
            if (bd) {
                bindDone++;
            }
            String mac = bd ? normalizeMac(bind.getDeviceMac()) : null;
            LockInstallLogDO logDO = mac != null ? latestLogMap.get(mac) : null;
            if (isTabDone(logDO, "physical")) {
                physicalDone++;
            }
            if (isTabDone(logDO, "connect")) {
                connectDone++;
            }
            if (isTabDone(logDO, "verify")) {
                verifyDone++;
            }
        }
        int total = allRooms.size();
        List<LockInstallSummaryRespVO.StatItem> stats = new ArrayList<>();
        stats.add(buildStat("bind", "安装绑定", bindDone, total - bindDone));
        stats.add(buildStat("physical", "物理安装检验", physicalDone, total - physicalDone));
        stats.add(buildStat("connect", "门锁蓝牙测试", connectDone, total - connectDone));
        stats.add(buildStat("verify", "综合信息验证", verifyDone, total - verifyDone));
        resp.setStats(stats);

        // 5. 当前页房间列表（复用房态分页查询，带出硬件/固件版本、电量等）
        RoomStatusPageReqVO pageReqVO = new RoomStatusPageReqVO();
        pageReqVO.setStoreId(storeId);
        pageReqVO.setKeyword(trimmedKeyword);
        pageReqVO.setPageNo(pageNo);
        pageReqVO.setPageSize(pageSize);
        PageResult<RoomStatusJoinRespVO> joinPage = roomMapper.selectRoomStatusPage(pageReqVO);

        // 版本字段由 RoomMapper.selectRoomStatusPage 刻意不选（避免分页/COUNT 额外关联设备表），
        // 这里按当前页主门锁 MAC 批量查设备表补齐，口径与房态页 RoomServiceImpl 一致。
        Map<String, DeviceDO> pageDeviceVersions = Collections.emptyMap();
        Set<String> pageDeviceMacs = joinPage.getList().stream()
                .map(item -> masterLockMap.get(item.getRoomId()))
                .filter(bind -> bind != null)
                .map(RoomDeviceBindDO::getDeviceMac)
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toSet());
        if (!pageDeviceMacs.isEmpty()) {
            pageDeviceVersions = deviceMapper.selectList(new LambdaQueryWrapper<DeviceDO>()
                            .select(DeviceDO::getDeviceMac,
                                    DeviceDO::getHardwareVersion,
                                    DeviceDO::getFirmwareVersion)
                            .in(DeviceDO::getDeviceMac, pageDeviceMacs)
                            .eq(DeviceDO::getDeleted, false))
                    .stream()
                    .collect(Collectors.toMap(DeviceDO::getDeviceMac, device -> device, (a, b) -> a));
        }

        List<LockInstallSummaryRespVO.RoomInstallStatusVO> list = new ArrayList<>();
        for (RoomStatusJoinRespVO item : joinPage.getList()) {
            LockInstallSummaryRespVO.RoomInstallStatusVO vo = new LockInstallSummaryRespVO.RoomInstallStatusVO();
            vo.setRoomId(item.getRoomId());
            vo.setStoreId(item.getStoreId());
            vo.setNickNum(item.getNickNum());
            vo.setNum(item.getNum());
            vo.setBuildId(item.getBuildId());
            vo.setFloorId(item.getFloorId());
            vo.setTypeId(item.getTypeId());
            vo.setStatus(item.getStatus());
            vo.setLiveStatus(item.getLiveStatus());
            vo.setCleanState(item.getCleanState());
            // 版本优先取设备表按 MAC 批量查到的值，查不到再回退分页查询结果。
            RoomDeviceBindDO versionBind = masterLockMap.get(item.getRoomId());
            String versionMac = versionBind == null ? null : normalizeMac(versionBind.getDeviceMac());
            DeviceDO pageDevice = versionMac == null ? null : pageDeviceVersions.get(versionMac);
            vo.setHardwareVersion(pageDevice != null ? pageDevice.getHardwareVersion() : item.getHardwareVersion());
            vo.setFirmwareVersion(pageDevice != null ? pageDevice.getFirmwareVersion() : item.getFirmwareVersion());
            vo.setPowerLevel(parsePower(item.getPower()));

            RoomDeviceBindDO bind = masterLockMap.get(item.getRoomId());
            boolean bd = bind != null;
            String mac = bd ? normalizeMac(bind.getDeviceMac()) : null;
            vo.setDeviceMac(mac != null ? mac : "");
            vo.setHasBoundLock(bd);
            vo.setBindDone(bd);

            LockInstallLogDO logDO = mac != null ? latestLogMap.get(mac) : null;
            vo.setPhysicalDone(isTabDone(logDO, "physical"));
            vo.setConnectDone(isTabDone(logDO, "connect"));
            vo.setVerifyDone(isTabDone(logDO, "verify"));
            list.add(vo);
        }
        resp.setList(list);
        resp.setTotal(joinPage.getTotal());
        return resp;
    }

    /**
     * 判断指定页签是否完成：最新日志中该 tabType 下已测试项条数达到预期值。
     * 已测试指 testResult 为"正常"或"异常"（"未测试"不计）。
     */
    private boolean isTabDone(LockInstallLogDO logDO, String tabType) {
        if (logDO == null || StrUtil.isBlank(logDO.getTestItemsJson())) {
            return false;
        }
        Integer expected = EXPECTED_TAB_COUNTS.get(tabType);
        if (expected == null) {
            return false;
        }
        try {
            JSONArray arr = JSONUtil.parseArray(logDO.getTestItemsJson());
            int count = 0;
            for (Object o : arr) {
                JSONObject obj = (JSONObject) o;
                String t = obj.getStr("tabType");
                String r = obj.getStr("testResult");
                if (tabType.equalsIgnoreCase(t) && ("正常".equals(r) || "异常".equals(r))) {
                    count++;
                }
            }
            return count >= expected;
        } catch (Exception e) {
            log.warn("【安装调试汇总】解析 testItemsJson 失败: tabType={}, json={}", tabType, logDO.getTestItemsJson(), e);
            return false;
        }
    }

    private LockInstallSummaryRespVO.StatItem buildStat(String key, String title, int done, int todo) {
        LockInstallSummaryRespVO.StatItem stat = new LockInstallSummaryRespVO.StatItem();
        stat.setKey(key);
        stat.setTitle(title);
        stat.setDone(done);
        stat.setTodo(todo < 0 ? 0 : todo);
        return stat;
    }

    private List<LockInstallSummaryRespVO.StatItem> buildEmptyStats() {
        List<LockInstallSummaryRespVO.StatItem> stats = new ArrayList<>();
        for (String[] stage : STAGE_META) {
            stats.add(buildStat(stage[0], stage[1], 0, 0));
        }
        return stats;
    }

    private Integer parsePower(String power) {
        if (StrUtil.isBlank(power)) {
            return null;
        }
        try {
            return Integer.parseInt(power.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private String normalizeMac(String mac) {
        if (mac == null) {
            return null;
        }
        return mac.trim().replace(":", "").replace("-", "").replace(" ", "").toUpperCase();
    }
}