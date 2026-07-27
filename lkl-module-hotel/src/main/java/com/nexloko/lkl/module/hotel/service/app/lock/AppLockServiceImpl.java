package com.nexloko.lkl.module.hotel.service.app.lock;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import cn.hutool.json.JSONObject;
import com.nexloko.lkl.module.hotel.controller.admin.log.vo.LogSaveReqVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockReplyRespVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.room.RoomDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomdevicebind.RoomDeviceBindDO;
import com.nexloko.lkl.module.hotel.dal.mysql.room.RoomMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomdevicebind.RoomDeviceBindMapper;
import com.nexloko.lkl.module.hotel.enums.LockB0SourceEnum;
import com.nexloko.lkl.module.hotel.enums.LockExecuteResultEnum;
import com.nexloko.lkl.module.hotel.enums.log.LockLogPlatformConstants;
import com.nexloko.lkl.module.hotel.service.log.LogService;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

@Service
@Slf4j
public class AppLockServiceImpl implements AppLockService {

    @Resource
    private RoomMapper roomMapper;

    @Resource
    private RoomDeviceBindMapper roomDeviceBindMapper;

    @Resource
    private LogService logService;

    private static final AtomicLong MESSAGE_ID_COUNTER = new AtomicLong(System.currentTimeMillis() % 1000000);

    private static final String CODE_A0 = "A0";
    private static final String CODE_A1 = "A1";
    private static final String CODE_A2 = "A2";
    private static final String CODE_A3 = "A3";
    private static final String CODE_A4 = "A4";
    private static final String CODE_PWD = "PWD";
    private static final String CODE_QRCODE = "QRCODE";
    private static final String A2_FUNCTION_MODE = "09";  //激活

    @Override
    public LockReplyRespVO reportLockReply(Long roomId, Long storeId, String storeCode, String deviceMac, String phone, String content) {
        log.info("【AppLockService】上报门锁回包: roomId={}, storeId={}, deviceMac={}, content={}, phone={}", roomId, storeId, deviceMac, content, phone);

        Long finalStoreId = storeId;
        RoomDO room = null;
        if (roomId != null) {
            room = roomMapper.selectById(roomId);
            if (room != null) {
                finalStoreId = room.getStoreId();
                log.info("【AppLockService】根据roomId获取storeId: roomId={}, storeId={}", roomId, finalStoreId);
            }
        }

        if (StrUtil.isBlank(content)) {
            return LockReplyRespVO.builder()
                    .resMsg("回包内容为空")
                    .success(false)
                    .build();
        }

        String hex = content.toUpperCase().replaceAll("\\s", "");

        if (!hex.startsWith("B0")) {
            return LockReplyRespVO.builder()
                    .resMsg("非B0回包，暂不处理")
                    .success(true)
                    .build();
        }

        if (hex.length() < 38) {
            return LockReplyRespVO.builder()
                    .resMsg("B0回包长度不足")
                    .success(false)
                    .build();
        }

        String cmd = hex.substring(2, 4);
        String message = hex.substring(4, 10);
        String source = hex.substring(10, 12);
        String executeResult = hex.substring(12, 14);
        String power = hex.substring(14, 16);
        String version = hex.substring(16, 18);
        String time = hex.substring(18, 26);
        String reportDeviceMac = hex.substring(26, 38);
        String crc = hex.length() >= 40 ? hex.substring(38, 40) : null;

        String utcTimeStr = utcHexToBeijingTimeStr(time);
        int powerDecimal = Integer.parseInt(power, 16);
        String executeResultText = parseB0ResultName(executeResult);
        String sourceText = parseB0Source(source);

        log.info("【AppLockService】B0解析: sendCmd={}, messageId={}, source={}({}), executeResult={}({}), powerHex={}, powerDecimal={}, version={}, utcHex={}, utcTime={}, packetDeviceMac={}, crc={}",
                cmd, message, source, sourceText, executeResult, executeResultText, power, powerDecimal, version, time, utcTimeStr, reportDeviceMac, crc);

        if (finalStoreId != null) {
            roomMapper.updateRoomPowerByStoreIdAndDeviceId(finalStoreId, powerDecimal + "", reportDeviceMac);
            log.info("【AppLockService】更新房间电量: deviceMac={}, power={}", reportDeviceMac, powerDecimal);
        }

        if (room == null && StrUtil.isNotBlank(reportDeviceMac)) {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(reportDeviceMac);
            if (bind != null) {
                room = roomMapper.selectById(bind.getRoomId());
                finalStoreId = bind.getStoreId();
                log.info("【AppLockService】根据deviceMac找到绑定房间: deviceMac={}, roomId={}, storeId={}", reportDeviceMac, bind.getRoomId(), finalStoreId);
            }
        }

        if (room == null) {
            log.warn("【AppLockService】未找到绑定房间，无法保存日志: deviceMac={}, roomId={}", reportDeviceMac, roomId);
            String resultName = parseB0ResultName(executeResult);
            boolean isSuccess = isB0SuccessCode(executeResult);
            return LockReplyRespVO.builder()
                    .resMsg(resultName)
                    .success(isSuccess)
                    .build();
        }

        try {
            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(room.getStoreId());
            logVO.setDeviceId(room.getId());
            logVO.setRoom(room.getNum());
            logVO.setType(2);
            logVO.setLogScene("B_CLIENT");
            logVO.setPlatformSource(LockLogPlatformConstants.PLATFORM_B_CLIENT);
            logVO.setCmd(cmd);
            logVO.setSendCmd(hex);
            logVO.setMessageId(message);
            logVO.setSource(sourceText);
            logVO.setExecuteResult(executeResultText);
            logVO.setPower(powerDecimal + "");
            logVO.setVersion(version);
            logVO.setLockEventTime(parseBeijingDateTime(utcTimeStr));
            logVO.setDeviceMac(reportDeviceMac);
            logVO.setCrc(crc);
            logVO.setContent(hex);
            logVO.setContentStr(buildB0Description(cmd, message, source, sourceText, executeResult, executeResultText, powerDecimal, version, utcTimeStr, reportDeviceMac));
            logVO.setDescription(logVO.getContentStr());
            logVO.setSendTime(LocalDateTime.now());
            logVO.setPhone(phone);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】B0日志保存完成: roomId={}, roomNo={}, deviceMac={}, sendCmd={}, messageId={}, executeResult={}",
                    logVO.getDeviceId(), logVO.getRoom(), logVO.getDeviceMac(), logVO.getSendCmd(), logVO.getMessageId(), logVO.getExecuteResult());
        } catch (Exception ex) {
            log.error("【AppLockService】【reportLockReply】【写入Mongo门锁日志失败】roomId={}, roomNo={}, deviceMac={}, sendCmd={}, messageId={}, error={}",
                    room.getId(), room.getNum(), reportDeviceMac, cmd, message, ex.getMessage(), ex);
        }

