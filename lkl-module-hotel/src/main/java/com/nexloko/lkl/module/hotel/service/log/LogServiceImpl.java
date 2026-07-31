package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.alert.AlertEventService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import java.util.List;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.WRITE_CARD_HAS_RELATED_DATA;

/**
 * 日志记录 Service 实现类。
 *
 * <p>重要：门锁日志已迁移到 MongoDB，后台日志相关查询不再走 MySQL lock_log。</p>
 */
@Service
@Validated
@Slf4j
public class LogServiceImpl implements LogService {

    @Resource
    private LogMongoRepository logMongoRepository;

    @Resource
    private AlertEventService alertEventService;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private RoomMapper roomMapper;

    @Override
    public Long createLog(LogSaveReqVO createReqVO) {
        repairBClientBleProtocolBeforeInsert(createReqVO);
        repairBClientBleDeviceMacBeforeInsert(createReqVO);
        Long id = logMongoRepository.insert(createReqVO);
        triggerFlyRoomAlert(id);
        return id;
    }

    @Override
    public boolean existsByCmdAndMessageIdAndDeviceMac(String cmd, String messageId, String deviceMac) {
        return logMongoRepository.existsByCmdAndMessageIdAndDeviceMac(cmd, messageId, deviceMac);
    }

    @Override
    public void updateLog(LogSaveReqVO updateReqVO) {
        validateLogExists(updateReqVO.getId());
        boolean success = logMongoRepository.updateByBusinessId(updateReqVO);
        if (!success) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public void deleteLog(Long id) {
        validateLogExists(id);
        boolean success = logMongoRepository.softDeleteByBusinessId(id);
        if (!success) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public void deleteLogListByIds(List<Long> ids) {
        logMongoRepository.softDeleteByBusinessIds(ids);
    }

    private void validateLogExists(Long id) {
        if (id == null || logMongoRepository.selectByBusinessId(id) == null) {
            throw exception(WRITE_CARD_HAS_RELATED_DATA);
        }
    }

    @Override
    public LogDO getLog(Long id) {
        LogDO logDO = logMongoRepository.selectByBusinessId(id);
        repairDeviceMacBeforeResponse(logDO);
        return logDO;
    }

    @Override
    public PageResult<LogDO> getLogPage(LogPageReqVO pageReqVO) {
        PageResult<LogDO> pageResult = logMongoRepository.selectPage(pageReqVO);
        if (pageResult != null && pageResult.getList() != null) {
            pageResult.getList().forEach(this::repairDeviceMacBeforeResponse);
        }
        return pageResult;
    }


    /**
     * 入库前最后一道防线：纠正历史/上游错位的 B端 BLE 协议字段。
     *
     * <p>正确语义：</p>
     * <ul>
     *     <li>cmd = 当前日志真实协议头，例如 B0/B1/B2/B3；</li>
     *     <li>sendCmd = B0/B2 等上传包内携带的“原下发指令头”，例如 A0/A2/A4；</li>
     *     <li>content/contentStr = 完整原始上传报文，不能把完整 B0 包塞进 sendCmd。</li>
     * </ul>
     */
    private void repairBClientBleProtocolBeforeInsert(LogSaveReqVO reqVO) {
        if (reqVO == null || !isBClientBleLog(reqVO)) {
            return;
        }
        if (reqVO.getType() == null || reqVO.getType() != 2) {
            return;
        }
        String rawHex = findBleUploadPacket(reqVO);
        if (rawHex == null || rawHex.length() < 2) {
            return;
        }
        String packetCmd = normalizeCmd(rawHex.substring(0, 2));
        if (!isBleUploadPacketCommand(packetCmd)) {
            return;
        }

        String oldCmd = normalizeCmd(reqVO.getCmd());
        String oldSendCmd = reqVO.getSendCmd();

        reqVO.setCmd(packetCmd);
        reqVO.setContentStr(rawHex);

        if ("B0".equals(packetCmd)) {
            String originalCmd = rawHex.length() >= 4 ? normalizeCmd(rawHex.substring(2, 4)) : null;
            reqVO.setSendCmd(originalCmd);
            reqVO.setContent(rawHex);
        } else if ("B1".equals(packetCmd)) {
            reqVO.setSendCmd(null);
        } else if ("B2".equals(packetCmd)) {
            // B2: B2 + UTC(4B) + 原下发指令头(1B) + 指令序号(3B) + 上传模式 + 内容...
            String originalCmd = rawHex.length() >= 12 ? normalizeCmd(rawHex.substring(10, 12)) : null;
            reqVO.setSendCmd(originalCmd);
        } else if ("B3".equals(packetCmd)) {
            reqVO.setSendCmd(null);
        }

        if (!packetCmd.equals(oldCmd) || looksLikeBleUploadPacket(oldSendCmd)) {
            log.warn("[repairBClientBleProtocolBeforeInsert][B端BLE协议字段已纠正 storeId={}, roomId={}, roomNo={}, oldCmd={}, newCmd={}, oldSendCmd={}, newSendCmd={}, raw={}]",
                    reqVO.getStoreId(), reqVO.getDeviceId(), reqVO.getRoom(), oldCmd, reqVO.getCmd(), oldSendCmd, reqVO.getSendCmd(), rawHex);
        }
    }

    private String findBleUploadPacket(LogSaveReqVO reqVO) {
        String[] candidates = new String[]{reqVO.getContentStr(), reqVO.getContent(), reqVO.getDescription(), reqVO.getSendCmd()};
        String best = null;
        for (String candidate : candidates) {
            String hex = extractHex(candidate);
            if (!looksLikeBleUploadPacket(hex)) {
                continue;
            }
            if (best == null || hex.length() > best.length()) {
                best = hex;
            }
        }
        return best;
    }

    private String extractHex(String text) {
        if (text == null) {
            return null;
        }

        // JDK8 注意：
        // 1. Java 字符串里不能直接写 \s，必须写成 \\s
        // 2. Java 字符串里不能直接写 payload\.data，必须写成 payload\\.data
        String compact = text.trim()
                .replace("0x", "")
                .replace("0X", "")
                .replaceAll("[\\s:：,，、-]", "")
                .toUpperCase();

        if (compact.matches("(?i)^[0-9a-f]{8,}$") && compact.length() % 2 == 0) {
            return compact;
        }

        java.util.regex.Matcher marked = java.util.regex.Pattern
                .compile("(?i)(?:原始数据|下发指令|payload\\.data|data)\\s*[:：=]\\s*(?:0x)?([0-9a-f]{8,})")
                .matcher(text);

        if (marked.find()) {
            String value = marked.group(1).toUpperCase();
            if (value.length() % 2 == 0) {
                return value;
            }
        }

        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?i)(?:0x)?([0-9a-f]{8,})")
                .matcher(text);

        String longest = null;
        while (matcher.find()) {
            String value = matcher.group(1).toUpperCase();
            if (value.length() % 2 != 0) {
                continue;
            }
            if (longest == null || value.length() > longest.length()) {
                longest = value;
            }
        }

        return longest;
    }



    private boolean looksLikeBleUploadPacket(String hex) {
        if (hex == null || hex.length() < 4) {
            return false;
        }
        return isBleUploadPacketCommand(normalizeCmd(hex.substring(0, 2)));
    }

    private boolean isBleUploadPacketCommand(String cmd) {
        return "B0".equals(cmd) || "B1".equals(cmd) || "B2".equals(cmd) || "B3".equals(cmd);
    }

    /**
     * 入库前最后一道防线：B端小程序 BLE 的 B1/B2/B3 回包自身没有真实门锁 MAC，
     * 一旦上游把 B1 业务字段误当成 MAC，这里强制按房间绑定关系纠正。
     */
    private void repairBClientBleDeviceMacBeforeInsert(LogSaveReqVO reqVO) {
        if (reqVO == null || reqVO.getStoreId() == null) {
            return;
        }

        String cmd = normalizeCmd(reqVO.getCmd());
        String oldMac = normalizeMac(reqVO.getDeviceMac());
        if (!shouldRepairDoorLockMac(cmd, reqVO.getPlatformSource(), reqVO.getLogScene(), reqVO.getSource(), reqVO.getDescription(), oldMac)) {
            return;
        }

        String rawHex = findBleUploadPacket(reqVO);
        String roomLockMac = resolveCorrectDoorLockMac(reqVO.getStoreId(), reqVO.getDeviceId(), reqVO.getRoom(), oldMac, rawHex);
        if (!isValidMac(roomLockMac)) {
            if (!isValidMac(oldMac) || isProbablyB1PseudoMac(oldMac)) {
                log.warn("[repairBClientBleDeviceMacBeforeInsert][未能纠正门锁MAC：未找到房间主门锁绑定 storeId={}, roomId={}, roomNo={}, cmd={}, oldMac={}]",
                        reqVO.getStoreId(), reqVO.getDeviceId(), reqVO.getRoom(), reqVO.getCmd(), oldMac);
            }
            return;
        }

        if (roomLockMac.equalsIgnoreCase(oldMac)) {
            return;
        }

        reqVO.setDeviceMac(roomLockMac);
        reqVO.setDescription(replaceMacText(reqVO.getDescription(), oldMac, roomLockMac));
        log.warn("[repairBClientBleDeviceMacBeforeInsert][门锁日志设备MAC已纠正 storeId={}, roomId={}, roomNo={}, cmd={}, oldMac={}, roomLockMac={}]",
                reqVO.getStoreId(), reqVO.getDeviceId(), reqVO.getRoom(), reqVO.getCmd(), oldMac, roomLockMac);
    }

    /**
     * 查询/详情返回前再兜底纠正一次。
     *
     * <p>原因：历史 MongoDB 数据已经把 B1 物理记录里的业务字段误存到了 deviceMac，
     * 仅靠入库前修复无法改变旧数据，所以列表接口也必须修复后再给前端。</p>
     */
    private void repairDeviceMacBeforeResponse(LogDO logDO) {
        if (logDO == null || logDO.getStoreId() == null) {
            return;
        }

        String cmd = normalizeCmd(logDO.getCmd());
        String oldMac = normalizeMac(logDO.getDeviceMac());
        if (!shouldRepairDoorLockMac(cmd, logDO.getPlatformSource(), logDO.getLogScene(), logDO.getSource(), logDO.getDescription(), oldMac)) {
            return;
        }

        String rawHex = findRawPacket(logDO.getContentStr(), logDO.getContent(), logDO.getDescription(), logDO.getSendCmd());
        String roomLockMac = resolveCorrectDoorLockMac(logDO.getStoreId(), logDO.getDeviceId(), logDO.getRoom(), oldMac, rawHex);
        if (!isValidMac(roomLockMac) || roomLockMac.equalsIgnoreCase(oldMac)) {
            return;
        }

        logDO.setDeviceMac(roomLockMac);
        logDO.setDescription(replaceMacText(logDO.getDescription(), oldMac, roomLockMac));
        log.warn("[repairDeviceMacBeforeResponse][门锁日志展示MAC已纠正 storeId={}, roomId={}, roomNo={}, cmd={}, oldMac={}, roomLockMac={}, logId={}]",
                logDO.getStoreId(), logDO.getDeviceId(), logDO.getRoom(), logDO.getCmd(), oldMac, roomLockMac, logDO.getId());
    }


    private boolean shouldRepairDoorLockMac(String cmd,
                                            String platformSource,
                                            String logScene,
                                            String source,
                                            String description,
                                            String currentMac) {
        boolean uploadCommand = isBleUploadPacketCommand(cmd) || "B5".equals(cmd);
        if (!uploadCommand) {
            return false;
        }

        String platform = LockLogPlatformConstants.normalizePlatformSource(platformSource, logScene, cmd, source, description);
        boolean bClientBle = LockLogPlatformConstants.PLATFORM_B_CLIENT.equals(platform)
                || containsIgnoreCase(logScene, "B_CLIENT")
                || containsIgnoreCase(source, "B端")
                || containsIgnoreCase(description, "B端小程序")
                || containsIgnoreCase(source, "B端蓝牙")
                || containsIgnoreCase(description, "B端蓝牙");

        // B1/B5 物理记录里常见的 0002C30E0104/0002C4FF0104 不是 MAC，是协议体字段。
        boolean pseudoPhysicalMac = isProbablyB1PseudoMac(currentMac)
                && ("B1".equals(cmd) || "B5".equals(cmd) || isBleUploadPacketCommand(cmd));

        return bClientBle || pseudoPhysicalMac;
    }

    private String resolveCorrectDoorLockMac(Long storeId,
                                             Long candidateRoomId,
                                             String roomNo,
                                             String currentMac,
                                             String rawHex) {
        // B0 完整回包里带真实门锁 MAC，优先使用协议中的 MAC。
        String fromB0Raw = extractDoorLockMacFromB0Raw(rawHex);
        if (isValidMac(fromB0Raw)) {
            return fromB0Raw;
        }

        // 优先按房号/别名找房间。截图这种列表通常有 room 字段，最不容易把 deviceId 误解成 h_device.id。
        String byRoomNo = resolveRoomNoLockMac(storeId, roomNo);
        if (isValidMac(byRoomNo)) {
            return byRoomNo;
        }

        // 其次把 deviceId 当房间 ID 处理。当前日志链路大量使用 deviceId 保存 roomId。
        if (candidateRoomId != null && isExistingRoom(storeId, candidateRoomId)) {
            String byRoomId = resolveRoomLockMac(storeId, candidateRoomId);
            if (isValidMac(byRoomId)) {
                return byRoomId;
            }
        }

        // 再兜底：如果 deviceId 实际是 h_device.id，则先通过绑定表反查 roomId，再取主门锁 MAC。
        String byBindDeviceId = resolveBindDeviceIdLockMac(storeId, candidateRoomId);
        if (isValidMac(byBindDeviceId)) {
            return byBindDeviceId;
        }

        // 最后兜底：如果当前 deviceMac 是房间里某个子设备/旧设备 MAC，则取该房间主门锁 MAC。
        String byCurrentMac = resolveBindMacLockMac(storeId, currentMac);
        if (isValidMac(byCurrentMac)) {
            return byCurrentMac;
        }

        return null;
    }

    private String resolveRoomNoLockMac(Long storeId, String roomNo) {
        if (storeId == null || roomNo == null || roomNo.trim().isEmpty()) {
            return null;
        }
        try {
            RoomDO room = roomMapper.selectByStoreIdAndRoomNoForAlert(storeId, roomNo);
            if (room == null || room.getId() == null) {
                return null;
            }
            return resolveRoomLockMac(storeId, room.getId());
        } catch (Exception ex) {
            log.warn("[resolveRoomNoLockMac][按房号查询主门锁失败 storeId={}, roomNo={}, reason={}]", storeId, roomNo, ex.getMessage());
            return null;
        }
    }

    private boolean isExistingRoom(Long storeId, Long roomId) {
        if (storeId == null || roomId == null) {
            return false;
        }
        try {
            return roomMapper.selectByIdAndStoreId(roomId, storeId) != null;
        } catch (Exception ex) {
            log.warn("[isExistingRoom][查询房间失败 storeId={}, roomId={}, reason={}]", storeId, roomId, ex.getMessage());
            return false;
        }
    }

    private String resolveBindDeviceIdLockMac(Long storeId, Long deviceId) {
        if (storeId == null || deviceId == null) {
            return null;
        }
        try {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceId(storeId, deviceId);
            if (bind == null || bind.getRoomId() == null) {
                return null;
            }
            return resolveRoomLockMac(storeId, bind.getRoomId());
        } catch (Exception ex) {
            log.warn("[resolveBindDeviceIdLockMac][按绑定设备ID反查主门锁失败 storeId={}, deviceId={}, reason={}]", storeId, deviceId, ex.getMessage());
            return null;
        }
    }

    private String resolveBindMacLockMac(Long storeId, String deviceMac) {
        if (storeId == null || deviceMac == null || !deviceMac.matches("(?i)^[0-9a-f]{12}$")) {
            return null;
        }
        try {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByStoreIdAndDeviceMac(storeId, deviceMac);
            if (bind == null || bind.getRoomId() == null) {
                return null;
            }
            return resolveRoomLockMac(storeId, bind.getRoomId());
        } catch (Exception ex) {
            log.warn("[resolveBindMacLockMac][按绑定MAC反查主门锁失败 storeId={}, deviceMac={}, reason={}]", storeId, deviceMac, ex.getMessage());
            return null;
        }
    }

    private String extractDoorLockMacFromB0Raw(String rawHex) {
        String raw = extractHex(rawHex);
        if (raw == null || raw.length() < 38 || !raw.startsWith("B0")) {
            return null;
        }
        String mac = normalizeMac(raw.substring(26, 38));
        return isValidMac(mac) ? mac : null;
    }

    private String findRawPacket(String... values) {
        String best = null;
        if (values == null) {
            return null;
        }
        for (String value : values) {
            String hex = extractHex(value);
            if (hex == null) {
                continue;
            }
            if (looksLikeBleUploadPacket(hex) || hex.startsWith("B5")) {
                if (best == null || hex.length() > best.length()) {
                    best = hex;
                }
            }
        }
        return best;
    }

    private boolean isBClientBleLog(LogSaveReqVO reqVO) {
        String platform = LockLogPlatformConstants.normalizePlatformSource(
                reqVO.getPlatformSource(), reqVO.getLogScene(), reqVO.getCmd(), reqVO.getSource(), reqVO.getDescription());
        return LockLogPlatformConstants.PLATFORM_B_CLIENT.equals(platform)
                || containsIgnoreCase(reqVO.getLogScene(), "B_CLIENT")
                || containsIgnoreCase(reqVO.getSource(), "B端")
                || containsIgnoreCase(reqVO.getDescription(), "B端小程序");
    }

    private String resolveRoomLockMac(Long storeId, Long roomId) {
        try {
            List<RoomDeviceBindDO> binds = roomDeviceBindMapper.selectActiveListByRoomId(storeId, roomId);
            String mac = pickBestLockMac(binds);
            if (isValidMac(mac)) {
                return mac;
            }
        } catch (Exception ex) {
            log.warn("[resolveRoomLockMac][查询房间绑定失败 storeId={}, roomId={}, reason={}]", storeId, roomId, ex.getMessage());
        }
        return null;
    }

    private String pickBestLockMac(List<RoomDeviceBindDO> binds) {
        if (binds == null || binds.isEmpty()) {
            return null;
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isMasterLockBind(bind)) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac)) return mac;
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (bind != null && bind.getDeviceType() != null && bind.getDeviceType() == 1) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac)) return mac;
            }
        }
        for (RoomDeviceBindDO bind : binds) {
            if (isProductLockBind(bind)) {
                String mac = normalizeMac(bind.getDeviceMac());
                if (isValidMac(mac)) return mac;
            }
        }
        return null;
    }

    private boolean isMasterLockBind(RoomDeviceBindDO bind) {
        if (bind == null) return false;
        String role = bind.getBindRole() == null ? "" : bind.getBindRole().trim().toUpperCase();
        return role.contains("MASTER_LOCK");
    }

    private boolean isProductLockBind(RoomDeviceBindDO bind) {
        if (bind == null || bind.getProductName() == null) return false;
        String name = bind.getProductName();
        return containsIgnoreCase(name, "门锁") || containsIgnoreCase(name, "lock");
    }

    private String replaceMacText(String text, String oldMac, String newMac) {
        if (text == null || oldMac == null || oldMac.isEmpty() || newMac == null || newMac.isEmpty()) {
            return text;
        }
        return text.replace(oldMac, newMac);
    }

    private boolean containsIgnoreCase(String text, String keyword) {
        return text != null && keyword != null && text.toLowerCase().contains(keyword.toLowerCase());
    }

    private String normalizeCmd(String value) {
        return value == null ? "" : value.trim().toUpperCase();
    }

    private String normalizeMac(String value) {
        if (value == null) {
            return null;
        }
        String mac = value.replace("0x", "").replace("0X", "").replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        if (mac.length() > 12) {
            mac = mac.substring(mac.length() - 12);
        }
        return mac;
    }

    private boolean isValidMac(String mac) {
        return mac != null && mac.matches("(?i)^[0-9a-f]{12}$") && !isProbablyB1PseudoMac(mac);
    }

    private boolean isProbablyB1PseudoMac(String mac) {
        String value = normalizeMac(mac);
        if (value == null || !value.matches("(?i)^[0-9a-f]{12}$")) {
            return false;
        }
        if (!value.startsWith("000")) {
            return false;
        }
        String physical = value.substring(6, 8);
        if ("FF".equalsIgnoreCase(physical)) {
            return true;
        }
        try {
            int physicalCode = Integer.parseInt(physical, 16);
            return (physicalCode >= 0x01 && physicalCode <= 0x1F)
                    || (physicalCode >= 0xE0 && physicalCode <= 0xF0);
        } catch (Exception ignore) {
            return false;
        }
    }

    /**
     * 门锁日志入库后，异步/容错地触发飞房和异常告警识别。
     *
     * <p>注意：这里不能反向影响日志写入主链路，哪怕规则配置、微信配置、Mongo 查询异常，
     * 也只能记录日志并放过，避免开锁/回调上报被告警系统拖垮。</p>
     */
    private void triggerFlyRoomAlert(Long id) {
        if (id == null) {
            return;
        }
        try {
            LogDO logDO = logMongoRepository.selectByBusinessId(id);
            alertEventService.detectByLockLog(logDO);
        } catch (Exception ex) {
            log.warn("[triggerFlyRoomAlert][飞房/异常告警识别失败 logId={}, reason={}]", id, ex.getMessage(), ex);
        }
    }
}