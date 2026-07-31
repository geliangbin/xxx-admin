package com.nexloko.lkl.module.hotel.service.log;

import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.log.LogDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mongo.log.LogMongoRepository;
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
        return logMongoRepository.selectByBusinessId(id);
    }

    @Override
    public PageResult<LogDO> getLogPage(LogPageReqVO pageReqVO) {
        return logMongoRepository.selectPage(pageReqVO);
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
        if (reqVO == null || reqVO.getStoreId() == null || reqVO.getDeviceId() == null) {
            return;
        }
        if (!isBClientBleLog(reqVO)) {
            return;
        }
        String cmd = normalizeCmd(reqVO.getCmd());
        if (!"B0".equals(cmd) && !"B1".equals(cmd) && !"B2".equals(cmd) && !"B3".equals(cmd)) {
            return;
        }

        String roomLockMac = resolveRoomLockMac(reqVO.getStoreId(), reqVO.getDeviceId());
        if (!isValidMac(roomLockMac)) {
            return;
        }

        String oldMac = normalizeMac(reqVO.getDeviceMac());
        if (isValidMac(oldMac) && oldMac.equalsIgnoreCase(roomLockMac) && !isProbablyB1PseudoMac(oldMac)) {
            return;
        }

        reqVO.setDeviceMac(roomLockMac);
        reqVO.setDescription(replaceMacText(reqVO.getDescription(), oldMac, roomLockMac));
        reqVO.setContentStr(reqVO.getContentStr());
        log.warn("[repairBClientBleDeviceMacBeforeInsert][B端BLE日志设备MAC已纠正 storeId={}, roomId={}, roomNo={}, cmd={}, oldMac={}, roomLockMac={}]",
                reqVO.getStoreId(), reqVO.getDeviceId(), reqVO.getRoom(), reqVO.getCmd(), oldMac, roomLockMac);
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