        String resultName = parseB0ResultName(executeResult);
        boolean isSuccess = isB0SuccessCode(executeResult);
        return LockReplyRespVO.builder()
                .resMsg(resultName)
                .success(isSuccess)
                .build();
    }

    private String utcHexToBeijingTimeStr(String utcHex) {
        if (StrUtil.isBlank(utcHex) || utcHex.length() != 8) {
            return null;
        }
        try {
            long unixSeconds = Long.parseUnsignedLong(utcHex, 16);
            LocalDateTime beijingTime = LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(unixSeconds), ZoneOffset.ofHours(8));
            return beijingTime.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            log.warn("【AppLockService】UTC时间转换失败: utcHex={}", utcHex, e);
            return null;
        }
    }

    private LocalDateTime parseBeijingDateTime(String dateTimeStr) {
        if (StrUtil.isBlank(dateTimeStr)) {
            return null;
        }
        try {
            return LocalDateTime.parse(dateTimeStr, java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        } catch (Exception e) {
            return null;
        }
    }

    private String buildB0Description(String cmd, String message, String source, String sourceText, String executeResult, String executeResultText, int power, String version, String utcTimeStr, String deviceMac) {
        return String.format("B端小程序B0门锁回包：指令=%s，序号=%s，来源=%s(%s)，结果=%s(%s)，电量=%d%%，版本=%s，时间=%s，设备MAC=%s，原始数据=%s",
                cmd, message, source, sourceText, executeResult, executeResultText, power, version, utcTimeStr, deviceMac, source + message + source + executeResult);
    }

    private String parseB0Source(String source) {
        return LockB0SourceEnum.getByCode(source).getName();
    }

    private String parseB0ResultName(String resultCode) {
        return LockExecuteResultEnum.getByCode(resultCode).getName();
    }

    private boolean isB0SuccessCode(String code) {
        if (StrUtil.isBlank(code)) {
            return false;
        }
        String c = code.toUpperCase();
        return "01".equals(c) || "02".equals(c) || "03".equals(c);
    }

    private void saveBClientDownCommandLog(String cmd, String commandHex, String messageId,
                                           Long storeId, String storeCode, String macValue, String phone,
                                           String description) {
        try {
            RoomDeviceBindDO bind = roomDeviceBindMapper.selectActiveByDeviceMac(macValue);
            Long roomId = null;
            String roomNum = null;
            if (bind != null) {
                RoomDO room = roomMapper.selectById(bind.getRoomId());
                if (room != null) {
                    roomId = room.getId();
                    roomNum = room.getNum();
                    storeId = bind.getStoreId();
                }
            }

            LogSaveReqVO logVO = new LogSaveReqVO();
            logVO.setStoreId(storeId);
            logVO.setDeviceId(roomId);
            logVO.setRoom(roomNum);
            logVO.setType(1);
            logVO.setLogScene("B_CLIENT");
            logVO.setPlatformSource(LockLogPlatformConstants.PLATFORM_B_CLIENT);
            logVO.setCmd(cmd);
            logVO.setSendCmd(commandHex);
            logVO.setMessageId(messageId);
            logVO.setSource("B端小程序");
            logVO.setPhone(phone);
            logVO.setExecuteResult("B端小程序下发");
            logVO.setSendTime(LocalDateTime.now());
            logVO.setLockEventTime(LocalDateTime.now());
            logVO.setDeviceMac(macValue);
            logVO.setContent(commandHex);
            logVO.setContentStr(description);
            logVO.setDescription(description);
            logVO.setStoreCode(storeCode);

            logService.createLog(logVO);
            log.info("【AppLockService】【saveBClientDownCommandLog】B端小程序下发指令日志保存成功: cmd={}, messageId={}, mac={}, roomId={}",
                    cmd, messageId, macValue, roomId);
        } catch (Exception ex) {
            log.error("【AppLockService】【saveBClientDownCommandLog】【写入Mongo门锁日志失败】cmd={}, mac={}, error={}",
                    cmd, macValue, ex.getMessage(), ex);
        }
    }

    @Override
    public LockCmdRespVO getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode,
                                       String building, String floor, String baseId, Integer validSeconds) throws Exception {
        log.info("【AppLockService】生成门锁指令: code={}, macValue={}, storeId={}, storeCode={}",
                code, macValue, storeId, storeCode);

        String codeUpper = code.toUpperCase();
        String command;
        String password = null;
        String qrcode = null;
        String qrcodeBase64 = null;
        String cmd1 = null;
        String cmd2 = null;

        if (CODE_A4.equals(codeUpper)) {
            String messageIdForA4 = generateMessageId();
            String storeIdHex = normalizeStoreIdToHex(storeCode);
            String buildingHex = StrUtil.blankToDefault(building, "00");
            String floorHex = StrUtil.blankToDefault(floor, "0000");
            String baseIdHex = StrUtil.blankToDefault(baseId, "00000000");
            int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 10;
            command = LockUtil2.buildA4OpenLockCommand(
                    storeIdHex,
                    macValue,
                    messageIdForA4,
                    baseIdHex,
                    buildingHex,
                    floorHex,
                    validSec,
                    functionMode
            );
            if (command != null && command.length() == 40) {
                cmd1 = command.substring(0, 32);
                cmd2 = command.substring(32);
            }
            saveBClientDownCommandLog(CODE_A4, command, messageIdForA4, storeId, storeCode, macValue, phone,
                    "B端小程序下发A4开锁指令：指令=A4，序号=" + messageIdForA4 + "，MAC=" + macValue + "，下发指令=" + command);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_PWD.equals(codeUpper)) {
            password = generateOfflinePassword(storeCode, macValue);
            command = "pwd";
        } else if (CODE_QRCODE.equals(codeUpper)) {
            password = generateOfflinePassword(storeCode, macValue);
            String a4Command = buildA4CommandWithParams(storeCode, macValue, building, floor, baseId, validSeconds, functionMode);
            JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
            qrcode = qrcodeJson.toString();
            QrConfig config = new QrConfig(256, 256);
            byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcode, config);
            qrcodeBase64 = "data:image/png;base64," + Base64.encode(qrcodeBytes);
            command = "qrcode";
        } else if (CODE_A0.equals(codeUpper)) {
            String messageId = generateMessageId();
            command = buildA0Command(storeCode, macValue, messageId);
            saveBClientDownCommandLog(CODE_A0, command, messageId, storeId, storeCode, macValue, phone,
                    "B端小程序下发A0对时指令：指令=A0，序号=" + messageId + "，MAC=" + macValue + "，下发指令=" + command);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_A1.equals(codeUpper)) {
            String storeIdHex = normalizeStoreIdToHex(storeCode);
            String messageId = generateMessageId();
            command = LockUtil2.cmdA1(CODE_A1, storeIdHex, macValue, messageId, functionMode);
            saveBClientDownCommandLog(CODE_A1, command, messageId, storeId, storeCode, macValue, phone,
                    "B端小程序下发A1功能指令：指令=A1，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode + "，下发指令=" + command);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_A2.equals(codeUpper)) {
            String messageId = generateMessageId();
            command = buildA2Command(storeCode, macValue, content, functionMode, messageId);
            saveBClientDownCommandLog(CODE_A2, command, messageId, storeId, storeCode, macValue, phone,
                    "B端小程序下发A2激活指令：指令=A2，序号=" + messageId + "，MAC=" + macValue + "，功能模式=" + functionMode + "，下发指令=" + command);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else {
            throw new IllegalArgumentException("不支持的指令码: " + code);
        }

        log.info("【AppLockService】指令生成成功: code={}, command={}, password={}", codeUpper, command, password);

        return LockCmdRespVO.builder()
                .command(command)
                .password(password)
                .qrcode(qrcode)
                .qrcodeBase64(qrcodeBase64)
                .cmd1(cmd1)
                .cmd2(cmd2)
                .build();
    }

    private String buildA4CommandWithParams(String storeCode, String macValue, String building, String floor, String baseId, Integer validSeconds, String functionMode) throws Exception {
        String messageId = generateMessageId();
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String buildingHex = StrUtil.blankToDefault(building, "00");
        String floorHex = StrUtil.blankToDefault(floor, "0000");
        String baseIdHex = StrUtil.blankToDefault(baseId, "00000000");
        int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 10;

        return LockUtil2.buildA4OpenLockCommand(
                storeIdHex,
                macValue,
                messageId,
                baseIdHex,
                buildingHex,
                floorHex,
                validSec,
                functionMode
        );
    }

    private String generateOfflinePassword(String storeCode, String macValue) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.offlineSecret(storeIdHex, macValue, "00");
    }

    private JSONObject buildQrcodeContent(String storeCode, String macValue, String command, String password) {
        JSONObject json = new JSONObject();
        json.put("storeCode", storeCode);
        json.put("mac", macValue);
        json.put("cmd", command);
        if (password != null) {
            json.put("pwd", password);
        }
        json.put("timestamp", System.currentTimeMillis());
        return json;
    }

    private String buildQrcodeCommand(String storeCode, String macValue) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String password = LockUtil2.offlineSecret(storeIdHex, macValue, "00");
        String a4Command = buildA4CommandWithParams(storeCode, macValue, null, null, null, 10, null);
        JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
        QrConfig config = new QrConfig(256, 256);
        byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcodeJson.toString(), config);
        return "data:image/png;base64," + Base64.encode(qrcodeBytes);
    }

    private String buildA0Command(String storeCode, String macValue, String messageId) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.cmdA0(CODE_A0, storeIdHex, macValue, messageId);
    }

    private String buildA1Command(String storeCode, String macValue, String content, String functionMode, String messageId) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String mode = StrUtil.blankToDefault(functionMode, "01");
        return LockUtil2.cmdA1(CODE_A1, storeIdHex, macValue, messageId, mode);
    }

    private String buildA2Command(String storeCode, String macValue, String content, String functionMode, String messageId) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String cmdContent = StrUtil.blankToDefault(content, storeCode);
        String mode = StrUtil.blankToDefault(functionMode, A2_FUNCTION_MODE);
        return LockUtil2.cmdA2("A2", storeIdHex, macValue, messageId, mode, cmdContent);
    }

    private String buildA3Command(String cardUuid) throws Exception {
        return LockUtil2.cmdA3(cardUuid);
    }

    private String buildA4Command(String storeCode, String macValue) throws Exception {
        return buildA4CommandWithParams(storeCode, macValue, null, null, null, null, null);
    }

    private String generateMessageId() {
        long id = MESSAGE_ID_COUNTER.incrementAndGet() % 1000000;
        return String.format("%06d", id);
    }

    private String normalizeStoreIdToHex(String storeCode) {
        if (StrUtil.isBlank(storeCode)) {
            return "000000000000";
        }
        String cleanCode = storeCode.replaceAll("[^0-9A-Fa-f]", "");
        if (cleanCode.length() < 12) {
            cleanCode = String.format("%012d", new BigInteger(cleanCode.isEmpty() ? "0" : cleanCode, 16));
        } else if (cleanCode.length() > 12) {
            cleanCode = cleanCode.substring(cleanCode.length() - 12);
        }
        return cleanCode.toUpperCase();
    }
}